package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.SearchGroundingAttributionSection
import com.example.ui.theme.*

@Composable
fun HelpSupportScreen(
    onContactSupport: (Context) -> Unit,
    onOpenAiHelp: () -> Unit,
    onBack: () -> Unit,
    feedbackItems: List<com.example.model.FeedbackItem> = emptyList(),
    isSubmittingFeedback: Boolean = false,
    feedbackError: String? = null,
    onSubmitFeedback: (category: String, title: String, message: String, onDone: (Result<com.example.model.FeedbackItem>) -> Unit) -> Unit = { _, _, _, onDone ->
        onDone(Result.failure(Exception("Feedback service unavailable")))
    },
    onClearFeedbackError: () -> Unit = {},
    onRefreshFeedback: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    androidx.activity.compose.BackHandler { onBack() }

    val context = LocalContext.current
    var selectedCategory by remember { mutableStateOf("General Feedback") }
    var feedbackTitle by remember { mutableStateOf("") }
    var feedbackMessage by remember { mutableStateOf("") }
    var lastSubmittedItem by remember { mutableStateOf<com.example.model.FeedbackItem?>(null) }
    var localValidationError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        onRefreshFeedback()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("help_support_screen")
    ) {
        // Top Bar
        Surface(color = MaterialTheme.colorScheme.surface) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                    Text(
                        text = "About, Feedback & Support",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Official About Card
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = androidx.compose.foundation.BorderStroke(0.75.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth().testTag("about_app_card")
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = VipGold.copy(alpha = 0.14f),
                                modifier = Modifier.size(38.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Filled.Verified, contentDescription = null, tint = VipGold, modifier = Modifier.size(20.dp))
                                }
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "AKASH SOCIAL",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Creator & Owner: Akash • Version 2.0 (Build 2)",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = "AKASH SOCIAL is an Indian creator-first community that starts from genuine zero and grows organically. Founded & developed by Akash (Akash Singh Parihar).",
                            fontSize = 12.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 18.sp
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        // Age & DPDP Privacy Compliance Summary
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = androidx.compose.foundation.BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "Safety, Age 13+ & India DPDP Act 2023 Compliance",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Intended for creators aged 13+. Users under 18 require parental/guardian consent per India's Digital Personal Data Protection (DPDP) Act 2023. You may request account or data deletion anytime at akashsocialappliction@gmail.com.",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    lineHeight = 16.sp
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Instagram link
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .clickable {
                                    val intent = Intent(
                                        Intent.ACTION_VIEW,
                                        Uri.parse("https://www.instagram.com/akash_social_application")
                                    )
                                    context.startActivity(intent)
                                }
                                .padding(10.dp)
                        ) {
                            Icon(Icons.Outlined.PhotoCamera, contentDescription = null, tint = ReachCyanGlow, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Official Instagram",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "@akash_social_application",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = ReachCyanGlow
                                )
                            }
                            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, tint = ReachCyanGlow, modifier = Modifier.size(16.dp))
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        // Email link
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .clickable { onContactSupport(context) }
                                .padding(10.dp)
                        ) {
                            Icon(Icons.Outlined.Email, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Public Contact & Support Email",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "akashsocialappliction@gmail.com",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Icon(Icons.Filled.Mail, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            // In-App Feedback Form Card
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = androidx.compose.foundation.BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth().testTag("feedback_form_card")
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Submit Feedback, Idea or Bug Report",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Saved to your account & reviewed directly by Owner Akash with instant AI triage.",
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))

                        // Category chips
                        val categories = listOf("Bug Report", "Feature Request", "UI/UX Suggestion", "Performance", "Safety")
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            categories.take(3).forEach { cat ->
                                val selected = selectedCategory == cat
                                FilterChip(
                                    selected = selected,
                                    onClick = { selectedCategory = cat },
                                    label = { Text(cat, fontSize = 10.sp) }
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            categories.drop(3).forEach { cat ->
                                val selected = selectedCategory == cat
                                FilterChip(
                                    selected = selected,
                                    onClick = { selectedCategory = cat },
                                    label = { Text(cat, fontSize = 10.sp) }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        OutlinedTextField(
                            value = feedbackTitle,
                            onValueChange = {
                                feedbackTitle = it
                                localValidationError = null
                                onClearFeedbackError()
                            },
                            label = { Text("Short Title", fontSize = 12.sp) },
                            placeholder = { Text("e.g., Video trim precision in Create Reel", fontSize = 12.sp) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("feedback_title_input"),
                            shape = RoundedCornerShape(10.dp)
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        OutlinedTextField(
                            value = feedbackMessage,
                            onValueChange = {
                                feedbackMessage = it
                                localValidationError = null
                                onClearFeedbackError()
                            },
                            label = { Text("Details", fontSize = 12.sp) },
                            placeholder = { Text("Describe steps, feature idea, or bug details...", fontSize = 12.sp) },
                            minLines = 3,
                            maxLines = 5,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("feedback_message_input"),
                            shape = RoundedCornerShape(10.dp)
                        )

                        val displayedError = localValidationError ?: feedbackError
                        if (!displayedError.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = displayedError,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.error
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Button(
                            onClick = {
                                val title = feedbackTitle.trim().ifBlank { "$selectedCategory Feedback" }
                                val msg = feedbackMessage.trim()
                                if (msg.length < 4) {
                                    localValidationError = "Please enter at least a few words describing your feedback."
                                    return@Button
                                }
                                onSubmitFeedback(selectedCategory, title, msg) { res ->
                                    res.onSuccess { item ->
                                        lastSubmittedItem = item
                                        feedbackTitle = ""
                                        feedbackMessage = ""
                                    }
                                }
                            },
                            enabled = !isSubmittingFeedback,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("submit_feedback_button"),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            if (isSubmittingFeedback) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Submitting...", fontSize = 13.sp)
                            } else {
                                Text("Submit $selectedCategory", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        // Instant AI Triage Response card after submission
                        val recentReplyItem = lastSubmittedItem
                        if (recentReplyItem != null) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = FriendEmerald.copy(alpha = 0.1f),
                                border = androidx.compose.foundation.BorderStroke(0.75.dp, FriendEmerald.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("feedback_ai_response_card")
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = FriendEmerald, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Saved (#${recentReplyItem.id}) • ${recentReplyItem.status.displayLabel}",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = FriendEmerald
                                        )
                                    }
                                    recentReplyItem.aiReply?.let { ai ->
                                        Text(
                                            text = "${ai.aiAssistantBadge} • ${ai.category}",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        if (ai.helpfulReply.isNotBlank()) {
                                            Text(
                                                text = ai.helpfulReply,
                                                fontSize = 12.sp,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                lineHeight = 17.sp
                                            )
                                        }
                                        if (ai.followUpQuestion.isNotBlank()) {
                                            Text(
                                                text = "Follow-up: ${ai.followUpQuestion}",
                                                fontSize = 11.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        if (ai.isGrounded || ai.searchQueries.isNotEmpty() || ai.sources.isNotEmpty()) {
                                            Spacer(modifier = Modifier.height(4.dp))
                                            SearchGroundingAttributionSection(
                                                isGrounded = ai.isGrounded,
                                                searchQueries = ai.searchQueries,
                                                sources = ai.sources
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Submitted Feedback History & Status Tracking
            if (feedbackItems.isNotEmpty()) {
                item {
                    Text(
                        text = "Your Feedback History (${feedbackItems.size})",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                items(feedbackItems.size) { index ->
                    val item = feedbackItems[index]
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = androidx.compose.foundation.BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("user_feedback_item_${item.id}")
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = item.title,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                ) {
                                    Text(
                                        text = item.status.displayLabel,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(
                                text = "${item.category} • ${item.createdAtText}",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = item.message,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            item.aiReply?.let { ai ->
                                if (ai.isGrounded || ai.searchQueries.isNotEmpty() || ai.sources.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    SearchGroundingAttributionSection(
                                        isGrounded = ai.isGrounded,
                                        searchQueries = ai.searchQueries,
                                        sources = ai.sources
                                    )
                                }
                            }
                            if (item.ownerReply.isNotBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = FriendEmerald.copy(alpha = 0.1f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "Owner Reply: ${item.ownerReply}",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = FriendEmerald,
                                        modifier = Modifier.padding(8.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Quick AI Assistant Card
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f),
                    border = androidx.compose.foundation.BorderStroke(0.75.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenAiHelp() }
                        .testTag("support_ai_assistant_card")
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(StarPrimary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = Color.White)
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Ask AKASH SOCIAL AI Assistant",
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Get instant 24/7 answers on Fans, Streaks, VIP Star & features",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = StarPrimaryLight)
                    }
                }
            }

            // FAQ Section
            item {
                Text(
                    text = "Frequently Asked Questions",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            item {
                FaqItem(
                    question = "How do Fans and Friends work?",
                    answer = "When you tap 'Be a Fan', you become a Fan of that creator. When two users become Fans of each other, they automatically become Friends 🤝! Friends can send direct messages and make voice and video calls."
                )
            }

            item {
                FaqItem(
                    question = "How do I earn the official 20-Day Premium Star badge?",
                    answer = "The official blue & gold Creator Badge is granted free for 20 consecutive calendar days! Activate your starter trial, maintain daily participation, and renew organically with 100 Fans and 500 cumulative Reach."
                )
            }

            item {
                FaqItem(
                    question = "How are Activity Streaks tracked?",
                    answer = "Streaks reward meaningful creative participation! Sharing posts, uploading StarClips, engaging with creator feedback, or completing active tasks keeps your streak active each day."
                )
            }

            item {
                FaqItem(
                    question = "How does Music & Audio licensing work?",
                    answer = "All music tracks in our built-in Audio Library are cleared for in-app creator sharing under royalty-free or creative commons licenses. You can preview waveforms and attach tracks directly to your posts and StarClips."
                )
            }

            // Compatibility, Security, and Updates FAQ
            item {
                FaqItem(
                    question = "What are the device compatibility & Android OS requirements?",
                    answer = "AKASH SOCIAL is fully compatible with Android 7.0 (Nougat, API 24) through Android 14+ (API 34+). It runs smoothly on budget, mid-range, and flagship devices with minimal battery drain, low memory usage (~45MB runtime), and integrated CameraX acceleration for crisp vertical Reels and Live streams."
                )
            }

            item {
                FaqItem(
                    question = "How are my login credentials, session, and privacy secured?",
                    answer = "Your password is protected using salted PBKDF2-HMAC-SHA256 key derivation—we never store or transmit plaintext passwords. Authenticated sessions are stored in private on-device storage so you remain signed in across launches, and no phone numbers or personal documents are required to start creating."
                )
            }

            item {
                FaqItem(
                    question = "How do in-app updates work and will I lose my data or streaks?",
                    answer = "AKASH SOCIAL checks for signed APK releases published by Owner Akash. When a newer build is released, you receive a prompt with release notes and official download links—never nagged when you're already on the latest version. Updating preserves all your accounts, posts, Reels, fans, friends, and streaks."
                )
            }
        }
    }
}

@Composable
fun FaqItem(question: String, answer: String) {
    var isExpanded by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = androidx.compose.foundation.BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { isExpanded = !isExpanded }
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = question,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = if (isExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (isExpanded) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = answer,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 17.sp
                )
            }
        }
    }
}
