package com.example.ui.screens

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AudioTrack
import com.example.ui.theme.*

enum class MusicSheetTab(val label: String) {
    CATALOG("Royalty-Free"),
    DEVICE("Device Audio"),
    STUDIO("Audio Studio & Trim"),
    SPOTIFY("Online & Spotify")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MusicAudioSheet(
    tracks: List<AudioTrack> = emptyList(),
    localTracks: List<AudioTrack> = emptyList(),
    spotifyTracks: List<AudioTrack> = emptyList(),
    currentTrack: AudioTrack? = null,
    playingTrackId: String? = null,
    isPlaying: Boolean = false,
    currentPositionMs: Int = 0,
    durationMs: Int = 0,
    volume: Float = 1.0f,
    isMuted: Boolean = false,
    trimStartMs: Int = 0,
    trimEndMs: Int = 0,
    activeEffect: String = "Normal",
    playbackError: String? = null,
    onPlayToggle: (String) -> Unit = {},
    onSeek: (Int) -> Unit = {},
    onVolumeChange: (Float) -> Unit = {},
    onToggleMute: () -> Unit = {},
    onSetTrimRange: (Int, Int) -> Unit = { _, _ -> },
    onSetAudioEffect: (String) -> Unit = {},
    onPreviewTrim: (AudioTrack, Int, Int) -> Unit = { _, _, _ -> },
    onImportLocalAudio: (Uri) -> Unit = {},
    onDeleteLocalAudio: (String) -> Unit = {},
    onOpenSpotifyTrack: (AudioTrack) -> Unit = {},
    onSelectTrack: (AudioTrack) -> Unit = {},
    onSearch: (String, String?) -> Unit = { _, _ -> },
    onClearError: () -> Unit = {},
    onDismiss: () -> Unit = {}
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableStateOf(MusicSheetTab.CATALOG) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }

