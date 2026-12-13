package com.example.ui.screens

import androidx.compose.animation.*
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.model.*
import com.example.ui.components.CollaboratorHeaderRow
import com.example.ui.components.ReshareAttributionCard
import com.example.ui.components.TaggedPeopleIndicatorPill
import com.example.ui.components.UserAvatar
import com.example.ui.theme.*
import kotlin.math.roundToInt

/**
 * AKASH SOCIAL — Immersive Story Viewer Modal
 * Displays creator stories with automatic segment timers, hold-to-pause,
 * interactive music player stickers, multi-style text overlays,
 * author viewers breakdown, and safety reporting.
 */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StoryViewerModal(
    currentUser: User,
    stories: List<Post>,
    initialStoryId: String? = null,
    isPlayingMusic: Boolean,
    onTogglePlayMusic: (AudioTrack) -> Unit,
    onDeleteStory: (storyId: String) -> Unit,
    onReportStory: (storyId: String, authorId: String) -> Unit,
    onCreatorClick: (creatorId: String) -> Unit,
    onCollaboratorClick: (creatorId: String) -> Unit = onCreatorClick,
    onOpenTaggedPeople: ((Post) -> Unit)? = null,
    onReshareStory: ((Post) -> Unit)? = null,
    onRemoveMyTag: ((String) -> Unit)? = null,
    onOpenOriginalPost: ((String) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    if (stories.isEmpty()) {
        onDismiss()
        return
    }

    var currentIndex by remember {
        val found = stories.indexOfFirst { it.id == initialStoryId }
        mutableIntStateOf(if (found >= 0) found else 0)
    }

    val currentStory = stories.getOrNull(currentIndex) ?: run {
        onDismiss()
        return
    }

    var isPaused by remember { mutableStateOf(false) }
    var isViewersSheetOpen by remember { mutableStateOf(false) }
    var isOptionsMenuOpen by remember { mutableStateOf(false) }
    var isDeleteConfirmOpen by remember { mutableStateOf(false) }

    val progress = remember { Animatable(0f) }
    val isAuthor = currentStory.authorId == currentUser.id

    // Story progress animation lifecycle
    LaunchedEffect(currentIndex, isPaused) {
        if (!isPaused) {
            val durationMs = if (currentStory.videoDurationSeconds > 0) currentStory.videoDurationSeconds * 1000 else 6000
            val remainingTarget = 1f
            val remainingDuration = ((1f - progress.value) * durationMs).roundToInt().coerceAtLeast(100)
            val result = progress.animateTo(
                targetValue = remainingTarget,
                animationSpec = tween(durationMillis = remainingDuration, easing = LinearEasing)
            )
            if (result.endReason == androidx.compose.animation.core.AnimationEndReason.Finished) {
                if (currentIndex < stories.size - 1) {
                    progress.snapTo(0f)
                    currentIndex += 1
                } else {
                    onDismiss()
                }
            }
        }
    }

    // Auto-play music if attached and not yet playing
    LaunchedEffect(currentStory.id) {
        currentStory.audioTrack?.let { track ->
            if (!isPlayingMusic) {
                onTogglePlayMusic(track)
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .testTag("story_viewer_modal")
        ) {
            // Media Background
            if (!currentStory.mediaUri.isNullOrBlank()) {
                AsyncImage(
                    model = currentStory.mediaUri,
                    contentDescription = "Story Media",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color(0xFF1E1B4B),
                                    Color(0xFF0F172A),
                                    Color(0xFF020617)
                                )
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.size(38.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = currentStory.caption,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            // Vignette shading for readability
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Black.copy(alpha = 0.65f),
                                Color.Transparent,
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.8f)
                            )
                        )
                    )
            )

            // Render Text Overlays
            currentStory.storyTextOverlays.forEach { overlay ->
                val parsedColor = remember(overlay.colorHex) {
                    try { Color(android.graphics.Color.parseColor(overlay.colorHex)) } catch (_: Exception) { Color.White }
                }
                val fontFam = when (overlay.styleName) {
                    "Bold" -> FontFamily.SansSerif
                    "Typewriter" -> FontFamily.Monospace
                    "Cosmic" -> FontFamily.Cursive
                    else -> FontFamily.Default
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            start = (overlay.xRatio * 300).dp.coerceIn(10.dp, 200.dp),
                            top = (overlay.yRatio * 500).dp.coerceIn(90.dp, 450.dp)
                        )
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                when (overlay.backgroundStyle) {
                                    "SOLID" -> Color.Black.copy(alpha = 0.85f)
                                    "TRANSLUCENT" -> Color.Black.copy(alpha = 0.45f)
                                    else -> Color.Transparent
                                }
                            )
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = overlay.text,
                            color = parsedColor,
                            fontSize = overlay.fontSizeSp.sp,
                            fontWeight = if (overlay.styleName == "Bold") FontWeight.Black else FontWeight.Bold,
                            fontFamily = fontFam,
                            textAlign = when (overlay.alignment) {
                                "LEFT" -> TextAlign.Start
                                "RIGHT" -> TextAlign.End
                                else -> TextAlign.Center
                            }
                        )
                    }
                }
            }

            // Reshare attribution & Tagged People pills on Story overlay
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .navigationBarsPadding()
                    .padding(
                        start = 16.dp,
                        end = 16.dp,
                        bottom = if (currentStory.audioTrack != null) 136.dp else 78.dp
                    ),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                currentStory.reshareAttribution?.let { attr ->
                    ReshareAttributionCard(
                        attribution = attr,
                        onOpenOriginalPost = { origId ->
                            onDismiss()
                            onOpenOriginalPost?.invoke(origId)
                        },
                        onCreatorClick = { cid ->
                            onDismiss()
                            onCreatorClick(cid)
                        },
                        darkSurface = true
                    )
                }
                if (currentStory.mediaTags.isNotEmpty() && onOpenTaggedPeople != null) {
                    TaggedPeopleIndicatorPill(
                        tagCount = currentStory.mediaTags.size,
                        pinsVisible = false,
                        onClick = {
                            isPaused = true
                            onOpenTaggedPeople(currentStory)
                        },
                        testTagValue = "story_tagged_pill_${currentStory.id}"
                    )
                }
            }

            // Floating Music Sticker
            if (currentStory.audioTrack != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .navigationBarsPadding()
                        .padding(start = 16.dp, bottom = 78.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.Black.copy(alpha = 0.56f))
                        .border(0.75.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(14.dp))
                        .clickable { onTogglePlayMusic(currentStory.audioTrack) }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                        .testTag("story_viewer_music_sticker")
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (isPlayingMusic) Icons.Filled.GraphicEq else Icons.Filled.MusicNote,
                            contentDescription = null,
                            tint = VipGold,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Column {
                            Text(
                                text = currentStory.audioTrack.title,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                maxLines = 1
                            )
                            Text(
                                text = "${currentStory.audioTrack.artist} • Licensed Audio",
                                fontSize = 9.5.sp,
                                color = Color.White.copy(alpha = 0.72f)
                            )
                        }
                    }
                }
            }

            // Top Progress Bar segments
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    stories.forEachIndexed { i, _ ->
                        val segmentProgress = when {
                            i < currentIndex -> 1f
                            i == currentIndex -> progress.value
                            else -> 0f
                        }
                        LinearProgressIndicator(
                            progress = { segmentProgress },
                            modifier = Modifier
                                .weight(1f)
                                .height(2.5.dp)
                                .clip(RoundedCornerShape(2.dp)),
                            color = Color.White,
                            trackColor = Color.White.copy(alpha = 0.3f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Creator Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    if (currentStory.isSharedCollaboration) {
                        CollaboratorHeaderRow(
                            post = currentStory,
                            onCreatorClick = { creatorId ->
                                onDismiss()
                                onCollaboratorClick(creatorId)
                            },
                            darkSurface = true,
                            showBadge = true,
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    onDismiss()
                                    onCreatorClick(currentStory.authorId)
                                }
                        ) {
                            val authorUser = remember(currentStory) {
                                User(
                                    id = currentStory.authorId,
                                    name = currentStory.authorName,
                                    username = currentStory.authorUsername,
                                    bio = "",
                                    avatarDrawableRes = currentStory.authorAvatarRes,
                                    avatarUri = currentStory.authorAvatarUri,
                                    vipStarActive = currentStory.authorHasVipStar
                                )
                            }
                            UserAvatar(user = authorUser, size = 36.dp)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = currentStory.authorName,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White
                                    )
                                    if (currentStory.authorHasVipStar) {
                                        Spacer(modifier = Modifier.width(4.dp))
                                        com.example.ui.components.VerifiedBadge(size = 13.dp)
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = currentStory.timestampText,
                                        fontSize = 10.sp,
                                        color = Color.White.copy(alpha = 0.75f)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "• ${currentStory.storyAudience.label}",
                                        fontSize = 10.sp,
                                        color = Color.White.copy(alpha = 0.85f)
                                    )
                                }
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        // Options menu (3-dots)
                        IconButton(
                            onClick = {
                                isPaused = true
                                isOptionsMenuOpen = true
                            },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.MoreVert,
                                contentDescription = "Options",
                                tint = Color.White
                            )
                        }

                        // Close Button
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Close",
                                tint = Color.White
                            )
                        }
                    }
                }
            }

            // Tap gesture detector for Navigation & Hold-to-pause
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 80.dp, bottom = 80.dp)
                    .pointerInput(currentIndex) {
                        detectTapGestures(
                            onPress = {
                                isPaused = true
                                tryAwaitRelease()
                                isPaused = false
                            },
                            onTap = { offset ->
                                val width = size.width
                                if (offset.x < width * 0.35f) {
                                    // Previous Story
                                    if (currentIndex > 0) {
                                        currentIndex -= 1
                                    }
                                } else {
                                    // Next Story
                                    if (currentIndex < stories.size - 1) {
                                        currentIndex += 1
                                    } else {
                                        onDismiss()
                                    }
                                }
                            }
                        )
                    }
            )

            // Bottom Bar: Viewers (if Author) or Quick Reply (if Visitor)
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (isAuthor) {
                    // Author View Counter & Viewers List Trigger
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Color.Black.copy(alpha = 0.65f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                        modifier = Modifier
                            .clickable {
                                isPaused = true
                                isViewersSheetOpen = true
                            }
                            .testTag("story_viewers_trigger")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Visibility,
                                contentDescription = "Views",
                                tint = ReachCyanGlow,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "${currentStory.viewsCount} ${if (currentStory.viewsCount == 1L) "viewer" else "viewers"}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }

                    // Author Quick Delete Story Button
                    IconButton(
                        onClick = {
                            isPaused = true
                            isDeleteConfirmOpen = true
                        },
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Color.Red.copy(alpha = 0.25f))
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = "Delete Story",
                            tint = Color.Red,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                } else {
                    // Visitor Quick Reply Field
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(Color.Black.copy(alpha = 0.5f))
                            .border(1.dp, Color.White.copy(alpha = 0.3f), RoundedCornerShape(22.dp))
                            .padding(horizontal = 14.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text(
                            text = "Send a thoughtful reply to ${currentStory.authorName.split(" ").firstOrNull()}...",
                            fontSize = 11.sp,
                            color = Color.White.copy(alpha = 0.7f)
                        )
                    }
                }
            }
        }

        // Viewers Breakdown Bottom Sheet
        if (isViewersSheetOpen) {
            ModalBottomSheet(
                onDismissRequest = {
                    isViewersSheetOpen = false
                    isPaused = false
                },
                containerColor = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 10.dp)
                        .navigationBarsPadding(),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Visibility,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Story Viewers (${currentStory.viewsCount})",
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        IconButton(onClick = {
                            isViewersSheetOpen = false
                            isPaused = false
                        }) {
                            Icon(imageVector = Icons.Filled.Close, contentDescription = "Close")
                        }
                    }

                    if (currentStory.storyViewers.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = Icons.Filled.VisibilityOff,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(30.dp)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "No viewers yet. Your story was shared with ${currentStory.storyAudience.label}.",
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 300.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(currentStory.storyViewers) { viewer ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        val dummyViewer = remember(viewer) {
                                            User(
                                                id = viewer.viewerId,
                                                name = viewer.viewerName,
                                                username = viewer.viewerUsername,
                                                bio = "",
                                                avatarDrawableRes = viewer.viewerAvatarRes,
                                                avatarUri = viewer.viewerAvatarUri
                                            )
                                        }
                                        UserAvatar(user = dummyViewer, size = 40.dp)
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column {
                                            Text(
                                                text = viewer.viewerName,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "@${viewer.viewerUsername}",
                                                fontSize = 11.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Text(
                                        text = "Watched",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Delete Confirmation Dialog
        if (isDeleteConfirmOpen) {
            AlertDialog(
                onDismissRequest = {
                    isDeleteConfirmOpen = false
                    isPaused = false
                },
                title = { Text("Delete this Story?") },
                text = { Text("Are you sure you want to permanently delete this story moment from AKASH SOCIAL?") },
                confirmButton = {
                    TextButton(
                        onClick = {
                            isDeleteConfirmOpen = false
                            onDeleteStory(currentStory.id)
                        }
                    ) {
                        Text("Delete", color = Color.Red, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = {
                        isDeleteConfirmOpen = false
                        isPaused = false
                    }) {
                        Text("Cancel")
                    }
                }
            )
        }

        // Options Bottom Sheet (Report Story / Info)
        if (isOptionsMenuOpen) {
            ModalBottomSheet(
                onDismissRequest = {
                    isOptionsMenuOpen = false
                    isPaused = false
                },
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp)
                        .navigationBarsPadding(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (onReshareStory != null && currentStory.storyAudience != StoryAudience.PRIVATE) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    isOptionsMenuOpen = false
                                    onDismiss()
                                    onReshareStory(currentStory)
                                }
                                .padding(12.dp)
                                .testTag("story_options_reshare_button"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(imageVector = Icons.Filled.Repeat, contentDescription = "Reshare Story", tint = ReachCyanGlow)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text("Reshare Story", fontWeight = FontWeight.Bold)
                        }
                    }

                    if (currentStory.isUserTagged(currentUser.id) && onRemoveMyTag != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    isOptionsMenuOpen = false
                                    isPaused = false
                                    onRemoveMyTag(currentStory.id)
                                }
                                .padding(12.dp)
                                .testTag("story_options_remove_tag_button"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(imageVector = Icons.Filled.PersonRemove, contentDescription = "Remove My Tag", tint = MaterialTheme.colorScheme.error)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text("Remove My Tag", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                        }
                    }

                    if (!isAuthor) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    isOptionsMenuOpen = false
                                    onDismiss()
                                    onReportStory(currentStory.id, currentStory.authorId)
                                }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(imageVector = Icons.Filled.Flag, contentDescription = "Report", tint = Color.Red)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text("Report Story", color = Color.Red, fontWeight = FontWeight.Bold)
                        }
                    }

                    if (isAuthor) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    isOptionsMenuOpen = false
                                    isDeleteConfirmOpen = true
                                }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(imageVector = Icons.Filled.Delete, contentDescription = "Delete", tint = Color.Red)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text("Delete Story", color = Color.Red, fontWeight = FontWeight.Bold)
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            isOptionsMenuOpen = false
                            isPaused = false
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Close")
                    }
                }
            }
        }
    }
}
