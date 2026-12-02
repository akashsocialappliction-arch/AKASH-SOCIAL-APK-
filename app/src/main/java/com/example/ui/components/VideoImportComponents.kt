package com.example.ui.components

import android.net.Uri
import android.view.ViewGroup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.rememberAsyncImagePainter
import com.example.media.MediaPlaybackHelper
import com.example.media.VideoMediaRepository
import com.example.media.VideoUploadState
import com.example.model.ImportedVideoMedia
import com.example.model.VideoCropAspect
import com.example.ui.theme.FriendEmerald
import com.example.ui.theme.ReachCyan
import com.example.ui.theme.ReachCyanGlow
import com.example.ui.theme.StarPrimary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun ExoVideoPreviewPlayer(
    mediaUri: String,
    trimStartMs: Long = 0L,
    trimEndMs: Long = 0L,
    cropAspect: VideoCropAspect = VideoCropAspect.ORIGINAL,
    isMuted: Boolean = false,
    autoPlay: Boolean = false,
    thumbnailUri: String? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var isPlaying by remember(mediaUri) { mutableStateOf(autoPlay) }
    var hasError by remember(mediaUri) { mutableStateOf(false) }
    var errorMessage by remember(mediaUri) { mutableStateOf<String?>(null) }
    var retryTrigger by remember(mediaUri) { mutableIntStateOf(0) }
    var currentMuted by remember(isMuted) { mutableStateOf(isMuted) }

    val resolvedUri = remember(context, mediaUri, retryTrigger) {
        MediaPlaybackHelper.resolvePlayableVideoUri(context, mediaUri)
    }

    val exoPlayer = remember(context, resolvedUri, retryTrigger) {
        MediaPlaybackHelper.createExoPlayer(context).apply {
            repeatMode = Player.REPEAT_MODE_ONE
            setMediaItem(MediaItem.fromUri(resolvedUri))
            prepare()
            if (trimStartMs > 0L) seekTo(trimStartMs)
        }
    }

    LaunchedEffect(isPlaying) {
        exoPlayer.playWhenReady = isPlaying
    }

    LaunchedEffect(currentMuted) {
        exoPlayer.volume = if (currentMuted) 0f else 1f
    }

    // Enforce trim start/end loop bounds while playing
    LaunchedEffect(isPlaying, trimStartMs, trimEndMs) {
        if (isPlaying && trimEndMs > trimStartMs) {
            while (true) {
                val pos = exoPlayer.currentPosition
                if (pos < trimStartMs || pos >= trimEndMs) {
                    exoPlayer.seekTo(trimStartMs)
                }
                delay(200)
            }
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                hasError = true
                errorMessage = MediaPlaybackHelper.describePlaybackError(error)
            }
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    hasError = false
                    errorMessage = null
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            try {
                exoPlayer.removeListener(listener)
                exoPlayer.stop()
                exoPlayer.release()
            } catch (_: Exception) {}
        }
    }

    val containerModifier = if (cropAspect.ratio != null) {
        modifier.aspectRatio(cropAspect.ratio.coerceIn(0.45f, 1.8f), matchHeightConstraintsFirst = false)
    } else {
        modifier
    }

    Box(
        modifier = containerModifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color.Black)
            .clickable { if (!hasError) isPlaying = !isPlaying },
        contentAlignment = Alignment.Center
    ) {
        if (hasError && !thumbnailUri.isNullOrBlank()) {
            Image(
                painter = rememberAsyncImagePainter(model = thumbnailUri),
                contentDescription = "Video thumbnail",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else if (hasError) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.padding(16.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.ErrorOutline,
                    contentDescription = "Playback Error",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(30.dp)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = errorMessage ?: "Video unavailable",
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 11.5.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        hasError = false
                        errorMessage = null
                        retryTrigger++
                        isPlaying = true
                    }
                ) {
                    Text("Retry", color = Color.White, fontSize = 11.5.sp)
                }
            }
        } else {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        resizeMode = if (cropAspect == VideoCropAspect.ORIGINAL) {
                            AspectRatioFrameLayout.RESIZE_MODE_FIT
                        } else {
                            AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                        }
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        player = exoPlayer
                    }
                },
                update = { view ->
                    view.player = exoPlayer
                    view.resizeMode = if (cropAspect == VideoCropAspect.ORIGINAL) {
                        AspectRatioFrameLayout.RESIZE_MODE_FIT
                    } else {
                        AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        // Play overlay when paused
        if (!isPlaying && !hasError) {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.65f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = "Play Video",
                    tint = Color.White,
                    modifier = Modifier.size(30.dp)
                )
            }
        }

        // Mute / Unmute floating toggle
        IconButton(
            onClick = { currentMuted = !currentMuted },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(8.dp)
                .size(34.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.6f))
        ) {
            Icon(
                imageVector = if (currentMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                contentDescription = "Toggle Video Audio",
                tint = Color.White,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
fun DeviceVideoEditorCard(
    videoRepository: VideoMediaRepository,
    userId: String,
    importedVideo: ImportedVideoMedia?,
    uploadState: VideoUploadState,
    onVideoImported: (ImportedVideoMedia) -> Unit = {},
    onClearVideo: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()

    val galleryVideoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val res = videoRepository.importAndInspectVideo(uri)
                res.getOrNull()?.let { onVideoImported(it) }
            }
        }
    }

    val documentVideoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val res = videoRepository.importAndInspectVideo(uri)
                res.getOrNull()?.let { onVideoImported(it) }
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            0.75.dp,
            if (importedVideo != null) FriendEmerald.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("device_video_editor_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(ReachCyan.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.VideoLibrary,
                            contentDescription = null,
                            tint = ReachCyanGlow,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Import Video from Device",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Gallery or File Manager • Original quality preserved",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (importedVideo != null) {
                    IconButton(
                        onClick = {
                            videoRepository.clearImportedVideo()
                            onClearVideo()
                        },
                        modifier = Modifier.testTag("clear_imported_video_button")
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Remove Video", tint = Color.Red)
                    }
                }
            }

            // Pick Buttons (Gallery & File Manager)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        galleryVideoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                        )
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("import_video_gallery_button")
                ) {
                    Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Phone Gallery", fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }

                OutlinedButton(
                    onClick = {
                        documentVideoPicker.launch(arrayOf("video/*"))
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("import_video_files_button")
                ) {
                    Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("File Manager", fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            // Validation or Upload Status Feedback
            when (uploadState) {
                is VideoUploadState.Validating -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Inspecting video format & extracting frames...", fontSize = 12.sp)
                    }
                }
                is VideoUploadState.Uploading -> {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        LinearProgressIndicator(
                            progress = { uploadState.progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = ReachCyanGlow
                        )
                        Text(
                            text = "Uploading original quality (${(uploadState.progress * 100).toInt()}% • ${VideoMediaRepository.formatFileSize(uploadState.bytesSent)} / ${VideoMediaRepository.formatFileSize(uploadState.totalBytes)})",
                            fontSize = 11.sp,
                            color = ReachCyanGlow
                        )
                    }
                }
                is VideoUploadState.Success -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.CloudDone, contentDescription = null, tint = FriendEmerald, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Synced to AKASH SOCIAL cloud media server ✓",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = FriendEmerald
                        )
                    }
                }
                is VideoUploadState.Failed -> {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = uploadState.message,
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.weight(1f)
                            )
                            if (uploadState.canRetry && importedVideo != null) {
                                TextButton(
                                    onClick = {
                                        scope.launch { videoRepository.uploadCurrentVideo(userId) }
                                    },
                                    modifier = Modifier.testTag("retry_video_upload_button")
                                ) {
                                    Text("Retry", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
                VideoUploadState.Idle -> {}
            }

            // Imported Video Preview + Controls
            if (importedVideo != null) {
                ExoVideoPreviewPlayer(
                    mediaUri = importedVideo.localUri,
                    trimStartMs = importedVideo.trimStartMs,
                    trimEndMs = importedVideo.trimEndMs,
                    cropAspect = importedVideo.cropAspect,
                    isMuted = importedVideo.isMuted,
                    autoPlay = false,
                    thumbnailUri = importedVideo.selectedThumbnailPath,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 180.dp, max = 260.dp)
                )

                // Specs summary + Cloud sync trigger
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${importedVideo.width}×${importedVideo.height} • ${VideoMediaRepository.formatFileSize(importedVideo.sizeBytes)} • ${(importedVideo.durationMs / 1000)}s",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (importedVideo.remoteMediaUrl == null && uploadState !is VideoUploadState.Uploading) {
                        TextButton(
                            onClick = {
                                scope.launch { videoRepository.uploadCurrentVideo(userId) }
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.testTag("upload_video_to_server_button")
                        ) {
                            Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Sync to Cloud", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // Trim Slider
                if (importedVideo.durationMs >= 2000L) {
                    val totalMs = importedVideo.durationMs.toFloat()
                    var sliderRange by remember(importedVideo.localUri, importedVideo.trimStartMs, importedVideo.trimEndMs) {
                        mutableStateOf(importedVideo.trimStartMs.toFloat()..importedVideo.trimEndMs.toFloat())
                    }
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Trim Video Clip",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${(sliderRange.start / 1000f).toInt()}s – ${(sliderRange.endInclusive / 1000f).toInt()}s",
                                fontSize = 11.sp,
                                color = ReachCyanGlow,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        RangeSlider(
                            value = sliderRange,
                            onValueChange = { newRange ->
                                sliderRange = newRange
                                videoRepository.updateTrimRange(
                                    newRange.start.toLong(),
                                    newRange.endInclusive.toLong()
                                )
                            },
                            valueRange = 0f..totalMs
                        )
                    }
                }

                // Crop Aspect Ratio Chips
                Text(
                    text = "Frame Crop Aspect:",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(VideoCropAspect.values()) { aspect ->
                        val isSelected = importedVideo.cropAspect == aspect
                        FilterChip(
                            selected = isSelected,
                            onClick = { videoRepository.updateCropAspect(aspect) },
                            label = { Text(aspect.label, fontSize = 11.sp) },
                            modifier = Modifier.testTag("video_crop_${aspect.name}")
                        )
                    }
                }

                // Thumbnail Frame Picker
                if (importedVideo.thumbnailPaths.isNotEmpty()) {
                    Text(
                        text = "Select Cover Thumbnail:",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(importedVideo.thumbnailPaths) { thumbPath ->
                            val isSelected = importedVideo.selectedThumbnailPath == thumbPath
                            Box(
                                modifier = Modifier
                                    .size(width = 64.dp, height = 84.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .border(
                                        width = if (isSelected) 2.5.dp else 1.dp,
                                        color = if (isSelected) ReachCyanGlow else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                    .clickable { videoRepository.selectThumbnail(thumbPath) }
                            ) {
                                Image(
                                    painter = rememberAsyncImagePainter(model = thumbPath),
                                    contentDescription = "Thumbnail Frame",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                if (isSelected) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(3.dp)
                                            .size(16.dp)
                                            .clip(CircleShape)
                                            .background(ReachCyanGlow),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Filled.Check, contentDescription = null, tint = Color.Black, modifier = Modifier.size(11.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
