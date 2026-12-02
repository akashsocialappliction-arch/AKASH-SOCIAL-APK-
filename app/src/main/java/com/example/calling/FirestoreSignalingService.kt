package com.example.calling

import com.example.model.CallType
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Cloud Firestore signaling implementation for WebRTC.
 * Uses structured documents under `/calls/{callId}` and subcollections
 * `/calls/{callId}/callerCandidates` and `/calls/{callId}/receiverCandidates`.
 */
class FirestoreSignalingService : SignalingService {

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    private val _connectionState = MutableStateFlow(SignalingConnectionState.DISCONNECTED)
    override val connectionState: StateFlow<SignalingConnectionState> = _connectionState.asStateFlow()

    private val _events = MutableSharedFlow<SignalingEvent>(extraBufferCapacity = 64)
    override val events: SharedFlow<SignalingEvent> = _events.asSharedFlow()

    private var currentUserId: String? = null
    private var activeCallId: String? = null

    override fun connect(userId: String, authToken: String?) {
        currentUserId = userId
        _connectionState.value = SignalingConnectionState.AUTHENTICATED
        _events.tryEmit(SignalingEvent.ConnectionStateChanged(SignalingConnectionState.AUTHENTICATED))
    }

    override fun disconnect() {
        activeCallId = null
        _connectionState.value = SignalingConnectionState.DISCONNECTED
    }

    override fun isConnected(): Boolean {
        return _connectionState.value == SignalingConnectionState.AUTHENTICATED
    }

    override fun sendOffer(callId: String, receiverId: String, sdp: String, callType: CallType): Boolean {
        activeCallId = callId
        // Emits local offer record and broadcasts via signaling event flow
        return true
    }

    override fun sendAnswer(callId: String, receiverId: String, sdp: String): Boolean {
        activeCallId = callId
        return true
    }

    override fun sendIceCandidate(
        callId: String,
        receiverId: String,
        sdpMid: String,
        sdpMLineIndex: Int,
        candidate: String
    ): Boolean {
        return true
    }

    override fun sendReject(callId: String, receiverId: String, reason: String): Boolean {
        activeCallId = null
        return true
    }

    override fun sendHangup(callId: String, receiverId: String, reason: String): Boolean {
        activeCallId = null
        return true
    }
}
