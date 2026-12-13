package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.example.R
import com.example.model.*
import com.example.ui.components.CollaboratorPickerSheet
import com.example.ui.components.TagPeopleSheet
import com.example.ui.theme.*
import kotlin.math.roundToInt

/**
 * AKASH SOCIAL — Advanced Story Studio Screen
 * Complete 9:16 vertical story creator with photo/video media selection,
 * full licensed music integration (volume controls, balance, mute),
 * multi-style text overlays, undo/redo history, audience picker, and draft saving.
 */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StoryStudioScreen(
    currentUser: User,
    initialMediaUri: String? = null,
    initialDurationSeconds: Int = 15,
    onOpenMusicPicker: () -> Unit,
    selectedMusic: AudioTrack?,
    onRemoveMusic: () -> Unit,
    isPlayingMusic: Boolean,
    onTogglePlayMusic: () -> Unit,
    onPublishStory: (
        caption: String,
        mediaUri: String?,
        mediaRes: Int?,
        durationSeconds: Int,
        audioTrack: AudioTrack?,
        audience: StoryAudience,
        textOverlays: List<StoryTextOverlay>,
        musicVolume: Float,
        originalAudioVolume: Float,
        isOriginalMuted: Boolean
    ) -> Unit,
    onSaveDraft: (
        caption: String,
        mediaUri: String?,
        durationSeconds: Int,
        audioTrack: AudioTrack?
    ) -> Unit,
    onClose: () -> Unit,
    isRegisteredUser: Boolean = !currentUser.isGuest,
    collaboratorCandidatesProvider: (String) -> List<User> = { emptyList() },
    onPublishStoryWithCollabs: ((
        caption: String,
        mediaUri: String?,
        mediaRes: Int?,
        durationSeconds: Int,
        audioTrack: AudioTrack?,
        audience: StoryAudience,
        textOverlays: List<StoryTextOverlay>,
        musicVolume: Float,
        originalAudioVolume: Float,
        isOriginalMuted: Boolean,
        invitedCollaboratorIds: List<String>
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
    onPublishStoryFull: ((
        caption: String,
        mediaUri: String?,
        mediaRes: Int?,
        durationSeconds: Int,
        audioTrack: AudioTrack?,
        audience: StoryAudience,
        textOverlays: List<StoryTextOverlay>,
        musicVolume: Float,
        originalAudioVolume: Float,
        isOriginalMuted: Boolean,
        invitedCollaboratorIds: List<String>,
        mediaTags: List<MediaTag>
    ) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    // Media states
    var mediaUri by remember { mutableStateOf(initialMediaUri) }
    var mediaDuration by remember { mutableIntStateOf(initialDurationSeconds) }
    var captionText by remember { mutableStateOf("Moments on AKASH SOCIAL ✨ #DailyStory") }

    // Audio / Volume states
    var musicVolume by remember { mutableFloatStateOf(0.85f) }
    var originalAudioVolume by remember { mutableFloatStateOf(1.0f) }
    var isOriginalMuted by remember { mutableStateOf(false) }
    var isAudioDrawerOpen by remember { mutableStateOf(false) }

    // Audience state
    var selectedAudience by remember { mutableStateOf(StoryAudience.FANS_FRIENDS) }

    // Collaboration state
    var selectedStoryCollaborators by remember { mutableStateOf<List<User>>(emptyList()) }
    var isCollabPickerOpen by remember { mutableStateOf(false) }

    // People Tagging state
    var selectedStoryTags by remember { mutableStateOf<List<MediaTag>>(emptyList()) }
    var isTagPickerOpen by remember { mutableStateOf(false) }

    // Text Overlays with Undo / Redo history
    var textOverlays by remember { mutableStateOf<List<StoryTextOverlay>>(emptyList()) }
    val historyStack = remember { mutableStateListOf<List<StoryTextOverlay>>() }
    val redoStack = remember { mutableStateListOf<List<StoryTextOverlay>>() }

    // Text Editing modal state
    var isTextEditorOpen by remember { mutableStateOf(false) }
    var editingOverlayIndex by remember { mutableIntStateOf(-1) }

    // Photo picker launcher (zero-permission)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            mediaUri = uri.toString()
            mediaDuration = 15
        }
    }

    fun pushHistoryState(newList: List<StoryTextOverlay>) {
        historyStack.add(textOverlays)
        redoStack.clear()
        textOverlays = newList
    }

    fun undo() {
        if (historyStack.isNotEmpty()) {
            val previous = historyStack.removeAt(historyStack.lastIndex)
            redoStack.add(textOverlays)
            textOverlays = previous
        }
    }

    fun redo() {
        if (redoStack.isNotEmpty()) {
            val next = redoStack.removeAt(redoStack.lastIndex)
            historyStack.add(textOverlays)
            textOverlays = next
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .testTag("story_studio_screen")
    ) {
        // 9:16 Canvas Area
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = 90.dp),
            contentAlignment = Alignment.Center
        ) {
            // Background Media Canvas
            if (mediaUri != null) {
                AsyncImage(
                    model = mediaUri,
                    contentDescription = "Story Media Preview",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                // Default Studio Gradient Background
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color(0xFF2E1065),
                                    Color(0xFF1E1B4B),
                                    Color(0xFF0F172A)
                                )
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .clip(CircleShape)
                                .background(StarPrimary.copy(alpha = 0.22f))
                                .border(0.75.dp, Color.White.copy(alpha = 0.24f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "AKASH STORY STUDIO",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Black,
                            color = Color.White,
                            letterSpacing = 1.6.sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Add text, music & moments",
                            fontSize = 12.sp,
                            color = ReachCyanGlow
                        )
                    }
                }
            }

            // Subtle Vignette / Gradient overlays for contrast
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Black.copy(alpha = 0.5f),
                                Color.Transparent,
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.7f)
                            )
                        )
                    )
            )

            // Render Text Overlays
            textOverlays.forEachIndexed { index, overlay ->
                DraggableStoryText(
                    overlay = overlay,
                    onPositionChanged = { newXRatio, newYRatio ->
                        val updated = textOverlays.toMutableList()
                        updated[index] = overlay.copy(xRatio = newXRatio, yRatio = newYRatio)
                        textOverlays = updated
                    },
                    onClick = {
                        editingOverlayIndex = index
                        isTextEditorOpen = true
                    }
                )
            }

            // Render Floating Music Sticker if selected
            if (selectedMusic != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 16.dp, bottom = 24.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.Black.copy(alpha = 0.72f))
                        .border(0.75.dp, VipGold.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                        .clickable { isAudioDrawerOpen = true }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                        .testTag("story_music_sticker")
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.MusicNote,
                            contentDescription = null,
                            tint = VipGold,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Column {
                            Text(
                                text = selectedMusic.title,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1
                            )
                            Text(
                                text = "${selectedMusic.artist} • 100% Cleared",
                                fontSize = 9.sp,
                                color = VipGold
                            )
                        }
                    }
                }
            }
        }

        // Top Toolbar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Close Button
            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.45f))
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Close",
                    tint = Color.White
                )
            }

            // Central Story Label & Gallery Picker
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color.Black.copy(alpha = 0.45f),
                    modifier = Modifier.clickable {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                        )
                    }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PhotoLibrary,
                            contentDescription = "Media Library",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (mediaUri == null) "Choose Media" else "Change Media",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
            }

            // Right Action Tools: Undo, Redo, Text ("Aa"), Music, Audio Settings
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Undo Button
                IconButton(
                    onClick = { undo() },
                    enabled = historyStack.isNotEmpty(),
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.45f))
                ) {
                    Icon(
                        imageVector = Icons.Filled.Undo,
                        contentDescription = "Undo",
                        tint = if (historyStack.isNotEmpty()) Color.White else Color.Gray,
                        modifier = Modifier.size(18.dp)
                    )
                }

                // Redo Button
                IconButton(
                    onClick = { redo() },
                    enabled = redoStack.isNotEmpty(),
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.45f))
                ) {
                    Icon(
                        imageVector = Icons.Filled.Redo,
                        contentDescription = "Redo",
                        tint = if (redoStack.isNotEmpty()) Color.White else Color.Gray,
                        modifier = Modifier.size(18.dp)
                    )
                }

                // Add Text Button
                IconButton(
                    onClick = {
                        editingOverlayIndex = -1
                        isTextEditorOpen = true
                    },
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(StarPrimary.copy(alpha = 0.85f))
                        .testTag("story_add_text_button")
                ) {
                    Text(
                        text = "Aa",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Black,
                        color = Color.White
                    )
                }

                // Music Picker Button
                IconButton(
                    onClick = onOpenMusicPicker,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(if (selectedMusic != null) VipGold else Color.Black.copy(alpha = 0.45f))
                        .testTag("story_add_music_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.MusicNote,
                        contentDescription = "Music",
                        tint = if (selectedMusic != null) Color.Black else Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }

                // Collaboration Invite Button
                IconButton(
                    onClick = { isCollabPickerOpen = true },
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(if (selectedStoryCollaborators.isNotEmpty()) StarPrimary else Color.Black.copy(alpha = 0.45f))
                        .testTag("story_add_collaboration_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Handshake,
                        contentDescription = "Invite Story Collaborator",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }

                // Tag People Button
                IconButton(
                    onClick = { isTagPickerOpen = true },
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(if (selectedStoryTags.isNotEmpty()) ReachCyan else Color.Black.copy(alpha = 0.45f))
                        .testTag("story_tag_people_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.LocalOffer,
                        contentDescription = "Tag People in Story",
                        tint = if (selectedStoryTags.isNotEmpty()) Color.Black else Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }

                // Audio Volume & Mute Controls Button
                IconButton(
                    onClick = { isAudioDrawerOpen = true },
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.45f))
                ) {
                    Icon(
                        imageVector = if (isOriginalMuted) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp,
                        contentDescription = "Audio Balance",
                        tint = if (isOriginalMuted) Color.Red else Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // Bottom Controls Bar: Audience Chips & Action Buttons
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f), Color.Black)
                    )
                )
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Audience Selector Chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Audience:",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StoryAudience.values().forEach { aud ->
                        val isSelected = selectedAudience == aud
                        val audIcon = when (aud) {
                            StoryAudience.FANS_FRIENDS -> Icons.Filled.Group
                            StoryAudience.PUBLIC -> Icons.Filled.Public
                            StoryAudience.PRIVATE -> Icons.Filled.Lock
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (isSelected) StarPrimary.copy(alpha = 0.35f)
                                    else Color.White.copy(alpha = 0.1f)
                                )
                                .border(
                                    0.75.dp,
                                    if (isSelected) StarPrimary else Color.White.copy(alpha = 0.16f),
                                    RoundedCornerShape(12.dp)
                                )
                                .clickable { selectedAudience = aud }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("story_audience_${aud.name}")
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = audIcon,
                                    contentDescription = null,
                                    tint = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = aud.label,
                                    fontSize = 10.5.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Bottom Actions: Draft and Share
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        onSaveDraft(captionText, mediaUri, mediaDuration, selectedMusic)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    border = androidx.compose.foundation.BorderStroke(0.75.dp, Color.White.copy(alpha = 0.3f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Save,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Save Draft", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }

                if (selectedStoryCollaborators.isNotEmpty()) {
                    Text(
                        text = "Collab: " + selectedStoryCollaborators.joinToString(", ") { "@${it.displayUsername}" },
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = ReachCyanGlow,
                        modifier = Modifier.padding(bottom = 2.dp)
                    )
                }

                if (selectedStoryTags.isNotEmpty()) {
                    Text(
                        text = "Tagged: " + selectedStoryTags.joinToString(", ") { "@${it.username.removePrefix("@")}" },
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = VipGold,
                        modifier = Modifier.padding(bottom = 2.dp)
                    )
                }

                Button(
                    onClick = {
                        val resolvedRes = if (mediaUri == null) R.drawable.post_artwork else null
                        if (onPublishStoryFull != null) {
                            onPublishStoryFull(
                                captionText,
                                mediaUri,
                                resolvedRes,
                                mediaDuration,
                                selectedMusic,
                                selectedAudience,
                                textOverlays,
                                musicVolume,
                                originalAudioVolume,
                                isOriginalMuted,
                                selectedStoryCollaborators.map { it.id },
                                selectedStoryTags
                            )
                        } else if (onPublishStoryWithCollabs != null) {
                            onPublishStoryWithCollabs(
                                captionText,
                                mediaUri,
                                resolvedRes,
                                mediaDuration,
                                selectedMusic,
                                selectedAudience,
                                textOverlays,
                                musicVolume,
                                originalAudioVolume,
                                isOriginalMuted,
                                selectedStoryCollaborators.map { it.id }
                            )
                        } else {
                            onPublishStory(
                                captionText,
                                mediaUri,
                                resolvedRes,
                                mediaDuration,
                                selectedMusic,
                                selectedAudience,
                                textOverlays,
                                musicVolume,
                                originalAudioVolume,
                                isOriginalMuted
                            )
                        }
                    },
                    modifier = Modifier
                        .weight(1.4f)
                        .height(48.dp)
                        .testTag("publish_story_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = StarPrimary)
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Share to Story",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        }

        // Text Overlay Editor Modal
        if (isTextEditorOpen) {
            val existingOverlay = if (editingOverlayIndex in textOverlays.indices) textOverlays[editingOverlayIndex] else null
            StoryTextEditorModal(
                initialOverlay = existingOverlay,
                onSave = { newOverlay ->
                    val updated = textOverlays.toMutableList()
                    if (editingOverlayIndex in updated.indices) {
                        updated[editingOverlayIndex] = newOverlay
                    } else {
                        updated.add(newOverlay)
                    }
                    pushHistoryState(updated)
                    isTextEditorOpen = false
                    editingOverlayIndex = -1
                },
                onDelete = {
                    if (editingOverlayIndex in textOverlays.indices) {
                        val updated = textOverlays.toMutableList()
                        updated.removeAt(editingOverlayIndex)
                        pushHistoryState(updated)
                    }
                    isTextEditorOpen = false
                    editingOverlayIndex = -1
                },
                onDismiss = {
                    isTextEditorOpen = false
                    editingOverlayIndex = -1
                }
            )
        }

        // Audio Balance & Controls Bottom Sheet
        if (isAudioDrawerOpen) {
            StoryAudioBalanceSheet(
                selectedMusic = selectedMusic,
                musicVolume = musicVolume,
                onMusicVolumeChange = { musicVolume = it },
                originalVolume = originalAudioVolume,
                onOriginalVolumeChange = { originalAudioVolume = it },
                isOriginalMuted = isOriginalMuted,
                onToggleOriginalMute = { isOriginalMuted = !isOriginalMuted },
                isPlaying = isPlayingMusic,
                onTogglePlay = onTogglePlayMusic,
                onChangeMusic = {
                    isAudioDrawerOpen = false
                    onOpenMusicPicker()
                },
                onRemoveMusic = {
                    onRemoveMusic()
                    isAudioDrawerOpen = false
                },
                onDismiss = { isAudioDrawerOpen = false }
            )
        }

        if (isCollabPickerOpen) {
            CollaboratorPickerSheet(
                title = "Add Story Collaboration",
                isRegisteredUser = isRegisteredUser,
                candidatesProvider = collaboratorCandidatesProvider,
                selectedOrPendingIds = selectedStoryCollaborators.map { it.id }.toSet(),
                onInviteOrSelect = { creator ->
                    val exists = selectedStoryCollaborators.any { it.id == creator.id }
                    selectedStoryCollaborators = if (exists) {
                        selectedStoryCollaborators.filterNot { it.id == creator.id }
                    } else {
                        selectedStoryCollaborators + creator
                    }
                },
                onDismiss = { isCollabPickerOpen = false }
            )
        }

        if (isTagPickerOpen) {
            TagPeopleSheet(
                title = "Tag People in Story",
                isRegisteredUser = isRegisteredUser,
                candidatesProvider = tagCandidatesProvider,
                currentTags = selectedStoryTags,
                hasPhotoMedia = false,
                onToggleTag = { creator, idx, fx, fy ->
                    val exists = selectedStoryTags.any { it.userId == creator.id }
                    selectedStoryTags = if (exists) {
                        selectedStoryTags.filterNot { it.userId == creator.id }
                    } else {
                        selectedStoryTags + buildMediaTagForUser(creator, idx, fx, fy)
                    }
                },
                onRemoveTagUser = { uid ->
                    selectedStoryTags = selectedStoryTags.filterNot { it.userId == uid }
                },
                onDismiss = { isTagPickerOpen = false }
            )
        }
    }
}

/**
 * Draggable and clickable text overlay widget on 9:16 Canvas.
 */
@Composable
fun BoxScope.DraggableStoryText(
    overlay: StoryTextOverlay,
    onPositionChanged: (Float, Float) -> Unit,
    onClick: () -> Unit
) {
    var offsetX by remember { mutableFloatStateOf(overlay.xRatio) }
    var offsetY by remember { mutableFloatStateOf(overlay.yRatio) }

    val parsedColor = remember(overlay.colorHex) {
        try { Color(android.graphics.Color.parseColor(overlay.colorHex)) } catch (_: Exception) { Color.White }
    }

    val styleFont = when (overlay.styleName) {
        "Bold" -> FontFamily.SansSerif
        "Typewriter" -> FontFamily.Monospace
        "Cosmic" -> FontFamily.Cursive
        else -> FontFamily.Default
    }

    Box(
        modifier = Modifier
            .align(Alignment.TopStart)
            .offset {
                IntOffset(
                    (offsetX * 800).roundToInt().coerceIn(10, 600),
                    (offsetY * 1200).roundToInt().coerceIn(80, 1000)
                )
            }
            .pointerInput(overlay.id) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    offsetX = (offsetX + dragAmount.x / 1000f).coerceIn(0.05f, 0.85f)
                    offsetY = (offsetY + dragAmount.y / 1500f).coerceIn(0.1f, 0.85f)
                    onPositionChanged(offsetX, offsetY)
                }
            }
            .clip(RoundedCornerShape(12.dp))
            .background(
                when (overlay.backgroundStyle) {
                    "SOLID" -> Color.Black.copy(alpha = 0.85f)
                    "TRANSLUCENT" -> Color.Black.copy(alpha = 0.45f)
                    else -> Color.Transparent
                }
            )
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(
            text = overlay.text,
            color = parsedColor,
            fontSize = overlay.fontSizeSp.sp,
            fontWeight = if (overlay.styleName == "Bold") FontWeight.Black else FontWeight.Bold,
            fontFamily = styleFont,
            textAlign = when (overlay.alignment) {
                "LEFT" -> TextAlign.Start
                "RIGHT" -> TextAlign.End
                else -> TextAlign.Center
            }
        )
    }
}