    // SAF Document Picker for local device audio files (Google Play compliant, zero special storage permissions)
    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            onImportLocalAudio(uri)
            selectedTab = MusicSheetTab.DEVICE
        }
    }

    val categories = listOf("All", "Trending", "Synthwave", "Electronic", "Lo-Fi Chill", "Acoustic", "Ambient")

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.testTag("music_audio_bottom_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 20.dp)
        ) {
            // Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(StarPrimary.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MusicNote,
                            contentDescription = null,
                            tint = StarPrimaryLight,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Music & Studio Audio",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Royalty-free sounds, phone audio & studio trimmer",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("close_music_sheet_button")
                ) {
                    Icon(imageVector = Icons.Default.Close, contentDescription = "Close music sheet")
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Playback Error Banner
            AnimatedVisibility(visible = playbackError != null, enter = fadeIn(), exit = fadeOut()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Filled.Warning,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = playbackError ?: "",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                        IconButton(onClick = onClearError, modifier = Modifier.size(24.dp)) {
                            Icon(Icons.Filled.Close, contentDescription = "Dismiss error", modifier = Modifier.size(14.dp))
                        }
                    }
                }
            }

            // Tab Navigation Row
            ScrollableTabRow(
                selectedTabIndex = selectedTab.ordinal,
                edgePadding = 0.dp,
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("music_tabs_row"),
                divider = { HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant) }
            ) {
                MusicSheetTab.values().forEach { tab ->
                    Tab(
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab },
                        text = {
                            Text(
                                text = tab.label,
                                fontSize = 13.sp,
                                fontWeight = if (selectedTab == tab) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        modifier = Modifier.testTag("music_tab_${tab.name.lowercase()}")
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Tab Content
            when (selectedTab) {
                MusicSheetTab.CATALOG -> {
                    CatalogTabContent(
                        tracks = tracks,
                        categories = categories,
                        searchQuery = searchQuery,
                        selectedCategory = selectedCategory,
                        playingTrackId = playingTrackId,
                        isPlaying = isPlaying,
                        onSearchChange = { q ->
                            searchQuery = q
                            onSearch(q, selectedCategory)
                        },
                        onCategorySelect = { cat ->
                            selectedCategory = cat
                            onSearch(searchQuery, cat)
                        },
                        onPlayToggle = onPlayToggle,
                        onSelectTrack = onSelectTrack,
                        onEditTrack = { track ->
                            selectedTab = MusicSheetTab.STUDIO
                        }
                    )
                }
                MusicSheetTab.DEVICE -> {
                    DeviceAudioTabContent(
                        localTracks = localTracks,
                        playingTrackId = playingTrackId,
                        isPlaying = isPlaying,
                        onPickAudio = {
                            audioPickerLauncher.launch(
                                arrayOf(
                                    "audio/*",
                                    "audio/mpeg",
                                    "audio/mp4",
                                    "audio/wav",
                                    "audio/aac",
                                    "audio/ogg",
                                    "audio/flac"
                                )
                            )
                        },
                        onPlayToggle = onPlayToggle,
                        onDeleteTrack = onDeleteLocalAudio,
                        onSelectTrack = onSelectTrack,
                        onEditTrack = { track ->
                            selectedTab = MusicSheetTab.STUDIO
                        }
                    )
                }
                MusicSheetTab.STUDIO -> {
                    AudioStudioTabContent(
                        track = currentTrack ?: tracks.firstOrNull(),
                        isPlaying = isPlaying,
                        currentPositionMs = currentPositionMs,
                        durationMs = durationMs,
                        volume = volume,
                        isMuted = isMuted,
                        trimStartMs = trimStartMs,
                        trimEndMs = trimEndMs,
                        activeEffect = activeEffect,
                        onPlayToggle = { trackId -> onPlayToggle(trackId) },
                        onSeek = onSeek,
                        onVolumeChange = onVolumeChange,
                        onToggleMute = onToggleMute,
                        onSetTrimRange = onSetTrimRange,
                        onSetAudioEffect = onSetAudioEffect,
                        onPreviewTrim = { trk, s, e -> onPreviewTrim(trk, s, e) },
                        onAttachToPost = { trk ->
                            onSelectTrack(trk)
                        }
                    )
                }
                MusicSheetTab.SPOTIFY -> {
                    SpotifyTabContent(
                        spotifyTracks = spotifyTracks,
                        onOpenSpotify = onOpenSpotifyTrack
                    )
                }
            }

            // Persistent Floating Mini-Player (if audio is currently active or loaded)
            if (currentTrack != null && selectedTab != MusicSheetTab.STUDIO) {
                Spacer(modifier = Modifier.height(10.dp))
                MiniAudioPlayerBar(
                    track = currentTrack,
                    isPlaying = isPlaying,
                    currentPositionMs = currentPositionMs,
                    durationMs = durationMs,
                    volume = volume,
                    isMuted = isMuted,
                    onPlayToggle = { onPlayToggle(currentTrack.id) },
                    onSeek = onSeek,
                    onToggleMute = onToggleMute,
                    onOpenStudio = { selectedTab = MusicSheetTab.STUDIO }
                )
            }
        }
    }
}

// ==========================================
// TAB 1: CATALOG TAB
// ==========================================
@Composable
private fun CatalogTabContent(
    tracks: List<AudioTrack>,
    categories: List<String>,
    searchQuery: String,
    selectedCategory: String,
    playingTrackId: String?,
    isPlaying: Boolean,
    onSearchChange: (String) -> Unit,
    onCategorySelect: (String) -> Unit,
    onPlayToggle: (String) -> Unit,
    onSelectTrack: (AudioTrack) -> Unit,
    onEditTrack: (AudioTrack) -> Unit
) {
    Column {
        // Search Bar
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchChange,
            placeholder = { Text("Search songs, artists, moods...") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "Search audio") },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchChange("") }) {
                        Icon(Icons.Filled.Clear, contentDescription = "Clear search")
                    }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("search_audio_input"),
            shape = RoundedCornerShape(14.dp),
            singleLine = true
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Categories Row
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(categories) { cat ->
                val isSelected = cat == selectedCategory
                FilterChip(
                    selected = isSelected,
                    onClick = { onCategorySelect(cat) },
                    label = { Text(cat, fontSize = 12.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = StarPrimary,
                        selectedLabelColor = Color.White
                    ),
                    modifier = Modifier.testTag("filter_chip_$cat")
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Compliance / Royalty-Free cleared banner
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = androidx.compose.foundation.BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.VerifiedUser,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = FriendEmerald
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "100% Cleared for AKASH SOCIAL • Free commercial creator distribution",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Track List
        if (tracks.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No tracks found matching \"$searchQuery\"",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 14.sp
                )
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 300.dp)
                    .testTag("catalog_audio_list")
            ) {
                items(tracks, key = { it.id }) { track ->
                    val isCurrentPlaying = track.id == playingTrackId && isPlaying
                    AudioTrackItem(
                        track = track,
                        isPlaying = isCurrentPlaying,
                        onPlayToggle = { onPlayToggle(track.id) },
                        onSelect = { onSelectTrack(track) },
                        onEdit = { onEditTrack(track) }
                    )
                }
            }
        }
    }
}

