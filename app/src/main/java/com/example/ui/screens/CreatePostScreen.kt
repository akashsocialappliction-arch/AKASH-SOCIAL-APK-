package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.camera.CameraEffectsRepository
import com.example.media.VideoMediaRepository
import com.example.media.VideoUploadState
import com.example.model.AudioTrack
import com.example.model.CreatePrefillData
import com.example.model.CreatorAssistMode
import com.example.model.CreatorSearchAssistResult
import com.example.model.ImportedVideoMedia
import com.example.model.MediaTag
import com.example.model.PostPrivacy
import com.example.model.PostType
import com.example.model.User
import com.example.ui.components.CarouselMediaPager
import com.example.ui.components.CollabAttributionBadge
import com.example.ui.components.CollaboratorPickerSheet
import com.example.ui.components.DeviceVideoEditorCard
import com.example.ui.components.HashtagSuggestionsCard
import com.example.ui.components.MediaTagPinsOverlay
import com.example.ui.components.MentionSuggestionsCard
import com.example.ui.components.MiniCreatorAvatar
import com.example.ui.components.PhotoPinTagEditorDialog
import com.example.ui.components.SearchGroundingAttributionSection
import com.example.ui.components.TagPeopleSheet
import com.example.ui.components.TaggedPeopleIndicatorPill
import com.example.ui.components.UserAvatar
import com.example.ui.components.extractActiveHashtagQuery
import com.example.ui.components.extractActiveMentionQuery
import com.example.ui.components.insertHashtagIntoText
import com.example.ui.components.insertMentionIntoText
import com.example.ui.components.parseHashtagsFromText
import com.example.ui.components.parseMentionUsernamesFromText
import com.example.ui.theme.*

private data class CreationFormatMeta(
    val type: PostType,
    val shortLabel: String,
    val aspectCue: String,
    val stageSubtitle: String,
    val publishCta: String,
    val captionHint: String,
    val icon: ImageVector
)

private val CREATION_FORMATS = listOf(
    CreationFormatMeta(
        type = PostType.PHOTO,
        shortLabel = "Photo",
        aspectCue = "4:5 FEED PHOTO",
        stageSubtitle = "Pick from gallery or snap a crisp photo",
        publishCta = "Publish Photo",
        captionHint = "Describe your photo... Use #tags or @mention creators",
        icon = Icons.Filled.PhotoCamera
    ),
    CreationFormatMeta(
        type = PostType.REEL,
        shortLabel = "Reel",
        aspectCue = "9:16 VERTICAL SHORT",
        stageSubtitle = "Full-screen vertical short video with music & FX",
        publishCta = "Share Reel",
        captionHint = "Hook viewers in the first line... Add #Reels or @mentions",
        icon = Icons.Filled.Movie
    ),
    CreationFormatMeta(
        type = PostType.VIDEO,
        shortLabel = "Video",
        aspectCue = "16:9 / 1:1 VIDEO",
        stageSubtitle = "Record or import high-quality feed video",
        publishCta = "Post Video",
        captionHint = "Share the story behind this video... Use #tags or @mentions",
        icon = Icons.Filled.Videocam
    ),
    CreationFormatMeta(
        type = PostType.STAR_CLIP,
        shortLabel = "Clip",
        aspectCue = "9:16 STARCLIP",
        stageSubtitle = "Fast vertical highlight clip for Discover & Clips",
        publishCta = "Publish Clip",
        captionHint = "Caption your StarClip... Use #StarClip or @mentions",
        icon = Icons.Filled.Bolt
    ),
    CreationFormatMeta(
        type = PostType.STORY,
        shortLabel = "Story",
        aspectCue = "9:16 24H STORY",
        stageSubtitle = "Share a quick daily moment with Fans & Friends",
        publishCta = "Share Story",
        captionHint = "Add a quick moment note... Use #DailyStory or @mentions",
        icon = Icons.Filled.AutoAwesome
    )
)