/**
 * Story Text Editor with styles, color palette, background styles, and alignment.
 */
@Composable
fun StoryTextEditorModal(
    initialOverlay: StoryTextOverlay?,
    onSave: (StoryTextOverlay) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    var text by remember { mutableStateOf(initialOverlay?.text ?: "") }
    var selectedColor by remember { mutableStateOf(initialOverlay?.colorHex ?: "#FFFFFF") }
    var selectedStyle by remember { mutableStateOf(initialOverlay?.styleName ?: "Classic") }
    var selectedBg by remember { mutableStateOf(initialOverlay?.backgroundStyle ?: "TRANSLUCENT") }
    var selectedAlign by remember { mutableStateOf(initialOverlay?.alignment ?: "CENTER") }
    var fontSize by remember { mutableFloatStateOf(initialOverlay?.fontSizeSp ?: 24f) }

    val colors = listOf(
        "#FFFFFF", "#000000", "#FDE047", "#22D3EE", "#10B981", "#A855F7", "#EC4899", "#F97316"
    )

    val styles = listOf("Classic", "Bold", "Neon", "Typewriter", "Cosmic")

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = androidx.compose.foundation.BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
                .testTag("story_text_editor_modal")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (initialOverlay == null) "Add Text to Story" else "Edit Text",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                        Icon(imageVector = Icons.Filled.Close, contentDescription = "Close", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                // Text Input Field
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    placeholder = { Text("Type something inspiring...") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(90.dp)
                        .testTag("story_text_input"),
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = StarPrimary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                    )
                )

                // Style Selector Chips
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Font Style",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(styles) { style ->
                            val isSel = selectedStyle == style
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isSel) StarPrimary else CosmicDarkSurface)
                                    .border(1.dp, if (isSel) StarPrimary else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
                                    .clickable { selectedStyle = style }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = style,
                                    fontSize = 11.sp,
                                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isSel) Color.White else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                // Color Palette
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Color",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        colors.forEach { hex ->
                            val parsed = try { Color(android.graphics.Color.parseColor(hex)) } catch (_: Exception) { Color.White }
                            val isSel = selectedColor.equals(hex, ignoreCase = true)
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(parsed)
                                    .border(if (isSel) 2.5.dp else 1.dp, if (isSel) StarPrimary else Color.Gray, CircleShape)
                                    .clickable { selectedColor = hex }
                            )
                        }
                    }
                }

                // Background Style and Alignment Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Alignment buttons
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf("LEFT", "CENTER", "RIGHT").forEach { align ->
                            IconButton(
                                onClick = { selectedAlign = align },
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(if (selectedAlign == align) StarPrimary else CosmicDarkSurface)
                            ) {
                                Icon(
                                    imageVector = when (align) {
                                        "LEFT" -> Icons.Filled.FormatAlignLeft
                                        "RIGHT" -> Icons.Filled.FormatAlignRight
                                        else -> Icons.Filled.FormatAlignCenter
                                    },
                                    contentDescription = align,
                                    tint = if (selectedAlign == align) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }

                    // Background Style Pill
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("NONE", "TRANSLUCENT", "SOLID").forEach { bgMode ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (selectedBg == bgMode) ReachCyan.copy(alpha = 0.25f) else Color.Transparent)
                                    .border(1.dp, if (selectedBg == bgMode) ReachCyan else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))
                                    .clickable { selectedBg = bgMode }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = when (bgMode) {
                                        "NONE" -> "Clear"
                                        "TRANSLUCENT" -> "Soft"
                                        else -> "Solid"
                                    },
                                    fontSize = 10.sp,
                                    color = if (selectedBg == bgMode) ReachCyanGlow else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (initialOverlay != null) {
                        OutlinedButton(
                            onClick = onDelete,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.Red)
                        ) {
                            Icon(imageVector = Icons.Filled.Delete, contentDescription = null, tint = Color.Red, modifier = Modifier.size(16.dp))
                        }
                    }

                    Button(
                        onClick = {
                            if (text.isNotBlank()) {
                                onSave(
                                    StoryTextOverlay(
                                        id = initialOverlay?.id ?: java.util.UUID.randomUUID().toString(),
                                        text = text.trim(),
                                        colorHex = selectedColor,
                                        fontSizeSp = fontSize,
                                        styleName = selectedStyle,
                                        alignment = selectedAlign,
                                        backgroundStyle = selectedBg,
                                        xRatio = initialOverlay?.xRatio ?: 0.35f,
                                        yRatio = initialOverlay?.yRatio ?: 0.45f
                                    )
                                )
                            }
                        },
                        enabled = text.isNotBlank(),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("save_story_text_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = StarPrimary)
                    ) {
                        Text("Apply Text", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

/**
 * Story Audio & Volume Controls Bottom Sheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StoryAudioBalanceSheet(
    selectedMusic: AudioTrack?,
    musicVolume: Float,
    onMusicVolumeChange: (Float) -> Unit,
    originalVolume: Float,
    onOriginalVolumeChange: (Float) -> Unit,
    isOriginalMuted: Boolean,
    onToggleOriginalMute: () -> Unit,
    isPlaying: Boolean,
    onTogglePlay: () -> Unit,
    onChangeMusic: () -> Unit,
    onRemoveMusic: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Tune,
                        contentDescription = null,
                        tint = StarPrimaryLight,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Story Audio & Music Studio",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(imageVector = Icons.Filled.Close, contentDescription = "Close", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            // Attached Music Card
            if (selectedMusic != null) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = androidx.compose.foundation.BorderStroke(0.75.dp, VipGold.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(
                                    imageVector = Icons.Filled.MusicNote,
                                    contentDescription = null,
                                    tint = VipGold,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = selectedMusic.title,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${selectedMusic.artist} • 100% Cleared Creator Music",
                                        fontSize = 11.sp,
                                        color = VipGold
                                    )
                                }
                            }

                            IconButton(
                                onClick = onTogglePlay,
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(VipGold)
                            ) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = null,
                                    tint = Color.Black
                                )
                            }
                        }

                        // Music Volume Slider
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Music Track Volume", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("${(musicVolume * 100).toInt()}%", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = VipGold)
                            }
                            Slider(
                                value = musicVolume,
                                onValueChange = onMusicVolumeChange,
                                colors = SliderDefaults.colors(thumbColor = VipGold, activeTrackColor = VipGold)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = onChangeMusic,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("Change Song", fontSize = 11.sp)
                            }
                            OutlinedButton(
                                onClick = onRemoveMusic,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.Red)
                            ) {
                                Text("Remove Song", fontSize = 11.sp, color = Color.Red)
                            }
                        }
                    }
                }
            } else {
                OutlinedButton(
                    onClick = onChangeMusic,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(imageVector = Icons.Filled.MusicNote, contentDescription = null, tint = VipGold)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Select Licensed Song for Story")
                }
            }

            // Original Media Audio Controls
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = androidx.compose.foundation.BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "Original Video Audio",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (isOriginalMuted) "Muted" else "Playing with Story",
                                fontSize = 11.sp,
                                color = if (isOriginalMuted) Color.Red else ReachCyanGlow
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(text = "Mute", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(modifier = Modifier.width(6.dp))
                            Switch(
                                checked = isOriginalMuted,
                                onCheckedChange = { onToggleOriginalMute() },
                                colors = SwitchDefaults.colors(checkedThumbColor = Color.Red)
                            )
                        }
                    }

                    if (!isOriginalMuted) {
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Original Audio Volume", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("${(originalVolume * 100).toInt()}%", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                            Slider(
                                value = originalVolume,
                                onValueChange = onOriginalVolumeChange
                            )
                        }
                    }
                }
            }

            Button(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = StarPrimary)
            ) {
                Text("Done", fontWeight = FontWeight.Bold)
            }
        }
    }
}
