package com.example.calling

import android.content.Context
import com.example.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class IceServer(
    val urls: List<String>,
    val username: String? = null,
    val credential: String? = null
)

data class IceDiagnostics(
    val hasStun: Boolean,
    val hasTurn: Boolean,
    val stunServers: List<String>,
    val turnServers: List<String>,
    val turnUsernameConfigured: Boolean,
    val isReadyForDirectP2P: Boolean,
    val isReadyForRelay: Boolean,
    val providerNotice: String
)

/**
 * WebRTC ICE, STUN & TURN server configuration manager.
 * Supplies standard discovery STUN servers and configurable TURN relay servers
 * required for NAT traversal across restrictive cellular and enterprise networks.
 *
 * Supports:
 * - BuildConfig / .env static injection
 * - Ephemeral temporary credential retrieval from Metered.ca or custom REST endpoints
 * - Device SharedPreferences persistence for testing without recompilation
 */
object IceServerConfig {

    private const val PREFS_NAME = "webrtc_calling_prefs"
    private const val KEY_CUSTOM_STUN = "custom_stun_urls"
    private const val KEY_CUSTOM_TURN = "custom_turn_urls"
    private const val KEY_TURN_USERNAME = "custom_turn_username"
    private const val KEY_TURN_CREDENTIAL = "custom_turn_credential"

    // Standard public STUN servers for address discovery (NAT traversal)
    val DEFAULT_STUN_SERVERS = listOf(
        "stun:stun.l.google.com:19302",
        "stun:stun1.l.google.com:19302",
        "stun:stun2.l.google.com:19302"
    )

    private var customStunUrls: List<String>? = null
    private var customTurnUrls: List<String>? = null
    private var turnUsername: String? = null
    private var turnCredential: String? = null
    private var appContext: Context? = null

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    init {
        // Read configuration from BuildConfig (.env / .env.example) with environment fallback
        try {
            val bcStun = try { BuildConfig.STUN_SERVER_URL } catch (_: Throwable) { null }
            val envStun = bcStun ?: System.getenv("STUN_SERVER_URL")
            if (!envStun.isNullOrBlank()) {
                customStunUrls = envStun.split(",").map { it.trim() }.filter { it.isNotEmpty() }
            }

            val bcTurn = try { BuildConfig.TURN_SERVER_URL } catch (_: Throwable) { null }
            val envTurn = bcTurn ?: System.getenv("TURN_SERVER_URL")
            if (!envTurn.isNullOrBlank()) {
                customTurnUrls = envTurn.split(",").map { it.trim() }.filter { it.isNotEmpty() }
            }

            val bcUser = try { BuildConfig.TURN_USERNAME } catch (_: Throwable) { null }
            turnUsername = bcUser ?: System.getenv("TURN_USERNAME")

            val bcCred = try { BuildConfig.TURN_CREDENTIAL } catch (_: Throwable) { null }
            turnCredential = bcCred ?: System.getenv("TURN_CREDENTIAL")
        } catch (_: Exception) {
            // Non-fatal if environment inspection is restricted
        }
    }

    fun initContext(context: Context) {
        appContext = context.applicationContext
        loadPersistedConfig()
    }

    private fun loadPersistedConfig() {
        val ctx = appContext ?: return
        try {
            val prefs = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val stunStr = prefs.getString(KEY_CUSTOM_STUN, null)
            if (!stunStr.isNullOrBlank()) {
                customStunUrls = stunStr.split(",").map { it.trim() }.filter { it.isNotEmpty() }
            }
            val turnStr = prefs.getString(KEY_CUSTOM_TURN, null)
            if (!turnStr.isNullOrBlank()) {
                customTurnUrls = turnStr.split(",").map { it.trim() }.filter { it.isNotEmpty() }
            }
            val uName = prefs.getString(KEY_TURN_USERNAME, null)
            if (!uName.isNullOrBlank()) {
                turnUsername = uName
            }
            val uCred = prefs.getString(KEY_TURN_CREDENTIAL, null)
            if (!uCred.isNullOrBlank()) {
                turnCredential = uCred
            }
        } catch (_: Exception) {}
    }

    fun configureTurn(
        urls: List<String>,
        username: String? = null,
        credential: String? = null,
        persist: Boolean = false
    ) {
        customTurnUrls = urls
        turnUsername = username
        turnCredential = credential

        if (persist && appContext != null) {
            try {
                val prefs = appContext!!.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                prefs.edit()
                    .putString(KEY_CUSTOM_TURN, urls.joinToString(","))
                    .putString(KEY_TURN_USERNAME, username ?: "")
                    .putString(KEY_TURN_CREDENTIAL, credential ?: "")
                    .apply()
            } catch (_: Exception) {}
        }
    }

    fun configureStun(urls: List<String>, persist: Boolean = false) {
        customStunUrls = urls
        if (persist && appContext != null) {
            try {
                val prefs = appContext!!.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                prefs.edit().putString(KEY_CUSTOM_STUN, urls.joinToString(",")).apply()
            } catch (_: Exception) {}
        }
    }

