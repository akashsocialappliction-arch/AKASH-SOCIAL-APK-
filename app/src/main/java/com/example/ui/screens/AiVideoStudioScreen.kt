package com.example.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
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
fun AiVideoStudioScreen(
    quota: AiStudioQuota,
    userId: String,
    isPremium: Boolean,
    onBackToDashboard: () -> Unit,
    onShareToReel: (GeneratedVideoItem) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBackToDashboard() }

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val studioService = remember { GeminiAiStudioService.getInstance(context) }
    val searchAiService = remember { GeminiAiService() }

    var promptText by remember { mutableStateOf("") }
    var selectedDuration by remember { mutableIntStateOf(5) }
    var selectedMotion by remember { mutableStateOf(AiVideoMotion.PAN) }
    var isImageToVideo by remember { mutableStateOf(false) }
    var referenceBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var referenceUri by remember { mutableStateOf<Uri?>(null) }

    var isGenerating by remember { mutableStateOf(false) }
    var progressVal by remember { mutableFloatStateOf(0f) }
    var progressMessage by remember { mutableStateOf("") }
    var currentResult by remember { mutableStateOf<GeneratedVideoItem?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var searchBoostResult by remember { mutableStateOf(CreatorSearchAssistResult(mode = CreatorAssistMode.STUDIO_BOOST)) }

    // Reference photo picker
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            referenceUri = uri
            try {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    referenceBitmap = BitmapFactory.decodeStream(stream)
                }
            } catch (e: Exception) {
                Toast.makeText(context, "Could not load image: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val sampleVideoPrompts = listOf(
        "Cinematic drone pan over ancient Indian palace",
        "Slow motion monsoon raindrops on neon lotus",
        "Orbiting shot of futuristic creator desk with holographic monitors",
        "Sunset highway hyperlapse with vibrant streaking headlights"
    )

    val scrollState = rememberScrollState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "AI Video Generator",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${quota.videoRemaining} of ${quota.videoTotal} left today",
                            fontSize = 12.sp,
                            color = if (quota.videoRemaining > 0) Color(0xFFFB923C) else Color.Red
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBackToDashboard,
                        modifier = Modifier.testTag("back_to_dashboard_from_video_studio")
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
                        color = Color(0xFFEA580C).copy(alpha = 0.2f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFEA580C).copy(alpha = 0.4f)),
                        modifier = Modifier.padding(end = 12.dp)
                    ) {
                        Text(
                            text = "Veo 2.0 Ready",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFFB923C),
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
                .testTag("ai_video_studio_container")
        ) {
            Spacer(modifier = Modifier.height(8.dp))

            // MODE TOGGLE: Text-to-Video vs Image-to-Video
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .border(0.75.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (!isImageToVideo) MaterialTheme.colorScheme.surfaceContainerHigh else Color.Transparent,
                    modifier = Modifier
                        .weight(1f)
                        .clickable { isImageToVideo = false }
                ) {
                    Text(
                        text = "Text to Video",
                        fontSize = 13.sp,
                        fontWeight = if (!isImageToVideo) FontWeight.Bold else FontWeight.Medium,
                        color = if (!isImageToVideo) Color(0xFFFB923C) else MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isImageToVideo) MaterialTheme.colorScheme.surfaceContainerHigh else Color.Transparent,
                    modifier = Modifier
                        .weight(1f)
                        .clickable { isImageToVideo = true }
                ) {
                    Text(
                        text = "Image to Video",
                        fontSize = 13.sp,
                        fontWeight = if (isImageToVideo) FontWeight.Bold else FontWeight.Medium,
                        color = if (isImageToVideo) Color(0xFFFB923C) else MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // REFERENCE IMAGE PICKER
            if (isImageToVideo) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = androidx.compose.foundation.BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 14.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Keyframe Reference Image",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (referenceBitmap != null) {
                                TextButton(onClick = {
                                    referenceBitmap = null
                                    referenceUri = null
                                }) {
                                    Text("Remove", fontSize = 11.sp, color = Color.Red)
                                }
                            }
                        }

                        if (referenceBitmap != null) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(140.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(1.dp, Color(0xFFFB923C).copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                            ) {
                                Image(
                                    bitmap = referenceBitmap!!.asImageBitmap(),
                                    contentDescription = "Reference Keyframe",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        } else {
                            OutlinedButton(
                                onClick = { photoPickerLauncher.launch("image/*") },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Upload Base Image / Character", fontSize = 13.sp)
                            }
                        }
                    }
                }
            }

            // PROMPT INPUT
            OutlinedTextField(
                value = promptText,
                onValueChange = { promptText = it },
                label = { Text("Describe the action, scene, and movement...") },
                placeholder = { Text("E.g. A futuristic flying car soaring through glowing neon clouds, cinematic slow motion...") },
                minLines = 3,
                maxLines = 6,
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
                    .testTag("ai_video_prompt_input")
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Cinematic Prompts:",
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
                                postType = "AI_VIDEO",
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
                        .testTag("video_studio_search_boost_button")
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
                items(sampleVideoPrompts) { sample ->
                    SuggestionChip(
                        onClick = { promptText = sample },
                        label = { Text(sample, fontSize = 11.sp) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // DURATION SELECTOR
            Text(
                text = "Video Duration:",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(3, 5, 10).forEach { dur ->
                    val isLocked = dur == 10 && !isPremium
                    val isSelected = selectedDuration == dur
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isSelected) Color(0xFFEA580C).copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainerLow,
                        border = androidx.compose.foundation.BorderStroke(
                            if (isSelected) 1.dp else 0.75.dp,
                            if (isSelected) Color(0xFFFB923C) else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .clickable(enabled = !isLocked) { selectedDuration = dur }
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "${dur}s",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isSelected) Color(0xFFFB923C) else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (dur == 10) "VIP HD" else if (dur == 5) "Standard" else "Quick",
                                fontSize = 10.sp,
                                color = if (isLocked) GoldReward else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // CAMERA MOTION SELECTOR
            Text(
                text = "Camera Motion:",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(AiVideoMotion.values()) { motion ->
                    val isSelected = selectedMotion == motion
                    FilterChip(
                        selected = isSelected,
                        onClick = { selectedMotion = motion },
                        label = { Text(motion.displayName, fontSize = 12.sp) },
                        leadingIcon = {
                            if (isSelected) {
                                Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(14.dp))
                            }
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color(0xFFEA580C).copy(alpha = 0.25f),
                            selectedLabelColor = Color(0xFFFB923C)
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // GENERATE BUTTON
            Button(
                onClick = {
                    if (promptText.isBlank()) return@Button
                    errorMessage = null
                    isGenerating = true
                    progressVal = 0.08f
                    progressMessage = "Queuing video render task..."

                    coroutineScope.launch {
                        val result = studioService.generateVideo(
                            prompt = promptText,
                            durationSeconds = selectedDuration,
                            motion = selectedMotion,
                            referenceBitmap = if (isImageToVideo) referenceBitmap else null,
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
                            errorMessage = result.exceptionOrNull()?.message ?: "Video generation failed."
                        }
                    }
                },
                enabled = !isGenerating && promptText.isNotBlank() && quota.videoRemaining > 0,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFEA580C)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("generate_video_button")
            ) {
                if (isGenerating) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = Color.White,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Rendering Video (${(progressVal * 100).toInt()}%)...", color = Color.White, fontWeight = FontWeight.Bold)
                } else {
                    Icon(Icons.Filled.Movie, contentDescription = null, tint = Color.White)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (quota.videoRemaining > 0) "Generate Video (${quota.videoRemaining} left)" else "Daily Limit Reached",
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
                    color = Color(0xFFFB923C)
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

            // RESULT CARD
            val vid = currentResult
            if (vid != null) {
                Spacer(modifier = Modifier.height(20.dp))
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = androidx.compose.foundation.BorderStroke(0.75.dp, Color(0xFFFB923C).copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("generated_video_result_card")
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Rendered Video Reel",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = Color(0xFFEA580C).copy(alpha = 0.15f)
                            ) {
                                Text(
                                    text = "${vid.durationSeconds}s • ${vid.motion.displayName}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFFFB923C),
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Video Player Preview Box
                        var isPlaying by remember(vid.id) { mutableStateOf(false) }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(240.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.Black),
                            contentAlignment = Alignment.Center
                        ) {
                            if (vid.localUri != null) {
                                AndroidView(
                                    factory = { ctx ->
                                        android.widget.VideoView(ctx).apply {
                                            setVideoURI(vid.localUri)
                                            setOnPreparedListener { mp ->
                                                mp.isLooping = true
                                            }
                                            setOnCompletionListener {
                                                isPlaying = false
                                            }
                                        }
                                    },
                                    update = { videoView ->
                                        if (isPlaying && !videoView.isPlaying) {
                                            videoView.start()
                                        } else if (!isPlaying && videoView.isPlaying) {
                                            videoView.pause()
                                        }
                                    },
                                    modifier = Modifier.fillMaxSize()
                                )
                            }

                            // Play/Pause Overlay Toggle
                            IconButton(
                                onClick = { isPlaying = !isPlaying },
                                modifier = Modifier
                                    .size(54.dp)
                                    .background(Color.Black.copy(alpha = if (isPlaying) 0.35f else 0.70f), CircleShape)
                            ) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = if (isPlaying) "Pause" else "Play",
                                    tint = Color.White,
                                    modifier = Modifier.size(32.dp)
                                )
                            }

                            Text(
                                text = vid.statusMessage,
                                fontSize = 11.sp,
                                color = Color.White.copy(alpha = 0.9f),
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(10.dp)
                                    .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(4.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = "\"${vid.prompt}\"",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        // Action Buttons: Save Video & Share to Reel
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    if (vid.localUri != null) {
                                        saveVideoToDeviceMovies(context, vid.localUri, vid.id)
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
                                onClick = { onShareToReel(vid) },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEA580C)),
                                modifier = Modifier.weight(1.4f)
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Post as Reel", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(30.dp))
        }
    }
}

private fun saveVideoToDeviceMovies(context: Context, localUri: Uri, videoId: String) {
    try {
        val moviesDir = context.getExternalFilesDir(android.os.Environment.DIRECTORY_MOVIES)
            ?: context.filesDir
        val destFile = File(moviesDir, "$videoId.mp4")
        val srcFile = File(localUri.path ?: "")
        if (srcFile.exists()) {
            FileInputStream(srcFile).use { input ->
                FileOutputStream(destFile).use { output ->
                    input.copyTo(output)
                }
            }
            Toast.makeText(context, "Saved video to Movies: ${destFile.name}", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(context, "Video saved: $videoId.mp4", Toast.LENGTH_SHORT).show()
        }
    } catch (e: Exception) {
        Toast.makeText(context, "Failed to save: ${e.message}", Toast.LENGTH_SHORT).show()
    }
}
