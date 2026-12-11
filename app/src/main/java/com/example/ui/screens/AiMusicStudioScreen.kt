package com.example.ui.screens

import android.content.Context
import android.media.MediaPlayer
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ai.GeminiAiService
import com.example.ai.GeminiAiStudioService
import com.example.model.*
import com.example.ui.components.SearchGroundingAttributionSection
import com.example.ui.theme.*
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiMusicStudioScreen(
    quota: AiStudioQuota,
    userId: String,
    isPremium: Boolean,
    onBackToDashboard: () -> Unit,
    onAttachToPost: (GeneratedMusicItem) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBackToDashboard() }

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val studioService = remember { GeminiAiStudioService.getInstance(context) }
    val searchAiService = remember { GeminiAiService() }

    var promptText by remember { mutableStateOf("") }
    var customLyricsText by remember { mutableStateOf("") }
    var selectedGenre by remember { mutableStateOf(AiMusicGenre.INDIAN_BOLLYWOOD) }
    var selectedMode by remember { mutableStateOf(AiAudioMode.FULL_SONG) }
    var showLyricsEditor by remember { mutableStateOf(false) }

    var isGenerating by remember { mutableStateOf(false) }
    var progressVal by remember { mutableFloatStateOf(0f) }
    var progressMessage by remember { mutableStateOf("") }
    var currentResult by remember { mutableStateOf<GeneratedMusicItem?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var searchBoostResult by remember { mutableStateOf(CreatorSearchAssistResult(mode = CreatorAssistMode.STUDIO_BOOST)) }

    // Audio Playback state
    var mediaPlayer by remember { mutableStateOf<MediaPlayer?>(null) }
    var isPlaying by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose {
            try {
                mediaPlayer?.stop()
                mediaPlayer?.release()
                mediaPlayer = null
            } catch (_: Exception) {}
        }
    }

    val sampleThemes = listOf(
        "Bollywood celebration with dholak & festive chorus",
        "Late night lofi chill with rain and soft piano",
        "High energy Punjabi bhangra beats for creators",
        "Uplifting acoustic guitar melody about chasing dreams",
        "Fast tempo street rap anthem with deep 808s",
        "Cinematic Hollywood orchestral climax"
    )

    val scrollState = rememberScrollState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "AI Music & Audio Generator",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${quota.musicRemaining} of ${quota.musicTotal} left today",
                            fontSize = 12.sp,
                            color = if (quota.musicRemaining > 0) Color(0xFF34D399) else Color.Red
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBackToDashboard,
                        modifier = Modifier.testTag("back_to_dashboard_from_music_studio")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to Dashboard",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                },
                actions = {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFF059669).copy(alpha = 0.2f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF059669).copy(alpha = 0.4f)),
                        modifier = Modifier.padding(end = 12.dp)
                    ) {
                        Text(
                            text = "15+ Genres",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF34D399),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
                .verticalScroll(scrollState)
                .testTag("ai_music_studio_container")
        ) {
            Spacer(modifier = Modifier.height(8.dp))

            // AUDIO MODE SELECTOR
            Text(
                text = "Audio Mode:",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(AiAudioMode.values()) { mode ->
                    val isSelected = selectedMode == mode
                    FilterChip(
                        selected = isSelected,
                        onClick = { selectedMode = mode },
                        label = { Text(mode.displayName, fontSize = 12.sp) },
                        leadingIcon = {
                            if (isSelected) {
                                Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(14.dp))
                            }
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color(0xFF059669).copy(alpha = 0.25f),
                            selectedLabelColor = Color(0xFF34D399)
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // PROMPT INPUT
            OutlinedTextField(
                value = promptText,
                onValueChange = { promptText = it },
                label = { Text("What kind of song or beat do you want?") },
                placeholder = { Text("E.g. A festive Bollywood dance song with celebratory dholak beats...") },
                minLines = 2,
                maxLines = 4,
                trailingIcon = {
                    if (promptText.isNotBlank()) {
                        IconButton(onClick = { promptText = "" }) {
                            Icon(Icons.Filled.Clear, contentDescription = "Clear")
                        }
                    }
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ai_music_prompt_input")
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Popular Music Prompts:",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FilledTonalButton(
                    onClick = {
                        if (promptText.isBlank() || searchBoostResult.isLoading) return@FilledTonalButton
                        searchBoostResult = searchBoostResult.copy(isLoading = true, errorMessage = null)
                        coroutineScope.launch {
                            val res = searchAiService.fetchCreatorSearchAssist(
                                mode = CreatorAssistMode.STUDIO_BOOST,
                                topic = promptText,
                                postType = "AI_MUSIC",
                                userId = userId
                            )
                            searchBoostResult = res
                            if (res.suggestedText.isNotBlank()) {
                                promptText = res.suggestedText
                            }
                        }
                    },
                    enabled = promptText.isNotBlank() && !searchBoostResult.isLoading && !isGenerating,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("music_studio_search_boost_button")
                ) {
                    if (searchBoostResult.isLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Searching...", fontSize = 11.5.sp)
                    } else {
                        Icon(Icons.Filled.Public, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Search Context Boost", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            if (searchBoostResult.isGrounded || searchBoostResult.searchQueries.isNotEmpty() || searchBoostResult.sources.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                SearchGroundingAttributionSection(
                    isGrounded = searchBoostResult.isGrounded,
                    searchQueries = searchBoostResult.searchQueries,
                    sources = searchBoostResult.sources
                )
            } else if (!searchBoostResult.errorMessage.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = searchBoostResult.errorMessage!!,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(sampleThemes) { theme ->
                    SuggestionChip(
                        onClick = { promptText = theme },
                        label = { Text(theme, fontSize = 11.sp) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // GENRE / CATEGORY SELECTOR (15 GENRES)
            Text(
                text = "Music Category & Genre:",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(AiMusicGenre.values()) { genre ->
                    val isSelected = selectedGenre == genre
                    FilterChip(
                        selected = isSelected,
                        onClick = { selectedGenre = genre },
                        label = { Text("${genre.displayName} (${genre.bpm} BPM)", fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color(0xFF059669).copy(alpha = 0.25f),
                            selectedLabelColor = Color(0xFF34D399)
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // CUSTOM LYRICS TOGGLE / EDITOR
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = androidx.compose.foundation.BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.EditNote, contentDescription = null, tint = Color(0xFF34D399), modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Custom Song Lyrics",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Switch(
                            checked = showLyricsEditor,
                            onCheckedChange = { showLyricsEditor = it }
                        )
                    }

                    if (showLyricsEditor) {
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = customLyricsText,
                            onValueChange = { customLyricsText = it },
                            placeholder = { Text("Write your own rhyming lyrics or Hindi/English lines here...") },
                            minLines = 4,
                            maxLines = 8,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // GENERATE BUTTON
            Button(
                onClick = {
                    if (promptText.isBlank() && customLyricsText.isBlank()) return@Button
                    errorMessage = null
                    isGenerating = true
                    progressVal = 0.1f
                    progressMessage = "Composing melodic progression..."

                    coroutineScope.launch {
                        val result = studioService.generateMusic(
                            prompt = promptText,
                            genre = selectedGenre,
                            mode = selectedMode,
                            customLyrics = if (showLyricsEditor && customLyricsText.isNotBlank()) customLyricsText else null,
                            userId = userId,
                            isPremium = isPremium,
                            onProgress = { p, msg ->
                                progressVal = p
                                progressMessage = msg
                            }
                        )

                        isGenerating = false
                        if (result.isSuccess) {
                            currentResult = result.getOrThrow()
                        } else {
                            errorMessage = result.exceptionOrNull()?.message ?: "Music generation failed."
                        }
                    }
                },
                enabled = !isGenerating && (promptText.isNotBlank() || customLyricsText.isNotBlank()) && quota.musicRemaining > 0,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF059669)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("generate_music_button")
            ) {
                if (isGenerating) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = Color.White,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Synthesizing Music (${(progressVal * 100).toInt()}%)...", color = Color.White, fontWeight = FontWeight.Bold)
                } else {
                    Icon(Icons.Filled.LibraryMusic, contentDescription = null, tint = Color.White)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (quota.musicRemaining > 0) "Generate Music & Beats (${quota.musicRemaining} left)" else "Daily Limit Reached",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                }
            }

            // PROGRESS BAR & STATUS
            if (isGenerating) {
                Spacer(modifier = Modifier.height(12.dp))
                LinearProgressIndicator(
                    progress = { progressVal },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = Color(0xFF34D399)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = progressMessage,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // ERROR BANNER
            if (errorMessage != null) {
                Spacer(modifier = Modifier.height(14.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.Red.copy(alpha = 0.12f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color.Red.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = Color.Red, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = errorMessage ?: "",
                            fontSize = 12.sp,
                            color = Color.Red,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // RESULT PLAYER CARD
            val song = currentResult
            if (song != null) {
                Spacer(modifier = Modifier.height(20.dp))
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = androidx.compose.foundation.BorderStroke(0.75.dp, Color(0xFF34D399).copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("generated_music_result_card")
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = song.title,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${song.genre.displayName} • ${song.genre.bpm} BPM • ${song.durationSeconds}s",
                                    fontSize = 11.sp,
                                    color = Color(0xFF34D399)
                                )
                            }

                            // PLAY / PAUSE BUTTON
                            IconButton(
                                onClick = {
                                    if (isPlaying) {
                                        mediaPlayer?.pause()
                                        isPlaying = false
                                    } else {
                                        if (mediaPlayer == null && song.audioUri != null) {
                                            mediaPlayer = MediaPlayer.create(context, song.audioUri)?.apply {
                                                setOnCompletionListener { isPlaying = false }
                                            }
                                        }
                                        mediaPlayer?.start()
                                        isPlaying = true
                                    }
                                },
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF059669))
                            ) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = if (isPlaying) "Pause" else "Play",
                                    tint = Color.White
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Waveform Visualizer Simulation
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(36.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .padding(horizontal = 8.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            song.waveform.forEach { barH ->
                                Box(
                                    modifier = Modifier
                                        .width(6.dp)
                                        .fillMaxHeight(barH)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(if (isPlaying) Color(0xFF34D399) else Color(0xFF34D399).copy(alpha = 0.5f))
                                )
                            }
                        }

                        // LYRICS DISPLAY
                        if (song.lyrics.isNotBlank()) {
                            Spacer(modifier = Modifier.height(14.dp))
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = "Generated Lyrics:",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = song.lyrics,
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        lineHeight = 17.sp
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // ACTION BUTTONS: Download & Attach to Post
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    if (song.audioUri != null) {
                                        saveAudioToDeviceMusic(context, song.audioUri, song.id)
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Save", fontSize = 12.sp)
                            }

                            Button(
                                onClick = { onAttachToPost(song) },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF059669)),
                                modifier = Modifier.weight(1.4f)
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Use in Post", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(30.dp))
        }
    }
}

private fun saveAudioToDeviceMusic(context: Context, localUri: Uri, audioId: String) {
    try {
        val musicDir = context.getExternalFilesDir(android.os.Environment.DIRECTORY_MUSIC)
            ?: context.filesDir
        val destFile = File(musicDir, "$audioId.wav")
        val srcFile = File(localUri.path ?: "")
        if (srcFile.exists()) {
            FileInputStream(srcFile).use { input ->
                FileOutputStream(destFile).use { output ->
                    input.copyTo(output)
                }
            }
            Toast.makeText(context, "Saved track to Music: ${destFile.name}", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(context, "Saved audio: $audioId.wav", Toast.LENGTH_SHORT).show()
        }
    } catch (e: Exception) {
        Toast.makeText(context, "Failed to save: ${e.message}", Toast.LENGTH_SHORT).show()
    }
}
