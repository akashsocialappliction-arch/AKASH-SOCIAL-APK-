package com.example.calling

import com.example.model.CallType
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

enum class SignalingConnectionState {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    AUTHENTICATED,
    RECONNECTING,
    FAILED
}

sealed class SignalingEvent {
    data class Offer(
        val callId: String,
        val senderId: String,
        val senderName: String,
        val sdp: String,
        val callType: CallType
    ) : SignalingEvent()

    data class Answer(
        val callId: String,
        val senderId: String,
        val sdp: String
    ) : SignalingEvent()

    data class IceCandidateReceived(
        val callId: String,
        val senderId: String,
        val sdpMid: String,
        val sdpMLineIndex: Int,
        val candidate: String
    ) : SignalingEvent()

    data class IncomingCall(
        val callId: String,
        val callerId: String,
        val callerName: String,
        val callType: CallType
    ) : SignalingEvent()

    data class CallRejected(
        val callId: String,
        val recipientId: String,
        val reason: String
    ) : SignalingEvent()

    data class Ringing(
        val callId: String,
        val recipientId: String
    ) : SignalingEvent()

    data class CallBusy(
        val callId: String,
        val recipientId: String,
        val reason: String
    ) : SignalingEvent()

    data class CallEnded(
        val callId: String,
        val reason: String
    ) : SignalingEvent()

    data class ConnectionStateChanged(
        val state: SignalingConnectionState
    ) : SignalingEvent()

    data class Error(
        val message: String
    ) : SignalingEvent()

    data class ChatMessageReceived(
        val id: String,
        val senderId: String,
        val receiverId: String,
        val senderName: String,
        val text: String,
        val mediaUrl: String?,
        val mediaType: String?,
        val sharedPostId: String?,
        val timestampText: String,
        val timestampMs: Long
    ) : SignalingEvent()

    data class TypingChanged(
        val senderId: String,
        val receiverId: String,
        val isTyping: Boolean
    ) : SignalingEvent()

    data class MessagesSeen(
        val readerId: String,
        val messageIds: List<String>
    ) : SignalingEvent()

    data class GroupMessageReceived(
        val id: String,
        val groupId: String,
        val senderId: String,
        val senderName: String,
        val text: String,
        val mediaUrl: String?,
        val mediaType: String?,
        val sharedPostId: String?,
        val timestampText: String,
        val timestampMs: Long
    ) : SignalingEvent()

    data class RealtimeNotification(
        val eventType: String,
        val payloadJson: String
    ) : SignalingEvent()
}

/**
 * Standard interface for WebRTC Signaling services (WebSocket or Firestore).
 * Provides handshake primitives for exchanging session descriptions (SDP offers/answers)
 * and ICE candidates between authorized caller and receiver peers.
 */
interface SignalingService {
    val connectionState: StateFlow<SignalingConnectionState>
    val events: SharedFlow<SignalingEvent>

    fun connect(userId: String, authToken: String? = null)
    fun disconnect()

    fun sendOffer(callId: String, receiverId: String, sdp: String, callType: CallType): Boolean
    fun sendAnswer(callId: String, receiverId: String, sdp: String): Boolean
    fun sendIceCandidate(callId: String, receiverId: String, sdpMid: String, sdpMLineIndex: Int, candidate: String): Boolean
    fun sendReject(callId: String, receiverId: String, reason: String = "declined"): Boolean
    fun sendHangup(callId: String, receiverId: String, reason: String = "ended"): Boolean

    fun isConnected(): Boolean
}