// ==========================================
// TAB 2: DEVICE AUDIO TAB
// ==========================================
@Composable
private fun DeviceAudioTabContent(
    localTracks: List<AudioTrack>,
    playingTrackId: String?,
    isPlaying: Boolean,
    onPickAudio: () -> Unit,
    onPlayToggle: (String) -> Unit,
    onDeleteTrack: (String) -> Unit,
    onSelectTrack: (AudioTrack) -> Unit,
    onEditTrack: (AudioTrack) -> Unit
) {
    Column {
        // Import Button Bar
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = androidx.compose.foundation.BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Phone & Storage Audio",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Select MP3, M4A, WAV, or AAC files from your device",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = onPickAudio,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = StarPrimary),
                    modifier = Modifier.testTag("import_device_audio_button")
                ) {
                    Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Import", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (localTracks.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 16.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AudioFile,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(44.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "No Device Audio Imported Yet",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Tap 'Import' above to choose songs, voice memos, or original recordings from your phone storage.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            }
        } else {
            Text(
                text = "Imported Tracks (${localTracks.size})",
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 8.dp)
            )

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 280.dp)
                    .testTag("device_audio_list")
            ) {
                items(localTracks, key = { it.id }) { track ->
                    val isCurrentPlaying = track.id == playingTrackId && isPlaying
                    AudioTrackItem(
                        track = track,
                        isPlaying = isCurrentPlaying,
                        onPlayToggle = { onPlayToggle(track.id) },
                        onSelect = { onSelectTrack(track) },
                        onEdit = { onEditTrack(track) },
                        onDelete = { onDeleteTrack(track.id) }
                    )
                }
            }
        }
    }
}

