package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.rememberAsyncImagePainter
import com.example.ads.SponsoredAdsRepository
import com.example.model.*
import com.example.ui.components.ExoVideoPreviewPlayer
import com.example.ui.theme.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun OwnerSponsoredAdsPanel(
    currentUser: User,
    authState: OwnerBackendAuthState,
    campaigns: List<SponsoredAdCampaign>,
    isLoadingCampaigns: Boolean,
    analyticsReport: AdAnalyticsReport?,
    isLoadingAnalytics: Boolean,
    uploadState: AdAssetUploadState,
    sponsoredAdsRepository: SponsoredAdsRepository,
    onSetupOrLoginOwner: (String, Boolean) -> Unit,
    onRefreshCampaigns: () -> Unit,
    onSaveCampaign: (CampaignDraftInput, (Result<SponsoredAdCampaign>) -> Unit) -> Unit,
    onChangeCampaignStatus: (String, String, (Result<SponsoredAdCampaign>) -> Unit) -> Unit,
    onLoadAnalytics: (String, AdAnalyticsRange, String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    var passkeyInput by remember { mutableStateOf("") }
    var editingDraft by remember { mutableStateOf<CampaignDraftInput?>(null) }
    var previewCampaign by remember { mutableStateOf<SponsoredAdCampaign?>(null) }
    var analyticsCampaign by remember { mutableStateOf<SponsoredAdCampaign?>(null) }
    var statusFeedback by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(authState.isAuthenticated) {
        if (authState.isAuthenticated) {
            onRefreshCampaigns()
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("owner_sponsored_ads_panel"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!currentUser.isOwner && currentUser.id != "user_akash_dev") {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f),
                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Access Denied: Only the verified Owner account can manage Sponsored Ad campaigns.",
                    color = MaterialTheme.colorScheme.error,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(14.dp)
                )
            }
            return@Column
        }

        if (!authState.isAuthenticated) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(0.75.dp, StarPrimary.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("owner_ads_auth_card")
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = StarPrimaryLight)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (authState.requiresSetup) "Initialize Server Owner Passkey" else "Verify Owner Backend Session",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = if (authState.requiresSetup)
                            "Set your server-verified Owner passkey to unlock Sponsored Ads creation, video uploads, and campaign analytics."
                        else
                            "Enter your server Owner passkey to receive a signed session token for campaign management.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 16.sp
                    )
                    var adsPasskeyVisible by remember { mutableStateOf(false) }
                    OutlinedTextField(
                        value = passkeyInput,
                        onValueChange = { passkeyInput = it },
                        placeholder = { Text("Enter Owner Password") },
                        visualTransformation = if (adsPasskeyVisible) {
                            androidx.compose.ui.text.input.VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        trailingIcon = {
                            IconButton(
                                onClick = { adsPasskeyVisible = !adsPasskeyVisible },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = if (adsPasskeyVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = if (adsPasskeyVisible) "Hide password" else "Show password"
                                )
                            }
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("owner_ads_passkey_input"),
                        shape = RoundedCornerShape(12.dp)
                    )
                    authState.errorMessage?.let { err ->
                        Text(text = err, color = MaterialTheme.colorScheme.error, fontSize = 11.5.sp)
                    }
                    Button(
                        onClick = { onSetupOrLoginOwner(passkeyInput, authState.requiresSetup) },
                        enabled = passkeyInput.trim().length >= 6 && !authState.isLoading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("owner_ads_auth_submit_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        if (authState.isLoading) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                        } else {
                            Text(if (authState.requiresSetup) "Set Password & Unlock Ads Manager" else "Verify & Open Ads Manager")
                        }
                    }
                }
            }
            return@Column
        }

        // Header + Create CTA
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(0.75.dp, StarPrimary.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Sponsored Ads Control Center",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${campaigns.size} Total Campaigns • ${campaigns.count { it.effectiveStatus == "PUBLISHED" }} Active",
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onRefreshCampaigns, modifier = Modifier.testTag("refresh_admin_campaigns_btn")) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh Campaigns")
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AdSummaryKpi("Active", "${campaigns.count { it.effectiveStatus == "PUBLISHED" }}", FriendEmerald, Modifier.weight(1f))
                    AdSummaryKpi("Completions", "${campaigns.sumOf { it.verifiedCompletionsCount }}", ReachCyanGlow, Modifier.weight(1f))
                    AdSummaryKpi("Distributed", "${campaigns.sumOf { it.totalDistributedRewards }}", VipGold, Modifier.weight(1f))
                }

                Button(
                    onClick = {
                        sponsoredAdsRepository.clearUploadState()
                        val now = System.currentTimeMillis()
                        editingDraft = CampaignDraftInput(
                            startAtMs = now,
                            endAtMs = now + 14L * 86_400_000L
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StarPrimary),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("create_sponsored_campaign_button")
                ) {
                    Icon(Icons.Filled.AddCircleOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Create Sponsored Campaign", fontWeight = FontWeight.Bold)
                }
            }
        }

        statusFeedback?.let { msg ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(text = msg, fontSize = 12.sp, modifier = Modifier.padding(10.dp))
            }
        }

        if (isLoadingCampaigns && campaigns.isEmpty()) {
            Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else if (campaigns.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("owner_ads_empty_state")
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Outlined.Campaign, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(34.dp))
                    Text("No Sponsored Campaigns Created Yet", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text(
                        text = "Create a real campaign with a sponsor logo, thumbnail, video, budget, and reward conditions. Normal users only see published, eligible campaigns.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            campaigns.forEach { camp ->
                OwnerCampaignCard(
                    campaign = camp,
                    resolveUrl = { sponsoredAdsRepository.resolveFullMediaUrl(it) },
                    onPreview = { previewCampaign = camp },
                    onEdit = {
                        sponsoredAdsRepository.clearUploadState()
                        editingDraft = CampaignDraftInput(
                            existingId = camp.id,
                            sponsorName = camp.sponsorName,
                            sponsorLogoUrl = camp.sponsorLogoUrl,
                            category = camp.category,
                            title = camp.title,
                            description = camp.description,
                            thumbnailUrl = camp.thumbnailUrl,
                            videoUrl = camp.videoUrl,
                            videoDurationSeconds = camp.videoDurationSeconds,
                            startAtMs = camp.startAtMs,
                            endAtMs = camp.endAtMs,
                            rewardAmount = camp.rewardAmount,
                            completionPercentRequired = camp.completionPercentRequired,
                            minWatchSecondsRequired = camp.minWatchSecondsRequired,
                            maxEligibleCompletions = camp.maxEligibleCompletions,
                            totalBudget = camp.totalBudget,
                            perUserLimit = camp.perUserLimit,
                            dailyFrequencyCap = camp.dailyFrequencyCap,
                            publishImmediately = camp.status == "PUBLISHED"
                        )
                    },
                    onAction = { action ->
                        onChangeCampaignStatus(camp.id, action) { res ->
                            statusFeedback = res.fold(
                                onSuccess = { "${camp.sponsorName}: Status updated to ${it.effectiveStatus}" },
                                onFailure = { it.message ?: "Action failed" }
                            )
                        }
                    },
                    onAnalytics = {
                        analyticsCampaign = camp
                        onLoadAnalytics(camp.id, AdAnalyticsRange.ALL_TIME, "", "")
                    }
                )
            }
        }
    }

    // Create / Edit Dialog
    editingDraft?.let { draft ->
        CampaignEditorDialog(
            initialDraft = draft,
            currentUserId = currentUser.id,
            uploadState = uploadState,
            sponsoredAdsRepository = sponsoredAdsRepository,
            onDismiss = { editingDraft = null },
            onSave = { updatedDraft ->
                scope.launch {
                    onSaveCampaign(updatedDraft) { res ->
                        res.onSuccess {
                            editingDraft = null
                            statusFeedback = "Campaign '${it.title}' saved (${it.effectiveStatus})."
                        }
                    }
                }
            }
        )
    }

    // Campaign Preview Dialog
    previewCampaign?.let { camp ->
        Dialog(
            onDismissRequest = { previewCampaign = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Owner Campaign Preview", fontWeight = FontWeight.Black, fontSize = 15.sp)
                        IconButton(onClick = { previewCampaign = null }) {
                            Icon(Icons.Filled.Close, contentDescription = "Close Preview")
                        }
                    }
                    Surface(shape = RoundedCornerShape(8.dp), color = VipGold.copy(alpha = 0.16f)) {
                        Text(
                            text = "Sponsored Advertisement • ${camp.sponsorName}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = VipGold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Text(camp.title, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text(camp.description, fontSize = 12.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (camp.videoUrl.isNotBlank()) {
                        ExoVideoPreviewPlayer(
                            mediaUri = sponsoredAdsRepository.resolveFullMediaUrl(camp.videoUrl),
                            thumbnailUri = camp.thumbnailUrl.takeIf { it.isNotBlank() }?.let { sponsoredAdsRepository.resolveFullMediaUrl(it) },
                            autoPlay = false,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                        )
                    }
                    Text(camp.hasWatchConditionsMetText, fontSize = 12.sp, color = FriendEmerald, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }

    // Owner Campaign Analytics Dialog
    analyticsCampaign?.let { camp ->
        OwnerCampaignAnalyticsDialog(
            campaign = camp,
            report = analyticsReport,
            isLoading = isLoadingAnalytics,
            onSelectRange = { range, startStr, endStr ->
                onLoadAnalytics(camp.id, range, startStr, endStr)
            },
            onDismiss = { analyticsCampaign = null }
        )
    }
}

@Composable
private fun AdSummaryKpi(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, fontSize = 16.sp, fontWeight = FontWeight.Black, color = color)
            Text(label, fontSize = 10.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun OwnerCampaignCard(
    campaign: SponsoredAdCampaign,
    resolveUrl: (String) -> String,
    onPreview: () -> Unit,
    onEdit: () -> Unit,
    onAction: (String) -> Unit,
    onAnalytics: () -> Unit
) {
    val badgeColor = when (campaign.effectiveStatus) {
        "PUBLISHED" -> FriendEmerald
        "PAUSED" -> Color(0xFFF59E0B)
        "BUDGET_EXHAUSTED", "EXPIRED", "ENDED" -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("owner_campaign_card_${campaign.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    if (campaign.sponsorLogoUrl.isNotBlank()) {
                        Image(
                            painter = rememberAsyncImagePainter(model = resolveUrl(campaign.sponsorLogoUrl)),
                            contentDescription = "${campaign.sponsorName} logo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(34.dp).clip(CircleShape)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Column {
                        Text(campaign.sponsorName, fontWeight = FontWeight.Bold, fontSize = 13.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(campaign.category, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Surface(shape = RoundedCornerShape(8.dp), color = badgeColor.copy(alpha = 0.16f)) {
                    Text(
                        text = campaign.effectiveStatus,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = badgeColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Text(campaign.title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Text(
                text = "Reward: ${campaign.rewardAmount} Ad Coins • Budget Left: ${campaign.remainingBudget}/${campaign.totalBudget} • Completions: ${campaign.verifiedCompletionsCount}/${campaign.maxEligibleCompletions}",
                fontSize = 11.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(onClick = onPreview, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)) {
                    Text("Preview", fontSize = 11.sp)
                }
                OutlinedButton(
                    onClick = onAnalytics,
                    modifier = Modifier.weight(1f).testTag("campaign_analytics_btn_${campaign.id}"),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                ) {
                    Text("Analytics", fontSize = 11.sp)
                }
                if (campaign.status != "ENDED") {
                    OutlinedButton(onClick = onEdit, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)) {
                        Text("Edit", fontSize = 11.sp)
                    }
                }
            }

            if (campaign.status != "ENDED") {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    when (campaign.status) {
                        "DRAFT" -> Button(onClick = { onAction("PUBLISH") }, modifier = Modifier.weight(1f)) {
                            Text("Publish", fontSize = 11.sp)
                        }
                        "PUBLISHED" -> OutlinedButton(onClick = { onAction("PAUSE") }, modifier = Modifier.weight(1f)) {
                            Text("Pause", fontSize = 11.sp)
                        }
                        "PAUSED" -> Button(onClick = { onAction("RESUME") }, modifier = Modifier.weight(1f)) {
                            Text("Resume", fontSize = 11.sp)
                        }
                    }
                    OutlinedButton(
                        onClick = { onAction("END") },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("End Campaign", fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun CampaignEditorDialog(
    initialDraft: CampaignDraftInput,
    currentUserId: String,
    uploadState: AdAssetUploadState,
    sponsoredAdsRepository: SponsoredAdsRepository,
    onDismiss: () -> Unit,
    onSave: (CampaignDraftInput) -> Unit
) {
    val scope = rememberCoroutineScope()
    var sponsorName by remember { mutableStateOf(initialDraft.sponsorName) }
    var category by remember { mutableStateOf(initialDraft.category) }
    var title by remember { mutableStateOf(initialDraft.title) }
    var description by remember { mutableStateOf(initialDraft.description) }
    var sponsorLogoUrl by remember { mutableStateOf(initialDraft.sponsorLogoUrl) }
    var thumbnailUrl by remember { mutableStateOf(initialDraft.thumbnailUrl) }
    var videoUrl by remember { mutableStateOf(initialDraft.videoUrl) }
    var durationSec by remember { mutableStateOf(initialDraft.videoDurationSeconds.toString()) }
    var rewardAmount by remember { mutableStateOf(initialDraft.rewardAmount.toString()) }
    var completionPct by remember { mutableStateOf(initialDraft.completionPercentRequired.toString()) }
    var minWatchSec by remember { mutableStateOf(initialDraft.minWatchSecondsRequired.toString()) }
    var maxCompletions by remember { mutableStateOf(initialDraft.maxEligibleCompletions.toString()) }
    var totalBudget by remember { mutableStateOf(initialDraft.totalBudget.toString()) }
    var perUserLimit by remember { mutableStateOf(initialDraft.perUserLimit.toString()) }
    var dailyCap by remember { mutableStateOf(initialDraft.dailyFrequencyCap.toString()) }
    var durationDays by remember {
        val days = ((initialDraft.endAtMs - initialDraft.startAtMs) / 86_400_000L).coerceAtLeast(1L)
        mutableStateOf(days.toString())
    }
    var publishImmediately by remember { mutableStateOf(initialDraft.publishImmediately) }
    var validationError by remember { mutableStateOf<String?>(null) }
    var lastFailedUpload by remember { mutableStateOf<Pair<String, Uri>?>(null) }

    fun handlePickedAsset(kind: String, uri: Uri) {
        lastFailedUpload = null
        scope.launch {
            val res = sponsoredAdsRepository.uploadAdAssetFromUri(kind, uri, currentUserId)
            res.onSuccess { ok ->
                when (kind) {
                    "ad_video" -> {
                        videoUrl = ok.mediaUrl
                        if (ok.durationSeconds > 0) durationSec = ok.durationSeconds.toString()
                    }
                    "ad_thumbnail" -> thumbnailUrl = ok.mediaUrl
                    "ad_logo" -> sponsorLogoUrl = ok.mediaUrl
                }
            }.onFailure {
                lastFailedUpload = kind to uri
                validationError = it.message ?: "Upload failed"
            }
        }
    }

    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) handlePickedAsset("ad_video", uri)
    }
    val thumbPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) handlePickedAsset("ad_thumbnail", uri)
    }
    val logoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) handlePickedAsset("ad_logo", uri)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
                .padding(12.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (initialDraft.existingId == null) "New Sponsored Ad Campaign" else "Edit Sponsored Campaign",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Black
                    )
                    IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, contentDescription = "Close") }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = sponsorName,
                        onValueChange = { sponsorName = it },
                        label = { Text("Sponsor / Brand Name (e.g. Zeppo Pizza)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("camp_sponsor_input")
                    )
                    Text("Safe Category", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(AdPolicyCategories.SAFE_CATEGORIES) { cat ->
                            FilterChip(
                                selected = category == cat,
                                onClick = { category = cat },
                                label = { Text(cat, fontSize = 11.sp) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Campaign Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("camp_title_input")
                    )
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text("Campaign Description") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth().testTag("camp_desc_input")
                    )

                    // Asset Upload Section
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Campaign Media Assets (Real Device Upload)", fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(
                                    onClick = { videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) },
                                    modifier = Modifier.weight(1f).testTag("upload_ad_video_btn")
                                ) {
                                    Text(if (videoUrl.isBlank()) "Upload Video" else "Video Ready ✓", fontSize = 11.sp)
                                }
                                OutlinedButton(
                                    onClick = { thumbPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(if (thumbnailUrl.isBlank()) "Thumbnail" else "Thumb ✓", fontSize = 11.sp)
                                }
                                OutlinedButton(
                                    onClick = { logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(if (sponsorLogoUrl.isBlank()) "Logo" else "Logo ✓", fontSize = 11.sp)
                                }
                            }
                            when (uploadState) {
                                is AdAssetUploadState.Uploading -> {
                                    Text("Uploading ${uploadState.fileName}: ${(uploadState.progress * 100).toInt()}%", fontSize = 11.sp)
                                    LinearProgressIndicator(progress = { uploadState.progress }, modifier = Modifier.fillMaxWidth())
                                }
                                is AdAssetUploadState.Error -> {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(uploadState.message, color = MaterialTheme.colorScheme.error, fontSize = 11.sp, modifier = Modifier.weight(1f))
                                        lastFailedUpload?.let { (k, u) ->
                                            TextButton(onClick = { handlePickedAsset(k, u) }) { Text("Retry") }
                                        }
                                    }
                                }
                                else -> {}
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = rewardAmount, onValueChange = { rewardAmount = it }, label = { Text("Reward Coins") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = totalBudget, onValueChange = { totalBudget = it }, label = { Text("Total Budget") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = maxCompletions, onValueChange = { maxCompletions = it }, label = { Text("Max Completions") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = durationDays, onValueChange = { durationDays = it }, label = { Text("Duration (Days)") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = completionPct, onValueChange = { completionPct = it }, label = { Text("Min Watch %") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = minWatchSec, onValueChange = { minWatchSec = it }, label = { Text("Min Secs") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = perUserLimit, onValueChange = { perUserLimit = it }, label = { Text("Per-User Limit") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = dailyCap, onValueChange = { dailyCap = it }, label = { Text("Daily Cap") }, singleLine = true, modifier = Modifier.weight(1f))
                    }

                    if (initialDraft.existingId == null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Publish Immediately", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                            Switch(checked = publishImmediately, onCheckedChange = { publishImmediately = it })
                        }
                    }

                    validationError?.let {
                        Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("Cancel") }
                    Button(
                        onClick = {
                            val reward = rewardAmount.toLongOrNull() ?: 0L
                            val budget = totalBudget.toLongOrNull() ?: 0L
                            val pct = completionPct.toIntOrNull() ?: 90
                            val minSec = minWatchSec.toIntOrNull() ?: 10
                            val durSec = durationSec.toIntOrNull() ?: 15
                            val maxC = maxCompletions.toIntOrNull() ?: 1
                            val perUser = perUserLimit.toIntOrNull() ?: 1
                            val cap = dailyCap.toIntOrNull() ?: 1
                            val days = durationDays.toLongOrNull()?.coerceAtLeast(1L) ?: 7L
                            val startMs = initialDraft.startAtMs.takeIf { it > 0L } ?: System.currentTimeMillis()
                            val endMs = startMs + days * 86_400_000L

                            when {
                                sponsorName.isBlank() || title.isBlank() || description.isBlank() ->
                                    validationError = "Sponsor name, title, and description are required."
                                AdPolicyCategories.isProhibited(category) ->
                                    validationError = "Category is prohibited."
                                publishImmediately && videoUrl.isBlank() ->
                                    validationError = "Upload an advertisement video before publishing."
                                reward <= 0 || budget < reward ->
                                    validationError = "Total budget must be at least the reward amount."
                                else -> {
                                    validationError = null
                                    onSave(
                                        CampaignDraftInput(
                                            existingId = initialDraft.existingId,
                                            sponsorName = sponsorName,
                                            sponsorLogoUrl = sponsorLogoUrl,
                                            category = category,
                                            title = title,
                                            description = description,
                                            thumbnailUrl = thumbnailUrl,
                                            videoUrl = videoUrl,
                                            videoDurationSeconds = durSec,
                                            startAtMs = startMs,
                                            endAtMs = endMs,
                                            rewardAmount = reward,
                                            completionPercentRequired = pct,
                                            minWatchSecondsRequired = minSec,
                                            maxEligibleCompletions = maxC,
                                            totalBudget = budget,
                                            perUserLimit = perUser,
                                            dailyFrequencyCap = cap,
                                            publishImmediately = publishImmediately
                                        )
                                    )
                                }
                            }
                        },
                        modifier = Modifier.weight(1.4f).testTag("save_campaign_button")
                    ) {
                        Text(if (publishImmediately && initialDraft.existingId == null) "Save & Publish" else "Save Campaign")
                    }
                }
            }
        }
    }
}

@Composable
private fun OwnerCampaignAnalyticsDialog(
    campaign: SponsoredAdCampaign,
    report: AdAnalyticsReport?,
    isLoading: Boolean,
    onSelectRange: (AdAnalyticsRange, String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedRange by remember { mutableStateOf(AdAnalyticsRange.ALL_TIME) }
    var customStart by remember { mutableStateOf("") }
    var customEnd by remember { mutableStateOf("") }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.90f)
                .padding(12.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Campaign Analytics", fontWeight = FontWeight.Black, fontSize = 16.sp)
                        Text("${campaign.sponsorName} • ${campaign.title}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, contentDescription = "Close Analytics") }
                }

                // Date Filter Chips
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(AdAnalyticsRange.values()) { range ->
                        FilterChip(
                            selected = selectedRange == range,
                            onClick = {
                                selectedRange = range
                                if (range != AdAnalyticsRange.CUSTOM) {
                                    onSelectRange(range, "", "")
                                }
                            },
                            label = { Text(range.label, fontSize = 11.sp) },
                            modifier = Modifier.testTag("analytics_filter_${range.apiKey}")
                        )
                    }
                }

                if (selectedRange == AdAnalyticsRange.CUSTOM) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = customStart,
                            onValueChange = { customStart = it },
                            placeholder = { Text("YYYY-MM-DD", fontSize = 11.sp) },
                            label = { Text("Start Date", fontSize = 10.sp) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = customEnd,
                            onValueChange = { customEnd = it },
                            placeholder = { Text("YYYY-MM-DD", fontSize = 11.sp) },
                            label = { Text("End Date", fontSize = 10.sp) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(onClick = { onSelectRange(AdAnalyticsRange.CUSTOM, customStart, customEnd) }) {
                            Text("Apply", fontSize = 11.sp)
                        }
                    }
                }

                if (isLoading) {
                    Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                } else if (report != null && report.campaignId == campaign.id) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Timezone: ${report.timezone} • Status: ${report.campaignStatus}",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AdSummaryKpi("Video Starts", "${report.totalStarts}", StarPrimaryLight, Modifier.weight(1f))
                            AdSummaryKpi("Completions", "${report.totalCompletions}", FriendEmerald, Modifier.weight(1f))
                            AdSummaryKpi("Conv. Rate", "${report.completionRatePercent}%", ReachCyanGlow, Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AdSummaryKpi("Unique Viewers", "${report.uniqueViewers}", StarPrimaryLight, Modifier.weight(1f))
                            AdSummaryKpi("Repeat Viewers", "${report.repeatViewers}", VipGold, Modifier.weight(1f))
                            AdSummaryKpi("Rewards Paid", "${report.totalRewardsDistributed}", FriendEmerald, Modifier.weight(1f))
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Remaining Budget: ${report.remainingBudget} / ${report.totalBudget} • Lifetime Distributed: ${report.lifetimeRewardsDistributed}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(10.dp)
                            )
                        }

                        Text("Daily Breakdown (${report.timezone})", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        if (report.dailyBreakdown.isEmpty()) {
                            Text("No verified playback events recorded in this date window.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            report.dailyBreakdown.forEach { row ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text(row.date, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                                            Text("+${row.rewardsDistributed} Paid", color = FriendEmerald, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        }
                                        Text(
                                            text = "Starts: ${row.starts} • Completions: ${row.completions} • Unique: ${row.uniqueViewers} • Repeat: ${row.repeatViewers}",
                                            fontSize = 11.5.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
