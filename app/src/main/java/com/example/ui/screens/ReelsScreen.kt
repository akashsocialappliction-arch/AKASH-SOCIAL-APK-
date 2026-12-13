package com.example.ui.screens

import android.net.Uri
import android.view.ViewGroup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.example.media.MediaPlaybackHelper
import com.example.media.VideoMediaRepository
import com.example.media.VideoUploadState
import com.example.model.AudioTrack
import com.example.model.GroupChat
import com.example.model.ImportedVideoMedia
import com.example.model.MediaTag
import com.example.model.Post
import com.example.model.PostType
import com.example.model.User
import com.example.ui.components.*
import com.example.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReelsScreen(
    reels: List<Post>,
    currentUser: User,
    onToggleLike: (String) -> Unit,
    onToggleSave: (String) -> Unit,
    onToggleFan: (String) -> Unit,
    onAddComment: (String, String) -> Unit,
    onSharePost: (String) -> Unit,
    onCreatorClick: (String) -> Unit,
    onUploadReel: (caption: String, videoUri: String?, audio: AudioTrack?) -> Unit,
    onOpenAudioPicker: () -> Unit,
    onReportReel: ((String) -> Unit)? = null,
    selectedAudio: AudioTrack? = null,
    onMentionClick: (String) -> Unit = {},
    onSearchCreators: (String) -> List<User> = { emptyList() },
    creators: List<User> = emptyList(),
    groupChats: List<GroupChat> = emptyList(),
    onDirectMessagePost: (String, String) -> Unit = { _, _ -> },
    onSendGroupPost: (String, String) -> Unit = { _, _ -> },
    videoRepository: VideoMediaRepository? = null,
    importedVideo: ImportedVideoMedia? = null,
    videoUploadState: VideoUploadState = VideoUploadState.Idle,
    isRegisteredUser: Boolean = !currentUser.isGuest,
    collaboratorCandidatesProvider: (String) -> List<User> = { q ->
        val clean = q.removePrefix("@").trim()
        creators.filter {
            it.id != currentUser.id && !it.isGuest &&
                (clean.isEmpty() || it.displayUsername.contains(clean, ignoreCase = true) || it.name.contains(clean, ignoreCase = true))
        }
    },
    onUploadReelWithCollabs: ((caption: String, videoUri: String?, audio: AudioTrack?, collaboratorIds: List<String>) -> Unit)? = null,
    tagCandidatesProvider: (String) -> List<User> = collaboratorCandidatesProvider,
    buildMediaTagForUser: (User, Int, Float?, Float?) -> MediaTag = { u, idx, fx, fy ->
        MediaTag(
            userId = u.id,
            username = u.displayUsername,
            name = u.name,
            avatarUri = u.avatarUri,
            isVerified = u.isVerified,
            hasVipStar = u.vipStarActive,
            mediaIndex = idx,
            xFraction = fx,
            yFraction = fy
        )
    },
    onUploadReelWithTags: ((caption: String, videoUri: String?, audio: AudioTrack?, collaboratorIds: List<String>, mediaTags: List<MediaTag>) -> Unit)? = null,
    onOpenTaggedPeople: ((Post) -> Unit)? = null,
    onReshareReel: ((Post) -> Unit)? = null,
    onOpenOriginalPost: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val validReels = remember(reels) {
        val list = reels.filter {
            it.type == PostType.REEL || it.type == PostType.STAR_CLIP || it.type == PostType.VIDEO
        }
        if (list.isNotEmpty()) list else reels
    }

    var isMuted by remember { mutableStateOf(false) }
    var activeCommentPostId by remember { mutableStateOf<String?>(null) }
    var activeShareReel by remember { mutableStateOf<Post?>(null) }
    var isUploadDialogOpen by remember { mutableStateOf(false) }
    var pickedVideoUri by remember { mutableStateOf<Uri?>(null) }
    var uploadCaption by remember { mutableStateOf("") }
    var selectedReelCollaborators by remember { mutableStateOf<List<User>>(emptyList()) }
    var showReelCollabPicker by remember { mutableStateOf(false) }
    var selectedReelTags by remember { mutableStateOf<List<MediaTag>>(emptyList()) }
    var showReelTagPicker by remember { mutableStateOf(false) }

    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            pickedVideoUri = uri
            isUploadDialogOpen = true
        }
    }

    // Also inspect URI in VideoMediaRepository if picked via legacy button
    LaunchedEffect(pickedVideoUri, videoRepository) {
        val uri = pickedVideoUri
        if (uri != null && videoRepository != null && importedVideo?.localUri != uri.toString()) {
            videoRepository.importAndInspectVideo(uri)
        }
    }

    // Upload Reel Dialog (with Gallery/File Manager picker, ExoPlayer preview, Trim/Crop/Thumbnail, & @mentions)
    if (isUploadDialogOpen) {
        val activeCaptionMention = remember(uploadCaption) { extractActiveMentionQuery(uploadCaption) }
        val captionMentionSuggestions = remember(activeCaptionMention) {
            if (activeCaptionMention == null) emptyList() else onSearchCreators(activeCaptionMention)
        }
        AlertDialog(
            onDismissRequest = {
                isUploadDialogOpen = false
                pickedVideoUri = null
            },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Filled.VideoCameraBack,
                        contentDescription = null,
                        tint = ReachCyanGlow,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Publish Short Reel", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 460.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (videoRepository != null) {
                        DeviceVideoEditorCard(
                            videoRepository = videoRepository,
                            userId = currentUser.id,
                            importedVideo = importedVideo,
                            uploadState = videoUploadState,
                            onClearVideo = { pickedVideoUri = null }
                        )
                    } else {
                        Text(
                            text = if (pickedVideoUri != null) "Video selected from phone storage ✓" else "Record or choose short vertical video",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    OutlinedTextField(
                        value = uploadCaption,
                        onValueChange = { uploadCaption = it },
                        placeholder = { Text("Write a caption with #hashtags or @mentions...") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 3,
                        maxLines = 5,
                        shape = RoundedCornerShape(12.dp)
                    )

                    if (activeCaptionMention != null && captionMentionSuggestions.isNotEmpty()) {
                        MentionSuggestionsCard(
                            query = activeCaptionMention,
                            suggestions = captionMentionSuggestions,
                            onSelectCreator = { creator ->
                                uploadCaption = insertMentionIntoText(uploadCaption, creator.displayUsername)
                            }
                        )
                    }

                    OutlinedButton(
                        onClick = { showReelCollabPicker = true },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("reel_add_collaboration_button")
                    ) {
                        Icon(Icons.Filled.Handshake, contentDescription = null, modifier = Modifier.size(16.dp), tint = ReachCyanGlow)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (selectedReelCollaborators.isEmpty()) {
                                "Add Collaboration"
                            } else {
                                "Collaborators (${selectedReelCollaborators.size} invited)"
                            },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (selectedReelCollaborators.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            selectedReelCollaborators.forEach { cu ->
                                InputChip(
                                    selected = true,
                                    onClick = {
                                        selectedReelCollaborators = selectedReelCollaborators.filterNot { it.id == cu.id }
                                    },
                                    label = { Text("@${cu.displayUsername} • Pending", fontSize = 11.sp) },
                                    trailingIcon = { Icon(Icons.Filled.Close, contentDescription = "Remove collaborator", modifier = Modifier.size(14.dp)) }
                                )
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = { showReelTagPicker = true },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("reel_tag_people_button")
                    ) {
                        Icon(Icons.Filled.LocalOffer, contentDescription = null, modifier = Modifier.size(16.dp), tint = ReachCyanGlow)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (selectedReelTags.isEmpty()) {
                                "Tag People"
                            } else {
                                "Tagged People (${selectedReelTags.size})"
                            },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (selectedReelTags.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            selectedReelTags.forEach { tag ->
                                InputChip(
                                    selected = true,
                                    onClick = {
                                        selectedReelTags = selectedReelTags.filterNot { it.userId == tag.userId }
                                    },
                                    label = { Text("@${tag.username.removePrefix("@")}", fontSize = 11.sp) },
                                    trailingIcon = { Icon(Icons.Filled.Close, contentDescription = "Remove tag", modifier = Modifier.size(14.dp)) }
                                )
                            }
                        }
                    }

                    if (selectedAudio != null) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Filled.MusicNote, contentDescription = null, tint = StarPrimaryLight, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "${selectedAudio.title} • ${selectedAudio.artist}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    } else {
                        OutlinedButton(
                            onClick = onOpenAudioPicker,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Filled.LibraryMusic, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Attach Soundtrack / Music", fontSize = 12.sp)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val finalCaption = uploadCaption.ifBlank { "New Reel by @${currentUser.username} 🚀 #AkashSocial #Reels" }
                        val finalUri = importedVideo?.remoteMediaUrl ?: importedVideo?.localUri ?: pickedVideoUri?.toString()
                        val collabIds = selectedReelCollaborators.map { it.id }
                        val finalMediaTags = selectedReelTags
                        if (onUploadReelWithTags != null) {
                            onUploadReelWithTags(finalCaption, finalUri, selectedAudio, collabIds, finalMediaTags)
                        } else if (onUploadReelWithCollabs != null) {
                            onUploadReelWithCollabs(finalCaption, finalUri, selectedAudio, collabIds)
                        } else {
                            onUploadReel(finalCaption, finalUri, selectedAudio)
                        }
                        isUploadDialogOpen = false
                        pickedVideoUri = null
                        uploadCaption = ""
                        selectedReelCollaborators = emptyList()
                        selectedReelTags = emptyList()
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ReachCyan)
                ) {
                    Text("Publish to Reels Feed", fontWeight = FontWeight.Bold, color = Color.Black)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    isUploadDialogOpen = false
                    pickedVideoUri = null
                    selectedReelCollaborators = emptyList()
                    selectedReelTags = emptyList()
                    videoRepository?.clearImportedVideo()
                }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showReelCollabPicker) {
        CollaboratorPickerSheet(
            title = "Add Reel Collaboration",
            isRegisteredUser = isRegisteredUser,
            candidatesProvider = collaboratorCandidatesProvider,
            selectedOrPendingIds = selectedReelCollaborators.map { it.id }.toSet(),
            onInviteOrSelect = { creator ->
                val exists = selectedReelCollaborators.any { it.id == creator.id }
                selectedReelCollaborators = if (exists) {
                    selectedReelCollaborators.filterNot { it.id == creator.id }
                } else {
                    selectedReelCollaborators + creator
                }
            },
            onDismiss = { showReelCollabPicker = false }
        )
    }

    if (showReelTagPicker) {
        TagPeopleSheet(
            title = "Tag People in Reel",
            isRegisteredUser = isRegisteredUser,
            candidatesProvider = tagCandidatesProvider,
            currentTags = selectedReelTags,
            hasPhotoMedia = false,
            onToggleTag = { creator, idx, fx, fy ->
                val exists = selectedReelTags.any { it.userId == creator.id }
                selectedReelTags = if (exists) {
                    selectedReelTags.filterNot { it.userId == creator.id }
                } else {
                    selectedReelTags + buildMediaTagForUser(creator, idx, fx, fy)
                }
            },
            onRemoveTagUser = { uid ->
                selectedReelTags = selectedReelTags.filterNot { it.userId == uid }
            },
            onDismiss = { showReelTagPicker = false }
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .testTag("reels_screen_container")
    ) {
        if (validReels.isEmpty()) {
            // Empty State
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    Icons.Filled.Videocam,
                    contentDescription = null,
                    tint = ReachCyanGlow,
                    modifier = Modifier.size(64.dp)
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Welcome to AKASH SOCIAL Reels",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Be the first creator to post an organic Reel and reach thousands of viewers across the community.",
                    fontSize = 13.sp,
                    color = Color.White.copy(alpha = 0.7f),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
                Spacer(modifier = Modifier.height(20.dp))
                Button(
                    onClick = {
                        videoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                        )
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ReachCyan)
                ) {
                    Icon(Icons.Filled.FileUpload, contentDescription = null, tint = Color.Black)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Upload Short Video from Phone", fontWeight = FontWeight.Bold, color = Color.Black)
                }
            }
        } else {
            val pagerState = rememberPagerState(pageCount = { validReels.size })

            VerticalPager(
                state = pagerState,
                key = { page -> validReels.getOrNull(page)?.id ?: page },
                modifier = Modifier.fillMaxSize()
            ) { page ->
                val reel = validReels[page]
                val isPageActive = pagerState.currentPage == page
                ReelPageItem(
                    reel = reel,
                    currentUser = currentUser,
                    isActive = isPageActive,
                    isMuted = isMuted,
                    onToggleMute = { isMuted = !isMuted },
                    onToggleLike = { onToggleLike(reel.id) },
                    onToggleSave = { onToggleSave(reel.id) },
                    onToggleFan = { onToggleFan(reel.authorId) },
                    onOpenComments = { activeCommentPostId = reel.id },
                    onShare = { activeShareReel = reel },
                    onCreatorClick = { onCreatorClick(reel.authorId) },
                    onOpenCollaboratorProfile = onCreatorClick,
                    onMentionClick = onMentionClick,
                    onReport = { onReportReel?.invoke(reel.id) },
                    onOpenTaggedPeople = onOpenTaggedPeople?.let { cb -> { cb(reel) } },
                    onReshareClick = onReshareReel?.let { cb -> { cb(reel) } },
                    onOpenOriginalPost = onOpenOriginalPost
                )
            }
        }

        // Top Overlay Header: Title & Upload Button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Reels",
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = Color.White.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = "FOR YOU",
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White.copy(alpha = 0.9f),
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.5.dp)
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                // Sound toggle button
                IconButton(
                    onClick = { isMuted = !isMuted },
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.42f))
                        .border(0.75.dp, Color.White.copy(alpha = 0.2f), CircleShape)
                ) {
                    Icon(
                        imageVector = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = "Mute/Unmute",
                        tint = Color.White,
                        modifier = Modifier.size(19.dp)
                    )
                }

                // Upload button
                Surface(
                    onClick = { isUploadDialogOpen = true },
                    shape = RoundedCornerShape(20.dp),
                    color = Color.White.copy(alpha = 0.92f),
                    modifier = Modifier
                        .height(38.dp)
                        .testTag("reels_upload_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, tint = Color(0xFF0B0F17), modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Create", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF0B0F17))
                    }
                }
            }
        }

        // Comments Bottom Sheet
        if (activeCommentPostId != null) {
            val post = validReels.find { it.id == activeCommentPostId }
            if (post != null) {
                ReelCommentsSheet(
                    post = post,
                    onAddComment = { text -> onAddComment(post.id, text) },
                    onSearchCreators = onSearchCreators,
                    onMentionClick = { username ->
                        activeCommentPostId = null
                        onMentionClick(username)
                    },
                    onDismiss = { activeCommentPostId = null }
                )
            }
        }

        // Share Reel Bottom Sheet (Friends & Group Chats + Native Share)
        if (activeShareReel != null) {
            ShareMediaBottomSheet(
                post = activeShareReel!!,
                friends = creators.filter { it.id != currentUser.id },
                groups = groupChats,
                onSendDirectMessage = { partnerId, reelId ->
                    onDirectMessagePost(partnerId, reelId)
                    onSharePost(reelId)
                },
                onSendGroupMessage = { groupId, reelId ->
                    onSendGroupPost(groupId, reelId)
                    onSharePost(reelId)
                },
                onNativeShareComplete = {
                    onSharePost(activeShareReel!!.id)
                },
                onDismiss = { activeShareReel = null }
            )
        }
    }
}

