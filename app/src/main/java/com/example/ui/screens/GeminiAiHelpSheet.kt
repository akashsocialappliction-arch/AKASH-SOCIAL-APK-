package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.AiChatMessage
import com.example.ai.AiStudioQuotaManager
import com.example.model.*
import com.example.ui.theme.*

/**
 * AKASH AI — Super Studio & Smart AI Companion.
 * Rich, responsive AI suite supporting:
 * - 4-Card Hero Dashboard: Agent Chat, Image Studio, Video Studio, Music Studio
 * - Real Google Gemini assistant with search grounding & source citations
 * - AI Image Generator with 6 styles, aspect ratios, reference images & instant feed sharing
 * - AI Video Generator with motion vectors, duration control & reel sharing
 * - AI Music Generator with 15 genres, original compositions, custom lyrics & audio trimming
 * - Daily generation limits for Free and VIP Premium users
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GeminiAiHelpSheet(
    messages: List<AiChatMessage>,
    isThinking: Boolean,
    isMaximized: Boolean = false,
    isGroundingEnabled: Boolean = true,
    userId: String = "user_akash_dev",
    isPremium: Boolean = false,
    onSendMessage: (String) -> Unit,
    onRetry: ((String) -> Unit)? = null,
    onClearChat: (() -> Unit)? = null,
    onToggleMaximize: (() -> Unit)? = null,
    onToggleGrounding: ((Boolean) -> Unit)? = null,
    onShareImageToPost: ((GeneratedImageItem) -> Unit)? = null,
    onShareVideoToReel: ((GeneratedVideoItem) -> Unit)? = null,
    onAttachMusicToPost: ((GeneratedMusicItem) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val quotaManager = remember { AiStudioQuotaManager.getInstance(context) }
    val quota by quotaManager.currentQuota.collectAsState()
    var currentDestination by remember { mutableStateOf(AkashAiDestination.DASHBOARD) }

    LaunchedEffect(userId, isPremium) {
        quotaManager.refreshQuota(userId, isPremium)
    }

    val studioContent: @Composable (Boolean) -> Unit = { isMax ->
        when (currentDestination) {
            AkashAiDestination.DASHBOARD -> {
                AkashAiDashboardScreen(
                    quota = quota,
                    userId = userId,
                    isPremium = isPremium,
                    onOpenChat = { currentDestination = AkashAiDestination.AGENT_CHAT },
                    onOpenImageStudio = { currentDestination = AkashAiDestination.IMAGE_STUDIO },
                    onOpenVideoStudio = { currentDestination = AkashAiDestination.VIDEO_STUDIO },
                    onOpenMusicStudio = { currentDestination = AkashAiDestination.MUSIC_STUDIO },
                    onClose = onDismiss
                )
            }
            AkashAiDestination.AGENT_CHAT -> {
                AkashAiChatContent(
                    messages = messages,
                    isThinking = isThinking,
                    isMaximized = isMax,
                    isGroundingEnabled = isGroundingEnabled,
                    onSendMessage = onSendMessage,
                    onRetry = onRetry,
                    onClearChat = onClearChat,
                    onToggleMaximize = onToggleMaximize,
                    onToggleGrounding = onToggleGrounding,
                    onBackToDashboard = { currentDestination = AkashAiDestination.DASHBOARD },
                    onDismiss = onDismiss
                )
            }
            AkashAiDestination.IMAGE_STUDIO -> {
                AiImageStudioScreen(
                    quota = quota,
                    userId = userId,
                    isPremium = isPremium,
                    onBackToDashboard = { currentDestination = AkashAiDestination.DASHBOARD },
                    onShareToPost = { img ->
                        onShareImageToPost?.invoke(img)
                        onDismiss()
                    }
                )
            }
            AkashAiDestination.VIDEO_STUDIO -> {
                AiVideoStudioScreen(
                    quota = quota,
                    userId = userId,
                    isPremium = isPremium,
                    onBackToDashboard = { currentDestination = AkashAiDestination.DASHBOARD },
                    onShareToReel = { vid ->
                        onShareVideoToReel?.invoke(vid)
                        onDismiss()
                    }
                )
            }
            AkashAiDestination.MUSIC_STUDIO -> {
                AiMusicStudioScreen(
                    quota = quota,
                    userId = userId,
                    isPremium = isPremium,
                    onBackToDashboard = { currentDestination = AkashAiDestination.DASHBOARD },
                    onAttachToPost = { mus ->
                        onAttachMusicToPost?.invoke(mus)
                        onDismiss()
                    }
                )
            }
        }
    }

    if (isMaximized || currentDestination != AkashAiDestination.AGENT_CHAT) {
        Dialog(
            onDismissRequest = onDismiss,
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("akash_ai_fullscreen_dialog"),
                color = MaterialTheme.colorScheme.surface
            ) {
                studioContent(true)
            }
        }
    } else {
        ModalBottomSheet(
            onDismissRequest = onDismiss,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.testTag("gemini_ai_help_bottom_sheet")
        ) {
            studioContent(false)
        }
    }
}

@Composable
private fun AkashAiChatContent(
    messages: List<AiChatMessage>,
    isThinking: Boolean,
    isMaximized: Boolean,
    isGroundingEnabled: Boolean,
    onSendMessage: (String) -> Unit,
    onRetry: ((String) -> Unit)?,
    onClearChat: (() -> Unit)?,
    onToggleMaximize: (() -> Unit)?,
    onToggleGrounding: ((Boolean) -> Unit)?,
    onBackToDashboard: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var inputText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    val suggestedPrompts = remember {
        listOf(
            "Explain quantum computing in simple words",
            "Kya haal hai? Aaj ka din kaisa chal raha hai?",
            "Write 3 viral Reel captions for photography",
            "Who won the latest cricket match?",
            "Step-by-step calculus integration guide",
            "How do Fans and Friends work on AKASH SOCIAL?"
        )
    }

    LaunchedEffect(messages.size, isThinking) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    BackHandler {
        if (onBackToDashboard != null) {
            onBackToDashboard()
        } else if (isMaximized && onToggleMaximize != null) {
            onToggleMaximize()
        } else {
            onDismiss()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (isMaximized) Modifier.fillMaxHeight().padding(top = 28.dp)
                else Modifier.fillMaxHeight(0.85f)
            )
            .padding(horizontal = 16.dp)
            .padding(bottom = 16.dp)
    ) {
        // --- Header ---
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                if (onBackToDashboard != null) {
                    IconButton(
                        onClick = onBackToDashboard,
                        modifier = Modifier.testTag("chat_back_to_dashboard_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to Dashboard",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                }

                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(
                            brush = Brush.linearGradient(
                                listOf(StarPrimary, ReachCyan)
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = "AKASH AI",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "AKASH AI",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = ReachCyan.copy(alpha = 0.18f)
                        ) {
                            Text(
                                text = if (isGroundingEnabled) "Gemini + Search" else "Gemini Direct",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = ReachCyanGlow,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = "Your Smart AI Companion",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Top Control Action Buttons
            Row(verticalAlignment = Alignment.CenterVertically) {
                // New Chat Button
                IconButton(
                    onClick = { onClearChat?.invoke() },
                    modifier = Modifier.testTag("ai_clear_chat_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = "New Chat",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Maximize / Minimize Full-Screen
                if (onToggleMaximize != null) {
                    IconButton(
                        onClick = onToggleMaximize,
                        modifier = Modifier.testTag("ai_toggle_maximize_button")
                    ) {
                        Icon(
                            imageVector = if (isMaximized) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                            contentDescription = if (isMaximized) "Compact View" else "Maximize View",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Close Button
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("ai_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close AKASH AI",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(modifier = Modifier.height(8.dp))

        // Grounding Mode Toggle Banner
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = androidx.compose.foundation.BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (isGroundingEnabled) Icons.Filled.TravelExplore else Icons.Filled.Psychology,
                        contentDescription = null,
                        tint = if (isGroundingEnabled) ReachCyanGlow else StarPrimaryLight,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isGroundingEnabled) "Google Search Grounding: Active" else "General Knowledge: Fast Mode",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                if (onToggleGrounding != null) {
                    Switch(
                        checked = isGroundingEnabled,
                        onCheckedChange = onToggleGrounding,
                        modifier = Modifier.testTag("ai_grounding_switch")
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Quick Topic Suggestion Chips
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(suggestedPrompts) { prompt ->
                SuggestionChip(
                    onClick = { if (!isThinking) onSendMessage(prompt) },
                    enabled = !isThinking,
                    label = { Text(prompt, fontSize = 11.5.sp) },
                    colors = SuggestionChipDefaults.suggestionChipColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    ),
                    modifier = Modifier.testTag("suggested_chip_$prompt")
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // --- Chat Messages List ---
        LazyColumn(
            state = listState,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            items(messages, key = { it.id }) { msg ->
                AkashAiChatBubble(
                    message = msg,
                    isThinking = isThinking,
                    onRetry = onRetry,
                    onCopy = { text ->
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("AKASH AI Answer", text))
                        Toast.makeText(context, "Copied to clipboard!", Toast.LENGTH_SHORT).show()
                    },
                    onOpenUrl = { url ->
                        try {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                            context.startActivity(intent)
                        } catch (_: Exception) {
                            Toast.makeText(context, "Unable to open link", Toast.LENGTH_SHORT).show()
                        }
                    }
                )
            }

            if (isThinking) {
                item {
                    AiThinkingIndicator(isGroundingEnabled = isGroundingEnabled)
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // --- Input Bar ---
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = androidx.compose.foundation.BorderStroke(
                0.75.dp,
                if (isThinking) ReachCyanGlow.copy(alpha = 0.6f) else MaterialTheme.colorScheme.outlineVariant
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = {
                        Text(
                            text = "Ask AKASH AI in English, Hindi, Hinglish...",
                            fontSize = 12.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            if (inputText.isNotBlank() && !isThinking) {
                                val text = inputText
                                inputText = ""
                                onSendMessage(text)
                            }
                        }
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ai_question_input"),
                    singleLine = true
                )

                IconButton(
                    onClick = {
                        if (inputText.isNotBlank() && !isThinking) {
                            val text = inputText
                            inputText = ""
                            onSendMessage(text)
                        }
                    },
                    enabled = inputText.isNotBlank() && !isThinking,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(if (inputText.isNotBlank()) StarPrimary else Color.Gray.copy(alpha = 0.4f))
                        .testTag("ai_send_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Send",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Privacy & Integrity Notice
        Text(
            text = "AKASH AI respects your privacy. Messages are private and never shared with other users.",
            fontSize = 10.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )
    }
}

@Composable
fun AkashAiChatBubble(
    message: AiChatMessage,
    isThinking: Boolean = false,
    onRetry: ((String) -> Unit)?,
    onCopy: (String) -> Unit,
    onOpenUrl: (String) -> Unit
) {
    val isUser = message.isUser
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        if (!isUser) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(StarPrimary.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.AutoAwesome,
                    contentDescription = null,
                    tint = StarPrimaryLight,
                    modifier = Modifier.size(16.dp)
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
        }

        Surface(
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = if (isUser) 16.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 16.dp
            ),
            color = when {
                isUser -> StarPrimary
                message.isError -> MaterialTheme.colorScheme.errorContainer
                else -> MaterialTheme.colorScheme.surfaceContainerHigh
            },
            border = if (!isUser && !message.isError) {
                androidx.compose.foundation.BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant)
            } else null,
            modifier = Modifier.widthIn(max = 330.dp)
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                // Grounding Badge Indicator
                if (!isUser && message.isGrounded) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = ReachCyan.copy(alpha = 0.15f),
                        modifier = Modifier.padding(bottom = 6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = ReachCyanGlow,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Grounded with Google Search",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = ReachCyanGlow
                            )
                        }
                    }
                }

                // Message Text
                Text(
                    text = message.text,
                    fontSize = 13.5.sp,
                    color = when {
                        isUser -> Color.White
                        message.isError -> MaterialTheme.colorScheme.onErrorContainer
                        else -> MaterialTheme.colorScheme.onSurface
                    },
                    lineHeight = 19.sp
                )

                // Source Citations Links
                if (!isUser && message.sources.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Sources & References:",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = ReachCyanGlow
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        message.sources.forEachIndexed { idx, source ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.6f))
                                    .clickable { onOpenUrl(source.url) }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                    contentDescription = "Open Source",
                                    tint = ReachCyanGlow,
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "[${idx + 1}] ${source.title}",
                                    fontSize = 10.5.sp,
                                    color = ReachCyanGlow,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                // Footer Row: Timestamp + Copy + Retry
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!isUser) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            // Copy Action
                            IconButton(
                                onClick = { onCopy(message.text) },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ContentCopy,
                                    contentDescription = "Copy Response",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp)
                                )
                            }

                            // Retry Action if Failed
                            if (message.canRetry && message.failedQuery != null && onRetry != null) {
                                Spacer(modifier = Modifier.width(4.dp))
                                TextButton(
                                    onClick = { if (!isThinking) onRetry(message.failedQuery) },
                                    enabled = !isThinking,
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                    modifier = Modifier.height(24.dp)
                                ) {
                                    Icon(Icons.Filled.Refresh, contentDescription = "Retry", modifier = Modifier.size(12.dp))
                                    Spacer(modifier = Modifier.width(2.dp))
                                    Text("Retry", fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    } else {
                        Spacer(modifier = Modifier.width(1.dp))
                    }

                    Text(
                        text = message.timestampText,
                        fontSize = 9.5.sp,
                        color = if (isUser) Color.White.copy(alpha = 0.7f) else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun AiThinkingIndicator(
    isGroundingEnabled: Boolean,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "dots_transition")
    val dot1Alpha by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(600, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dot1"
    )
    val dot2Alpha by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(600, delayMillis = 200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dot2"
    )
    val dot3Alpha by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(600, delayMillis = 400, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dot3"
    )

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
        border = androidx.compose.foundation.BorderStroke(1.dp, ReachCyanGlow.copy(alpha = 0.35f)),
        modifier = modifier.padding(vertical = 4.dp, horizontal = 4.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(StarPrimary, ReachCyanGlow))),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.AutoAwesome,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(12.dp)
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (isGroundingEnabled) "Searching Google & generating answer" else "Analyzing & generating answer",
                fontSize = 12.sp,
                color = ReachCyanGlow,
                fontWeight = FontWeight.Medium
            )
            Spacer(modifier = Modifier.width(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(ReachCyanGlow.copy(alpha = dot1Alpha))
                )
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(ReachCyanGlow.copy(alpha = dot2Alpha))
                )
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(ReachCyanGlow.copy(alpha = dot3Alpha))
                )
            }
        }
    }
}