// ==========================================
// TAB 3: AUDIO STUDIO & TRIM TAB
// ==========================================
@Composable
private fun AudioStudioTabContent(
    track: AudioTrack?,
    isPlaying: Boolean,
    currentPositionMs: Int,
    durationMs: Int,
    volume: Float,
    isMuted: Boolean,
    trimStartMs: Int,
    trimEndMs: Int,
    activeEffect: String,
    onPlayToggle: (String) -> Unit,
    onSeek: (Int) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onToggleMute: () -> Unit,
    onSetTrimRange: (Int, Int) -> Unit,
    onSetAudioEffect: (String) -> Unit,
    onPreviewTrim: (AudioTrack, Int, Int) -> Unit,
    onAttachToPost: (AudioTrack) -> Unit
) {
    if (track == null) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(200.dp),
            contentAlignment = Alignment.Center
        ) {
            Text("Select or play an audio track first to edit & trim", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }

    val totalMs = if (durationMs > 0) durationMs else (track.durationSeconds * 1000)
    var currentStartMs by remember(track.id) { mutableStateOf(if (trimStartMs > 0) trimStartMs else 0) }
    var currentEndMs by remember(track.id) { mutableStateOf(if (trimEndMs > 0) trimEndMs else totalMs) }

    val effects = listOf("Normal", "Bass Boost", "Slowed & Reverb", "Cyber Upbeat")

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 420.dp)
            .testTag("audio_studio_editor")
    ) {
        item {
            // Track Info Card
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = androidx.compose.foundation.BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(StarPrimary.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.GraphicEq, contentDescription = null, tint = ReachCyanGlow)
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = track.title,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${track.artist} • Total: ${formatTime(totalMs)}",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item {
            // Interactive Playback & Seek Bar
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = androidx.compose.foundation.BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Playback Position",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${formatTime(currentPositionMs)} / ${formatTime(totalMs)}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = StarPrimaryLight
                        )
                    }

                    Slider(
                        value = currentPositionMs.toFloat(),
                        onValueChange = { pos -> onSeek(pos.toInt()) },
                        valueRange = 0f..totalMs.toFloat().coerceAtLeast(1f),
                        colors = SliderDefaults.colors(
                            thumbColor = StarPrimaryLight,
                            activeTrackColor = StarPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("audio_playback_slider")
                    )

                    // Controls Row: Replay, Play/Pause, Stop
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { onSeek(currentStartMs) },
                            modifier = Modifier.testTag("audio_replay_button")
                        ) {
                            Icon(Icons.Filled.Replay, contentDescription = "Seek to start")
                        }

                        Spacer(modifier = Modifier.width(16.dp))

                        FilledIconButton(
                            onClick = { onPlayToggle(track.id) },
                            colors = IconButtonDefaults.filledIconButtonColors(containerColor = StarPrimary),
                            modifier = Modifier
                                .size(50.dp)
                                .testTag("audio_studio_play_toggle")
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                tint = Color.White,
                                modifier = Modifier.size(28.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(16.dp))

                        IconButton(
                            onClick = { onSeek(0) },
                            modifier = Modifier.testTag("audio_stop_seek_button")
                        ) {
                            Icon(Icons.Filled.Stop, contentDescription = "Stop")
                        }
                    }
                }
            }
        }

        item {
            // Trimming Section
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = androidx.compose.foundation.BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.ContentCut, contentDescription = null, tint = ReachCyanGlow, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Audio Trimmer & Segment",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = "${formatTime(currentStartMs)} → ${formatTime(currentEndMs)} (${(currentEndMs - currentStartMs) / 1000}s)",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = FriendEmerald
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(text = "Start Trim: ${formatTime(currentStartMs)}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Slider(
                        value = currentStartMs.toFloat(),
                        onValueChange = { s ->
                            val safeStart = s.toInt().coerceAtMost(currentEndMs - 1000)
                            currentStartMs = safeStart
                            onSetTrimRange(safeStart, currentEndMs)
                        },
                        valueRange = 0f..totalMs.toFloat().coerceAtLeast(1f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("trim_start_slider")
                    )

                    Text(text = "End Trim: ${formatTime(currentEndMs)}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Slider(
                        value = currentEndMs.toFloat(),
                        onValueChange = { e ->
                            val safeEnd = e.toInt().coerceAtLeast(currentStartMs + 1000)
                            currentEndMs = safeEnd
                            onSetTrimRange(currentStartMs, safeEnd)
                        },
                        valueRange = 0f..totalMs.toFloat().coerceAtLeast(1f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("trim_end_slider")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        OutlinedButton(
                            onClick = {
                                onPreviewTrim(track, currentStartMs, currentEndMs)
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.testTag("preview_trimmed_button")
                        ) {
                            Icon(Icons.Filled.PlayCircleOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Preview Trim", fontSize = 12.sp)
                        }

                        TextButton(
                            onClick = {
                                currentStartMs = 0
                                currentEndMs = totalMs
                                onSetTrimRange(0, totalMs)
                            },
                            modifier = Modifier.testTag("reset_trim_button")
                        ) {
                            Text("Reset Trim", fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        item {
            // Volume & Audio Effects Section
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = androidx.compose.foundation.BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    // Volume Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = onToggleMute, modifier = Modifier.testTag("toggle_mute_button")) {
                                Icon(
                                    imageVector = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = if (isMuted) "Unmute" else "Mute",
                                    tint = if (isMuted) Color.Red else ReachCyanGlow
                                )
                            }
                            Text(
                                text = if (isMuted) "Muted" else "Volume (${(volume * 100).toInt()}%)",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Slider(
                        value = if (isMuted) 0f else volume,
                        onValueChange = onVolumeChange,
                        valueRange = 0f..1f,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("audio_volume_slider")
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    // Audio Effect Chips
                    Text(
                        text = "Sound Profile & Effects",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(effects) { effect ->
                            val isSelected = effect == activeEffect
                            FilterChip(
                                selected = isSelected,
                                onClick = { onSetAudioEffect(effect) },
                                label = { Text(effect, fontSize = 12.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = StarPrimary,
                                    selectedLabelColor = Color.White
                                ),
                                modifier = Modifier.testTag("effect_chip_${effect.replace(" ", "_")}")
                            )
                        }
                    }
                }
            }
        }

        item {
            // Attach / Save Audio Button
            Button(
                onClick = {
                    val finalTrack = track.copy(
                        trimStartMs = currentStartMs,
                        trimEndMs = currentEndMs,
                        volume = volume,
                        isMuted = isMuted,
                        audioEffect = activeEffect
                    )
                    onAttachToPost(finalTrack)
                },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = StarPrimary),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("apply_and_attach_audio_button")
            ) {
                Icon(Icons.Filled.CheckCircle, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Apply & Attach to Post / Reel", fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
        }
    }
}

// ==========================================
// TAB 4: SPOTIFY ONLINE & COMPLIANCE TAB
// ==========================================
@Composable
private fun SpotifyTabContent(
    spotifyTracks: List<AudioTrack>,
    onOpenSpotify: (AudioTrack) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("spotify_tab_content")
    ) {
        // Spotify Developer Policy & Compliance Notice Card
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = androidx.compose.foundation.BorderStroke(0.75.dp, StarPrimary.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Security,
                        contentDescription = null,
                        tint = StarPrimaryLight,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Spotify Developer Policy & Compliance",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "• Spotify copyrighted audio cannot be downloaded, extracted, or synchronized into user videos without direct copyright holder synchronization licenses.\n• The tracks below utilize Spotify Web API metadata and provide authorized deep links to listen directly in the Spotify app or web player.\n• To attach cleared audio to your posts or Reels, please use our 100% royalty-free catalogue or import your own authorized device recordings.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 16.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = "Verified Spotify Tracks (${spotifyTracks.size})",
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 280.dp)
        ) {
            items(spotifyTracks, key = { it.id }) { track ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = androidx.compose.foundation.BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(FriendEmerald.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.Headphones, contentDescription = null, tint = FriendEmerald)
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = track.title,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${track.artist} • ${track.category}",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Spotify Web API • Deep Link",
                                fontSize = 10.sp,
                                color = FriendEmerald,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        OutlinedButton(
                            onClick = { onOpenSpotify(track) },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("listen_on_spotify_${track.id}")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Open", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

// ==========================================
// AUDIO TRACK LIST ITEM
// ==========================================
@Composable
fun AudioTrackItem(
    track: AudioTrack,
    isPlaying: Boolean,
    onPlayToggle: () -> Unit,
    onSelect: () -> Unit,
    onEdit: () -> Unit,
    onDelete: (() -> Unit)? = null
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isPlaying) StarPrimary.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceContainerHigh,
        border = androidx.compose.foundation.BorderStroke(
            if (isPlaying) 1.dp else 0.75.dp,
            if (isPlaying) StarPrimaryLight else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("audio_track_${track.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Play / Pause Circle Button
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(if (isPlaying) StarPrimary else MaterialTheme.colorScheme.surface)
                    .clickable { onPlayToggle() }
                    .testTag("play_audio_${track.id}"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    tint = if (isPlaying) Color.White else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            // Track Details & Waveform
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = track.title,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (track.isLocal) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = StarPrimary.copy(alpha = 0.2f)
                        ) {
                            Text(
                                text = "Device",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = StarPrimaryLight,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Text(
                    text = "${track.artist} • ${track.durationSeconds}s • ${track.category}",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(6.dp))

                // Simulated Waveform Bars
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    track.waveformPreview.forEach { heightRatio ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(fraction = heightRatio.coerceIn(0.1f, 1f))
                                .clip(RoundedCornerShape(2.dp))
                                .background(if (isPlaying) ReachCyanGlow else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Action Buttons: Edit, Use, Delete
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier
                        .size(34.dp)
                        .testTag("edit_audio_${track.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Tune,
                        contentDescription = "Edit and trim",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Button(
                    onClick = onSelect,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = StarPrimary),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("use_sound_button_${track.id}")
                ) {
                    Text(text = "Use", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }

                if (onDelete != null) {
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier
                            .size(34.dp)
                            .testTag("delete_local_audio_${track.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = "Delete local audio",
                            tint = Color.Red.copy(alpha = 0.8f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

// ==========================================
// PERSISTENT MINI PLAYER BAR
// ==========================================
@Composable
fun MiniAudioPlayerBar(
    track: AudioTrack,
    isPlaying: Boolean,
    currentPositionMs: Int,
    durationMs: Int,
    volume: Float,
    isMuted: Boolean,
    onPlayToggle: () -> Unit,
    onSeek: (Int) -> Unit,
    onToggleMute: () -> Unit,
    onOpenStudio: () -> Unit
) {
    val totalMs = if (durationMs > 0) durationMs else (track.durationSeconds * 1000)

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = androidx.compose.foundation.BorderStroke(0.75.dp, StarPrimary.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("mini_audio_player_bar")
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Play / Pause Circle
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(StarPrimary)
                        .clickable { onPlayToggle() }
                        .testTag("mini_player_play_toggle"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${formatTime(currentPositionMs)} / ${formatTime(totalMs)} • ${track.artist}",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Mute button
                IconButton(onClick = onToggleMute, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = "Mute toggle",
                        tint = if (isMuted) Color.Red else ReachCyanGlow,
                        modifier = Modifier.size(18.dp)
                    )
                }

                // Studio Trim Shortcut
                IconButton(
                    onClick = onOpenStudio,
                    modifier = Modifier
                        .size(32.dp)
                        .testTag("mini_player_open_studio")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Tune,
                        contentDescription = "Open Studio",
                        tint = StarPrimaryLight,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Slim progress indicator
            Slider(
                value = currentPositionMs.toFloat(),
                onValueChange = { onSeek(it.toInt()) },
                valueRange = 0f..totalMs.toFloat().coerceAtLeast(1f),
                colors = SliderDefaults.colors(
                    thumbColor = StarPrimaryLight,
                    activeTrackColor = StarPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(20.dp)
                    .testTag("mini_player_seek_slider")
            )
        }
    }
}

private fun formatTime(ms: Int): String {
    val totalSeconds = (ms / 1000).coerceAtLeast(0)
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return String.format("%d:%02d", minutes, seconds)
}
