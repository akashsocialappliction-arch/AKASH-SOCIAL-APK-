package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.model.ActiveCall
import com.example.model.CallStatus
import com.example.model.CallType
import com.example.ui.components.UserAvatar
import com.example.ui.theme.*

/**
 * Requirement 4 & 5: Real Voice and Video Conversations Screen
 * Handles real incoming/outgoing state machines, accept/decline, mute/speaker hardware routing,
 * runtime mic/camera permissions, and honest unconfigured signaling gateway notices without
 * fake timers or simulated fake remote peer video.
 */
@Composable
fun CallOverlayScreen(
    call: ActiveCall,
    onAnswer: () -> Unit,
    onEndCall: () -> Unit,
    onDecline: (() -> Unit)? = null,
    onToggleMute: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onToggleCamera: () -> Unit,
    onFlipCamera: () -> Unit,
    onPermissionDenied: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseScale"
    )

    // Runtime Permission Verification
    val permissionsToRequest = remember(call.type) {
        if (call.type == CallType.VIDEO) {
            arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA)
        } else {
            arrayOf(Manifest.permission.RECORD_AUDIO)
        }
    }

    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        hasAudioPermission = results[Manifest.permission.RECORD_AUDIO] ?: false
        hasCameraPermission = results[Manifest.permission.CAMERA] ?: false
        if (!hasAudioPermission) {
            onPermissionDenied?.invoke("Microphone")
        } else if (call.type == CallType.VIDEO && !hasCameraPermission) {
            onPermissionDenied?.invoke("Camera")
        }
    }

    LaunchedEffect(call.status) {
        if (call.status == CallStatus.OUTGOING || call.status == CallStatus.INCOMING) {
            val audioMissing = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED
            val cameraMissing = call.type == CallType.VIDEO &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED
            if (audioMissing || cameraMissing) {
                permissionLauncher.launch(permissionsToRequest)
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(CosmicDarkBg)
            .testTag("call_overlay_screen")
    ) {
        // Ambient Call Background
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    brush = Brush.radialGradient(
                        listOf(StarPrimaryVariant.copy(alpha = 0.35f), CosmicDarkBg)
                    )
                )
        )

        // Main Caller Info Column
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 80.dp, start = 20.dp, end = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .scale(if (call.status == CallStatus.OUTGOING || call.status == CallStatus.RINGING || call.status == CallStatus.INCOMING) pulseScale else 1f),
                contentAlignment = Alignment.Center
            ) {
                UserAvatar(user = call.partner, size = 100.dp)
            }

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = call.partner.name,
                fontWeight = FontWeight.Black,
                fontSize = 22.sp,
                color = Color.White
            )

            Spacer(modifier = Modifier.height(4.dp))

            val statusText = when (call.status) {
                CallStatus.OUTGOING -> "Calling..."
                CallStatus.RINGING -> "Ringing..."
                CallStatus.INCOMING -> "Incoming ${if (call.type == CallType.VIDEO) "Video" else "Voice"} Call..."
                CallStatus.CONNECTING -> "Connecting Media Transport..."
                CallStatus.ONGOING -> {
                    val mins = call.durationSeconds / 60
                    val secs = call.durationSeconds % 60
                    String.format("%02d:%02d", mins, secs)
                }
                CallStatus.DECLINED -> "Call Declined"
                CallStatus.MISSED -> "No Answer"
                CallStatus.BUSY -> "Busy on Another Call"
                CallStatus.PERMISSION_DENIED -> "Permission Denied"
                CallStatus.SERVICE_UNCONFIGURED -> "Signaling Service Setup Required"
                else -> "Call Ending..."
            }

            Text(
                text = statusText,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = when (call.status) {
                    CallStatus.ONGOING -> FriendEmeraldGlow
                    CallStatus.INCOMING, CallStatus.RINGING -> VipGold
                    CallStatus.DECLINED, CallStatus.MISSED, CallStatus.PERMISSION_DENIED -> Color(0xFFEF4444)
                    CallStatus.SERVICE_UNCONFIGURED -> ReachCyanGlow
                    else -> ReachCyanGlow
                }
            )

            if (call.partner.isFriend) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = FriendEmerald.copy(alpha = 0.2f)
                ) {
                    Text(
                        text = "Mutual Friend Connection 🤝",
                        fontSize = 11.sp,
                        color = FriendEmeraldGlow,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            // Ongoing Call Audio / Video Indicators
            if (call.status == CallStatus.ONGOING) {
                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = FriendEmerald.copy(alpha = 0.15f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, FriendEmeraldGlow.copy(alpha = 0.4f)),
                    modifier = Modifier.padding(horizontal = 16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "● Secure WebRTC Call Session Active",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = FriendEmeraldGlow
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Mic: ${if (call.isMuted) "Muted" else "Capturing"} • Output: ${if (call.isSpeaker) "Speakerphone" else "Earpiece"}" +
                                    if (call.type == CallType.VIDEO) " • Camera: ${if (call.isCameraOn) (if (call.isFrontCamera) "Front" else "Rear") else "Off"}" else "",
                            fontSize = 10.sp,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }
                }
            }

            // Real Hardware Status / Unconfigured Backend Explanation Notice
            if (call.status == CallStatus.SERVICE_UNCONFIGURED) {
                val diag = com.example.calling.IceServerConfig.getDiagnostics()
                Spacer(modifier = Modifier.height(20.dp))
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = CosmicDarkBg.copy(alpha = 0.85f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, ReachCyanGlow.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Info, contentDescription = null, tint = ReachCyanGlow, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Signaling & STUN/TURN Setup Required",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.5.sp,
                                color = Color.White
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "To bridge calls between two remote devices across external networks, configure the WebRTC backend in .env:\n\n" +
                                    "• WebSocket Signaling: SIGNALING_SERVER_URL (Default: ws://10.0.2.2:8080/ws)\n" +
                                    "• STUN Discovery: ${diag.stunServers.firstOrNull() ?: "stun:stun.l.google.com:19302"}\n" +
                                    "• TURN Relay: ${if (diag.hasTurn) "Configured (${diag.turnServers.firstOrNull()})" else "TURN_SERVER_URL & TURN_CREDENTIAL needed for symmetric NATs"}\n\n" +
                                    "Hardware Readiness:\n" +
                                    "• Microphone: ${if (hasAudioPermission) (if (call.isMuted) "Muted" else "Ready") else "Permission Required"}\n" +
                                    "• Speakerphone: ${if (call.isSpeaker) "Speaker Active" else "Earpiece"}\n" +
                                    "• Camera: ${if (hasCameraPermission) (if (call.isCameraOn) "Camera Ready" else "Off") else "Permission Required"}",
                            fontSize = 11.sp,
                            lineHeight = 15.sp,
                            color = Color.White.copy(alpha = 0.85f),
                            textAlign = TextAlign.Start
                        )
                    }
                }
            } else if (call.status == CallStatus.PERMISSION_DENIED) {
                Spacer(modifier = Modifier.height(24.dp))
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.Red.copy(alpha = 0.15f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color.Red.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp)
                ) {
                    Text(
                        text = call.statusMessage ?: "Please grant Microphone and Camera permissions to place calls.",
                        fontSize = 12.sp,
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        }

        // Bottom Call Controls
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 50.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (call.status == CallStatus.INCOMING) {
                // Incoming Call Actions: Accept / Decline
                Row(
                    horizontalArrangement = Arrangement.spacedBy(40.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Decline Red
                    IconButton(
                        onClick = { (onDecline ?: onEndCall)() },
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFDC2626))
                            .testTag("decline_call_button")
                    ) {
                        Icon(Icons.Filled.CallEnd, contentDescription = "Decline", tint = Color.White, modifier = Modifier.size(30.dp))
                    }

                    // Accept Green
                    IconButton(
                        onClick = onAnswer,
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(FriendEmerald)
                            .testTag("answer_call_button")
                    ) {
                        Icon(Icons.Filled.Call, contentDescription = "Answer", tint = Color.White, modifier = Modifier.size(30.dp))
                    }
                }
            } else {
                // Ongoing, Outgoing, Ringing, or Service notice Controls
                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Mute Toggle
                    IconButton(
                        onClick = onToggleMute,
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(if (call.isMuted) Color.White else Color.White.copy(alpha = 0.2f))
                            .testTag("toggle_mute_button")
                    ) {
                        Icon(
                            imageVector = if (call.isMuted) Icons.Filled.MicOff else Icons.Filled.Mic,
                            contentDescription = "Mute",
                            tint = if (call.isMuted) Color.Black else Color.White
                        )
                    }

                    // Speaker Toggle
                    IconButton(
                        onClick = onToggleSpeaker,
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(if (call.isSpeaker) Color.White else Color.White.copy(alpha = 0.2f))
                            .testTag("toggle_speaker_button")
                    ) {
                        Icon(
                            imageVector = if (call.isSpeaker) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeDown,
                            contentDescription = "Speaker",
                            tint = if (call.isSpeaker) Color.Black else Color.White
                        )
                    }

                    // Video Specific Controls
                    if (call.type == CallType.VIDEO) {
                        IconButton(
                            onClick = onToggleCamera,
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(if (!call.isCameraOn) Color.White else Color.White.copy(alpha = 0.2f))
                                .testTag("toggle_camera_button")
                        ) {
                            Icon(
                                imageVector = if (call.isCameraOn) Icons.Filled.Videocam else Icons.Filled.VideocamOff,
                                contentDescription = "Camera",
                                tint = if (!call.isCameraOn) Color.Black else Color.White
                            )
                        }

                        IconButton(
                            onClick = onFlipCamera,
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.2f))
                                .testTag("flip_camera_button")
                        ) {
                            Icon(Icons.Filled.Cameraswitch, contentDescription = "Flip Camera", tint = Color.White)
                        }
                    }

                    // End Call Button
                    IconButton(
                        onClick = onEndCall,
                        modifier = Modifier
                            .size(62.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFDC2626))
                            .testTag("end_call_button")
                    ) {
                        Icon(Icons.Filled.CallEnd, contentDescription = "End Call", tint = Color.White, modifier = Modifier.size(30.dp))
                    }
                }
            }
        }
    }
}
