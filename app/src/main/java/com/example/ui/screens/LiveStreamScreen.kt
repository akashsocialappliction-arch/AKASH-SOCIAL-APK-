package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import android.net.Uri
import android.view.ViewGroup
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.media.MediaPlaybackHelper
import com.example.model.LiveChatMessage
import com.example.model.LiveStream
import com.example.model.User
import com.example.ui.components.CreatorBadge
import com.example.ui.components.FanFriendButton
import com.example.ui.components.UserAvatar
import com.example.ui.components.VipStarBadge
import com.example.ui.theme.*

enum class LiveHostStage {
    PRE_LIVE,
    ACTIVE_LIVE,
    SESSION_ENDED
}

@Composable
fun LiveStreamScreen(
    stream: LiveStream,
    currentUser: User,
    onSendComment: (String) -> Unit,
    onSendSpark: () -> Unit,
    onToggleFan: () -> Unit,
    onClose: () -> Unit,
    onEndLive: () -> Unit = onClose,
    onDeleteMessage: ((String) -> Unit)? = null,
    onSetPinnedAnnouncement: ((String?) -> Unit)? = null,
    onToggleMuteChat: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val isHost = stream.creator.id == currentUser.id || stream.isHost || stream.id.startsWith("live_own_") || stream.id == "own_stream"

    // Host session stage: Pre-Live -> Active Live -> Session Ended
    var hostStage by remember {
        mutableStateOf(if (isHost) LiveHostStage.PRE_LIVE else LiveHostStage.ACTIVE_LIVE)
    }

    var streamTitle by remember { mutableStateOf(stream.title) }
    var commentInput by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    var showEndLiveConfirm by remember { mutableStateOf(false) }
    var showModerationSheet by remember { mutableStateOf(false) }
    var streamSeconds by remember { mutableIntStateOf(0) }
    var isMicMuted by remember { mutableStateOf(false) }

    // CameraX & Permissions State
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        hasCameraPermission = permissions[Manifest.permission.CAMERA] == true
        hasAudioPermission = permissions[Manifest.permission.RECORD_AUDIO] == true
    }

    LaunchedEffect(isHost) {
        if (isHost && (!hasCameraPermission || !hasAudioPermission)) {
            permissionLauncher.launch(arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO))
        }
    }

    var lensFacing by remember { mutableIntStateOf(CameraSelector.LENS_FACING_FRONT) }
    var isTorchOn by remember { mutableStateOf(false) }
    var cameraProviderRef by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    var cameraRef by remember { mutableStateOf<Camera?>(null) }
    var isCameraError by remember { mutableStateOf(false) }
    var retryCameraTrigger by remember { mutableIntStateOf(0) }

    // Stop and unbind camera when screen is disposed or session ended
    DisposableEffect(lifecycleOwner) {
        onDispose {
            try {
                cameraProviderRef?.unbindAll()
            } catch (_: Exception) {}
        }
    }

    // Active Live Timer loop
    LaunchedEffect(hostStage) {
        if (hostStage == LiveHostStage.ACTIVE_LIVE) {
            while (true) {
                kotlinx.coroutines.delay(1000)
                streamSeconds++
            }
        }
    }

    val streamDurationText = remember(streamSeconds) {
        val mins = streamSeconds / 60
        val secs = streamSeconds % 60
        String.format(java.util.Locale.US, "%02d:%02d", mins, secs)
    }

    // Scroll to latest chat message
    LaunchedEffect(stream.chatMessages.size) {
        if (stream.chatMessages.isNotEmpty()) {
            listState.animateScrollToItem(stream.chatMessages.size - 1)
        }
    }

    // Back handling
    BackHandler {
        if (isHost) {
            when (hostStage) {
                LiveHostStage.PRE_LIVE -> onClose()
                LiveHostStage.ACTIVE_LIVE -> showEndLiveConfirm = true
                LiveHostStage.SESSION_ENDED -> onEndLive()
            }
        } else {
            onClose()
        }
    }

    val quickLanguagePresets = listOf(
        "नमस्ते 🙏",
        "बहुत खूब! 🌟",
        "Super stream 🔥",
        "Kaise ho? 😃",
        "Awesome! 🚀",
        "Like & Share ❤️",
        "Boht badhiya 👏",
        "✨",
        "🔥",
        "👏",
        "❤️",
        "🚀",
        "💯"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(CosmicDarkBg)
            .testTag("live_stream_screen")
    ) {
        // LAYER 1: VIDEO/CAMERA VIEWPORT
        if (isHost && hostStage != LiveHostStage.SESSION_ENDED) {
            if (hasCameraPermission && !isCameraError) {
                // Real Live CameraX Viewfinder
                key(lensFacing, retryCameraTrigger) {
                    AndroidView(
                        factory = { ctx ->
                            val previewView = PreviewView(ctx).apply {
                                implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                            }
                            val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                            cameraProviderFuture.addListener({
                                try {
                                    val cameraProvider = cameraProviderFuture.get()
                                    cameraProviderRef = cameraProvider
                                    val preview = Preview.Builder().build().also {
                                        it.setSurfaceProvider(previewView.surfaceProvider)
                                    }
                                    val hasFront = cameraProvider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)
                                    val hasBack = cameraProvider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)
                                    val targetSelector = when {
                                        lensFacing == CameraSelector.LENS_FACING_FRONT && hasFront -> CameraSelector.DEFAULT_FRONT_CAMERA
                                        lensFacing == CameraSelector.LENS_FACING_BACK && hasBack -> CameraSelector.DEFAULT_BACK_CAMERA
                                        hasBack -> {
                                            lensFacing = CameraSelector.LENS_FACING_BACK
                                            CameraSelector.DEFAULT_BACK_CAMERA
                                        }
                                        hasFront -> {
                                            lensFacing = CameraSelector.LENS_FACING_FRONT
                                            CameraSelector.DEFAULT_FRONT_CAMERA
                                        }
                                        else -> null
                                    }

                                    if (targetSelector == null) {
                                        isCameraError = true
                                    } else {
                                        cameraProvider.unbindAll()
                                        val cam = cameraProvider.bindToLifecycle(
                                            lifecycleOwner,
                                            targetSelector,
                                            preview
                                        )
                                        cameraRef = cam
                                        if (lensFacing == CameraSelector.LENS_FACING_BACK) {
                                            cam.cameraControl.enableTorch(isTorchOn)
                                        }
                                        isCameraError = false
                                    }
                                } catch (_: Exception) {
                                    isCameraError = true
                                }
                            }, ContextCompat.getMainExecutor(ctx))
                            previewView
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Dark vignette gradient for text and chat readability
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Black.copy(alpha = 0.55f),
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.8f)
                                )
                            )
                        )
                )
            } else {
                // Camera Permission Required or Initialization Error State
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xFF0F172A), Color(0xFF1E1B4B), CosmicDarkBg)
                            )
                        )
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(72.dp)
                                .clip(CircleShape)
                                .background(Color.Red.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isCameraError) Icons.Filled.ErrorOutline else Icons.Filled.VideocamOff,
                                contentDescription = null,
                                tint = Color.Red,
                                modifier = Modifier.size(36.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Text(
                            text = if (isCameraError) "Camera Initialization Failed" else "Camera Permission Required",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = if (isCameraError) {
                                "The app could not access your device camera. Please check your camera hardware or tap retry."
                            } else {
                                "AKASH SOCIAL Live Studio requires camera and microphone permissions to broadcast live."
                            },
                            fontSize = 13.sp,
                            color = Color.White.copy(alpha = 0.7f),
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(20.dp))

                        if (isCameraError) {
                            Button(
                                onClick = {
                                    isCameraError = false
                                    retryCameraTrigger++
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = ReachCyan)
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = null, tint = Color.Black)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Retry Camera", color = Color.Black, fontWeight = FontWeight.Bold)
                            }
                        } else {
                            Button(
                                onClick = {
                                    permissionLauncher.launch(
                                        arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = ReachCyan)
                            ) {
                                Icon(Icons.Filled.Check, contentDescription = null, tint = Color.Black)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Grant Camera & Mic Access", color = Color.Black, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        } else if (!isHost) {
            // VIEWER MODE (Watching community live stream with bundled offline-safe fallback stream)
            var streamPlaybackError by remember(stream.id) { mutableStateOf<String?>(null) }
            val streamVideoUri = remember(stream.id) {
                MediaPlaybackHelper.getBundledSampleVideoUri(context, stream.id)
            }
            val viewerExoPlayer = remember(context, stream.id, streamVideoUri) {
                MediaPlaybackHelper.createExoPlayer(context).apply {
                    repeatMode = Player.REPEAT_MODE_ONE
                    setMediaItem(MediaItem.fromUri(streamVideoUri))
                    prepare()
                    playWhenReady = true
                }
            }

            DisposableEffect(viewerExoPlayer) {
                val listener = object : Player.Listener {
                    override fun onPlayerError(error: PlaybackException) {
                        streamPlaybackError = MediaPlaybackHelper.describePlaybackError(error)
                    }
                    override fun onPlaybackStateChanged(playbackState: Int) {
                        if (playbackState == Player.STATE_READY) {
                            streamPlaybackError = null
                        }
                    }
                }
                viewerExoPlayer.addListener(listener)
                onDispose {
                    try {
                        viewerExoPlayer.removeListener(listener)
                        viewerExoPlayer.stop()
                        viewerExoPlayer.release()
                    } catch (_: Exception) {}
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
            ) {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            useController = false
                            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            this.player = viewerExoPlayer
                        }
                    },
                    update = { view -> view.player = viewerExoPlayer },
                    modifier = Modifier.fillMaxSize()
                )

                // Dark vignette overlay for text & live chat readability
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Black.copy(alpha = 0.55f),
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.85f)
                                )
                            )
                        )
                )

                if (streamPlaybackError != null) {
                    Text(
                        text = streamPlaybackError!!,
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp)
                            .background(Color.Black.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
                            .padding(14.dp)
                    )
                }
            }
        }

        // LAYER 2: HOST STAGES (PRE_LIVE, ACTIVE_LIVE, SESSION_ENDED)
        if (isHost) {
            when (hostStage) {
                LiveHostStage.PRE_LIVE -> {
                    // PRE-LIVE SETUP STAGE
                    Box(modifier = Modifier.fillMaxSize()) {
                        // Pre-Live Top Bar
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .statusBarsPadding()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color.Black.copy(alpha = 0.65f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(VipGold)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "LIVE STUDIO SETUP",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Black,
                                        color = Color.White
                                    )
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                // Camera Flip Button
                                IconButton(
                                    onClick = {
                                        lensFacing = if (lensFacing == CameraSelector.LENS_FACING_FRONT) {
                                            CameraSelector.LENS_FACING_BACK
                                        } else {
                                            CameraSelector.LENS_FACING_FRONT
                                        }
                                    },
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.6f))
                                        .testTag("pre_live_flip_camera_button")
                                ) {
                                    Icon(
                                        Icons.Filled.FlipCameraAndroid,
                                        contentDescription = "Flip Camera",
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }

                                // Microphone Mute Toggle
                                IconButton(
                                    onClick = { isMicMuted = !isMicMuted },
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.6f))
                                        .testTag("pre_live_mic_toggle_button")
                                ) {
                                    Icon(
                                        if (isMicMuted) Icons.Filled.MicOff else Icons.Filled.Mic,
                                        contentDescription = "Toggle Mic",
                                        tint = if (isMicMuted) Color.Red else ReachCyanGlow,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }

                                // Close Studio Button
                                IconButton(
                                    onClick = onClose,
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.6f))
                                        .testTag("pre_live_close_button")
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White)
                                }
                            }
                        }

                        // Pre-Live Center/Bottom Action Card
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = Color(0xFF0F172A).copy(alpha = 0.92f),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.15f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.BottomCenter)
                                .navigationBarsPadding()
                                .padding(16.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    UserAvatar(user = currentUser, size = 44.dp)
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = currentUser.name,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 15.sp,
                                            color = Color.White
                                        )
                                        Text(
                                            text = if (isMicMuted) "Camera Ready • Mic Muted 🔇" else "Camera Ready • Mic Active 🎙️",
                                            fontSize = 11.sp,
                                            color = if (isMicMuted) Color.Yellow else ReachCyanGlow
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(14.dp))

                                OutlinedTextField(
                                    value = streamTitle,
                                    onValueChange = { streamTitle = it },
                                    label = { Text("Broadcast Title") },
                                    placeholder = { Text("What are you sharing with your fans?") },
                                    singleLine = true,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = ReachCyan,
                                        unfocusedBorderColor = Color.White.copy(alpha = 0.3f),
                                        focusedLabelColor = ReachCyan,
                                        unfocusedLabelColor = Color.White.copy(alpha = 0.7f),
                                        focusedTextColor = Color.White,
                                        unfocusedTextColor = Color.White
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("live_title_input")
                                )

                                Spacer(modifier = Modifier.height(16.dp))

                                Button(
                                    onClick = {
                                        hostStage = LiveHostStage.ACTIVE_LIVE
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color.Red),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("start_live_broadcast_button")
                                ) {
                                    Icon(Icons.Filled.Podcasts, contentDescription = null, tint = Color.White)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        "START LIVE BROADCAST 🔴",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Black,
                                        color = Color.White
                                    )
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                Text(
                                    text = "Local camera session • Streaming server unconfigured",
                                    fontSize = 11.sp,
                                    color = Color.White.copy(alpha = 0.6f)
                                )
                            }
                        }
                    }
                }

                LiveHostStage.ACTIVE_LIVE -> {
                    // ACTIVE LIVE SESSION OVERLAYS
                    // Handled below in common header + chat overlays
                }

                LiveHostStage.SESSION_ENDED -> {
                    // SESSION ENDED SUMMARY STATE
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(CosmicDarkBg)
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = Color(0xFF1E1B4B),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("live_session_ended_summary")
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(CircleShape)
                                        .background(Color.Red.copy(alpha = 0.2f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Filled.DoneAll,
                                        contentDescription = null,
                                        tint = ReachCyanGlow,
                                        modifier = Modifier.size(32.dp)
                                    )
                                }

                                Spacer(modifier = Modifier.height(16.dp))

                                Text(
                                    text = "Live Broadcast Concluded",
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color.White
                                )

                                Spacer(modifier = Modifier.height(6.dp))

                                Text(
                                    text = streamTitle,
                                    fontSize = 14.sp,
                                    color = Color.White.copy(alpha = 0.8f),
                                    textAlign = TextAlign.Center
                                )

                                Spacer(modifier = Modifier.height(18.dp))

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color.Black.copy(alpha = 0.4f))
                                        .padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceAround
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text("Duration", fontSize = 11.sp, color = Color.White.copy(alpha = 0.6f))
                                        Text(streamDurationText, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = ReachCyanGlow)
                                    }
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text("Peak Viewers", fontSize = 11.sp, color = Color.White.copy(alpha = 0.6f))
                                        Text("0 (Local)", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                    }
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text("Messages", fontSize = 11.sp, color = Color.White.copy(alpha = 0.6f))
                                        Text("${stream.chatMessages.size}", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = VipGold)
                                    }
                                }

                                Spacer(modifier = Modifier.height(14.dp))

                                Text(
                                    text = "Camera resources have been safely released. Multi-user cloud streaming server remains unconfigured.",
                                    fontSize = 11.sp,
                                    color = Color.White.copy(alpha = 0.65f),
                                    textAlign = TextAlign.Center
                                )

                                Spacer(modifier = Modifier.height(20.dp))

                                Button(
                                    onClick = onEndLive,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = ReachCyan),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("live_summary_done_button")
                                ) {
                                    Text("Done & Return to AKASH SOCIAL", color = Color.Black, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }

        // ACTIVE LIVE SESSION OVERLAYS (For Active Host or Viewer)
        if (hostStage == LiveHostStage.ACTIVE_LIVE) {
            // Top Overlay Header: Host info, Live badge, Elapsed timer, Viewer count, Controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    UserAvatar(user = stream.creator, size = 40.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = stream.creator.name,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = Color.White
                            )
                            if (stream.creator.isDeveloper || stream.creator.isCreator) {
                                Spacer(modifier = Modifier.width(4.dp))
                                CreatorBadge(size = 11.dp, showLabel = false)
                            } else if (stream.creator.vipStarActive) {
                                Spacer(modifier = Modifier.width(4.dp))
                                VipStarBadge(size = 12.dp)
                            }
                        }
                        Text(
                            text = "${stream.creator.fansCount} Fans • ${stream.creator.friendsCount} Friends",
                            fontSize = 11.sp,
                            color = Color.White.copy(alpha = 0.7f)
                        )
                    }

                    if (!isHost) {
                        Spacer(modifier = Modifier.width(10.dp))
                        FanFriendButton(
                            user = stream.creator,
                            onToggleFan = onToggleFan,
                            compact = true
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Red LIVE Pill with Elapsed Time
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.Red.copy(alpha = 0.9f),
                        modifier = Modifier.testTag("live_timer_badge")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(Color.White)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "LIVE $streamDurationText",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Black,
                                color = Color.White
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    // Viewer Count Badge (Truthful local count)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.Black.copy(alpha = 0.65f)
                    ) {
                        Row(
                            modifier = Modifier
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                .testTag("live_viewer_count_badge"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Visibility,
                                contentDescription = "Live Viewers",
                                tint = Color.White,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "${stream.viewerCount}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    // Host Studio Controls: Flip, Torch, Mic, End Live
                    if (isHost) {
                        if (hasCameraPermission && !isCameraError) {
                            IconButton(
                                onClick = {
                                    lensFacing = if (lensFacing == CameraSelector.LENS_FACING_FRONT) {
                                        CameraSelector.LENS_FACING_BACK
                                    } else {
                                        CameraSelector.LENS_FACING_FRONT
                                    }
                                },
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.5f))
                                    .testTag("host_flip_camera_button")
                            ) {
                                Icon(
                                    Icons.Filled.FlipCameraAndroid,
                                    contentDescription = "Flip Camera",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            if (lensFacing == CameraSelector.LENS_FACING_BACK) {
                                IconButton(
                                    onClick = {
                                        isTorchOn = !isTorchOn
                                        cameraRef?.cameraControl?.enableTorch(isTorchOn)
                                    },
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.5f))
                                        .testTag("host_torch_button")
                                ) {
                                    Icon(
                                        if (isTorchOn) Icons.Filled.FlashOn else Icons.Filled.FlashOff,
                                        contentDescription = "Torch",
                                        tint = if (isTorchOn) VipGold else Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        IconButton(
                            onClick = { isMicMuted = !isMicMuted },
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.5f))
                                .testTag("host_mic_toggle_button")
                        ) {
                            Icon(
                                if (isMicMuted) Icons.Filled.MicOff else Icons.Filled.Mic,
                                contentDescription = "Toggle Mic",
                                tint = if (isMicMuted) Color.Red else Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(4.dp))

                        Button(
                            onClick = { showEndLiveConfirm = true },
                            colors = ButtonDefaults.buttonColors(containerColor = Color.Red),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.testTag("host_end_live_button")
                        ) {
                            Text("End Live", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    } else {
                        IconButton(
                            onClick = onClose,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.5f))
                                .testTag("live_close_button")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White)
                        }
                    }
                }
            }

            // Pinned Announcement Banner
            if (stream.pinnedAnnouncement != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = VipGold.copy(alpha = 0.85f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .padding(top = 76.dp, start = 14.dp, end = 14.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("📌", fontSize = 12.sp)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stream.pinnedAnnouncement!!,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.Black
                        )
                    }
                }
            }

            // Live Chat Messages (Bottom Left)
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth(0.85f)
                    .padding(bottom = 128.dp, start = 14.dp)
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 240.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(stream.chatMessages) { chat ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.Black.copy(alpha = 0.65f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${chat.username}: ",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = when {
                                        chat.isCreator -> Color(0xFFC084FC)
                                        chat.isVip -> VipGold
                                        else -> ReachCyanGlow
                                    }
                                )
                                Text(
                                    text = chat.message,
                                    fontSize = 12.sp,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }

            // Quick Preset Reaction Chips
            LazyRow(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(bottom = 68.dp, start = 14.dp, end = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(quickLanguagePresets) { preset ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color.Black.copy(alpha = 0.5f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                        modifier = Modifier.clickable { onSendComment(preset) }
                    ) {
                        Text(
                            text = preset,
                            fontSize = 12.sp,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // Bottom Interactive Input Bar
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = commentInput,
                    onValueChange = { commentInput = it },
                    placeholder = {
                        Text(
                            text = if (stream.isChatMuted && !isHost) "Host muted chat..." else "Say something in Live...",
                            fontSize = 13.sp,
                            color = Color.White.copy(alpha = 0.5f)
                        )
                    },
                    enabled = !stream.isChatMuted || isHost,
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color.Black.copy(alpha = 0.5f),
                        unfocusedContainerColor = Color.Black.copy(alpha = 0.5f),
                        focusedBorderColor = ReachCyan,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.3f),
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("live_chat_input")
                )

                Spacer(modifier = Modifier.width(8.dp))

                IconButton(
                    onClick = {
                        if (commentInput.isNotBlank()) {
                            onSendComment(commentInput.trim())
                            commentInput = ""
                        }
                    },
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(ReachCyan)
                        .testTag("live_send_comment_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Send Comment",
                        tint = Color.Black,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                // Send Starlight Spark Button
                IconButton(
                    onClick = onSendSpark,
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(listOf(StarPrimary, ReachCyan))
                        )
                        .testTag("live_send_spark_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = "Send Spark",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }

    // Host End Live Confirmation Dialog
    if (showEndLiveConfirm) {
        AlertDialog(
            onDismissRequest = { showEndLiveConfirm = false },
            title = { Text("End Live Broadcast?", fontSize = 16.sp, fontWeight = FontWeight.Bold) },
            text = { Text("Are you sure you want to end your live session? Your broadcast timer will stop and camera will be released.") },
            confirmButton = {
                Button(
                    onClick = {
                        showEndLiveConfirm = false
                        try {
                            cameraProviderRef?.unbindAll()
                        } catch (_: Exception) {}
                        hostStage = LiveHostStage.SESSION_ENDED
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Red)
                ) {
                    Text("End Broadcast")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEndLiveConfirm = false }) {
                    Text("Stay Live")
                }
            }
        )
    }

    // Host Moderation Modal
    if (showModerationSheet) {
        var announcementInput by remember { mutableStateOf(stream.pinnedAnnouncement ?: "") }

        AlertDialog(
            onDismissRequest = { showModerationSheet = false },
            title = { Text("Live Host Moderation", fontSize = 16.sp, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = announcementInput,
                        onValueChange = { announcementInput = it },
                        label = { Text("Pinned Announcement") },
                        placeholder = { Text("Welcome to my stream!") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Button(
                        onClick = {
                            onSetPinnedAnnouncement?.invoke(if (announcementInput.isBlank()) null else announcementInput.trim())
                            showModerationSheet = false
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Update Announcement")
                    }

                    if (onToggleMuteChat != null) {
                        OutlinedButton(
                            onClick = {
                                onToggleMuteChat()
                                showModerationSheet = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (stream.isChatMuted) "Unmute Chat" else "Mute Chat for Viewers")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showModerationSheet = false }) {
                    Text("Close")
                }
            }
        )
    }
}
