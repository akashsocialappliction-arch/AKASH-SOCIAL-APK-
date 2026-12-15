package com.example.calling

import com.example.model.CallType
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.*
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Production-ready WebSocket implementation of [SignalingService] using OkHttp.
 * Encapsulates the WebRTC signaling handshake protocol:
 * - Login / authentication handshake
 * - SDP Offer & Answer exchange
 * - Trickle ICE Candidate transmission
 * - Rejection and Hangup termination events
 * - Automatic heartbeat & reconnect handling
 */
class WebSocketSignalingService(
    serverUrlParam: String? = null,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .pingInterval(15, TimeUnit.SECONDS)
        .build()
) : SignalingService {

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    private var configuredServerUrl: String = serverUrlParam
        ?: (try { com.example.BuildConfig.SIGNALING_SERVER_URL } catch (_: Throwable) { null })
        ?: System.getenv("SIGNALING_SERVER_URL")
        ?: "ws://10.0.2.2:8080/ws"

    private var appContext: android.content.Context? = null

    private val _connectionState = MutableStateFlow(SignalingConnectionState.DISCONNECTED)
    override val connectionState: StateFlow<SignalingConnectionState> = _connectionState.asStateFlow()

    private val _events = MutableSharedFlow<SignalingEvent>(extraBufferCapacity = 64)
    override val events: SharedFlow<SignalingEvent> = _events.asSharedFlow()

    private var webSocket: WebSocket? = null
    private var currentUserId: String? = null
    private var currentAuthToken: String? = null
    private var reconnectJob: Job? = null
    private var isExplicitDisconnect = false
    private var reconnectAttempts = 0

    companion object {
        private const val PREFS_NAME = "webrtc_calling_prefs"
        private const val KEY_CUSTOM_URL = "custom_signaling_url"

        @Volatile
        var activeContext: android.content.Context? = null

        fun normalizeWebSocketUrl(input: String): String {
            var url = input.trim()
            if (url.isEmpty()) return "ws://10.0.2.2:8080/ws"

            // Convert http(s) scheme to ws(s)
            if (url.startsWith("https://", ignoreCase = true)) {
                url = "wss://" + url.substring(8)
            } else if (url.startsWith("http://", ignoreCase = true)) {
                url = "ws://" + url.substring(7)
            } else if (!url.startsWith("wss://", ignoreCase = true) && !url.startsWith("ws://", ignoreCase = true)) {
                val isLocal = url.startsWith("localhost") || url.startsWith("10.0.2.2") || url.startsWith("127.0.0.1")
                url = if (isLocal) "ws://$url" else "wss://$url"
            }

            // Ensure trailing /ws path if base domain provided
            val schemeEnd = url.indexOf("://")
            if (schemeEnd != -1) {
                val scheme = url.substring(0, schemeEnd + 3)
                val rest = url.substring(schemeEnd + 3)
                if (!rest.contains("/")) {
                    url = "$scheme$rest/ws"
                } else if (rest.endsWith("/")) {
                    url = "$scheme${rest}ws"
                }
            }
            return url
        }

        fun getPersistedServerUrl(context: android.content.Context? = activeContext): String? {
            val ctx = (context ?: activeContext) ?: return null
            return try {
                val prefs = ctx.getSharedPreferences(PREFS_NAME, android.content.Context.MODE_PRIVATE)
                prefs.getString(KEY_CUSTOM_URL, null)?.trim()?.takeIf { it.isNotBlank() }
            } catch (_: Exception) {
                null
            }
        }

        fun getEffectiveWebSocketUrl(
            context: android.content.Context? = activeContext,
            explicitOverride: String? = null
        ): String {
            val raw = explicitOverride?.trim()?.takeIf { it.isNotBlank() }
                ?: getPersistedServerUrl(context)
                ?: (if (context !== activeContext) getPersistedServerUrl(activeContext) else null)
                ?: (try { com.example.BuildConfig.SIGNALING_SERVER_URL } catch (_: Throwable) { null })
                    ?.trim()?.takeIf { it.isNotBlank() }
                ?: System.getenv("SIGNALING_SERVER_URL")?.trim()?.takeIf { it.isNotBlank() }
                ?: "ws://10.0.2.2:8080/ws"
            return normalizeWebSocketUrl(raw)
        }

        fun resolveHttpUrl(
            context: android.content.Context? = activeContext,
            path: String,
            explicitOverride: String? = null
        ): String {
            val cleanPath = path.trim()
            if (cleanPath.startsWith("http://", ignoreCase = true) ||
                cleanPath.startsWith("https://", ignoreCase = true)
            ) {
                return cleanPath
            }
            val normalizedPath = if (cleanPath.startsWith("/")) cleanPath else "/$cleanPath"
            val overrideTrimmed = explicitOverride?.trim()?.takeIf { it.isNotBlank() }
            if (overrideTrimmed != null) {
                val base = if (overrideTrimmed.startsWith("ws://", ignoreCase = true) ||
                    overrideTrimmed.startsWith("wss://", ignoreCase = true)
                ) {
                    normalizeWebSocketUrl(overrideTrimmed)
                        .replace(Regex("^wss://", RegexOption.IGNORE_CASE), "https://")
                        .replace(Regex("^ws://", RegexOption.IGNORE_CASE), "http://")
                        .removeSuffix("/ws")
                } else {
                    overrideTrimmed.trimEnd('/')
                }
                return "$base$normalizedPath"
            }
            val wsUrl = getEffectiveWebSocketUrl(context)
            val httpBase = when {
                wsUrl.startsWith("wss://", ignoreCase = true) ->
                    "https://" + wsUrl.substring(6)
                wsUrl.startsWith("ws://", ignoreCase = true) ->
                    "http://" + wsUrl.substring(5)
                else -> "http://$wsUrl"
            }.removeSuffix("/ws").trimEnd('/')
            return "$httpBase$normalizedPath"
        }
    }

    fun initContext(context: android.content.Context) {
        val appCtx = context.applicationContext ?: context
        appContext = appCtx
        activeContext = appCtx
        loadPersistedUrl()
    }

    private fun loadPersistedUrl() {
        val ctx = appContext ?: activeContext ?: return
        try {
            val prefs = ctx.getSharedPreferences(PREFS_NAME, android.content.Context.MODE_PRIVATE)
            val savedUrl = prefs.getString(KEY_CUSTOM_URL, null)
            if (!savedUrl.isNullOrBlank()) {
                configuredServerUrl = normalizeWebSocketUrl(savedUrl)
            }
        } catch (_: Exception) {}
    }

    fun setServerUrl(url: String, persist: Boolean = true) {
        val cleanUrl = normalizeWebSocketUrl(url)
        configuredServerUrl = cleanUrl
        val ctx = appContext ?: activeContext
        if (persist && ctx != null) {
            try {
                val prefs = ctx.getSharedPreferences(PREFS_NAME, android.content.Context.MODE_PRIVATE)
                prefs.edit().putString(KEY_CUSTOM_URL, cleanUrl).commit()
            } catch (_: Exception) {}
        }
        val uid = currentUserId
        if (!uid.isNullOrBlank()) {
            disconnect()
            connect(uid, currentAuthToken)
        }
    }

    fun getServerUrl(): String {
        val persisted = getPersistedServerUrl(appContext ?: activeContext)
        if (!persisted.isNullOrBlank()) {
            configuredServerUrl = normalizeWebSocketUrl(persisted)
        }
        return configuredServerUrl
    }

    fun testConnection(targetUrl: String? = null, onResult: (Boolean, String) -> Unit) {
        val url = normalizeWebSocketUrl(targetUrl ?: configuredServerUrl)
        scope.launch {
            try {
                val req = Request.Builder().url(url).build()
                val testWs = client.newWebSocket(req, object : WebSocketListener() {
                    override fun onOpen(webSocket: WebSocket, response: Response) {
                        webSocket.close(1000, "Test complete")
                        onResult(true, "Successfully connected to WebSocket signaling endpoint at $url")
                    }

                    override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                        onResult(false, "Connection failed: ${t.localizedMessage ?: t.message}")
                    }
                })
            } catch (e: Exception) {
                onResult(false, "Invalid URL or network error: ${e.message}")
            }
        }
    }

    override fun connect(userId: String, authToken: String?) {
        currentUserId = userId
        currentAuthToken = authToken
        isExplicitDisconnect = false

        if (_connectionState.value == SignalingConnectionState.CONNECTED ||
            _connectionState.value == SignalingConnectionState.AUTHENTICATED
        ) {
            return
        }

        reconnectJob?.cancel()
        _connectionState.value = SignalingConnectionState.CONNECTING

        try {
            val activeUrl = getServerUrl()
            val request = Request.Builder()
                .url(activeUrl)
                .build()

            webSocket = client.newWebSocket(request, createWebSocketListener())
        } catch (e: Exception) {
            _connectionState.value = SignalingConnectionState.FAILED
            _events.tryEmit(SignalingEvent.Error("Connection initiation failed: ${e.message}"))
            scheduleReconnect()
        }
    }

    override fun disconnect() {
        isExplicitDisconnect = true
        reconnectAttempts = 0
        reconnectJob?.cancel()
        webSocket?.close(1000, "Normal closure")
        webSocket = null
        _connectionState.value = SignalingConnectionState.DISCONNECTED
    }

    override fun isConnected(): Boolean {
        return _connectionState.value == SignalingConnectionState.AUTHENTICATED ||
                _connectionState.value == SignalingConnectionState.CONNECTED
    }

    override fun sendOffer(callId: String, receiverId: String, sdp: String, callType: CallType): Boolean {
        val json = JSONObject().apply {
            put("type", "offer")
            put("callId", callId)
            put("callerId", currentUserId ?: "")
            put("receiverId", receiverId)
            put("callType", callType.name)
            put("sdp", sdp)
            put("timestamp", System.currentTimeMillis())
        }
        return sendMessage(json.toString())
    }

    override fun sendAnswer(callId: String, receiverId: String, sdp: String): Boolean {
        val json = JSONObject().apply {
            put("type", "answer")
            put("callId", callId)
            put("callerId", receiverId)
            put("receiverId", currentUserId ?: "")
            put("sdp", sdp)
            put("timestamp", System.currentTimeMillis())
        }
        return sendMessage(json.toString())
    }

    override fun sendIceCandidate(
        callId: String,
        receiverId: String,
        sdpMid: String,
        sdpMLineIndex: Int,
        candidate: String
    ): Boolean {
        val candidateObj = JSONObject().apply {
            put("sdpMid", sdpMid)
            put("sdpMLineIndex", sdpMLineIndex)
            put("candidate", candidate)
        }
        val json = JSONObject().apply {
            put("type", "candidate")
            put("callId", callId)
            put("senderId", currentUserId ?: "")
            put("receiverId", receiverId)
            put("candidate", candidateObj)
            put("timestamp", System.currentTimeMillis())
        }
        return sendMessage(json.toString())
    }

    override fun sendReject(callId: String, receiverId: String, reason: String): Boolean {
        val json = JSONObject().apply {
            put("type", "reject")
            put("callId", callId)
            put("senderId", currentUserId ?: "")
            put("receiverId", receiverId)
            put("reason", reason)
            put("timestamp", System.currentTimeMillis())
        }
        return sendMessage(json.toString())
    }

    override fun sendHangup(callId: String, receiverId: String, reason: String): Boolean {
        val json = JSONObject().apply {
            put("type", "hangup")
            put("callId", callId)
            put("senderId", currentUserId ?: "")
            put("receiverId", receiverId)
            put("reason", reason)
            put("timestamp", System.currentTimeMillis())
        }
        return sendMessage(json.toString())
    }

    private fun sendMessage(payload: String): Boolean {
        val ws = webSocket
        if (ws != null && isConnected()) {
            return ws.send(payload)
        }
        return false
    }

    private fun createWebSocketListener(): WebSocketListener {
        return object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                reconnectAttempts = 0
                _connectionState.value = SignalingConnectionState.CONNECTED
                _events.tryEmit(SignalingEvent.ConnectionStateChanged(SignalingConnectionState.CONNECTED))

                // Send authenticated handshake
                currentUserId?.let { uid ->
                    val authPayload = JSONObject().apply {
                        put("type", "login")
                        put("userId", uid)
                        if (!currentAuthToken.isNullOrBlank()) {
                            put("token", currentAuthToken)
                        }
                    }
                    webSocket.send(authPayload.toString())
                }
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                handleIncomingMessage(text)
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(1000, null)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                _connectionState.value = SignalingConnectionState.DISCONNECTED
                _events.tryEmit(SignalingEvent.ConnectionStateChanged(SignalingConnectionState.DISCONNECTED))
                if (!isExplicitDisconnect) {
                    scheduleReconnect()
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                _connectionState.value = SignalingConnectionState.FAILED
                _events.tryEmit(SignalingEvent.Error("Signaling transport error: ${t.message}"))
                if (!isExplicitDisconnect) {
                    scheduleReconnect()
                }
            }
        }
    }

    private fun handleIncomingMessage(rawText: String) {
        try {
            val json = JSONObject(rawText)
            val type = json.optString("type", "").trim().uppercase()

            when (type) {
                "LOGIN_ACK", "LOGIN_SUCCESS" -> {
                    _connectionState.value = SignalingConnectionState.AUTHENTICATED
                    _events.tryEmit(SignalingEvent.ConnectionStateChanged(SignalingConnectionState.AUTHENTICATED))
                }
                "OFFER" -> {
                    val callId = json.getString("callId")
                    val callerId = json.getString("callerId")
                    val callerName = json.optString("callerName", "AKASH SOCIAL Creator")
                    val sdp = json.getString("sdp")
                    val callTypeStr = json.optString("callType", "VOICE")
                    val callType = try { CallType.valueOf(callTypeStr.uppercase()) } catch (_: Exception) { CallType.VOICE }

                    _events.tryEmit(SignalingEvent.IncomingCall(callId, callerId, callerName, callType))
                    _events.tryEmit(SignalingEvent.Offer(callId, callerId, callerName, sdp, callType))
                }
                "ANSWER" -> {
                    val callId = json.getString("callId")
                    val senderId = json.optString("senderId", json.optString("receiverId", ""))
                    val sdp = json.getString("sdp")
                    _events.tryEmit(SignalingEvent.Answer(callId, senderId, sdp))
                }
                "CANDIDATE", "ICE_CANDIDATE" -> {
                    val callId = json.getString("callId")
                    val senderId = json.optString("senderId", "")
                    val candObj = json.optJSONObject("candidate")
                    val sdpMid = candObj?.optString("sdpMid", "0") ?: json.optString("sdpMid", "0")
                    val sdpMLineIndex = candObj?.optInt("sdpMLineIndex", 0) ?: json.optInt("sdpMLineIndex", 0)
                    val candidate = candObj?.optString("candidate", "") ?: json.optString("candidate", "")
                    if (candidate.isNotBlank()) {
                        _events.tryEmit(SignalingEvent.IceCandidateReceived(callId, senderId, sdpMid, sdpMLineIndex, candidate))
                    }
                }
                "RINGING", "CALL_RINGING" -> {
                    val callId = json.getString("callId")
                    val receiverId = json.optString("receiverId", "")
                    _events.tryEmit(SignalingEvent.Ringing(callId, receiverId))
                }
                "BUSY", "CALL_BUSY" -> {
                    val callId = json.getString("callId")
                    val receiverId = json.optString("receiverId", "")
                    val reason = json.optString("reason", "User is busy on another call")
                    _events.tryEmit(SignalingEvent.CallBusy(callId, receiverId, reason))
                }
                "REJECT", "CALL_REJECT" -> {
                    val callId = json.getString("callId")
                    val senderId = json.optString("senderId", "")
                    val reason = json.optString("reason", "Call declined")
                    _events.tryEmit(SignalingEvent.CallRejected(callId, senderId, reason))
                }
                "HANGUP", "CALL_HANGUP" -> {
                    val callId = json.getString("callId")
                    val reason = json.optString("reason", "Call ended by peer")
                    _events.tryEmit(SignalingEvent.CallEnded(callId, reason))
                }
                "PING" -> {
                    webSocket?.send(JSONObject().put("type", "pong").toString())
                }
                "CHAT_MESSAGE" -> {
                    val id = json.optString("id", "msg_${System.currentTimeMillis()}")
                    val senderId = json.optString("senderId", "")
                    val receiverId = json.optString("receiverId", "")
                    val senderName = json.optString("senderName", "Creator")
                    val text = json.optString("text", "")
                    val mediaUrl = json.optString("mediaUrl", "").ifBlank { null }
                    val mediaType = json.optString("mediaType", "").ifBlank { null }
                    val sharedPostId = json.optString("sharedPostId", "").ifBlank { null }
                    val timestampText = json.optString("timestampText", "Just now")
                    val timestampMs = json.optLong("timestampMs", System.currentTimeMillis())
                    if (senderId.isNotBlank()) {
                        _events.tryEmit(
                            SignalingEvent.ChatMessageReceived(
                                id = id,
                                senderId = senderId,
                                receiverId = receiverId,
                                senderName = senderName,
                                text = text,
                                mediaUrl = mediaUrl,
                                mediaType = mediaType,
                                sharedPostId = sharedPostId,
                                timestampText = timestampText,
                                timestampMs = timestampMs
                            )
                        )
                    }
                }
                "USER_TYPING" -> {
                    val senderId = json.optString("senderId", json.optString("userId", ""))
                    val receiverId = json.optString("receiverId", json.optString("targetId", ""))
                    val isTyping = json.optBoolean("isTyping", false)
                    if (senderId.isNotBlank()) {
                        _events.tryEmit(SignalingEvent.TypingChanged(senderId, receiverId, isTyping))
                    }
                }
                "MESSAGES_SEEN" -> {
                    val readerId = json.optString("readerId", "")
                    val arr = json.optJSONArray("messageIds")
                    val ids = if (arr != null) {
                        (0 until arr.length()).mapNotNull { idx -> arr.optString(idx).takeIf { it.isNotBlank() } }
                    } else emptyList()
                    if (readerId.isNotBlank()) {
                        _events.tryEmit(SignalingEvent.MessagesSeen(readerId, ids))
                    }
                }
                "GROUP_MESSAGE" -> {
                    val id = json.optString("id", "grp_msg_${System.currentTimeMillis()}")
                    val groupId = json.optString("groupId", "")
                    val senderId = json.optString("senderId", "")
                    val senderName = json.optString("senderName", "Creator")
                    val text = json.optString("text", "")
                    val mediaUrl = json.optString("mediaUrl", "").ifBlank { null }
                    val mediaType = json.optString("mediaType", "").ifBlank { null }
                    val sharedPostId = json.optString("sharedPostId", "").ifBlank { null }
                    val timestampText = json.optString("timestampText", "Just now")
                    val timestampMs = json.optLong("timestampMs", System.currentTimeMillis())
                    if (groupId.isNotBlank() && senderId.isNotBlank()) {
                        _events.tryEmit(
                            SignalingEvent.GroupMessageReceived(
                                id = id,
                                groupId = groupId,
                                senderId = senderId,
                                senderName = senderName,
                                text = text,
                                mediaUrl = mediaUrl,
                                mediaType = mediaType,
                                sharedPostId = sharedPostId,
                                timestampText = timestampText,
                                timestampMs = timestampMs
                            )
                        )
                    }
                }
                else -> {
                    val evt = json.optString("eventType", "").trim()
                    if (evt.isNotBlank()) {
                        _events.tryEmit(SignalingEvent.RealtimeNotification(evt, rawText))
                    }
                }
            }
        } catch (e: Exception) {
            _events.tryEmit(SignalingEvent.Error("Invalid signaling frame: ${e.message}"))
        }
    }

    private fun scheduleReconnect() {
        if (isExplicitDisconnect || currentUserId == null) return
        reconnectJob?.cancel()
        reconnectJob = scope.launch {
            _connectionState.value = SignalingConnectionState.RECONNECTING
            val delayMs = (3000L * (1L shl reconnectAttempts.coerceAtMost(4))).coerceAtMost(45000L)
            reconnectAttempts++
            delay(delayMs)
            if (!isExplicitDisconnect && currentUserId != null) {
                connect(currentUserId!!, currentAuthToken)
            }
        }
    }
}
