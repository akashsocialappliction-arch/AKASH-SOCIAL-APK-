package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AchievementItem
import com.example.model.Post
import com.example.model.User
import com.example.ui.screens.AchievementCard
import com.example.ui.theme.*
import java.text.NumberFormat
import java.util.Locale

enum class MilestoneCategory(val title: String, val unitLabel: String) {
    ALL("All Goals", "goals"),
    FOLLOWERS("Followers", "followers"),
    VIEWS("Total Views", "views"),
    STREAK("Streak", "days"),
    REACH("Reach", "reach")
}

data class MilestoneTier(
    val target: Long,
    val title: String,
    val shortLabel: String,
    val perkDescription: String
)

data class CreatorMilestoneTrack(
    val id: String,
    val category: MilestoneCategory,
    val title: String,
    val subtitle: String,
    val currentValue: Long,
    val formattedCurrent: String,
    val tiers: List<MilestoneTier>,
    val nextTier: MilestoneTier?,
    val unlockedTiersCount: Int,
    val progressFraction: Float,
    val remainingToNext: Long,
    val accentColor: Color,
    val icon: ImageVector
)

data class CreatorMilestonesSummary(
    val tracks: List<CreatorMilestoneTrack>,
    val totalUnlockedTiers: Int,
    val totalTiersCount: Int,
    val overallProgress: Float,
    val totalViews: Long
)

fun formatMilestoneCount(value: Long): String {
    return NumberFormat.getNumberInstance(Locale.US).format(value.coerceAtLeast(0L))
}

fun buildCreatorMilestonesSummary(
    user: User,
    userPosts: List<Post>
): CreatorMilestonesSummary {
    val totalViews = userPosts.sumOf { it.viewsCount }.coerceAtLeast(0L)

    val followerTiers = listOf(
        MilestoneTier(5L, "Starter Circle", "5", "Reach your first 5 community followers"),
        MilestoneTier(25L, "Rising Voice", "25", "Build a growing core audience of 25 followers"),
        MilestoneTier(100L, "Premium Qualifier", "100", "Meets the 100-Follower requirement for free Premium renewal"),
        MilestoneTier(500L, "Spotlight Leader", "500", "Stand out across Discover & Creator Spotlights"),
        MilestoneTier(1000L, "Star Creator", "1K", "Elite 1,000+ creator community milestone")
    )

    val viewsTiers = listOf(
        MilestoneTier(100L, "First Hundred", "100", "Earn 100 cumulative views across your posts & reels"),
        MilestoneTier(500L, "Momentum Builder", "500", "500 total views across your published content"),
        MilestoneTier(1000L, "1K Views Club", "1K", "Cross 1,000 cumulative views on AKASH SOCIAL"),
        MilestoneTier(5000L, "Trending Feed", "5K", "Sustained creator viewership at 5,000+ views"),
        MilestoneTier(10000L, "Viral Milestone", "10K", "10,000 total content views milestone")
    )

    val streakTiers = listOf(
        MilestoneTier(1L, "Day 1 Spark", "1d", "Start your daily creator publishing streak"),
        MilestoneTier(7L, "Weekly Streak", "7d", "Stay active 7 days in a row"),
        MilestoneTier(15L, "Fortnight Pro", "15d", "Unlocks the 15-Day Streak achievement & badge boost"),
        MilestoneTier(30L, "Monthly Legend", "30d", "30 consecutive days of creator momentum"),
        MilestoneTier(60L, "Unstoppable", "60d", "Master 60-day creator consistency streak")
    )

    val reachTiers = listOf(
        MilestoneTier(100L, "Initial Wave", "100", "Reach 100 unique accounts organically"),
        MilestoneTier(500L, "Pro Renewal Goal", "500", "Satisfies the 500-Reach threshold for 20-Day Premium"),
        MilestoneTier(1000L, "1K Reach Club", "1K", "Unlock the 1K Reach Club achievement milestone"),
        MilestoneTier(5000L, "Community Reach", "5K", "Reach 5,000 creators across feed & explore"),
        MilestoneTier(10000L, "Platform Star", "10K", "10,000+ cumulative organic reach milestone")
    )

    fun createTrack(
        id: String,
        category: MilestoneCategory,
        title: String,
        subtitle: String,
        current: Long,
        formattedCurrent: String,
        tiers: List<MilestoneTier>,
        accentColor: Color,
        icon: ImageVector
    ): CreatorMilestoneTrack {
        val unlockedCount = tiers.count { current >= it.target }
        val next = tiers.firstOrNull { current < it.target }
        val fraction = if (next == null) {
            1f
        } else {
            (current.toDouble() / next.target.toDouble()).toFloat().coerceIn(0f, 1f)
        }
        val remaining = next?.let { (it.target - current).coerceAtLeast(0L) } ?: 0L
        return CreatorMilestoneTrack(
            id = id,
            category = category,
            title = title,
            subtitle = subtitle,
            currentValue = current,
            formattedCurrent = formattedCurrent,
            tiers = tiers,
            nextTier = next,
            unlockedTiersCount = unlockedCount,
            progressFraction = fraction,
            remainingToNext = remaining,
            accentColor = accentColor,
            icon = icon
        )
    }

    val tracks = listOf(
        createTrack(
            id = "followers",
            category = MilestoneCategory.FOLLOWERS,
            title = "Follower Growth",
            subtitle = "Fans & community followers supporting you",
            current = user.fansCount.toLong().coerceAtLeast(0L),
            formattedCurrent = formatMilestoneCount(user.fansCount.toLong()),
            tiers = followerTiers,
            accentColor = StarPrimaryLight,
            icon = Icons.Filled.Group
        ),
        createTrack(
            id = "views",
            category = MilestoneCategory.VIEWS,
            title = "Total Content Views",
            subtitle = "Cumulative views across posts, reels & clips",
            current = totalViews,
            formattedCurrent = formatMilestoneCount(totalViews),
            tiers = viewsTiers,
            accentColor = ReachCyanGlow,
            icon = Icons.Filled.Visibility
        ),
        createTrack(
            id = "streak",
            category = MilestoneCategory.STREAK,
            title = "Streak Duration",
            subtitle = "Consecutive active days creating content",
            current = user.streakDays.toLong().coerceAtLeast(0L),
            formattedCurrent = "${user.streakDays}d",
            tiers = streakTiers,
            accentColor = StreakFlameLight,
            icon = Icons.Filled.LocalFireDepartment
        ),
        createTrack(
            id = "reach",
            category = MilestoneCategory.REACH,
            title = "Organic Reach",
            subtitle = "Platform-wide creator discovery footprint",
            current = user.totalReach.coerceAtLeast(0L),
            formattedCurrent = formatMilestoneCount(user.totalReach),
            tiers = reachTiers,
            accentColor = FriendEmerald,
            icon = Icons.Filled.TrendingUp
        )
    )

    val totalUnlocked = tracks.sumOf { it.unlockedTiersCount }
    val totalTiers = tracks.sumOf { it.tiers.size }
    val overall = (totalUnlocked.toFloat() / totalTiers.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)

    return CreatorMilestonesSummary(
        tracks = tracks,
        totalUnlockedTiers = totalUnlocked,
        totalTiersCount = totalTiers,
        overallProgress = overall,
        totalViews = totalViews
    )
}

