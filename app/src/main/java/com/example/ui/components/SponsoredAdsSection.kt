package com.example.ui.components

import android.net.Uri
import android.view.ViewGroup
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.rememberAsyncImagePainter
import com.example.ads.SponsoredAdsRepository
import com.example.media.MediaPlaybackHelper
import com.example.model.*
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun SponsoredAdsSection(
    currentUser: User,
    eligibleResult: EligibleAdResult,
    isLoadingEligible: Boolean,
    adWallet: AdRewardWallet,
    adTransactions: List<AdRewardTransaction>,
    sponsoredAdsRepository: SponsoredAdsRepository,
    onRefreshAds: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    var activeWatchingCampaign by remember { mutableStateOf<SponsoredAdCampaign?>(null) }
    var showHistory by remember { mutableStateOf(false) }
    var rewardBannerMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(currentUser.id) {
        onRefreshAds(null)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("sponsored_ads_tasks_section"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Dedicated Separate Ad Reward Wallet (Strict Separation from AI Credits & Premium)
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(0.75.dp, VipGold.copy(alpha = 0.4f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("sponsored_ad_reward_wallet_card")
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Sponsored Ad Reward Balance",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${adWallet.balance} Ad Coins",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Black,
                            color = VipGold,
                            modifier = Modifier.testTag("ad_wallet_balance_text")
                        )
                    }
                    Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                        Text(
                            text = "${adWallet.completedAdsCount} Verified Ads",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = FriendEmerald,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
                Text(
                    text = "Separate from AI Studio Credits and VIP Premium. Only server-verified Sponsored Ad completions credit this balance.",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (adTransactions.isNotEmpty()) {
                    TextButton(
                        onClick = { showHistory = !showHistory },
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier.testTag("toggle_ad_reward_history_btn")
                    ) {
                        Text(
                            text = if (showHistory) "Hide Reward Transactions (${adTransactions.size})" else "View Reward Transactions (${adTransactions.size})",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (showHistory) {
                        adTransactions.take(5).forEach { txn ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${txn.sponsorName} • ${txn.campaignTitle}", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${txn.dateKeyIST} • ID: ${txn.id}", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Text("+${txn.amount}", fontSize = 13.sp, fontWeight = FontWeight.Black, color = FriendEmerald)
                                }
                            }
                        }
                    }
                }
            }
        }

        rewardBannerMessage?.let { msg ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = FriendEmerald.copy(alpha = 0.14f),
                border = BorderStroke(0.75.dp, FriendEmerald.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = msg,
                    color = FriendEmerald,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        // Eligible Rotated Campaign Card — shown ONLY when a real published, eligible backend campaign exists
        val campaign = eligibleResult.campaign
        if (campaign != null) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(0.75.dp, StarPrimary.copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sponsored_ad_campaign_card_${campaign.id}")
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = VipGold.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = "Sponsored Advertisement",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = VipGold,
                                modifier = Modifier
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                                    .testTag("sponsored_ad_label")
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = FriendEmerald.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = "+${campaign.rewardAmount} Ad Coins",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Black,
                                color = FriendEmerald,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (campaign.sponsorLogoUrl.isNotBlank()) {
                            Image(
                                painter = rememberAsyncImagePainter(
                                    model = sponsoredAdsRepository.resolveFullMediaUrl(campaign.sponsorLogoUrl)
                                ),
                                contentDescription = "${campaign.sponsorName} logo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(38.dp).clip(CircleShape)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(campaign.sponsorName, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            Text(campaign.category, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(
                            text = "${campaign.videoDurationSeconds}s Video",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = ReachCyanGlow
                        )
                    }

                    if (campaign.thumbnailUrl.isNotBlank()) {
                        Image(
                            painter = rememberAsyncImagePainter(
                                model = sponsoredAdsRepository.resolveFullMediaUrl(campaign.thumbnailUrl)
                            ),
                            contentDescription = "${campaign.title} thumbnail",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(150.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                    }

                    Text(campaign.title, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Text(campaign.description, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 16.sp)

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = "Reward Condition: ${campaign.hasWatchConditionsMetText}",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Participation Status: ${campaign.userRemainingParticipations} remaining (${campaign.userCompletionsCount}/${campaign.perUserLimit} completed)",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { activeWatchingCampaign = campaign },
                            colors = ButtonDefaults.buttonColors(containerColor = StarPrimary),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("watch_sponsored_ad_button")
                        ) {
                            Icon(Icons.Filled.PlayCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Watch Advertisement", fontWeight = FontWeight.Bold)
                        }
                        if (eligibleResult.otherEligibleCount > 0) {
                            OutlinedButton(
                                onClick = { onRefreshAds(campaign.id) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("next_sponsored_ad_button")
                            ) {
                                Text("Next Ad", fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        } else if (isLoadingEligible) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
    }

    activeWatchingCampaign?.let { campaign ->
        SponsoredAdPlayerDialog(
            userId = currentUser.id,
            campaign = campaign,
            repository = sponsoredAdsRepository,
            onDismiss = { activeWatchingCampaign = null },
            onRewardCompleted = { txn ->
                activeWatchingCampaign = null
                if (txn != null) {
                    rewardBannerMessage = "Verified! +${txn.amount} Ad Coins credited for watching ${txn.sponsorName} (Txn ${txn.id})."
                }
            }
        )
    }
}

@Composable
fun SponsoredAdPlayerDialog(
    userId: String,
    campaign: SponsoredAdCampaign,
    repository: SponsoredAdsRepository,
    onDismiss: () -> Unit,
    onRewardCompleted: (AdRewardTransaction?) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val fullVideoUrl = remember(campaign.videoUrl) { repository.resolveFullMediaUrl(campaign.videoUrl) }

    var watchSession by remember(campaign.id) { mutableStateOf<AdWatchSession?>(null) }
    var sessionError by remember(campaign.id) { mutableStateOf<String?>(null) }
    var isBuffering by remember(campaign.id) { mutableStateOf(true) }
    var isPlaying by remember(campaign.id) { mutableStateOf(true) }
    var isMuted by remember { mutableStateOf(false) }
    var watchedSeconds by remember(campaign.id) { mutableDoubleStateOf(0.0) }
    var isVerifyingReward by remember(campaign.id) { mutableStateOf(false) }
    var rewardClaimed by remember(campaign.id) { mutableStateOf(false) }

    val requiredSec = remember(campaign) {
        campaign.minWatchSecondsRequired.coerceAtLeast(3)
    }

    val exoPlayer = remember(context, fullVideoUrl) {
        MediaPlaybackHelper.createExoPlayer(context).apply {
            repeatMode = Player.REPEAT_MODE_OFF
            if (fullVideoUrl.isNotBlank()) {
                setMediaItem(MediaItem.fromUri(Uri.parse(fullVideoUrl)))
                prepare()
                playWhenReady = true
            }
        }
    }

    LaunchedEffect(isMuted) {
        exoPlayer.volume = if (isMuted) 0f else 1f
    }

    LaunchedEffect(isPlaying) {
        exoPlayer.playWhenReady = isPlaying
    }

    // Create backend verification session when dialog opens
    LaunchedEffect(campaign.id) {
        val startRes = repository.startWatchSession(userId, campaign.id)
        startRes.onSuccess { sess ->
            watchSession = sess
            sessionError = null
        }.onFailure { err ->
            sessionError = err.message ?: "Unable to verify ad session"
        }
    }

    // Poll actual playback progress & send server heartbeats every 3 seconds
    LaunchedEffect(watchSession, isPlaying, rewardClaimed) {
        val sess = watchSession ?: return@LaunchedEffect
        var hbCounter = 0
        while (!rewardClaimed) {
            delay(500L)
            if (exoPlayer.isPlaying) {
                watchedSeconds += 0.5
                hbCounter++
                val posSec = exoPlayer.currentPosition / 1000.0
                val durSec = (exoPlayer.duration.takeIf { it > 0L } ?: (campaign.videoDurationSeconds * 1000L)) / 1000.0
                if (hbCounter % 6 == 0) {
                    repository.reportWatchProgress(
                        userId = userId,
                        session = sess,
                        positionSeconds = posSec,
                        durationSeconds = durSec,
                        isPlaying = true,
                        eventId = "prog_${sess.sessionId}_$hbCounter"
                    )
                }
                if (watchedSeconds >= requiredSec.toDouble() && !isVerifyingReward) {
                    isVerifyingReward = true
                    val res = repository.completeWatchAndClaimReward(userId, sess, watchedSeconds, durSec)
                    isVerifyingReward = false
                    res.onSuccess { txn ->
                        rewardClaimed = true
                        onRewardCompleted(txn)
                    }.onFailure { err ->
                        sessionError = err.message ?: "Reward verification failed"
                    }
                }
            }
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_ENDED && !rewardClaimed) {
                    val sess = watchSession
                    if (sess != null && !isVerifyingReward && watchedSeconds >= requiredSec.toDouble()) {
                        scope.launch {
                            isVerifyingReward = true
                            val durSec = (exoPlayer.duration.takeIf { it > 0L } ?: (campaign.videoDurationSeconds * 1000L)) / 1000.0
                            val res = repository.completeWatchAndClaimReward(userId, sess, watchedSeconds, durSec)
                            isVerifyingReward = false
                            res.onSuccess { txn ->
                                rewardClaimed = true
                                onRewardCompleted(txn)
                            }.onFailure { err ->
                                sessionError = err.message ?: "Reward verification failed"
                            }
                        }
                    }
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                isBuffering = false
                sessionError = MediaPlaybackHelper.describePlaybackError(error)
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            try {
                exoPlayer.removeListener(listener)
                exoPlayer.stop()
                exoPlayer.release()
            } catch (_: Exception) {}
        }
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
                .padding(14.dp)
                .testTag("sponsored_ad_player_dialog")
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Sponsored Advertisement • ${campaign.sponsorName}", fontSize = 11.sp, color = VipGold, fontWeight = FontWeight.Bold)
                        Text(campaign.title, fontSize = 14.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("close_ad_player_button")) {
                        Icon(Icons.Filled.Close, contentDescription = "Close Ad")
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(240.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.Black),
                    contentAlignment = Alignment.Center
                ) {
                    AndroidView(
                        factory = { ctx ->
                            PlayerView(ctx).apply {
                                useController = false
                                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                                player = exoPlayer
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                    if (isBuffering) {
                        CircularProgressIndicator(color = Color.White)
                    }
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        IconButton(
                            onClick = { isPlaying = !isPlaying },
                            modifier = Modifier.size(36.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.65f))
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = if (isPlaying) "Pause" else "Resume",
                                tint = Color.White
                            )
                        }
                        IconButton(
                            onClick = { isMuted = !isMuted },
                            modifier = Modifier.size(36.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.65f))
                        ) {
                            Icon(
                                imageVector = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = "Toggle Mute",
                                tint = Color.White
                            )
                        }
                    }
                }

                val progressFraction = (watchedSeconds / requiredSec.toDouble()).toFloat().coerceIn(0f, 1f)
                LinearProgressIndicator(
                    progress = { progressFraction },
                    modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)),
                    color = FriendEmerald
                )

                Text(
                    text = if (isVerifyingReward)
                        "Verifying watch completion with backend..."
                    else
                        "Watched ${watchedSeconds.toInt()}s / ${requiredSec}s required for +${campaign.rewardAmount} Ad Coins",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                sessionError?.let { err ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(modifier = Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(err, fontSize = 11.5.sp, color = MaterialTheme.colorScheme.error, modifier = Modifier.weight(1f))
                            TextButton(onClick = {
                                sessionError = null
                                exoPlayer.prepare()
                                exoPlayer.playWhenReady = true
                            }) {
                                Text("Retry")
                            }
                        }
                    }
                }
            }
        }
    }
}