@Composable
fun CreatePostScreen(
    currentUser: User,
    selectedAudio: AudioTrack?,
    onOpenAudioPicker: () -> Unit,
    onRemoveAudio: () -> Unit,
    onPublish: (PostType, String, List<String>, List<String>, Int?, Int) -> Unit,
    onSaveDraft: ((PostType, String, List<String>, List<String>, Int?, Int) -> Unit)? = null,
    onStartLive: (() -> Unit)? = null,
    onOpenAiStudio: (() -> Unit)? = null,
    creators: List<User> = emptyList(),
    onSearchCreators: (String) -> List<User> = { q ->
        val clean = q.removePrefix("@").trim()
        creators.filter {
            clean.isEmpty() || it.displayUsername.contains(clean, ignoreCase = true) || it.name.contains(clean, ignoreCase = true)
        }
    },
    videoRepository: VideoMediaRepository? = null,
    importedVideo: ImportedVideoMedia? = null,
    videoUploadState: VideoUploadState = VideoUploadState.Idle,
    onPublishWithMedia: ((PostType, String, List<String>, List<String>, Int?, Int, String?) -> Unit)? = null,
    onSaveDraftWithMedia: ((PostType, String, List<String>, List<String>, Int?, Int, String?) -> Unit)? = null,
    onPublishWithPrivacy: ((PostType, String, List<String>, List<String>, Int?, Int, String?, PostPrivacy) -> Unit)? = null,
    onSaveDraftWithPrivacy: ((PostType, String, List<String>, List<String>, Int?, Int, String?, PostPrivacy) -> Unit)? = null,
    isCloseFriend: (String) -> Boolean = { false },
    onToggleCloseFriend: (String) -> Result<Boolean> = { Result.success(true) },
    creatorAssistState: CreatorSearchAssistResult = CreatorSearchAssistResult(),
    onRunCreatorAssist: (CreatorAssistMode, String, String, String) -> Unit = { _, _, _, _ -> },
    onClearCreatorAssist: () -> Unit = {},
    isRegisteredUser: Boolean = !currentUser.isGuest,
    collaboratorCandidatesProvider: (String) -> List<User> = { q ->
        val clean = q.removePrefix("@").trim()
        creators.filter {
            it.id != currentUser.id && !it.isGuest &&
                (clean.isEmpty() || it.displayUsername.contains(clean, ignoreCase = true) || it.name.contains(clean, ignoreCase = true))
        }
    },
    prefillData: CreatePrefillData? = null,
    onClearPrefill: () -> Unit = {},
    onOpenCollaborationsHub: (() -> Unit)? = null,
    onPublishFull: ((
        PostType, String, List<String>, List<String>, Int?, Int, String?, List<String>, PostPrivacy, List<String>
    ) -> Unit)? = null,
    onSaveDraftFull: ((
        PostType, String, List<String>, List<String>, Int?, Int, String?, List<String>, PostPrivacy, List<String>
    ) -> Unit)? = null,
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
    onPublishWithTags: ((
        PostType, String, List<String>, List<String>, Int?, Int, String?, List<String>, PostPrivacy, List<String>, List<MediaTag>
    ) -> Unit)? = null,
    onSaveDraftWithTags: ((
        PostType, String, List<String>, List<String>, Int?, Int, String?, List<String>, PostPrivacy, List<String>, List<MediaTag>
    ) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val effectsRepo = remember { CameraEffectsRepository.getInstance(context) }
    val activeEffect by effectsRepo.activeEffect.collectAsState()
    var isEffectsStudioOpen by remember { mutableStateOf(false) }
    var capturedEffectName by remember { mutableStateOf<String?>(null) }

    var selectedType by remember { mutableStateOf(PostType.PHOTO) }
    var selectedPrivacy by remember { mutableStateOf(PostPrivacy.PUBLIC) }
    var showCloseFriendsDialog by remember { mutableStateOf(false) }
    var captionText by remember { mutableStateOf("") }
    var selectedHashtags by remember { mutableStateOf(listOf("#AkashSocial", "#DailyStreak")) }
    var customHashtagInput by remember { mutableStateOf("") }
    var selectedMentions by remember { mutableStateOf(emptyList<String>()) }
    var creatorSearchQuery by remember { mutableStateOf("") }
    var isCreatorSearchExpanded by remember { mutableStateOf(false) }

    // Creator Collaboration selections
    var selectedCollaboratorUsers by remember { mutableStateOf<List<User>>(emptyList()) }
    var showCollaboratorPicker by remember { mutableStateOf(false) }

    // Instant People Tagging state (visual photo pins + tag sheet across all media types)
    var selectedMediaTags by remember { mutableStateOf<List<MediaTag>>(emptyList()) }
    var showTagPeopleSheet by remember { mutableStateOf(false) }
    var showPinTagEditor by remember { mutableStateOf(false) }

    // Media state across Photo, Multi-Photo Carousel, Video, and Vertical Short formats
    var selectedPhotoUri by remember { mutableStateOf<String?>(null) }
    var selectedCarouselUris by remember { mutableStateOf<List<String>>(emptyList()) }
    var attachSampleArtwork by remember { mutableStateOf(false) }
    var isCameraPhotoCaptured by remember { mutableStateOf(false) }
    var isCameraOpen by remember { mutableStateOf(false) }
    var cameraMode by remember { mutableStateOf(CameraMode.REEL) }
    var recordedVideoDuration by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(prefillData) {
        if (prefillData != null) {
            selectedType = prefillData.type
            if (prefillData.caption.isNotBlank()) captionText = prefillData.caption
            if (prefillData.mediaUris.isNotEmpty()) {
                selectedCarouselUris = prefillData.mediaUris
                selectedPhotoUri = prefillData.mediaUris.firstOrNull()
            }
            if (prefillData.mediaTags.isNotEmpty()) {
                selectedMediaTags = prefillData.mediaTags
            }
            onClearPrefill()
        }
    }

    // Zero-permission Photo Picker (supports multi-photo carousel selection)
    val multiPhotoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 10)
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            val newStrings = uris.map { it.toString() }
            val merged = (selectedCarouselUris + newStrings).distinct()
            selectedCarouselUris = merged
            selectedPhotoUri = merged.firstOrNull()
            attachSampleArtwork = false
            isCameraPhotoCaptured = false
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            val str = uri.toString()
            selectedPhotoUri = str
            selectedCarouselUris = listOf(str)
            attachSampleArtwork = false
            isCameraPhotoCaptured = false
        }
    }

    if (isCameraOpen) {
        CameraCaptureScreen(
            initialMode = cameraMode,
            onMediaCaptured = { result ->
                capturedEffectName = result.appliedEffectName
                if (result.caption.isNotBlank() && captionText.isBlank()) {
                    captionText = result.caption
                }
                if (result.isPhoto) {
                    selectedPhotoUri = result.mediaUri
                    isCameraPhotoCaptured = true
                    if (selectedType != PostType.STORY) {
                        selectedType = PostType.PHOTO
                    }
                } else {
                    recordedVideoDuration = result.durationSeconds
                    if (result.mode == CameraMode.REEL && selectedType == PostType.PHOTO) {
                        selectedType = PostType.REEL
                    } else if (result.mode == CameraMode.STORY) {
                        selectedType = PostType.STORY
                    }
                }
                isCameraOpen = false
            },
            onVideoCaptured = { duration ->
                if (duration > 0) recordedVideoDuration = duration
                isCameraOpen = false
            },
            onClose = { isCameraOpen = false }
        )
        return
    }

    val hashtagSuggestions = remember {
        listOf("#AkashSocial", "#CreatorReach", "#DailyStreak", "#StarClip", "#Reels", "#Photography", "#Design", "#Music", "#Nagod")
    }

    val activeCaptionMentionQuery = remember(captionText) {
        extractActiveMentionQuery(captionText)
    }
    val captionMentionSuggestions = remember(activeCaptionMentionQuery, creators) {
        if (activeCaptionMentionQuery == null) emptyList()
        else onSearchCreators(activeCaptionMentionQuery).filter { it.id != currentUser.id }
    }

    val activeCaptionHashtagQuery = remember(captionText) {
        extractActiveHashtagQuery(captionText)
    }
    val captionHashtagSuggestions = remember(activeCaptionHashtagQuery, selectedHashtags) {
        val q = activeCaptionHashtagQuery ?: return@remember emptyList()
        hashtagSuggestions.filter { tag ->
            q.isBlank() || tag.removePrefix("#").contains(q, ignoreCase = true)
        }
    }

    val creatorTagSuggestions = remember(creatorSearchQuery, creators) {
        onSearchCreators(creatorSearchQuery).filter { it.id != currentUser.id }
    }

    val formatMeta = remember(selectedType) {
        CREATION_FORMATS.first { it.type == selectedType }
    }

    val hasAttachedPhoto = selectedCarouselUris.isNotEmpty() || selectedPhotoUri != null || attachSampleArtwork || isCameraPhotoCaptured
    val hasAttachedVideo = importedVideo != null || recordedVideoDuration != null
    val hasMediaReady = if (selectedType == PostType.PHOTO) hasAttachedPhoto else hasAttachedVideo

    fun collectFinalHashtags(): List<String> {
        val inlineTags = parseHashtagsFromText(captionText)
        return (selectedHashtags + inlineTags)
            .map { if (it.startsWith("#")) it else "#$it" }
            .distinctBy { it.lowercase() }
    }

    fun collectFinalMentions(): List<String> {
        val inlineMentions = parseMentionUsernamesFromText(captionText).map { "@$it" }
        return (selectedMentions + inlineMentions).distinctBy { it.lowercase() }
    }

    fun addCustomHashtag(raw: String) {
        val cleaned = raw.trim().removePrefix("#").replace(Regex("[^A-Za-z0-9_]"), "")
        if (cleaned.isBlank()) return
        val formatted = "#$cleaned"
        if (selectedHashtags.none { it.equals(formatted, ignoreCase = true) }) {
            selectedHashtags = selectedHashtags + formatted
        }
        customHashtagInput = ""
    }

    val scrollState = rememberScrollState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("create_post_screen")
    ) {
        // Scrollable Creation Body
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Compact Header Strip (Author + Subtle Quick Actions)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                UserAvatar(user = currentUser, size = 40.dp)
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = currentUser.name,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.5.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "New ${formatMeta.shortLabel} • ${currentUser.fansCount} Fans",
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (onStartLive != null) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color.Red.copy(alpha = 0.12f),
                            border = BorderStroke(0.75.dp, Color.Red.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .height(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onStartLive() }
                                .testTag("create_screen_broadcast_live_card")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(Color.Red)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("Live", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = Color.Red)
                            }
                        }
                    }

                    if (onOpenAiStudio != null) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = StarPrimary.copy(alpha = 0.14f),
                            border = BorderStroke(0.75.dp, StarPrimary.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .height(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onOpenAiStudio() }
                                .testTag("open_ai_studio_from_create_post_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = StarPrimaryLight, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("AI", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = StarPrimaryLight)
                            }
                        }
                    }
                }
            }

            // 2. Format Switcher (Photo, Reel, Video, Clip, Story)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    CREATION_FORMATS.forEach { item ->
                        val isSelected = selectedType == item.type
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent)
                                .clickable { selectedType = item.type }
                                .padding(vertical = 9.dp)
                                .testTag("type_tab_${item.type.name}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = null,
                                    tint = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = item.shortLabel,
                                    fontSize = 11.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            // 3. Streamlined Visual Media Stage (adapts cleanly to Photo / Short Vertical / Video)
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(
                    0.75.dp,
                    if (hasMediaReady) FriendEmerald.copy(alpha = 0.6f)
                    else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Format Cue & Aspect Ratio Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = if (selectedType == PostType.REEL || selectedType == PostType.STAR_CLIP || selectedType == PostType.STORY) {
                                    ReachCyan.copy(alpha = 0.16f)
                                } else {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                }
                            ) {
                                Text(
                                    text = formatMeta.aspectCue,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.6.sp,
                                    color = if (selectedType == PostType.REEL || selectedType == PostType.STAR_CLIP || selectedType == PostType.STORY) {
                                        ReachCyanGlow
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    },
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = formatMeta.stageSubtitle,
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    AnimatedContent(
                        targetState = selectedType == PostType.PHOTO,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "media_stage_mode"
                    ) { isPhotoMode ->
                        if (isPhotoMode) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (selectedCarouselUris.size > 1) {
                                    Box(modifier = Modifier.fillMaxWidth()) {
                                        CarouselMediaPager(
                                            mediaUris = selectedCarouselUris,
                                            height = 220.dp
                                        )
                                        Surface(
                                            onClick = { showPinTagEditor = true },
                                            color = Color.Black.copy(alpha = 0.72f),
                                            shape = RoundedCornerShape(999.dp),
                                            border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.28f)),
                                            modifier = Modifier
                                                .align(Alignment.BottomStart)
                                                .padding(10.dp)
                                                .heightIn(min = 36.dp)
                                                .testTag("create_post_pin_tags_button")
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.PersonAdd,
                                                    contentDescription = "Pin tags on photo",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Spacer(modifier = Modifier.width(5.dp))
                                                Text(
                                                    text = if (selectedMediaTags.isEmpty()) "Tap to Pin People" else "${selectedMediaTags.size} Tagged • Edit Pins",
                                                    color = Color.White,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                        }
                                    }
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(selectedCarouselUris) { uriStr ->
                                            Box(
                                                modifier = Modifier
                                                    .size(64.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .border(0.75.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
                                            ) {
                                                AsyncImage(
                                                    model = uriStr,
                                                    contentDescription = "Carousel photo item",
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                                IconButton(
                                                    onClick = {
                                                        val removedIdx = selectedCarouselUris.indexOf(uriStr)
                                                        val updated = selectedCarouselUris.filterNot { it == uriStr }
                                                        selectedCarouselUris = updated
                                                        selectedPhotoUri = updated.firstOrNull()
                                                        if (removedIdx >= 0) {
                                                            selectedMediaTags = selectedMediaTags.mapNotNull { tag ->
                                                                when {
                                                                    tag.mediaIndex == removedIdx -> tag.copy(mediaIndex = 0, xFraction = null, yFraction = null)
                                                                    tag.mediaIndex > removedIdx -> tag.copy(mediaIndex = tag.mediaIndex - 1)
                                                                    else -> tag
                                                                }
                                                            }
                                                        }
                                                    },
                                                    modifier = Modifier
                                                        .align(Alignment.TopEnd)
                                                        .size(22.dp)
                                                        .clip(CircleShape)
                                                        .background(Color.Black.copy(alpha = 0.65f))
                                                ) {
                                                    Icon(Icons.Filled.Close, contentDescription = "Remove slide", tint = Color.White, modifier = Modifier.size(12.dp))
                                                }
                                            }
                                        }
                                    }
                                } else if (selectedPhotoUri != null || attachSampleArtwork || isCameraPhotoCaptured) {
                                    // Live Photo Preview Frame
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(210.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                            .border(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(14.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        when {
                                            selectedPhotoUri != null -> {
                                                AsyncImage(
                                                    model = selectedPhotoUri,
                                                    contentDescription = "Selected photo preview",
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .clickable { showPinTagEditor = true }
                                                )
                                            }
                                            attachSampleArtwork -> {
                                                Image(
                                                    painter = painterResource(id = R.drawable.post_artwork),
                                                    contentDescription = "Sample artwork preview",
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            }
                                            else -> {
                                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                    Icon(
                                                        imageVector = Icons.Filled.CheckCircle,
                                                        contentDescription = null,
                                                        tint = FriendEmerald,
                                                        modifier = Modifier.size(34.dp)
                                                    )
                                                    Spacer(modifier = Modifier.height(6.dp))
                                                    Text(
                                                        text = "Camera Photo Captured",
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 14.sp,
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                    Text(
                                                        text = "Ready to publish",
                                                        fontSize = 11.5.sp,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        }
                                        if (selectedPhotoUri != null && selectedMediaTags.isNotEmpty()) {
                                            MediaTagPinsOverlay(
                                                mediaTags = selectedMediaTags,
                                                pageIndex = 0,
                                                visible = true,
                                                onCreatorClick = {},
                                                onRemovePin = { target ->
                                                    selectedMediaTags = selectedMediaTags.filterNot { it.userId == target.userId }
                                                }
                                            )
                                        }
                                        if (selectedPhotoUri != null) {
                                            Surface(
                                                onClick = { showPinTagEditor = true },
                                                color = Color.Black.copy(alpha = 0.72f),
                                                shape = RoundedCornerShape(999.dp),
                                                border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.28f)),
                                                modifier = Modifier
                                                    .align(Alignment.BottomStart)
                                                    .padding(10.dp)
                                                    .heightIn(min = 36.dp)
                                                    .testTag("create_post_pin_tags_button")
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Filled.PersonAdd,
                                                        contentDescription = "Pin tags on photo",
                                                        tint = Color.White,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(5.dp))
                                                    Text(
                                                        text = if (selectedMediaTags.isEmpty()) "Tap to Pin People" else "${selectedMediaTags.size} Tagged • Edit Pins",
                                                        color = Color.White,
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                }
                                            }
                                        }

                                        // Clear photo overlay pill
                                        IconButton(
                                            onClick = {
                                                selectedPhotoUri = null
                                                selectedCarouselUris = emptyList()
                                                attachSampleArtwork = false
                                                isCameraPhotoCaptured = false
                                            },
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(8.dp)
                                                .size(32.dp)
                                                .clip(CircleShape)
                                                .background(Color.Black.copy(alpha = 0.6f))
                                        ) {
                                            Icon(Icons.Filled.Close, contentDescription = "Remove photo", tint = Color.White, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }

                                // 1-tap Photo & Carousel Source Actions
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    FilledTonalButton(
                                        onClick = {
                                            multiPhotoPickerLauncher.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("pick_photo_gallery_button")
                                    ) {
                                        Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (selectedCarouselUris.isNotEmpty()) "+ Photos (${selectedCarouselUris.size})" else "Photos",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1
                                        )
                                    }

                                    FilledTonalButton(
                                        onClick = {
                                            cameraMode = CameraMode.STORY
                                            isCameraOpen = true
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("open_camera_capture_button")
                                    ) {
                                        Icon(Icons.Filled.PhotoCamera, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Camera", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                    }

                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (attachSampleArtwork) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                                        border = BorderStroke(
                                            0.75.dp,
                                            if (attachSampleArtwork) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                        ),
                                        modifier = Modifier
                                            .height(48.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable {
                                                attachSampleArtwork = !attachSampleArtwork
                                                if (attachSampleArtwork) {
                                                    selectedPhotoUri = null
                                                    selectedCarouselUris = emptyList()
                                                }
                                            }
                                            .testTag("attach_artwork_checkbox")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = if (attachSampleArtwork) Icons.Filled.Check else Icons.Filled.Palette,
                                                contentDescription = "Sample artwork",
                                                tint = if (attachSampleArtwork) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = "Art",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (attachSampleArtwork) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            // Video & Short-Form Vertical Stage
                            val isVerticalShort = selectedType == PostType.REEL || selectedType == PostType.STAR_CLIP || selectedType == PostType.STORY
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                // Visual frame indicator + CameraX record card
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (recordedVideoDuration != null) FriendEmerald.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                                    border = BorderStroke(
                                        0.75.dp,
                                        if (recordedVideoDuration != null) FriendEmerald.copy(alpha = 0.6f) else ReachCyanGlow.copy(alpha = 0.35f)
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                            // Visual Aspect Ratio Cue Icon Frame
                                            Box(
                                                modifier = Modifier
                                                    .size(
                                                        width = if (isVerticalShort) 30.dp else 44.dp,
                                                        height = if (isVerticalShort) 46.dp else 30.dp
                                                    )
                                                    .clip(RoundedCornerShape(7.dp))
                                                    .background(
                                                        Brush.linearGradient(
                                                            if (recordedVideoDuration != null) listOf(FriendEmerald, ReachCyan)
                                                            else listOf(StarPrimary.copy(alpha = 0.28f), ReachCyan.copy(alpha = 0.28f))
                                                        )
                                                    )
                                                    .border(
                                                        0.75.dp,
                                                        if (recordedVideoDuration != null) FriendEmerald else ReachCyanGlow.copy(alpha = 0.55f),
                                                        RoundedCornerShape(7.dp)
                                                    ),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = if (recordedVideoDuration != null) Icons.Filled.Check else formatMeta.icon,
                                                    contentDescription = null,
                                                    tint = Color.White,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Column {
                                                Text(
                                                    text = if (recordedVideoDuration != null) {
                                                        "Captured (${recordedVideoDuration}s)"
                                                    } else if (isVerticalShort) {
                                                        "Record Vertical ${formatMeta.shortLabel}"
                                                    } else {
                                                        "Record Feed Video"
                                                    },
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 13.5.sp,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = if (recordedVideoDuration != null) "Ready to publish or trim below" else "CameraX studio capture with live effects",
                                                    fontSize = 11.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }

                                        Button(
                                            onClick = {
                                                cameraMode = if (selectedType == PostType.STORY) CameraMode.STORY else CameraMode.REEL
                                                isCameraOpen = true
                                            },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = if (recordedVideoDuration != null) MaterialTheme.colorScheme.surface else ReachCyan
                                            ),
                                            shape = RoundedCornerShape(12.dp),
                                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                            modifier = Modifier
                                                .height(48.dp)
                                                .testTag("open_camera_capture_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Videocam,
                                                contentDescription = null,
                                                tint = if (recordedVideoDuration != null) MaterialTheme.colorScheme.onSurface else Color.Black,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(5.dp))
                                            Text(
                                                text = if (recordedVideoDuration != null) "Retake" else "Record",
                                                color = if (recordedVideoDuration != null) MaterialTheme.colorScheme.onSurface else Color.Black,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.5.sp
                                            )
                                        }
                                    }
                                }

                                // Device Video Import, Preview, Trim, Crop, Thumbnail & Cloud Sync
                                if (videoRepository != null) {
                                    DeviceVideoEditorCard(
                                        videoRepository = videoRepository,
                                        userId = currentUser.id,
                                        importedVideo = importedVideo,
                                        uploadState = videoUploadState,
                                        onVideoImported = { media ->
                                            recordedVideoDuration = ((media.trimEndMs - media.trimStartMs).coerceAtLeast(1000L) / 1000L).toInt()
                                        },
                                        onClearVideo = {
                                            recordedVideoDuration = null
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 4. Unified Caption, Live @Mentions & #Hashtags Composer Card
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Caption & Details",
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${captionText.length}/500",
                            fontSize = 11.sp,
                            color = if (captionText.length > 460) StreakFlameLight else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    OutlinedTextField(
                        value = captionText,
                        onValueChange = { if (it.length <= 500) captionText = it },
                        placeholder = { Text(formatMeta.captionHint, fontSize = 13.sp) },
                        minLines = 3,
                        maxLines = 6,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("caption_input_field")
                    )

                    // Live Inline @Mention Suggestions while typing in Caption
                    if (activeCaptionMentionQuery != null && captionMentionSuggestions.isNotEmpty()) {
                        MentionSuggestionsCard(
                            query = activeCaptionMentionQuery,
                            suggestions = captionMentionSuggestions,
                            onSelectCreator = { creator ->
                                val tag = "@${creator.displayUsername}"
                                captionText = insertMentionIntoText(captionText, creator.displayUsername)
                                if (selectedMentions.none { it.equals(tag, ignoreCase = true) }) {
                                    selectedMentions = selectedMentions + tag
                                }
                            }
                        )
                    }

                    // Live Inline #Hashtag Suggestions while typing # in Caption
                    if (activeCaptionHashtagQuery != null &&
                        (captionHashtagSuggestions.isNotEmpty() || activeCaptionHashtagQuery.isNotBlank())
                    ) {
                        HashtagSuggestionsCard(
                            query = activeCaptionHashtagQuery,
                            suggestions = captionHashtagSuggestions,
                            onSelectHashtag = { tag ->
                                captionText = insertHashtagIntoText(captionText, tag)
                                val normalized = if (tag.startsWith("#")) tag else "#$tag"
                                if (selectedHashtags.none { it.equals(normalized, ignoreCase = true) }) {
                                    selectedHashtags = selectedHashtags + normalized
                                }
                            }
                        )
                    }

                    // Google Search AI Creator Assist Bar (Hashtags, Fact-Check Caption, Reel Hook Script)
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth().testTag("creator_search_assist_bar")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.Public,
                                    contentDescription = null,
                                    tint = ReachCyanGlow,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "AI Search Assist",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = ReachCyanGlow
                                )
                            }
                            if (creatorAssistState.suggestedText.isNotBlank() || creatorAssistState.hashtags.isNotEmpty() || !creatorAssistState.errorMessage.isNullOrBlank()) {
                                TextButton(
                                    onClick = onClearCreatorAssist,
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                    modifier = Modifier.height(32.dp)
                                ) {
                                    Text("Dismiss", fontSize = 11.sp)
                                }
                            }
                        }

                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(
                                listOf(
                                    CreatorAssistMode.HASHTAGS to "Trending #Tags",
                                    CreatorAssistMode.CAPTION_FACT_CHECK to "Fact-Check Caption",
                                    CreatorAssistMode.REEL_SCRIPT to "Reel Script"
                                )
                            ) { (mode, label) ->
                                FilterChip(
                                    selected = creatorAssistState.mode == mode && (creatorAssistState.isLoading || creatorAssistState.suggestedText.isNotBlank()),
                                    onClick = {
                                        onRunCreatorAssist(
                                            mode,
                                            captionText.ifBlank { selectedHashtags.joinToString(" ") },
                                            captionText,
                                            selectedType.name
                                        )
                                    },
                                    enabled = !creatorAssistState.isLoading,
                                    leadingIcon = {
                                        Icon(
                                            imageVector = when (mode) {
                                                CreatorAssistMode.HASHTAGS -> Icons.Filled.Tag
                                                CreatorAssistMode.CAPTION_FACT_CHECK -> Icons.Filled.FactCheck
                                                else -> Icons.Filled.Movie
                                            },
                                            contentDescription = null,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    },
                                    label = { Text(label, fontSize = 11.5.sp) },
                                    modifier = Modifier.testTag("assist_chip_${mode.name.lowercase()}")
                                )
                            }
                        }

                        if (creatorAssistState.isLoading) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(vertical = 4.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 2.dp,
                                    color = ReachCyanGlow
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Searching Google for trends & facts...",
                                    fontSize = 11.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else if (!creatorAssistState.errorMessage.isNullOrBlank()) {
                            Text(
                                text = creatorAssistState.errorMessage,
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else if (creatorAssistState.suggestedText.isNotBlank() || creatorAssistState.hashtags.isNotEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(0.75.dp, ReachCyan.copy(alpha = 0.4f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("creator_assist_result_card")
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (creatorAssistState.suggestedText.isNotBlank()) {
                                        Text(
                                            text = creatorAssistState.suggestedText,
                                            fontSize = 12.5.sp,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            lineHeight = 18.sp
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            FilledTonalButton(
                                                onClick = {
                                                    captionText = creatorAssistState.suggestedText.take(500)
                                                },
                                                shape = RoundedCornerShape(8.dp),
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("apply_assist_caption_button")
                                            ) {
                                                Text("Apply Text", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                            }
                                            if (creatorAssistState.hashtags.isNotEmpty()) {
                                                OutlinedButton(
                                                    onClick = {
                                                        val merged = (selectedHashtags + creatorAssistState.hashtags).distinctBy { it.lowercase() }
                                                        selectedHashtags = merged
                                                    },
                                                    shape = RoundedCornerShape(8.dp),
                                                    modifier = Modifier
                                                        .heightIn(min = 48.dp)
                                                        .testTag("apply_assist_tags_button")
                                                ) {
                                                    Text("+ Add ${creatorAssistState.hashtags.size} Tags", fontSize = 12.sp)
                                                }
                                            }
                                        }
                                    }

                                    if (creatorAssistState.hashtags.isNotEmpty()) {
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            items(creatorAssistState.hashtags) { tag ->
                                                SuggestionChip(
                                                    onClick = {
                                                        val normalized = if (tag.startsWith("#")) tag else "#$tag"
                                                        if (selectedHashtags.none { it.equals(normalized, ignoreCase = true) }) {
                                                            selectedHashtags = selectedHashtags + normalized
                                                        }
                                                    },
                                                    label = { Text(tag, fontSize = 11.sp) }
                                                )
                                            }
                                        }
                                    }

                                    SearchGroundingAttributionSection(
                                        isGrounded = creatorAssistState.isGrounded,
                                        searchQueries = creatorAssistState.searchQueries,
                                        sources = creatorAssistState.sources
                                    )
                                }
                            }
                        }
                    }

                    // One-Tap Composer Quick Toolbar: # Tag, @ Mention, Music, Effects
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilledTonalButton(
                                onClick = {
                                    if (!captionText.endsWith("#")) {
                                        captionText = if (captionText.isBlank()) "#" else "${captionText.trimEnd()} #"
                                    }
                                },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .height(40.dp)
                                    .testTag("quick_insert_hashtag_button")
                            ) {
                                Text("#", fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, color = ReachCyanGlow)
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("Add Tag", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }

                        item {
                            FilledTonalButton(
                                onClick = {
                                    isCreatorSearchExpanded = true
                                    if (!captionText.endsWith("@")) {
                                        captionText = if (captionText.isBlank()) "@" else "${captionText.trimEnd()} @"
                                    }
                                },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .height(40.dp)
                                    .testTag("quick_insert_mention_button")
                            ) {
                                Icon(Icons.Filled.AlternateEmail, contentDescription = null, modifier = Modifier.size(15.dp), tint = StarPrimaryLight)
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("Mention", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }

                        item {
                            FilledTonalButton(
                                onClick = onOpenAudioPicker,
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .height(40.dp)
                                    .testTag("open_audio_library_button")
                            ) {
                                Icon(Icons.Filled.MusicNote, contentDescription = null, modifier = Modifier.size(15.dp), tint = ReachCyanGlow)
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = selectedAudio?.title ?: "Music",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        item {
                            FilledTonalButton(
                                onClick = { isEffectsStudioOpen = true },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .height(40.dp)
                                    .testTag("open_effects_studio_button")
                            ) {
                                Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(15.dp), tint = ReachCyanGlow)
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = capturedEffectName ?: activeEffect?.name ?: "Effects",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    // Attached Audio Summary Pill (only appears when music is added)
                    AnimatedVisibility(visible = selectedAudio != null) {
                        if (selectedAudio != null) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(0.75.dp, StarPrimary.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Filled.Headphones, contentDescription = null, tint = StarPrimaryLight, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = selectedAudio.title,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.5.sp,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${selectedAudio.artist} • ${selectedAudio.durationSeconds}s",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    TextButton(
                                        onClick = onOpenAudioPicker,
                                        contentPadding = PaddingValues(horizontal = 8.dp),
                                        modifier = Modifier.testTag("edit_attached_audio_button")
                                    ) {
                                        Text("Edit", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                    IconButton(
                                        onClick = onRemoveAudio,
                                        modifier = Modifier
                                            .size(32.dp)
                                            .testTag("remove_selected_audio")
                                    ) {
                                        Icon(Icons.Filled.Close, contentDescription = "Remove audio", tint = Color.Red.copy(alpha = 0.85f), modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }

                    // Applied Camera Effect Pill (only appears when an effect is active)
                    val currentEffectLabel = capturedEffectName ?: activeEffect?.name
                    AnimatedVisibility(visible = currentEffectLabel != null) {
                        if (currentEffectLabel != null) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = ReachCyanGlow.copy(alpha = 0.1f),
                                border = BorderStroke(0.75.dp, ReachCyanGlow.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Filled.FilterVintage, contentDescription = null, tint = ReachCyanGlow, modifier = Modifier.size(15.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Effect: $currentEffectLabel",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = ReachCyanGlow
                                        )
                                    }
                                    TextButton(
                                        onClick = {
                                            capturedEffectName = null
                                            effectsRepo.clearActiveEffect()
                                        },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                        modifier = Modifier.height(28.dp)
                                    ) {
                                        Text("Clear", fontSize = 11.sp, color = Color.Red.copy(alpha = 0.85f))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 5. Easy Hashtags & Creator Mentions Card
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Hashtags Header + Custom Tag Input
                    Text(
                        text = "Hashtags",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = customHashtagInput,
                            onValueChange = { customHashtagInput = it },
                            placeholder = { Text("Add custom #hashtag...", fontSize = 12.sp) },
                            prefix = { Text("#", fontWeight = FontWeight.Bold, color = ReachCyanGlow) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { addCustomHashtag(customHashtagInput) }),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("custom_hashtag_input")
                        )
                        FilledTonalButton(
                            onClick = { addCustomHashtag(customHashtagInput) },
                            enabled = customHashtagInput.isNotBlank(),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .height(50.dp)
                                .testTag("add_custom_hashtag_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = "Add hashtag", modifier = Modifier.size(18.dp))
                        }
                    }

                    // Trending + Custom Selected Hashtag Chips
                    val displayedTags = remember(hashtagSuggestions, selectedHashtags) {
                        (selectedHashtags + hashtagSuggestions).distinctBy { it.lowercase() }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(displayedTags, key = { it.lowercase() }) { tag ->
                            val isSelected = selectedHashtags.any { it.equals(tag, ignoreCase = true) }
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    selectedHashtags = if (isSelected) {
                                        selectedHashtags.filterNot { it.equals(tag, ignoreCase = true) }
                                    } else {
                                        selectedHashtags + tag
                                    }
                                },
                                label = { Text(tag, fontSize = 11.5.sp, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium) },
                                trailingIcon = if (isSelected) {
                                    { Icon(Icons.Filled.Close, contentDescription = "Remove $tag", modifier = Modifier.size(13.dp)) }
                                } else null,
                                modifier = Modifier.testTag("chip_tag_$tag")
                            )
                        }
                    }

                    HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))

                    // Creator Mentions Section
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { isCreatorSearchExpanded = !isCreatorSearchExpanded },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.AlternateEmail, contentDescription = null, tint = StarPrimaryLight, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (selectedMentions.isEmpty()) "Tag Creators" else "Tagged Creators (${selectedMentions.size})",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Icon(
                            imageVector = if (isCreatorSearchExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                            contentDescription = "Toggle creator search",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    // Active selected mentions pills (always visible when non-empty)
                    if (selectedMentions.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(selectedMentions, key = { it.lowercase() }) { mention ->
                                InputChip(
                                    selected = true,
                                    onClick = { selectedMentions = selectedMentions.filterNot { it.equals(mention, ignoreCase = true) } },
                                    label = { Text(mention, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold) },
                                    trailingIcon = { Icon(Icons.Filled.Close, contentDescription = "Remove $mention", modifier = Modifier.size(13.dp)) }
                                )
                            }
                        }
                    }

                    // Creator search + suggestion chips
                    AnimatedVisibility(visible = isCreatorSearchExpanded || creatorSearchQuery.isNotEmpty() || selectedMentions.isEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = creatorSearchQuery,
                                onValueChange = { creatorSearchQuery = it },
                                placeholder = { Text("Search creator by name or @username...", fontSize = 12.sp) },
                                leadingIcon = { Icon(Icons.Filled.PersonSearch, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                trailingIcon = {
                                    if (creatorSearchQuery.isNotEmpty()) {
                                        IconButton(onClick = { creatorSearchQuery = "" }) {
                                            Icon(Icons.Filled.Close, contentDescription = "Clear creator search", modifier = Modifier.size(16.dp))
                                        }
                                    }
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("create_post_creator_search_input")
                            )

                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(creatorTagSuggestions.take(12), key = { it.id }) { creator ->
                                    val mention = "@${creator.displayUsername}"
                                    val isSelected = selectedMentions.any { it.equals(mention, ignoreCase = true) }
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = {
                                            if (isSelected) {
                                                selectedMentions = selectedMentions.filterNot { it.equals(mention, ignoreCase = true) }
                                            } else {
                                                selectedMentions = selectedMentions + mention
                                                if (!captionText.contains(mention, ignoreCase = true)) {
                                                    captionText = if (captionText.isBlank()) "$mention " else "${captionText.trimEnd()} $mention "
                                                }
                                            }
                                        },
                                        label = { Text("${creator.name} ($mention)", fontSize = 11.sp) },
                                        modifier = Modifier.testTag("chip_mention_$mention")
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 5b. Audience & Post Privacy Card (Public / Private Friends / Close Friends)
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("create_post_privacy_card")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Audience & Privacy",
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        TextButton(
                            onClick = { showCloseFriendsDialog = true },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.testTag("manage_close_friends_button")
                        ) {
                            Icon(Icons.Filled.GroupAdd, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Close Friends (${currentUser.closeFriendsIds.size})",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PostPrivacy.values().forEach { privacy ->
                            val isSelected = selectedPrivacy == privacy
                            FilterChip(
                                selected = isSelected,
                                onClick = { selectedPrivacy = privacy },
                                label = {
                                    Text(
                                        text = "${privacy.iconEmoji} ${privacy.label}",
                                        fontSize = 10.5.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("privacy_option_${privacy.name}")
                            )
                        }
                    }

                    Text(
                        text = selectedPrivacy.description,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // 5c. 50/50 Creator Collaboration Card
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(
                    0.85.dp,
                    if (selectedCollaboratorUsers.isNotEmpty()) StarPrimaryLight.copy(alpha = 0.65f)
                    else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("create_post_collaboration_card")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "Creator Collaboration",
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                CollabAttributionBadge(compact = true)
                            }
                            Text(
                                text = "Co-author 50/50 with another registered creator across feeds & profiles",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (onOpenCollaborationsHub != null) {
                            TextButton(
                                onClick = onOpenCollaborationsHub,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("create_post_manage_collabs_button")
                            ) {
                                Text("Manage", fontSize = 12.sp)
                            }
                        }
                    }

                    if (selectedCollaboratorUsers.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(selectedCollaboratorUsers, key = { it.id }) { collabUser ->
                                InputChip(
                                    selected = true,
                                    onClick = {
                                        selectedCollaboratorUsers = selectedCollaboratorUsers.filterNot { it.id == collabUser.id }
                                    },
                                    avatar = {
                                        MiniCreatorAvatar(
                                            name = collabUser.name,
                                            avatarUri = collabUser.avatarUri,
                                            size = 24.dp
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = "@${collabUser.displayUsername} • Invite Pending",
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    },
                                    trailingIcon = {
                                        Icon(
                                            imageVector = Icons.Filled.Close,
                                            contentDescription = "Remove collaborator ${collabUser.name}",
                                            modifier = Modifier.size(14.dp)
                                        )
                                    },
                                    modifier = Modifier.testTag("selected_collab_chip_${collabUser.id}")
                                )
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = { showCollaboratorPicker = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("add_collaboration_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Handshake,
                            contentDescription = "Add Collaboration",
                            tint = StarPrimaryLight,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (selectedCollaboratorUsers.isEmpty()) {
                                "Add Collaboration / Invite Collaborator"
                            } else {
                                "Add More Collaborators (${selectedCollaboratorUsers.size} invited)"
                            },
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp
                        )
                    }
                }
            }

            // 5d. Instant People Tagging Card (Visual Photo Pins + Tag People Sheet)
            val availablePhotoUris = remember(selectedCarouselUris, selectedPhotoUri) {
                if (selectedCarouselUris.isNotEmpty()) selectedCarouselUris else listOfNotNull(selectedPhotoUri)
            }
            val hasPhotoAttachment = selectedType == PostType.PHOTO && availablePhotoUris.isNotEmpty()
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(
                    0.85.dp,
                    if (selectedMediaTags.isNotEmpty()) ReachCyanGlow.copy(alpha = 0.65f)
                    else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("create_post_tag_people_card")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Tag People",
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (hasPhotoAttachment) {
                                    "Pin friends on photos or tag from the list — instant notification & Profile Tagged tab"
                                } else {
                                    "Tag registered creators — they get notified and can reshare immediately"
                                },
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (hasPhotoAttachment) {
                            TextButton(
                                onClick = { showPinTagEditor = true },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("create_post_open_pin_editor_button")
                            ) {
                                Icon(Icons.Filled.PinDrop, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Pin Photo", fontSize = 12.sp)
                            }
                        }
                    }

                    if (selectedMediaTags.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(selectedMediaTags, key = { it.userId }) { tag ->
                                val pinSuffix = if (tag.xFraction != null && tag.yFraction != null) {
                                    " • Pin P${tag.mediaIndex + 1}"
                                } else ""
                                InputChip(
                                    selected = true,
                                    onClick = {
                                        selectedMediaTags = selectedMediaTags.filterNot { it.userId == tag.userId }
                                    },
                                    avatar = {
                                        MiniCreatorAvatar(
                                            name = tag.name.ifBlank { tag.username },
                                            avatarUri = tag.avatarUri,
                                            size = 24.dp
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = "@${tag.username.removePrefix("@")}$pinSuffix",
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    },
                                    trailingIcon = {
                                        Icon(
                                            imageVector = Icons.Filled.Close,
                                            contentDescription = "Remove tag ${tag.username}",
                                            modifier = Modifier.size(14.dp)
                                        )
                                    },
                                    modifier = Modifier.testTag("create_post_tag_chip_${tag.userId}")
                                )
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = { showTagPeopleSheet = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("tag_people_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.LocalOffer,
                            contentDescription = "Tag People",
                            tint = ReachCyanGlow,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (selectedMediaTags.isEmpty()) {
                                "Tag People"
                            } else {
                                "Tagged People (${selectedMediaTags.size}) • Edit"
                            },
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }

        // 6. Pinned Bottom Action Dock (Minimal-Step One-Tap Publish & Draft)
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Concise Readiness & Reach Visual Cue
                    val finalTagCount = collectFinalHashtags().size
                    val finalMentionCount = collectFinalMentions().size
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(if (hasMediaReady || captionText.isNotBlank()) FriendEmerald else ReachCyanGlow)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = buildString {
                                    append(if (hasMediaReady) "Media attached" else formatMeta.shortLabel)
                                    if (finalTagCount > 0) append(" • $finalTagCount tags")
                                    if (selectedMediaTags.isNotEmpty()) append(" • ${selectedMediaTags.size} people")
                                    if (finalMentionCount > 0) append(" • $finalMentionCount mentions")
                                },
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = "Est. reach 1.2K–2.2K",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = ReachCyanGlow
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (onSaveDraft != null || onSaveDraftWithMedia != null || onSaveDraftFull != null || onSaveDraftWithTags != null) {
                            OutlinedButton(
                                onClick = {
                                    val finalCaption = if (captionText.isBlank()) "Untitled Draft" else captionText
                                    val mediaRes = if (attachSampleArtwork) R.drawable.post_artwork else null
                                    val duration = recordedVideoDuration ?: when (selectedType) {
                                        PostType.REEL -> 45
                                        PostType.STAR_CLIP -> 38
                                        PostType.VIDEO -> 65
                                        else -> 0
                                    }
                                    val finalTags = collectFinalHashtags()
                                    val finalMentions = collectFinalMentions()
                                    val collabIds = selectedCollaboratorUsers.map { it.id }
                                    val finalMediaUris = if (selectedCarouselUris.isNotEmpty()) selectedCarouselUris else listOfNotNull(selectedPhotoUri)
                                    val finalPeopleTags = selectedMediaTags
                                    if (onSaveDraftWithTags != null) {
                                        onSaveDraftWithTags(selectedType, finalCaption, finalTags, finalMentions, mediaRes, duration, selectedPhotoUri, finalMediaUris, selectedPrivacy, collabIds, finalPeopleTags)
                                    } else if (onSaveDraftFull != null) {
                                        onSaveDraftFull(selectedType, finalCaption, finalTags, finalMentions, mediaRes, duration, selectedPhotoUri, finalMediaUris, selectedPrivacy, collabIds)
                                    } else if (onSaveDraftWithPrivacy != null) {
                                        onSaveDraftWithPrivacy(selectedType, finalCaption, finalTags, finalMentions, mediaRes, duration, selectedPhotoUri, selectedPrivacy)
                                    } else if (onSaveDraftWithMedia != null) {
                                        onSaveDraftWithMedia(selectedType, finalCaption, finalTags, finalMentions, mediaRes, duration, selectedPhotoUri)
                                    } else {
                                        onSaveDraft?.invoke(selectedType, finalCaption, finalTags, finalMentions, mediaRes, duration)
                                    }
                                    selectedCollaboratorUsers = emptyList()
                                    selectedMediaTags = emptyList()
                                    selectedCarouselUris = emptyList()
                                },
                                shape = RoundedCornerShape(14.dp),
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("save_draft_button")
                            ) {
                                Icon(Icons.Filled.BookmarkBorder, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Draft", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }

                        Button(
                            onClick = {
                                val finalCaption = if (captionText.isBlank()) {
                                    when (selectedType) {
                                        PostType.PHOTO -> "Sharing a new moment on AKASH SOCIAL"
                                        PostType.VIDEO -> "New studio workflow video. Check out the creative process!"
                                        PostType.STAR_CLIP -> "Daily StarClip: Keeping the creative streak alive!"
                                        PostType.REEL -> "New vertical Reel on AKASH SOCIAL #Reels"
                                        PostType.STORY -> "Daily Story update #DailyStory"
                                    }
                                } else captionText

                                val mediaRes = if (attachSampleArtwork) R.drawable.post_artwork else null
                                val duration = recordedVideoDuration ?: when (selectedType) {
                                    PostType.REEL -> 45
                                    PostType.STAR_CLIP -> 38
                                    PostType.VIDEO -> 65
                                    else -> 0
                                }
                                val finalTags = collectFinalHashtags()
                                val finalMentions = collectFinalMentions()
                                val collabIds = selectedCollaboratorUsers.map { it.id }
                                val finalMediaUris = if (selectedCarouselUris.isNotEmpty()) selectedCarouselUris else listOfNotNull(selectedPhotoUri)
                                val finalPeopleTags = selectedMediaTags
                                if (onPublishWithTags != null) {
                                    onPublishWithTags(selectedType, finalCaption, finalTags, finalMentions, mediaRes, duration, selectedPhotoUri, finalMediaUris, selectedPrivacy, collabIds, finalPeopleTags)
                                } else if (onPublishFull != null) {
                                    onPublishFull(selectedType, finalCaption, finalTags, finalMentions, mediaRes, duration, selectedPhotoUri, finalMediaUris, selectedPrivacy, collabIds)
                                } else if (onPublishWithPrivacy != null) {
                                    onPublishWithPrivacy(selectedType, finalCaption, finalTags, finalMentions, mediaRes, duration, selectedPhotoUri, selectedPrivacy)
                                } else if (onPublishWithMedia != null) {
                                    onPublishWithMedia(selectedType, finalCaption, finalTags, finalMentions, mediaRes, duration, selectedPhotoUri)
                                } else {
                                    onPublish(selectedType, finalCaption, finalTags, finalMentions, mediaRes, duration)
                                }
                                selectedCollaboratorUsers = emptyList()
                                selectedMediaTags = emptyList()
                                selectedCarouselUris = emptyList()
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = StarPrimary),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("publish_post_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, tint = Color.White, modifier = Modifier.size(17.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = formatMeta.publishCta,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCollaboratorPicker) {
        CollaboratorPickerSheet(
            title = "Add Collaboration",
            isRegisteredUser = isRegisteredUser,
            candidatesProvider = collaboratorCandidatesProvider,
            selectedOrPendingIds = selectedCollaboratorUsers.map { it.id }.toSet(),
            onInviteOrSelect = { creator ->
                val exists = selectedCollaboratorUsers.any { it.id == creator.id }
                selectedCollaboratorUsers = if (exists) {
                    selectedCollaboratorUsers.filterNot { it.id == creator.id }
                } else {
                    selectedCollaboratorUsers + creator
                }
            },
            onDismiss = { showCollaboratorPicker = false }
        )
    }

    if (showTagPeopleSheet) {
        val photoUris = if (selectedCarouselUris.isNotEmpty()) selectedCarouselUris else listOfNotNull(selectedPhotoUri)
        TagPeopleSheet(
            title = "Tag People",
            isRegisteredUser = isRegisteredUser,
            candidatesProvider = tagCandidatesProvider,
            currentTags = selectedMediaTags,
            hasPhotoMedia = selectedType == PostType.PHOTO && photoUris.isNotEmpty(),
            onToggleTag = { creator, idx, fx, fy ->
                val exists = selectedMediaTags.any { it.userId == creator.id }
                selectedMediaTags = if (exists) {
                    selectedMediaTags.filterNot { it.userId == creator.id }
                } else {
                    selectedMediaTags + buildMediaTagForUser(creator, idx, fx, fy)
                }
            },
            onRemoveTagUser = { uid ->
                selectedMediaTags = selectedMediaTags.filterNot { it.userId == uid }
            },
            onOpenPinEditor = {
                showTagPeopleSheet = false
                showPinTagEditor = true
            },
            onDismiss = { showTagPeopleSheet = false }
        )
    }

    if (showPinTagEditor) {
        val photoUris = if (selectedCarouselUris.isNotEmpty()) selectedCarouselUris else listOfNotNull(selectedPhotoUri)
        PhotoPinTagEditorDialog(
            mediaUris = photoUris,
            initialTags = selectedMediaTags,
            isRegisteredUser = isRegisteredUser,
            candidatesProvider = tagCandidatesProvider,
            buildTagForUser = buildMediaTagForUser,
            onSaveTags = { updatedTags ->
                selectedMediaTags = updatedTags
                showPinTagEditor = false
            },
            onDismiss = { showPinTagEditor = false }
        )
    }

    if (isEffectsStudioOpen) {
        CameraEffectsStudioSheet(
            repository = effectsRepo,
            onDismiss = { isEffectsStudioOpen = false }
        )
    }

    if (showCloseFriendsDialog) {
        val candidateCreators = creators.filter { it.id != currentUser.id }
        AlertDialog(
            onDismissRequest = { showCloseFriendsDialog = false },
            title = { Text("Manage Close Friends", fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Only selected Close Friends can see posts marked 'Close Friends'.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (candidateCreators.isEmpty()) {
                        Text(
                            text = "No other creators available yet.",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        candidateCreators.forEach { creator ->
                            val inList = isCloseFriend(creator.id)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onToggleCloseFriend(creator.id) }
                                    .padding(vertical = 6.dp, horizontal = 4.dp)
                                    .testTag("toggle_close_friend_${creator.id}"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = inList,
                                    onCheckedChange = { onToggleCloseFriend(creator.id) }
                                )
                                UserAvatar(user = creator, size = 32.dp)
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(creator.name, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                    Text("@${creator.displayUsername}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = { showCloseFriendsDialog = false }) {
                    Text("Done")
                }
            }
        )
    }
}
