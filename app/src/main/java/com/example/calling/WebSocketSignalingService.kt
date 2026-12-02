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
    }

    fun initContext(context: android.content.Context) {
        appContext = context.applicationContext
        loadPersistedUrl()
    }

    private fun loadPersistedUrl() {
        val ctx = appContext ?: return
        try {
            val prefs = ctx.getSharedPreferences("webrtc_calling_prefs", android.content.Context.MODE_PRIVATE)
            val savedUrl = prefs.getString("custom_signaling_url", null)
            if (!savedUrl.isNullOrBlank()) {
                configuredServerUrl = normalizeWebSocketUrl(savedUrl)
            }
        } catch (_: Exception) {}
    }

    fun setServerUrl(url: String, persist: Boolean = true) {
        val cleanUrl = normalizeWebSocketUrl(url)
        configuredServerUrl = cleanUrl
        if (persist && appContext != null) {
            try {
                val prefs = appContext!!.getSharedPreferences("webrtc_calling_prefs", android.content.Context.MODE_PRIVATE)
                prefs.edit().putString("custom_signaling_url", cleanUrl).apply()
            } catch (_: Exception) {}
        }
        if (_connectionState.value == SignalingConnectionState.CONNECTED ||
            _connectionState.value == SignalingConnectionState.AUTHENTICATED
        ) {
            disconnect()
            currentUserId?.let { connect(it, currentAuthToken) }
        }
    }

    fun getServerUrl(): String = configuredServerUrl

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
            val request = Request.Builder()
                .url(configuredServerUrl)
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
            val type = json.optString("type", "")

            when (type) {
                "login_ack" -> {
                    _connectionState.value = SignalingConnectionState.AUTHENTICATED
                    _events.tryEmit(SignalingEvent.ConnectionStateChanged(SignalingConnectionState.AUTHENTICATED))
                }
                "offer" -> {
                    val callId = json.getString("callId")
                    val callerId = json.getString("callerId")
                    val callerName = json.optString("callerName", "AKASH SOCIAL Creator")
                    val sdp = json.getString("sdp")
                    val callTypeStr = json.optString("callType", "VOICE")
                    val callType = try { CallType.valueOf(callTypeStr) } catch (_: Exception) { CallType.VOICE }

                    _events.tryEmit(SignalingEvent.IncomingCall(callId, callerId, callerName, callType))
                    _events.tryEmit(SignalingEvent.Offer(callId, callerId, callerName, sdp, callType))
                }
                "answer" -> {
                    val callId = json.getString("callId")
                    val senderId = json.optString("senderId", json.optString("receiverId", ""))
                    val sdp = json.getString("sdp")
                    _events.tryEmit(SignalingEvent.Answer(callId, senderId, sdp))
                }
                "candidate" -> {
                    val callId = json.getString("callId")
                    val senderId = json.optString("senderId", "")
                    val candObj = json.getJSONObject("candidate")
                    val sdpMid = candObj.optString("sdpMid", "0")
                    val sdpMLineIndex = candObj.optInt("sdpMLineIndex", 0)
                    val candidate = candObj.getString("candidate")
                    _events.tryEmit(SignalingEvent.IceCandidateReceived(callId, senderId, sdpMid, sdpMLineIndex, candidate))
                }
                "ringing" -> {
                    val callId = json.getString("callId")
                    val receiverId = json.optString("receiverId", "")
                    _events.tryEmit(SignalingEvent.Ringing(callId, receiverId))
                }
                "busy" -> {
                    val callId = json.getString("callId")
                    val receiverId = json.optString("receiverId", "")
                    val reason = json.optString("reason", "User is busy on another call")
                    _events.tryEmit(SignalingEvent.CallBusy(callId, receiverId, reason))
                }
                "reject" -> {
                    val callId = json.getString("callId")
                    val senderId = json.optString("senderId", "")
                    val reason = json.optString("reason", "Call declined")
                    _events.tryEmit(SignalingEvent.CallRejected(callId, senderId, reason))
                }
                "hangup" -> {
                    val callId = json.getString("callId")
                    val reason = json.optString("reason", "Call ended by peer")
                    _events.tryEmit(SignalingEvent.CallEnded(callId, reason))
                }
                "ping" -> {
                    webSocket?.send(JSONObject().put("type", "pong").toString())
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