@Composable
fun CreatorMilestonesSection(
    user: User,
    userPosts: List<Post>,
    achievements: List<AchievementItem> = emptyList(),
    onClaimAchievement: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val summary = remember(user, userPosts) {
        buildCreatorMilestonesSummary(user = user, userPosts = userPosts)
    }
    var selectedCategory by remember { mutableStateOf(MilestoneCategory.ALL) }

    val visibleTracks = remember(summary, selectedCategory) {
        if (selectedCategory == MilestoneCategory.ALL) summary.tracks
        else summary.tracks.filter { it.category == selectedCategory }
    }

    val animatedOverall by animateFloatAsState(
        targetValue = summary.overallProgress,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "milestones_overall_progress"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("creator_milestones_section"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Milestones Mastery Hero Summary Card
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("milestones_summary_card")
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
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
                                .background(VipGold.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.EmojiEvents,
                                contentDescription = null,
                                tint = VipGold,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Creator Milestones",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Track your progress across platform goals",
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = VipGold.copy(alpha = 0.14f),
                        border = BorderStroke(0.75.dp, VipGold.copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = "${summary.totalUnlockedTiers}/${summary.totalTiersCount} Unlocked",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = VipGold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                // Overall Milestone Progress Bar
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Platform Mastery",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${(summary.overallProgress * 100).toInt()}%",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = VipGold
                        )
                    }
                    LinearProgressIndicator(
                        progress = { animatedOverall },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = VipGold,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    )
                }

                // 3-Stat Quick Snapshot Strip (Followers, Total Views, Streak)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MilestoneSnapshotTile(
                        label = "Followers",
                        value = formatMilestoneCount(user.fansCount.toLong()),
                        icon = Icons.Filled.Group,
                        accentColor = StarPrimaryLight,
                        modifier = Modifier.weight(1f)
                    )
                    MilestoneSnapshotTile(
                        label = "Total Views",
                        value = formatMilestoneCount(summary.totalViews),
                        icon = Icons.Filled.Visibility,
                        accentColor = ReachCyanGlow,
                        modifier = Modifier.weight(1f)
                    )
                    MilestoneSnapshotTile(
                        label = "Streak",
                        value = "${user.streakDays}d",
                        icon = Icons.Filled.LocalFireDepartment,
                        accentColor = StreakFlameLight,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 2. Category Filter Chips
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(MilestoneCategory.values()) { category ->
                val isSelected = selectedCategory == category
                FilterChip(
                    selected = isSelected,
                    onClick = { selectedCategory = category },
                    label = {
                        Text(
                            text = category.title,
                            fontSize = 11.5.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        )
                    },
                    modifier = Modifier.testTag("milestone_filter_${category.name}")
                )
            }
        }

        // 3. Individual Platform Goal Track Cards
        visibleTracks.forEach { track ->
            MilestoneTrackCard(track = track)
        }

        // 4. Optional Claimable Platform Achievements (when in creator's hub)
        if (achievements.isNotEmpty() && onClaimAchievement != null) {
            Spacer(modifier = Modifier.height(2.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.EmojiEvents,
                        contentDescription = null,
                        tint = VipGold,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Milestone Rewards",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                val claimableCount = achievements.count { it.isUnlocked && !it.isClaimed }
                if (claimableCount > 0) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = FriendEmerald.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = "$claimableCount ready to claim",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = FriendEmerald,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                achievements.forEach { ach ->
                    AchievementCard(
                        achievement = ach,
                        onClaim = { onClaimAchievement(ach.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun MilestoneSnapshotTile(
    label: String,
    value: String,
    icon: ImageVector,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = accentColor,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = value,
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = label,
                fontSize = 10.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun MilestoneTrackCard(track: CreatorMilestoneTrack) {
    var inspectedTier by remember(track.id) { mutableStateOf<MilestoneTier?>(null) }
    val animatedProgress by animateFloatAsState(
        targetValue = track.progressFraction,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "track_progress_${track.id}"
    )
    val allCompleted = track.nextTier == null

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            0.75.dp,
            if (allCompleted) FriendEmerald.copy(alpha = 0.55f)
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("milestone_track_${track.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Card Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(track.accentColor.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = track.icon,
                            contentDescription = track.title,
                            tint = track.accentColor,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = track.title,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = track.subtitle,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (allCompleted) FriendEmerald.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Text(
                        text = if (allCompleted) "MAX TIER" else "${track.unlockedTiersCount}/${track.tiers.size} Tiers",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (allCompleted) FriendEmerald else track.accentColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            // Current Progress toward Next Goal
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = track.formattedCurrent,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (track.nextTier != null) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "/ ${track.nextTier.shortLabel} (${track.nextTier.title})",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 1.dp)
                        )
                    }
                }

                Text(
                    text = "${(track.progressFraction * 100).toInt()}%",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (allCompleted) FriendEmerald else track.accentColor
                )
            }

            LinearProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = if (allCompleted) FriendEmerald else track.accentColor,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
            )

            // Tier Ladder Chips (tappable for tier perk detail)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                track.tiers.forEach { tier ->
                    val isUnlocked = track.currentValue >= tier.target
                    val isNextTarget = track.nextTier?.target == tier.target
                    val isInspected = inspectedTier?.target == tier.target

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                when {
                                    isUnlocked -> FriendEmerald.copy(alpha = 0.14f)
                                    isNextTarget -> track.accentColor.copy(alpha = 0.12f)
                                    else -> MaterialTheme.colorScheme.surfaceContainerHigh
                                }
                            )
                            .border(
                                width = if (isInspected || isNextTarget) 1.dp else 0.5.dp,
                                color = when {
                                    isInspected -> track.accentColor
                                    isUnlocked -> FriendEmerald.copy(alpha = 0.5f)
                                    isNextTarget -> track.accentColor.copy(alpha = 0.55f)
                                    else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                },
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable {
                                inspectedTier = if (isInspected) null else tier
                            }
                            .padding(vertical = 7.dp, horizontal = 3.dp)
                            .testTag("milestone_tier_${track.id}_${tier.target}")
                    ) {
                        if (isUnlocked) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = "Completed",
                                tint = FriendEmerald,
                                modifier = Modifier.size(13.dp)
                            )
                        } else {
                            Icon(
                                imageVector = if (isNextTarget) Icons.Filled.Flag else Icons.Filled.Lock,
                                contentDescription = if (isNextTarget) "Current Goal" else "Locked Tier",
                                tint = if (isNextTarget) track.accentColor else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                modifier = Modifier.size(12.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = tier.shortLabel,
                            fontSize = 11.sp,
                            fontWeight = if (isUnlocked || isNextTarget) FontWeight.Bold else FontWeight.Medium,
                            color = when {
                                isUnlocked -> FriendEmerald
                                isNextTarget -> track.accentColor
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1
                        )
                    }
                }
            }

            // Tier Inspection Detail Banner (when user taps a tier node)
            AnimatedVisibility(visible = inspectedTier != null) {
                val selected = inspectedTier
                if (selected != null) {
                    val unlocked = track.currentValue >= selected.target
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(0.5.dp, track.accentColor.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (unlocked) Icons.Filled.Verified else Icons.Filled.Info,
                                contentDescription = null,
                                tint = if (unlocked) FriendEmerald else track.accentColor,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "${selected.title} (${formatMilestoneCount(selected.target)}): ${selected.perkDescription}",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                lineHeight = 15.sp
                            )
                        }
                    }
                }
            }

            // Remaining Goal Nudge
            val footerText = if (track.nextTier != null) {
                "${formatMilestoneCount(track.remainingToNext)} more ${track.category.unitLabel} to unlock ${track.nextTier.title}"
            } else {
                "Every ${track.title.lowercase()} milestone achieved!"
            }
            Text(
                text = footerText,
                fontSize = 11.5.sp,
                fontWeight = if (allCompleted) FontWeight.SemiBold else FontWeight.Normal,
                color = if (allCompleted) FriendEmerald else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