@Composable
fun ReelPageItem(
    reel: Post,
    currentUser: User,
    isActive: Boolean = true,
    isMuted: Boolean,
    onToggleMute: () -> Unit,
    onToggleLike: () -> Unit,
    onToggleSave: () -> Unit,
    onToggleFan: () -> Unit,
    onOpenComments: () -> Unit,
    onShare: () -> Unit,
    onCreatorClick: () -> Unit,
    onOpenCollaboratorProfile: (String) -> Unit = { onCreatorClick() },
    onMentionClick: (String) -> Unit = {},
    onReport: (() -> Unit)? = null,
    onOpenTaggedPeople: (() -> Unit)? = null,
    onReshareClick: (() -> Unit)? = null,
    onOpenOriginalPost: ((String) -> Unit)? = null
) {
    val likeScale by animateFloatAsState(
        targetValue = if (reel.isLiked) 1.25f else 1.0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "reel_like_scale"
    )
    val saveScale by animateFloatAsState(
        targetValue = if (reel.isSaved) 1.22f else 1.0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "reel_save_scale"
    )

    val context = LocalContext.current
    var isPlaying by remember { mutableStateOf(true) }
    var isBuffering by remember { mutableStateOf(true) }
    var hasPlaybackError by remember { mutableStateOf(false) }
    var playbackErrorText by remember { mutableStateOf<String?>(null) }
    var showPlayPauseIndicator by remember { mutableStateOf(false) }
    var retryTrigger by remember { mutableIntStateOf(0) }

    // Resolve real video URI (falls back to bundled offline-safe H.264 MP4 clips for community reels or dead sample URLs)
    val videoUri = remember(reel.id, reel.mediaUri, retryTrigger) {
        MediaPlaybackHelper.resolvePlayableVideoUri(
            context = context,
            rawUri = reel.mediaUri,
            fallbackKey = reel.id
        )
    }

    val exoPlayer = remember(context, reel.id, videoUri, retryTrigger) {
        MediaPlaybackHelper.createExoPlayer(context).apply {
            repeatMode = Player.REPEAT_MODE_ONE
            val mediaItem = MediaItem.fromUri(videoUri)
            setMediaItem(mediaItem)
            prepare()
        }
    }

    // Play only when active and user hasn't paused
    LaunchedEffect(isActive, isPlaying) {
        if (isActive) {
            exoPlayer.playWhenReady = isPlaying
        } else {
            exoPlayer.playWhenReady = false
        }
    }

    // Volume control
    LaunchedEffect(isMuted) {
        exoPlayer.volume = if (isMuted) 0f else 1f
    }

    // Buffering & Error listener
    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                isBuffering = (state == Player.STATE_BUFFERING)
                if (state == Player.STATE_READY) {
                    hasPlaybackError = false
                    playbackErrorText = null
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                isBuffering = false
                hasPlaybackError = true
                playbackErrorText = MediaPlaybackHelper.describePlaybackError(error)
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

    // Vinyl spinning rotation
    val infiniteTransition = rememberInfiniteTransition(label = "vinyl_spin")
    val rotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(4000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rotation"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = {
                        isPlaying = !isPlaying
                        showPlayPauseIndicator = true
                    },
                    onDoubleTap = {
                        if (!reel.isLiked) {
                            onToggleLike()
                        }
                    }
                )
            }
    ) {
        // Real Video Surface (ExoPlayer with PlayerView)
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            if (isActive) {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            useController = false
                            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            this.player = exoPlayer
                        }
                    },
                    update = { view ->
                        view.player = exoPlayer
                    },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black)
                )
            }

            // Subtle top & bottom gradient scrims keeping center playback untouched
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Black.copy(alpha = 0.52f),
                            0.22f to Color.Transparent,
                            0.58f to Color.Transparent,
                            1.0f to Color.Black.copy(alpha = 0.86f)
                        )
                    )
            )

            // Buffering Spinner
            if (isBuffering && !hasPlaybackError && isActive) {
                CircularProgressIndicator(
                    color = ReachCyanGlow,
                    strokeWidth = 3.dp,
                    modifier = Modifier.size(44.dp)
                )
            }

            // Playback Error State with Retry
            if (hasPlaybackError && isActive) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .padding(28.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.Black.copy(alpha = 0.8f))
                        .padding(20.dp)
                ) {
                    Icon(
                        Icons.Filled.ErrorOutline,
                        contentDescription = null,
                        tint = Color.Red,
                        modifier = Modifier.size(36.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Video temporarily unavailable",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = playbackErrorText ?: "Check connection or swipe to the next Reel",
                        color = Color.White.copy(alpha = 0.7f),
                        fontSize = 11.sp,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = {
                            hasPlaybackError = false
                            isBuffering = true
                            retryTrigger++
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ReachCyan)
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, tint = Color.Black)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Retry", color = Color.Black, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Play / Pause Indicator Feedback
        LaunchedEffect(showPlayPauseIndicator) {
            if (showPlayPauseIndicator) {
                kotlinx.coroutines.delay(650)
                showPlayPauseIndicator = false
            }
        }
        if (showPlayPauseIndicator) {
            Box(
                modifier = Modifier
                    .fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.65f),
                    modifier = Modifier.size(72.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(40.dp)
                        )
                    }
                }
            }
        }

        // Right-Hand Interactive Action Rail
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 12.dp, bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Creator Avatar with Follow / Fan Badge
            Box(
                modifier = Modifier.clickable { onCreatorClick() },
                contentAlignment = Alignment.BottomCenter
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .border(1.5.dp, Color.White, CircleShape)
                        .background(StarPrimary.copy(alpha = 0.4f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = reel.authorName.take(1).uppercase(),
                        fontWeight = FontWeight.Black,
                        color = Color.White,
                        fontSize = 18.sp
                    )
                }
                if (reel.authorId != currentUser.id) {
                    Box(
                        modifier = Modifier
                            .offset(y = 6.dp)
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(ReachCyan)
                            .clickable { onToggleFan() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = "Be a Fan",
                            tint = Color.Black,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Like Button
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(
                    onClick = onToggleLike,
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("reel_like_button_${reel.id}")
                ) {
                    Icon(
                        imageVector = if (reel.isLiked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = "Like",
                        tint = if (reel.isLiked) Color(0xFFFF2D55) else Color.White,
                        modifier = Modifier.size(28.dp).scale(likeScale)
                    )
                }
                Text(
                    text = "${reel.likesCount}",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            // Comments Button
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(
                    onClick = onOpenComments,
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.ChatBubbleOutline,
                        contentDescription = "Comments",
                        tint = Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                }
                Text(
                    text = "${reel.commentsCount}",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            // Share Button
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(
                    onClick = onShare,
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Share,
                        contentDescription = "Share",
                        tint = Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                }
                Text(
                    text = "${reel.sharesCount}",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            // Reshare Button
            if (onReshareClick != null) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    IconButton(
                        onClick = onReshareClick,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("reel_reshare_button_${reel.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Repeat,
                            contentDescription = "Reshare",
                            tint = ReachCyanGlow,
                            modifier = Modifier.size(25.dp)
                        )
                    }
                    Text(
                        text = "Reshare",
                        color = Color.White,
                        fontSize = 10.sp
                    )
                }
            }

            // Save / Bookmark
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(
                    onClick = onToggleSave,
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        imageVector = if (reel.isSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                        contentDescription = "Save",
                        tint = if (reel.isSaved) VipGold else Color.White,
                        modifier = Modifier.size(26.dp).scale(saveScale)
                    )
                }
                Text(
                    text = "Save",
                    color = Color.White,
                    fontSize = 10.sp
                )
            }

            // Report Reel
            if (onReport != null) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    IconButton(
                        onClick = onReport,
                        modifier = Modifier.size(44.dp).testTag("reel_report_button_${reel.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Flag,
                            contentDescription = "Report Reel",
                            tint = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Text(
                        text = "Report",
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 10.sp
                    )
                }
            }

            // Rotating Vinyl Disc (Music)
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF1E293B))
                    .border(1.dp, Color.White.copy(alpha = 0.5f), CircleShape)
                    .rotate(if (isPlaying && !isMuted) rotation else 0f),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.MusicNote,
                    contentDescription = null,
                    tint = ReachCyanGlow,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // Bottom Left Creator & Caption Info
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .navigationBarsPadding()
                .fillMaxWidth(0.78f)
                .padding(start = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            reel.reshareAttribution?.let { attr ->
                ReshareAttributionCard(
                    attribution = attr,
                    onOpenOriginalPost = { origId -> onOpenOriginalPost?.invoke(origId) },
                    onCreatorClick = onOpenCollaboratorProfile,
                    darkSurface = true
                )
            }

            if (reel.mediaTags.isNotEmpty() && onOpenTaggedPeople != null) {
                TaggedPeopleIndicatorPill(
                    tagCount = reel.mediaTags.size,
                    pinsVisible = false,
                    onClick = onOpenTaggedPeople,
                    testTagValue = "reel_tagged_pill_${reel.id}"
                )
            }

            // Creator Name & 50/50 Collaboration Attribution
            if (reel.isSharedCollaboration) {
                CollaboratorHeaderRow(
                    post = reel,
                    onCreatorClick = onOpenCollaboratorProfile,
                    darkSurface = true,
                    showBadge = true
                )
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { onCreatorClick() }
                ) {
                    Text(
                        text = "@${reel.authorUsername.removePrefix("@")}",
                        fontWeight = FontWeight.Black,
                        fontSize = 15.sp,
                        color = Color.White
                    )
                    if (reel.authorHasVipStar || reel.authorId == "user_akash_dev") {
                        Spacer(modifier = Modifier.width(6.dp))
                        VerifiedBadge(size = 14.dp)
                    }
                }
            }

            // Caption Text with clickable @mention links
            ClickableMentionText(
                text = reel.caption,
                onMentionClick = onMentionClick,
                mentionColor = ReachCyanGlow,
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = Color.White,
                    fontSize = 13.sp,
                    lineHeight = 17.sp
                ),
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )

            // Music Soundtrack Line
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = 2.dp)
            ) {
                Icon(
                    Icons.Filled.MusicNote,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.8f),
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (reel.audioTrack != null) "${reel.audioTrack.title} • ${reel.audioTrack.artist}" else "Original Sound - @${reel.authorUsername}",
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReelCommentsSheet(
    post: Post,
    onAddComment: (String) -> Unit,
    onSearchCreators: (String) -> List<User> = { emptyList() },
    onMentionClick: (String) -> Unit = {},
    onDismiss: () -> Unit
) {
    var commentInput by remember { mutableStateOf("") }
    val activeMentionQuery = remember(commentInput) { extractActiveMentionQuery(commentInput) }
    val mentionSuggestions = remember(activeMentionQuery) {
        if (activeMentionQuery == null) emptyList() else onSearchCreators(activeMentionQuery)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxHeight(0.65f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Comments (${post.comments.size})",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "Close")
                }
            }

            HorizontalDivider()

            if (post.comments.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No comments yet. Be the first to reply.",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(post.comments) { c ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = "@${c.authorUsername}",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.clickable { onMentionClick(c.authorUsername) }
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                ClickableMentionText(
                                    text = c.text,
                                    onMentionClick = onMentionClick,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontSize = 13.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                )
                            }
                        }
                    }
                }
            }

            if (activeMentionQuery != null && mentionSuggestions.isNotEmpty()) {
                MentionSuggestionsCard(
                    query = activeMentionQuery,
                    suggestions = mentionSuggestions,
                    onSelectCreator = { creator ->
                        commentInput = insertMentionIntoText(commentInput, creator.displayUsername)
                    }
                )
                Spacer(modifier = Modifier.height(6.dp))
            }

            // Input Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = commentInput,
                    onValueChange = { commentInput = it },
                    placeholder = { Text("Add a comment or @mention...", fontSize = 13.sp) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(20.dp),
                    maxLines = 2
                )
                Spacer(modifier = Modifier.width(8.dp))
                IconButton(
                    onClick = {
                        if (commentInput.isNotBlank()) {
                            onAddComment(commentInput.trim())
                            commentInput = ""
                        }
                    },
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(StarPrimary)
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Send",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
