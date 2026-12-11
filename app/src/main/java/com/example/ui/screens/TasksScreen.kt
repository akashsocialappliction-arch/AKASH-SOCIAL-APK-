package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ads.SponsoredAdsRepository
import com.example.model.*
import com.example.ui.components.PremiumStarBadgeImage
import com.example.ui.components.SponsoredAdsSection
import com.example.ui.components.VerifiedBadge
import com.example.ui.theme.*

@Composable
fun TasksScreen(
    currentUser: User,
    tasks: List<TaskItem>,
    achievements: List<AchievementItem>,
    onClaimTask: (String) -> Unit,
    onClaimAchievement: (String) -> Unit,
    onClaimLaunchVipStar: () -> Unit,
    onRenewVipStar: () -> Unit,
    sponsoredAdsRepository: SponsoredAdsRepository? = null,
    eligibleSponsoredAd: EligibleAdResult = EligibleAdResult(),
    isLoadingEligibleAd: Boolean = false,
    adRewardWallet: AdRewardWallet = AdRewardWallet(),
    adRewardTransactions: List<AdRewardTransaction> = emptyList(),
    onRefreshSponsoredAds: (String?) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var selectedSection by remember { mutableStateOf("Tasks") } // "Tasks" or "Achievements"

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("tasks_and_streaks_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Streak Hero Banner
        item {
            StreakHeroCard(streakDays = currentUser.streakDays)
        }

        // Live Daily Progress & Star Badge Milestone Tracker Card
        item {
            StarBadgeLiveTrackerCard(
                currentUser = currentUser,
                tasks = tasks,
                onClaimVip = if (!currentUser.isLaunchRewardClaimed && currentUser.premiumTrialStartedAtMs == 0L) onClaimLaunchVipStar else onRenewVipStar
            )
        }

        // VIP Star Card
        item {
            VipStarStatusCard(
                currentUser = currentUser,
                onClaimLaunch = onClaimLaunchVipStar,
                onRenew = onRenewVipStar
            )
        }

        // Section Tabs: Active Tasks vs Achievements
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = androidx.compose.foundation.BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf("Tasks", "Achievements").forEach { section ->
                        val isSelected = selectedSection == section
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent)
                                .clickable { selectedSection = section }
                                .padding(vertical = 10.dp)
                                .testTag("section_tab_$section"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (section == "Tasks") "Active Tasks (${tasks.count { !it.isClaimed }})" else "Achievements (${achievements.count { it.isUnlocked }})",
                                fontSize = 13.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Section Content
        if (selectedSection == "Tasks") {
            if (sponsoredAdsRepository != null) {
                item {
                    SponsoredAdsSection(
                        currentUser = currentUser,
                        eligibleResult = eligibleSponsoredAd,
                        isLoadingEligible = isLoadingEligibleAd,
                        adWallet = adRewardWallet,
                        adTransactions = adRewardTransactions,
                        sponsoredAdsRepository = sponsoredAdsRepository,
                        onRefreshAds = onRefreshSponsoredAds
                    )
                }
            }
            items(tasks) { task ->
                TaskCard(
                    task = task,
                    onClaim = { onClaimTask(task.id) }
                )
            }
        } else {
            items(achievements) { ach ->
                AchievementCard(
                    achievement = ach,
                    onClaim = { onClaimAchievement(ach.id) }
                )
            }
        }
    }
}

@Composable
fun StreakHeroCard(streakDays: Int) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = androidx.compose.foundation.BorderStroke(0.75.dp, StreakFlame.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("streak_hero_card")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = StreakFlame.copy(alpha = 0.14f),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.LocalFireDepartment,
                                contentDescription = null,
                                tint = StreakFlameLight,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "$streakDays Days Activity Streak",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = StreakFlameLight
                        )
                        Text(
                            text = "Rewards meaningful creative participation",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = StreakFlame.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = "Active Pulse",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = StreakFlameLight,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Streak Milestones Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                listOf(
                    "1 Day" to (streakDays >= 1),
                    "7 Days" to (streakDays >= 7),
                    "15 Days" to (streakDays >= 15),
                    "30 Days" to (streakDays >= 30),
                    "60 Days" to (streakDays >= 60)
                ).forEach { (milestone, isReached) ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(if (isReached) StreakFlame else MaterialTheme.colorScheme.surfaceContainerHigh)
                                .border(
                                    0.75.dp,
                                    if (isReached) StreakFlameLight else MaterialTheme.colorScheme.outlineVariant,
                                    CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isReached) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f))
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = milestone,
                            fontSize = 10.sp,
                            fontWeight = if (isReached) FontWeight.Bold else FontWeight.Normal,
                            color = if (isReached) StreakFlameLight else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun StarBadgeLiveTrackerCard(
    currentUser: User,
    tasks: List<TaskItem>,
    onClaimVip: () -> Unit
) {
    val isFansQualified = currentUser.fansCount >= 100
    val isReachQualified = currentUser.totalReach >= 500L
    val isQualified = isFansQualified && isReachQualified
    val fansProgressFloat = (currentUser.fansCount / 100f).coerceIn(0f, 1f)
    val reachProgressFloat = (currentUser.totalReach / 500f).coerceIn(0f, 1f)

    val expiryDateText = remember(currentUser.premiumTrialExpiresAtMs, currentUser.premiumTasksEarnedExpiresAtMs, currentUser.premiumSource) {
        val expiryMs = if (currentUser.premiumSource == "TRIAL") currentUser.premiumTrialExpiresAtMs else currentUser.premiumTasksEarnedExpiresAtMs
        if (expiryMs > 0L) {
            val sdf = java.text.SimpleDateFormat("dd MMM yyyy", java.util.Locale.getDefault())
            sdf.format(java.util.Date(expiryMs))
        } else {
            "${currentUser.vipStarExpiresInDays} Days"
        }
    }

    val statusBadgeTitle: String
    val statusBadgeColor: Color
    val statusDescription: String

    when {
        currentUser.vipStarActive && currentUser.premiumSource == "TRIAL" -> {
            statusBadgeTitle = "PREMIUM TRIAL ACTIVE"
            statusBadgeColor = FriendEmerald
            statusDescription = "Premium Valid Until $expiryDateText • 100% Free Trial"
        }
        currentUser.vipStarActive && currentUser.premiumSource == "TASKS" -> {
            statusBadgeTitle = "PREMIUM EARNED THROUGH TASKS"
            statusBadgeColor = FriendEmerald
            statusDescription = "Premium Valid Until $expiryDateText • Earned via Community Milestones"
        }
        currentUser.isLaunchRewardClaimed || currentUser.premiumTrialStartedAtMs > 0L -> {
            statusBadgeTitle = "TRIAL EXPIRED — COMPLETE TASKS TO EARN PREMIUM AGAIN"
            statusBadgeColor = Color(0xFFF59E0B)
            statusDescription = "Initial 20-day trial concluded. Satisfy both creator thresholds below to renew."
        }
        else -> {
            statusBadgeTitle = "20-DAY FREE STARTER TRIAL AVAILABLE"
            statusBadgeColor = VipGold
            statusDescription = "Start your creative journey with 20 days of distinguished VIP creator aura."
        }
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = androidx.compose.foundation.BorderStroke(0.75.dp, VipGold.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("star_badge_live_tracker_card")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PremiumStarBadgeImage(size = 36.dp)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Premium Star Badge",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Black,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = statusBadgeColor.copy(alpha = 0.18f)
                        ) {
                            Text(
                                text = statusBadgeTitle,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = statusBadgeColor,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = statusDescription,
                fontSize = 11.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Threshold 1: Fans Progress Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Group, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Genuine Fans:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Fans: ${currentUser.fansCount}/100", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text("${(fansProgressFloat * 100).toInt()}%", fontSize = 12.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.primary)
            }
            Spacer(modifier = Modifier.height(5.dp))
            LinearProgressIndicator(
                progress = { fansProgressFloat },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Threshold 2: Reach Progress Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.TrendingUp, contentDescription = null, tint = StreakFlame, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Cumulative Reach:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Reach: ${currentUser.totalReach}/500", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text("${(reachProgressFloat * 100).toInt()}%", fontSize = 12.sp, fontWeight = FontWeight.Black, color = StreakFlame)
            }
            Spacer(modifier = Modifier.height(5.dp))
            LinearProgressIndicator(
                progress = { reachProgressFloat },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = StreakFlame,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Remaining Status / Instructions
            val remainingText = when {
                isQualified -> "Both thresholds satisfied! Tap below to unlock 20-Day Free Premium."
                !isFansQualified && !isReachQualified -> "Remaining: ${(100 - currentUser.fansCount).coerceAtLeast(0)} Fans and ${(500L - currentUser.totalReach).coerceAtLeast(0L)} Reach to qualify for 20-Day Premium renewal."
                !isFansQualified -> "Remaining: ${(100 - currentUser.fansCount).coerceAtLeast(0)} Fans to qualify for 20-Day Premium renewal."
                else -> "Remaining: ${(500L - currentUser.totalReach).coerceAtLeast(0L)} Reach to qualify for 20-Day Premium renewal."
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (isQualified) FriendEmerald.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = remainingText,
                    fontSize = 11.5.sp,
                    fontWeight = if (isQualified) FontWeight.Bold else FontWeight.Normal,
                    color = if (isQualified) FriendEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (!currentUser.isLaunchRewardClaimed && !currentUser.vipStarActive) {
                Button(
                    onClick = onClaimVip,
                    colors = ButtonDefaults.buttonColors(containerColor = VipGoldDark),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("claim_20_day_star_badge_button")
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PremiumStarBadgeImage(size = 18.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Activate 20-Day Free Starter Trial", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
            } else if (!currentUser.vipStarActive) {
                Button(
                    onClick = onClaimVip,
                    enabled = isQualified,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VipGoldDark,
                        disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("claim_20_day_star_badge_button")
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PremiumStarBadgeImage(size = 18.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isQualified) "Claim 20-Day Free Premium Renewal" else "Earn 100 Fans & 500 Reach to Renew",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = if (isQualified) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = FriendEmerald.copy(alpha = 0.12f),
                    border = androidx.compose.foundation.BorderStroke(0.75.dp, FriendEmerald.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PremiumStarBadgeImage(size = 20.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Official Premium Star Badge active! Valid until $expiryDateText",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = FriendEmerald
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun VipStarStatusCard(
    currentUser: User,
    onClaimLaunch: () -> Unit,
    onRenew: () -> Unit
) {
    val isQualified = currentUser.fansCount >= 100 && currentUser.totalReach >= 500L

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = androidx.compose.foundation.BorderStroke(0.75.dp, VipGold.copy(alpha = 0.5f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("vip_star_card")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    VerifiedBadge(size = 22.dp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "VIP Star Status",
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Black,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = if (currentUser.vipStarActive) FriendEmerald.copy(alpha = 0.2f) else VipGold.copy(alpha = 0.2f)
                            ) {
                                Text(
                                    text = if (currentUser.vipStarActive) "ACTIVE" else "LOCKED",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (currentUser.vipStarActive) FriendEmerald else VipGold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = "Task-Based Entitlement • 20-Day Free Starter Trial",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Validity Countdown:",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${currentUser.vipStarExpiresInDays} Days Remaining",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = VipGold
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = "After the 20-day starter trial, renew by satisfying creator requirements: at least 100 Fans (${currentUser.fansCount}/100) and at least 500 cumulative Reach (${currentUser.totalReach}/500). Never requires payment.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        lineHeight = 15.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (!currentUser.isLaunchRewardClaimed && !currentUser.vipStarActive) {
                Button(
                    onClick = onClaimLaunch,
                    colors = ButtonDefaults.buttonColors(containerColor = VipGoldDark),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("claim_launch_vip_star_button")
                ) {
                    Text("Claim Free 20-Day Launch VIP Star", fontWeight = FontWeight.Bold)
                }
            } else if (!currentUser.vipStarActive) {
                Button(
                    onClick = onRenew,
                    enabled = isQualified,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VipGoldDark,
                        disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("renew_vip_star_button")
                ) {
                    Text(
                        text = if (isQualified) "Renew VIP Star for +20 Days (Eligible)" else "Reach 100 Fans & 500 Reach to Renew",
                        fontWeight = FontWeight.Bold,
                        color = if (isQualified) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                OutlinedButton(
                    onClick = onRenew,
                    enabled = isQualified,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("renew_vip_star_button")
                ) {
                    Text(
                        text = if (isQualified) "Renew VIP Star for +20 Days (Eligible)" else "Active • 100 Fans & 500 Reach required for next cycle",
                        color = if (isQualified) VipGold else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun TaskCard(
    task: TaskItem,
    onClaim: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = androidx.compose.foundation.BorderStroke(
            0.75.dp,
            if (task.isCompleted && !task.isClaimed) FriendEmerald.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("task_card_${task.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = task.category,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.Schedule,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = task.timeRemaining,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = task.title,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = MaterialTheme.colorScheme.onSurface
            )

            Text(
                text = task.description,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 16.sp
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Progress Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Progress: ${task.progress} / ${task.target}",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${((task.progress.toFloat() / task.target) * 100).toInt().coerceAtMost(100)}%",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (task.isCompleted) FriendEmerald else StarPrimaryLight
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            LinearProgressIndicator(
                progress = { (task.progress.toFloat() / task.target).coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = if (task.isCompleted) FriendEmerald else StarPrimaryLight,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Reward: ${task.rewardTitle}",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = VipGold
                )

                if (task.isClaimed) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = FriendEmerald, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Claimed",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = FriendEmerald
                        )
                    }
                } else if (task.isCompleted) {
                    Button(
                        onClick = onClaim,
                        colors = ButtonDefaults.buttonColors(containerColor = FriendEmerald),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("claim_task_button_${task.id}")
                    ) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Claim Reward", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                } else {
                    Text(
                        text = "In Progress",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun AchievementCard(
    achievement: AchievementItem,
    onClaim: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = androidx.compose.foundation.BorderStroke(
            0.75.dp,
            if (achievement.isUnlocked) VipGold.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("achievement_card_${achievement.id}")
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(if (achievement.isUnlocked) VipGold.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center
            ) {
                Text(text = achievement.iconEmoji, fontSize = 22.sp)
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = achievement.title,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (achievement.isUnlocked) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Filled.EmojiEvents,
                            contentDescription = "Unlocked",
                            tint = VipGold,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }

                Text(
                    text = achievement.description,
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text(
                    text = "Bonus: ${achievement.reward}",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = VipGold
                )
            }

            if (achievement.isClaimed) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = FriendEmerald, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Unlocked",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = FriendEmerald
                    )
                }
            } else if (achievement.isUnlocked) {
                Button(
                    onClick = onClaim,
                    colors = ButtonDefaults.buttonColors(containerColor = VipGoldDark),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.testTag("claim_achievement_button_${achievement.id}")
                ) {
                    Text("Claim", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            } else {
                Text(
                    text = "${achievement.progress}/${achievement.target}",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