    fun getIceServers(): List<IceServer> {
        val servers = mutableListOf<IceServer>()

        // 1. STUN Servers (Always configured for public candidate gathering)
        val stunList = customStunUrls ?: DEFAULT_STUN_SERVERS
        servers.add(IceServer(urls = stunList))

        // 2. TURN Relay Servers (Added if configured)
        val turnList = customTurnUrls
        if (!turnList.isNullOrEmpty()) {
            servers.add(
                IceServer(
                    urls = turnList,
                    username = turnUsername,
                    credential = turnCredential
                )
            )
        }

        return servers
    }

    /**
     * Fetches real temporary time-limited TURN credentials from Metered.ca or any REST provider.
     * Prevents embedding permanent private credentials directly in client code.
     *
     * Example API: https://<app-name>.metered.ca/api/v1/turn/credentials?apiKey=<api-key>
     */
    fun fetchTemporaryTurnCredentials(
        apiUrl: String,
        apiKey: String? = null,
        onResult: (Boolean, String) -> Unit
    ) {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val fullUrl = if (!apiKey.isNullOrBlank() && !apiUrl.contains("apiKey=")) {
                    if (apiUrl.contains("?")) "$apiUrl&apiKey=$apiKey" else "$apiUrl?apiKey=$apiKey"
                } else apiUrl

                val request = Request.Builder()
                    .url(fullUrl)
                    .get()
                    .build()

                val response = httpClient.newCall(request).execute()
                val body = response.body?.string()

                if (!response.isSuccessful || body.isNullOrBlank()) {
                    onResult(false, "Failed to retrieve credentials: HTTP ${response.code}")
                    return@launch
                }

                // Parse Metered / Xirsys format: Array of ICE Server objects
                val turnUrls = mutableListOf<String>()
                var parsedUser: String? = null
                var parsedCred: String? = null

                if (body.trim().startsWith("[")) {
                    val arr = JSONArray(body)
                    for (i in 0 until arr.length()) {
                        val obj = arr.getJSONObject(i)
                        val urlsObj = obj.opt("urls")
                        if (urlsObj is JSONArray) {
                            for (j in 0 until urlsObj.length()) {
                                turnUrls.add(urlsObj.getString(j))
                            }
                        } else if (urlsObj is String) {
                            turnUrls.add(urlsObj)
                        }
                        if (parsedUser == null && obj.has("username")) parsedUser = obj.getString("username")
                        if (parsedCred == null && obj.has("credential")) parsedCred = obj.getString("credential")
                    }
                } else if (body.trim().startsWith("{")) {
                    val obj = JSONObject(body)
                    val iceServers = obj.optJSONArray("iceServers")
                    if (iceServers != null) {
                        for (i in 0 until iceServers.length()) {
                            val item = iceServers.getJSONObject(i)
                            val urlsObj = item.opt("urls")
                            if (urlsObj is JSONArray) {
                                for (j in 0 until urlsObj.length()) {
                                    turnUrls.add(urlsObj.getString(j))
                                }
                            } else if (urlsObj is String) {
                                turnUrls.add(urlsObj)
                            }
                            if (parsedUser == null && item.has("username")) parsedUser = item.getString("username")
                            if (parsedCred == null && item.has("credential")) parsedCred = item.getString("credential")
                        }
                    }
                }

                if (turnUrls.isNotEmpty()) {
                    configureTurn(turnUrls, parsedUser, parsedCred, persist = true)
                    onResult(true, "Successfully loaded ${turnUrls.size} TURN relay server(s)")
                } else {
                    onResult(false, "No TURN relay URLs found in provider response")
                }
            } catch (e: Exception) {
                onResult(false, "Network error fetching TURN credentials: ${e.message}")
            }
        }
    }

    fun getDiagnostics(): IceDiagnostics {
        val stuns = customStunUrls ?: DEFAULT_STUN_SERVERS
        val turns = customTurnUrls ?: emptyList()
        val hasTurn = turns.isNotEmpty() && !turnCredential.isNullOrBlank()

        val notice = if (hasTurn) {
            "TURN relay configured (${turns.firstOrNull()}). Direct P2P and symmetric NAT fallback active."
        } else {
            "STUN active (${stuns.firstOrNull()}). Direct P2P available for open/full-cone NATs. For restrictive firewalls & symmetric mobile networks, a TURN relay (Coturn / Twilio / Metered) is required."
        }

        return IceDiagnostics(
            hasStun = stuns.isNotEmpty(),
            hasTurn = hasTurn,
            stunServers = stuns,
            turnServers = turns,
            turnUsernameConfigured = !turnUsername.isNullOrBlank(),
            isReadyForDirectP2P = stuns.isNotEmpty(),
            isReadyForRelay = hasTurn,
            providerNotice = notice
        )
    }
}
