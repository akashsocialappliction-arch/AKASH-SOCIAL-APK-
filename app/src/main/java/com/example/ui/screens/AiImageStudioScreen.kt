package com.example.ui.screens

import android.content.Context
import android.content.Intent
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ai.GeminiAiService
import com.example.ai.GeminiAiStudioService
import com.example.model.AiAspectRatio
import com.example.model.AiImageStyle
import com.example.model.AiStudioQuota
import com.example.model.CreatorAssistMode
import com.example.model.CreatorSearchAssistResult
import com.example.model.GeneratedImageItem
import com.example.ui.components.SearchGroundingAttributionSection
import com.example.ui.theme.*
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiImageStudioScreen(
    quota: AiStudioQuota,
    userId: String,
    isPremium: Boolean,
    onBackToDashboard: () -> Unit,
    onShareToPost: (GeneratedImageItem) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBackToDashboard() }

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val studioService = remember { GeminiAiStudioService.getInstance(context) }
    val searchAiService = remember { GeminiAiService() }

    var promptText by remember { mutableStateOf("") }
    var selectedStyle by remember { mutableStateOf(AiImageStyle.REALISTIC) }
    var selectedAspectRatio by remember { mutableStateOf(AiAspectRatio.SQUARE_1_1) }
    var isImageToImage by remember { mutableStateOf(false) }
    var referenceBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var referenceUri by remember { mutableStateOf<Uri?>(null) }

    var isGenerating by remember { mutableStateOf(false) }
    var progressVal by remember { mutableFloatStateOf(0f) }
    var progressMessage by remember { mutableStateOf("") }
    var currentResult by remember { mutableStateOf<GeneratedImageItem?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var searchBoostResult by remember { mutableStateOf(CreatorSearchAssistResult(mode = CreatorAssistMode.STUDIO_BOOST)) }

    // History of generated items in session
    val historyItems = remember { mutableStateListOf<GeneratedImageItem>() }

    // Android Photo Picker for Reference Image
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

    val samplePrompts = listOf(
        "Golden Hour Temple in 3D",
        "Cyberpunk Mumbai Neon City",
        "Anime Creator in Starlight Studio",
        "Futuristic Nagod Starlight Skyline",
        "Majestic Royal Bengal Tiger in Monsoon",
        "Minimalist Scandinavian Studio Interior"
    )

    val scrollState = rememberScrollState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "AI Image Generator",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${quota.imageRemaining} of ${quota.imageTotal} left today",
                            fontSize = 12.sp,
                            color = if (quota.imageRemaining > 0) ReachCyanGlow else Color.Red
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBackToDashboard,
                        modifier = Modifier.testTag("back_to_dashboard_from_image_studio")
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
                        color = Color(0xFF8B5CF6).copy(alpha = 0.2f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF8B5CF6).copy(alpha = 0.4f)),
                        modifier = Modifier.padding(end = 12.dp)
                    ) {
                        Text(
                            text = "Imagen 3",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFA78BFA),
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
                .testTag("ai_image_studio_container")
        ) {
            Spacer(modifier = Modifier.height(8.dp))

            // MODE SELECTOR: TEXT-TO-IMAGE vs IMAGE-TO-IMAGE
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
                    color = if (!isImageToImage) MaterialTheme.colorScheme.surfaceContainerHigh else Color.Transparent,
                    modifier = Modifier
                        .weight(1f)
                        .clickable { isImageToImage = false }
                        .testTag("tab_text_to_image")
                ) {
                    Text(
                        text = "Text to Image",
                        fontSize = 13.sp,
                        fontWeight = if (!isImageToImage) FontWeight.Bold else FontWeight.Medium,
                        color = if (!isImageToImage) ReachCyanGlow else MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isImageToImage) MaterialTheme.colorScheme.surfaceContainerHigh else Color.Transparent,
                    modifier = Modifier
                        .weight(1f)
                        .clickable { isImageToImage = true }
                        .testTag("tab_image_to_image")
                ) {
                    Text(
                        text = "Image to Image",
                        fontSize = 13.sp,
                        fontWeight = if (isImageToImage) FontWeight.Bold else FontWeight.Medium,
                        color = if (isImageToImage) ReachCyanGlow else MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // REFERENCE IMAGE PICKER (FOR IMAGE-TO-IMAGE)
            if (isImageToImage) {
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
                                text = "Reference Image",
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
                                    .border(1.dp, ReachCyanGlow.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                            ) {
                                Image(
                                    bitmap = referenceBitmap!!.asImageBitmap(),
                                    contentDescription = "Reference Image",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        } else {
                            OutlinedButton(
                                onClick = { photoPickerLauncher.launch("image/*") },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("upload_reference_image_button")
                            ) {
                                Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Upload Reference Photo", fontSize = 13.sp)
                            }
                        }
                    }
                }
            }

            // PROMPT INPUT
            OutlinedTextField(
                value = promptText,
                onValueChange = { promptText = it },
                label = { Text("Describe the image you want to create...") },
                placeholder = { Text("E.g. A serene mountain monastery at sunrise, hyper-realistic, golden light rays...") },
                minLines = 3,
                maxLines = 6,
                trailingIcon = {
                    if (promptText.isNotBlank()) {
                        IconButton(onClick = { promptText = "" }) {
                            Icon(Icons.Filled.Clear, contentDescription = "Clear Prompt")
                        }
                    }
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ai_image_prompt_input")
            )

            Spacer(modifier = Modifier.height(10.dp))

            // GOOGLE SEARCH CONTEXT BOOST FOR REALISTIC DETAILS
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Ideas to Try:",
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
                                postType = "AI_IMAGE",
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
                        .testTag("image_studio_search_boost_button")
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
                items(samplePrompts) { sample ->
                    SuggestionChip(
                        onClick = { promptText = sample },
                        label = { Text(sample, fontSize = 11.sp) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // STYLE PICKER (6 Styles)
            Text(
                text = "Visual Style:",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(AiImageStyle.values()) { style ->
                    val isSelected = selectedStyle == style
                    FilterChip(
                        selected = isSelected,
                        onClick = { selectedStyle = style },
                        label = { Text(style.displayName, fontSize = 12.sp, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal) },
                        leadingIcon = {
                            if (isSelected) {
                                Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(14.dp))
                            }
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color(0xFF8B5CF6).copy(alpha = 0.25f),
                            selectedLabelColor = Color(0xFFA78BFA)
                        ),
                        modifier = Modifier.testTag("chip_style_${style.name}")
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // ASPECT RATIO PICKER
            Text(
                text = "Aspect Ratio:",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AiAspectRatio.values().forEach { ratio ->
                    val isSelected = selectedAspectRatio == ratio
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isSelected) ReachCyanGlow.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainerLow,
                        border = androidx.compose.foundation.BorderStroke(
                            if (isSelected) 1.dp else 0.75.dp,
                            if (isSelected) ReachCyanGlow else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .clickable { selectedAspectRatio = ratio }
                            .testTag("ratio_${ratio.name}")
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = ratio.ratioLabel,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isSelected) ReachCyanGlow else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = ratio.displayName.split(" ").getOrNull(1) ?: "",
                                fontSize = 9.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // GENERATE BUTTON
            Button(
                onClick = {
                    if (promptText.isBlank()) return@Button
                    errorMessage = null
                    isGenerating = true
                    progressVal = 0.05f
                    progressMessage = "Starting AI Image generation..."

                    coroutineScope.launch {
                        val result = studioService.generateImage(
                            prompt = promptText,
                            style = selectedStyle,
                            aspectRatio = selectedAspectRatio,
                            referenceBitmap = if (isImageToImage) referenceBitmap else null,
                            userId = userId,
                            isPremium = isPremium,
                            onProgress = { p, msg ->
                                progressVal = p
                                progressMessage = msg
                            }
                        )

                        isGenerating = false
                        if (result.isSuccess) {
                            val item = result.getOrThrow()
                            currentResult = item
                            historyItems.add(0, item)
                        } else {
                            errorMessage = result.exceptionOrNull()?.message ?: "Generation failed."
                        }
                    }
                },
                enabled = !isGenerating && promptText.isNotBlank() && quota.imageRemaining > 0,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF8B5CF6)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("generate_image_button")
            ) {
                if (isGenerating) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = Color.White,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Creating (${(progressVal * 100).toInt()}%)...", color = Color.White, fontWeight = FontWeight.Bold)
                } else {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = Color.White)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (quota.imageRemaining > 0) "Generate Artwork (${quota.imageRemaining} left)" else "Daily Limit Reached",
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
                    color = Color(0xFF8B5CF6)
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
            val resultItem = currentResult
            if (resultItem != null) {
                Spacer(modifier = Modifier.height(20.dp))
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = androidx.compose.foundation.BorderStroke(0.75.dp, ReachCyanGlow.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("generated_image_result_card")
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Generated Masterpiece",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = ReachCyanGlow.copy(alpha = 0.15f)
                            ) {
                                Text(
                                    text = "${resultItem.style.displayName} • ${resultItem.aspectRatio.ratioLabel}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = ReachCyanGlow,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // IMAGE DISPLAY
                        val bmp = resultItem.bitmap
                        if (bmp != null) {
                            val aspect = resultItem.aspectRatio.widthFactor / resultItem.aspectRatio.heightFactor
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(aspect.coerceIn(0.56f, 1.77f))
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color.Black)
                            ) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = resultItem.prompt,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = "\"${resultItem.prompt}\"",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        // ACTION BUTTONS: Download, Share to Post, Regenerate
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    if (resultItem.bitmap != null) {
                                        saveImageToPicturesGallery(context, resultItem.bitmap, resultItem.id)
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("download_image_button")
                            ) {
                                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Save", fontSize = 12.sp)
                            }

                            Button(
                                onClick = { onShareToPost(resultItem) },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = ReachCyan),
                                modifier = Modifier
                                    .weight(1.4f)
                                    .testTag("share_image_to_post_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Post to Feed", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.Black)
                            }
                        }
                    }
                }
            }

            // CREATION HISTORY
            if (historyItems.size > 1) {
                Spacer(modifier = Modifier.height(24.dp))
                Text(
                    text = "Recent Creations in Session",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(historyItems) { item ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
                            modifier = Modifier
                                .size(90.dp)
                                .clickable { currentResult = item }
                        ) {
                            if (item.bitmap != null) {
                                Image(
                                    bitmap = item.bitmap.asImageBitmap(),
                                    contentDescription = item.prompt,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(30.dp))
        }
    }
}

private fun saveImageToPicturesGallery(context: Context, bitmap: Bitmap, imageId: String) {
    try {
        val picturesDir = context.getExternalFilesDir(android.os.Environment.DIRECTORY_PICTURES)
            ?: context.filesDir
        val file = File(picturesDir, "$imageId.jpg")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 95, out)
        }
        Toast.makeText(context, "Saved to device: ${file.name}", Toast.LENGTH_SHORT).show()
    } catch (e: Exception) {
        Toast.makeText(context, "Failed to save image: ${e.message}", Toast.LENGTH_SHORT).show()
    }
}
