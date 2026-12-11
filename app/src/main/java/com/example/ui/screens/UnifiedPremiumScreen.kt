package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AchievementItem
import com.example.model.DailyProgressRecord
import com.example.model.Post
import com.example.model.TaskItem
import com.example.model.User
import com.example.credits.UserCreditsManager
import com.example.ads.SponsoredAdsRepository
import com.example.model.*
import com.example.ui.components.CreatorMilestonesSection
import com.example.ui.components.EarlyCreditClaimCard
import com.example.ui.components.PremiumStarBadgeImage
import com.example.ui.components.SponsoredAdsSection
import androidx.compose.ui.platform.LocalContext
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.*

import androidx.compose.ui.graphics.vector.ImageVector

enum class PremiumScreenSection(val title: String, val icon: ImageVector) {
    BENEFITS("Benefits", Icons.Filled.AutoAwesome),
    COMPARISON("Free vs Pro", Icons.Filled.CompareArrows),
    PROGRESS("Progress", Icons.Filled.Insights),
    SETTINGS("Settings", Icons.Filled.Tune)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UnifiedPremiumScreen(
    currentUser: User,
    tasks: List<TaskItem>,
    achievements: List<AchievementItem>,
    dailyHistory: List<DailyProgressRecord>,
    onClaimTask: (String) -> Unit,
    onClaimAchievement: (String) -> Unit,
    onClaimLaunchVipStar: () -> Unit,
    onRenewVipStar: () -> Unit,
    onToggleBadgeVisibility: (String, Boolean) -> Unit,
    onBack: () -> Unit,
    userPosts: List<Post> = emptyList(),
    sponsoredAdsRepository: SponsoredAdsRepository? = null,
    eligibleSponsoredAd: EligibleAdResult = EligibleAdResult(),
    isLoadingEligibleAd: Boolean = false,
    adRewardWallet: AdRewardWallet = AdRewardWallet(),
    adRewardTransactions: List<AdRewardTransaction> = emptyList(),
    onRefreshSponsoredAds: (String?) -> Unit = {},
    hardwareCapabilities: HardwareMediaCapabilities = HardwareMediaCapabilities(),
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val creditsManager = remember { UserCreditsManager.getInstance(context) }
    val earlyClaimStatus by creditsManager.earlyClaimStatus.collectAsState()

    LaunchedEffect(currentUser.id, currentUser.vipStarActive) {
        creditsManager.onUserChanged(currentUser.id, currentUser.vipStarActive)
    }

    var selectedSection by remember { mutableStateOf(PremiumScreenSection.PROGRESS) }

    val isFansQualified = currentUser.fansCount >= 100
    val isReachQualified = currentUser.totalReach >= 500L
    val isQualified = isFansQualified && isReachQualified

    val fansProgressFloat = (currentUser.fansCount / 100f).coerceIn(0f, 1f)
    val reachProgressFloat = (currentUser.totalReach / 500f).coerceIn(0f, 1f)

    val expiryDateText = remember(currentUser.premiumTrialExpiresAtMs, currentUser.premiumTasksEarnedExpiresAtMs, currentUser.premiumSource) {
        val expiryMs = if (currentUser.premiumSource == "TRIAL") currentUser.premiumTrialExpiresAtMs else currentUser.premiumTasksEarnedExpiresAtMs
        if (expiryMs > 0L) {
            val sdf = SimpleDateFormat("MMM dd, yyyy", Locale.US)
            sdf.format(Date(expiryMs))
        } else {
            "${currentUser.vipStarExpiresInDays} Days Remaining"
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("unified_premium_screen")
    ) {
        // Top App Bar Header (flat surface with hairline divider)
        Surface(
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("back_from_premium_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "AKASH SOCIAL Premium",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                PremiumStarBadgeImage(size = 18.dp)
                            }
                            Text(
                                text = if (currentUser.vipStarActive) "Status: Active ($expiryDateText)" else "Status: Free Creator Tier",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (currentUser.vipStarActive) FriendEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Status pill
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = if (currentUser.vipStarActive) VipGold.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(0.75.dp, if (currentUser.vipStarActive) VipGold.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (currentUser.vipStarActive) {
                                Icon(Icons.Filled.Star, contentDescription = null, tint = VipGold, modifier = Modifier.size(12.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                            }
                            Text(
                                text = if (currentUser.vipStarActive) "PRO AURA" else "FREE TIER",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (currentUser.vipStarActive) VipGold else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            }
        }

        // Section Selector Tabs (Exactly 4 Sections)
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                PremiumScreenSection.values().forEach { section ->
                    val isSelected = selectedSection == section
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent)
                            .clickable { selectedSection = section }
                            .padding(vertical = 8.dp, horizontal = 2.dp)
                            .testTag("premium_tab_${section.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = section.icon,
                                contentDescription = null,
                                tint = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = section.title,
                                fontSize = 11.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // Section Content
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            when (selectedSection) {
                PremiumScreenSection.BENEFITS -> {
                    PremiumBenefitsSection(
                        isVipActive = currentUser.vipStarActive,
                        hardwareCapabilities = hardwareCapabilities
                    )
                }
                PremiumScreenSection.COMPARISON -> {
                    FreeVsPremiumSection(
                        isVipActive = currentUser.vipStarActive,
                        hardwareCapabilities = hardwareCapabilities
                    )
                }
                PremiumScreenSection.PROGRESS -> {
                    YourProgressSection(
                        currentUser = currentUser,
                        userPosts = userPosts,
                        isFansQualified = isFansQualified,
                        isReachQualified = isReachQualified,
                        isQualified = isQualified,
                        fansProgressFloat = fansProgressFloat,
                        reachProgressFloat = reachProgressFloat,
                        expiryDateText = expiryDateText,
                        dailyHistory = dailyHistory,
                        tasks = tasks,
                        achievements = achievements,
                        onClaimLaunchVipStar = onClaimLaunchVipStar,
                        onRenewVipStar = onRenewVipStar,
                        onClaimTask = onClaimTask,
                        onClaimAchievement = onClaimAchievement,
                        earlyClaimStatus = earlyClaimStatus,
                        onClaimEarlyCredits = { creditsManager.claimNextMonthEarly(currentUser.id, currentUser.vipStarActive) },
                        sponsoredAdsRepository = sponsoredAdsRepository,
                        eligibleSponsoredAd = eligibleSponsoredAd,
                        isLoadingEligibleAd = isLoadingEligibleAd,
                        adRewardWallet = adRewardWallet,
                        adRewardTransactions = adRewardTransactions,
                        onRefreshSponsoredAds = onRefreshSponsoredAds
                    )
                }
                PremiumScreenSection.SETTINGS -> {
                    BadgesAndSettingsSection(
                        currentUser = currentUser,
                        expiryDateText = expiryDateText,
                        onToggleBadgeVisibility = onToggleBadgeVisibility
                    )
                }
            }
        }
    }
}

// ==========================================
// SECTION A: PREMIUM BENEFITS
// ==========================================
@Composable
private fun PremiumBenefitsSection(
    isVipActive: Boolean,
    hardwareCapabilities: HardwareMediaCapabilities = HardwareMediaCapabilities(),
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .testTag("section_premium_benefits"),
        contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = VipGoldDark.copy(alpha = 0.15f),
                border = BorderStroke(1.dp, VipGold.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PremiumStarBadgeImage(size = 32.dp)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "AKASH SOCIAL Creator Suite",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = VipGold
                        )
                        Text(
                            text = "Earned through participation, never bought. 100% Free.",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Bolt, contentDescription = null, tint = VipGold, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Implemented Premium Benefits",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        item {
            BenefitCard(
                icon = Icons.Filled.Star,
                iconTint = VipGold,
                title = "Official Premium Star Badge",
                description = "Distinguished profile verification aura shown beside your name in the feed, reels, spotlight, and livestreams.",
                status = "Active & Implemented"
            )
        }

        item {
            BenefitCard(
                icon = Icons.Filled.MusicNote,
                iconTint = StarPrimaryLight,
                title = "Studio Audio Editing & Trimming",
                description = "Custom millisecond precision audio trimmer, volume controls, mute/unmute, and speed/pitch effects (Slowed & Reverb, Cyber Upbeat).",
                status = "Active & Implemented"
            )
        }

        item {
            BenefitCard(
                icon = Icons.Filled.Bookmark,
                iconTint = ReachCyanGlow,
                title = "Drafts with Attached Audio",
                description = "Save rich post drafts containing selected soundtracks, trimming bounds, and effects restored automatically across restarts.",
                status = "Active & Implemented"
            )
        }

        item {
            BenefitCard(
                icon = Icons.Filled.LocalFireDepartment,
                iconTint = StreakFlameLight,
                title = "Activity Streak Boosters",
                description = "Double streak bonus days and protection tokens to safeguard your daily creative momentum.",
                status = "Active & Implemented"
            )
        }

        item {
            BenefitCard(
                icon = Icons.Filled.Explore,
                iconTint = FriendEmerald,
                title = "Creator Spotlight Priority",
                description = "Eligible for featured placement in Community Spotlight across Trending, Fans, and Reach categories.",
                status = "Active & Implemented"
            )
        }

        item {
            BenefitCard(
                icon = Icons.Filled.Verified,
                iconTint = VipGold,
                title = "Badge Visibility Control",
                description = "Freely show or hide your Premium badge at any time from Settings without losing your underlying benefits.",
                status = "Active & Implemented"
            )
        }

        item {
            Spacer(modifier = Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Construction, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(17.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Under Development / Roadmap",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        item {
            BenefitCard(
                icon = Icons.Filled.Hd,
                iconTint = if (hardwareCapabilities.supports4kResolution) FriendEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                title = "4K & HDR Hardware Codec Check",
                description = hardwareCapabilities.pipelineSummary,
                status = when {
                    hardwareCapabilities.supportsHevc10BitHdr -> "4K + 10-bit HDR Ready"
                    hardwareCapabilities.supports4kResolution -> "4K Encoder Ready"
                    else -> "1080p Hardware Limit"
                },
                isUnderDevelopment = !hardwareCapabilities.supports4kResolution
            )
        }

        item {
            BenefitCard(
                icon = Icons.Filled.CloudSync,
                iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                title = "Multi-Device Cloud Sync",
                description = "Automatic cross-device profile synchronization. Currently data is safely saved on this device.",
                status = "Requires Cloud Backend",
                isUnderDevelopment = true
            )
        }
    }
}

@Composable
private fun BenefitCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color,
    title: String,
    description: String,
    status: String,
    isUnderDevelopment: Boolean = false
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            0.75.dp,
            if (isUnderDevelopment) MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(iconTint.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(20.dp))
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (isUnderDevelopment) MaterialTheme.colorScheme.surfaceVariant else FriendEmerald.copy(alpha = 0.15f)
                    ) {
                        Text(
                            text = status,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isUnderDevelopment) MaterialTheme.colorScheme.onSurfaceVariant else FriendEmerald,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = description,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 17.sp
                )
            }
        }
    }
}

// ==========================================
// SECTION B: FREE VS PREMIUM COMPARISON
// ==========================================
@Composable
private fun FreeVsPremiumSection(
    isVipActive: Boolean,
    hardwareCapabilities: HardwareMediaCapabilities = HardwareMediaCapabilities(),
    modifier: Modifier = Modifier
) {
    val categories = listOf(
        "All",
        "Social & Posting",
        "Profile",
        "Reels & Tools",
        "Music & Audio",
        "Messaging",
        "Creator Insights",
        "Badges & Themes",
        "Live Features"
    )
    var selectedCategory by remember { mutableStateOf("All") }
    var expandedFeatureId by remember { mutableStateOf<String?>(null) }

    val allComparisonItems = remember {
        listOf(
            // 1. Social and Posting Features
            ComparisonRow(
                id = "soc_view",
                feature = "Browse Feed & Stories",
                category = "Social & Posting",
                description = "Viewing creator posts, stories, photos, and public updates without limitations.",
                freeTier = "Unlimited Free",
                premiumTier = "Unlimited Free",
                status = "Fully Working",
                isEssentialFree = true
            ),
            ComparisonRow(
                id = "soc_post",
                feature = "Create Posts & StarClips",
                category = "Social & Posting",
                description = "Publishing text, photos, hashtags, user mentions, and community updates.",
                freeTier = "Unlimited Free",
                premiumTier = "Unlimited Free + Pro Border",
                status = "Fully Working",
                isEssentialFree = true
            ),
            ComparisonRow(
                id = "soc_interactions",
                feature = "Likes, Comments & Shares",
                category = "Social & Posting",
                description = "Engaging with creator content across feeds, direct reposting, and threaded replies.",
                freeTier = "Unlimited Free",
                premiumTier = "Unlimited Free + VIP Comment Star",
                status = "Fully Working",
                isEssentialFree = true
            ),
            ComparisonRow(
                id = "soc_pin",
                feature = "Pin Favorite Posts",
                category = "Social & Posting",
                description = "Pinning your best posts to the top of your creator profile for maximum reach.",
                freeTier = "1 Pinned Post",
                premiumTier = "Up to 3 Pinned Posts",
                status = "Fully Working",
                isEssentialFree = false
            ),

            // 2. Profile Customization
            ComparisonRow(
                id = "prof_bio",
                feature = "Creator Profile & Bio",
                category = "Profile",
                description = "Setting creator display name, unique handle, bio description, and profile picture.",
                freeTier = "Standard Bio (160 chars)",
                premiumTier = "Rich Bio + Verified Creator Links",
                status = "Fully Working",
                isEssentialFree = true
            ),
            ComparisonRow(
                id = "prof_glow",
                feature = "VIP Star Profile Aura",
                category = "Profile",
                description = "Distinguished golden gradient avatar ring and VIP star badge on your profile.",
                freeTier = "Standard Avatar Ring",
                premiumTier = "Golden Star Aura Ring 🌟",
                status = "Fully Working",
                isEssentialFree = false
            ),
            ComparisonRow(
                id = "prof_cover",
                feature = "Custom Animated Covers",
                category = "Profile",
                description = "Dynamic animated background banner for creator profile showcase.",
                freeTier = "Static Palette",
                premiumTier = "Dynamic Animated Covers",
                status = "Planned / Roadmap",
                isEssentialFree = false
            ),

            // 3. Reels & Creator Tools
            ComparisonRow(
                id = "reel_camerax",
                feature = "CameraX Reel Recording",
                category = "Reels & Tools",
                description = "Direct video recording with front/back camera, flash toggle, and timer countdown.",
                freeTier = "Full CameraX Access",
                premiumTier = "Full CameraX Access",
                status = "Fully Working",
                isEssentialFree = true
            ),
            ComparisonRow(
                id = "reel_drafts",
                feature = "Audio-Attached Drafts",
                category = "Reels & Tools",
                description = "Saving unfinished video, reel, and photo drafts with custom trimmed audio.",
                freeTier = "1 Local Draft",
                premiumTier = "Unlimited Drafts + Full Audio State",
                status = "Fully Working",
                isEssentialFree = false
            ),
            ComparisonRow(
                id = "reel_hd_export",
                feature = "4K / HDR Hardware Video Support",
                category = "Reels & Tools",
                description = hardwareCapabilities.pipelineSummary,
                freeTier = "Standard 1080p Capture",
                premiumTier = if (hardwareCapabilities.supportsHevc10BitHdr) "4K + 10-Bit HDR Supported" else if (hardwareCapabilities.supports4kResolution) "4K Codec Supported" else "1080p Device Codec",
                status = if (hardwareCapabilities.supports4kResolution) "Fully Working" else "Device Dependent",
                isEssentialFree = false
            ),

            // 4. Music & Audio Editing
            ComparisonRow(
                id = "aud_saf",
                feature = "Local Audio Import (SAF)",
                category = "Music & Audio",
                description = "Importing your device audio files using Android Storage Access Framework with zero broad storage permissions.",
                freeTier = "Full Access (Zero Permissions)",
                premiumTier = "Full Access (Zero Permissions)",
                status = "Fully Working",
                isEssentialFree = true
            ),
            ComparisonRow(
                id = "aud_playback",
                feature = "Real Audio Player & Seek",
                category = "Music & Audio",
                description = "Live MediaPlayer with interactive seekbar, volume controls, mute toggle, and audio focus management.",
                freeTier = "Full Player Controls",
                premiumTier = "Full Player Controls",
                status = "Fully Working",
                isEssentialFree = true
            ),
            ComparisonRow(
                id = "aud_trimmer",
                feature = "Studio Audio Trimmer & FX",
                category = "Music & Audio",
                description = "Segment trimming (start/end ms), audio volume scaling, and pitch/speed presets (Slowed & Reverb, Cyber Upbeat).",
                freeTier = "Full Track Attachment",
                premiumTier = "Studio Trimmer + Speed/Pitch FX",
                status = "Fully Working",
                isEssentialFree = false
            ),
            ComparisonRow(
                id = "aud_spotify",
                feature = "Spotify Music Linking",
                category = "Music & Audio",
                description = "Browse trending tracks with compliant deep-linking to official Spotify client per Spotify Developer Policy.",
                freeTier = "Full Compliant Linking",
                premiumTier = "Full Compliant Linking",
                status = "Fully Working",
                isEssentialFree = true
            ),

            // 5. Messaging & Chat Customization
            ComparisonRow(
                id = "msg_chat",
                feature = "Direct 1-on-1 Messaging",
                category = "Messaging",
                description = "Real-time private messaging, read receipts, and post attachments with online presence indicator.",
                freeTier = "Unlimited Messages",
                premiumTier = "Unlimited Messages + VIP Aura",
                status = "Fully Working",
                isEssentialFree = true
            ),
            ComparisonRow(
                id = "msg_calls",
                feature = "Voice & Video Calling",
                category = "Messaging",
                description = "High-definition creator audio and video calls with mute, speaker, and camera flip controls.",
                freeTier = "Full Calling Access",
                premiumTier = "Full Calling Access + VIP Caller Badge",
                status = "Fully Working",
                isEssentialFree = true
            ),
            ComparisonRow(
                id = "msg_themes",
                feature = "Chat Themes & Pro Stickers",
                category = "Messaging",
                description = "Custom bubble themes, animated creator reaction stickers, and gold text accents.",
                freeTier = "Default Modern Theme",
                premiumTier = "VIP Gold & Cyber Themes",
                status = "Under Development",
                isEssentialFree = false
            ),

            // 6. Creator Insights & Analytics
            ComparisonRow(
                id = "ins_reach",
                feature = "Organic Reach & Views Counter",
                category = "Creator Insights",
                description = "Authentic view count and unique creator account reach tracking without fabricated data.",
                freeTier = "Verified Reach & Views",
                premiumTier = "Verified Reach & Views",
                status = "Fully Working",
                isEssentialFree = true
            ),
            ComparisonRow(
                id = "ins_milestones",
                feature = "Reach Milestone Notifications",
                category = "Creator Insights",
                description = "Automated milestone awards (100+ Reach, Story 11, Reel 11) with notification badges.",
                freeTier = "Standard Notifications",
                premiumTier = "Instant Milestone Alerts + Streak Bonuses",
                status = "Fully Working",
                isEssentialFree = false
            ),
            ComparisonRow(
                id = "ins_demographics",
                feature = "Deep Audience Analytics",
                category = "Creator Insights",
                description = "Demographic breakdown by age group, follower geography, and peak viewing hours.",
                freeTier = "Basic Reach Total",
                premiumTier = "Full Demographics & Hourly Heatmap",
                status = "Planned / Roadmap",
                isEssentialFree = false
            ),

            // 7. Badges, Themes & Personalization
            ComparisonRow(
                id = "badge_star",
                feature = "Official Premium Star Badge",
                category = "Badges & Themes",
                description = "The distinguished golden 20-day VIP Star badge marking accomplished creators.",
                freeTier = "Not Included",
                premiumTier = "Earned 20-Day Official Star Badge 🌟",
                status = "Fully Working",
                isEssentialFree = false
            ),
            ComparisonRow(
                id = "badge_toggle",
                feature = "Badge Show / Hide Preference",
                category = "Badges & Themes",
                description = "Freely hide or show your Premium badge anytime from Settings without losing underlying benefits.",
                freeTier = "N/A",
                premiumTier = "Full Toggle Control",
                status = "Fully Working",
                isEssentialFree = false
            ),
            ComparisonRow(
                id = "theme_creator",
                feature = "Creator Dark & Gold Themes",
                category = "Badges & Themes",
                description = "Access to luxury creator colorways including Cyber Cyan and Royal Gold accent palettes.",
                freeTier = "Dark / Dynamic Theme",
                premiumTier = "Cyber Cyan & Royal Gold Themes",
                status = "Fully Working",
                isEssentialFree = false
            ),

            // 8. Live Features
            ComparisonRow(
                id = "live_view",
                feature = "Live Stream Viewing & Chat",
                category = "Live Features",
                description = "Watch ongoing creator live streams, participate in real-time chat, and send reactions.",
                freeTier = "Full Access & Chat",
                premiumTier = "Full Access + Highlighted Messages",
                status = "Fully Working",
                isEssentialFree = true
            ),
            ComparisonRow(
                id = "live_host",
                feature = "Host Live Broadcasts",
                category = "Live Features",
                description = "Go live to all creators with front/back camera streaming and real-time host chat moderation.",
                freeTier = "Full Broadcast Access",
                premiumTier = "Broadcast + Priority Spotlight Listing",
                status = "Fully Working",
                isEssentialFree = true
            ),
            ComparisonRow(
                id = "live_filters",
                feature = "Live Studio Virtual Filters",
                category = "Live Features",
                description = "Augmented reality beauty lighting, virtual stage backgrounds, and face tracking filters.",
                freeTier = "Clean Natural Camera",
                premiumTier = "Studio AR Lighting Filters",
                status = "Under Development",
                isEssentialFree = false
            ),

            // General Entitlement
            ComparisonRow(
                id = "cost_model",
                feature = "Cost / Payment Requirement",
                category = "Social & Posting",
                description = "AKASH SOCIAL creator model strictly eliminates subscriptions and paywalls. Premium is earned.",
                freeTier = "100% Free Forever",
                premiumTier = "100% Free (Earn via 100 Fans & 500 Reach)",
                status = "Fully Working",
                isEssentialFree = true
            )
        )
    }

    val filteredItems = remember(selectedCategory, allComparisonItems) {
        if (selectedCategory == "All") allComparisonItems
        else allComparisonItems.filter { it.category == selectedCategory }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .testTag("section_free_vs_premium"),
        contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Banner Card
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.CompareArrows, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Transparent Free vs Premium Matrix",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Essential social features (feeds, posting, chat, calls, audio playback, and live streaming) are 100% free forever. Premium adds distinguished creator aesthetics and studio tools, earned through participation rather than paywalls.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 17.sp
                    )
                }
            }
        }

        // Category Filter Chips (8 Categories per Prompt 5 Requirement 2)
        item {
            androidx.compose.foundation.lazy.LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
            ) {
                items(categories) { cat ->
                    val isCatSelected = selectedCategory == cat
                    FilterChip(
                        selected = isCatSelected,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat, fontSize = 11.5.sp, fontWeight = if (isCatSelected) FontWeight.Bold else FontWeight.Normal) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = StarPrimary,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }
        }

        // Table Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Feature & Category", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1.3f))
                Text("Free", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(0.9f), textAlign = TextAlign.Center)
                Text("Premium Pro", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = VipGold, modifier = Modifier.weight(1.1f), textAlign = TextAlign.End)
            }
        }

        // List of Comparison Items
        items(filteredItems) { item ->
            val isExpanded = expandedFeatureId == item.id
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(0.75.dp, if (isExpanded) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expandedFeatureId = if (isExpanded) null else item.id }
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1.3f)) {
                            Text(
                                text = item.feature,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = item.category,
                                fontSize = 10.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                            )
                        }
                        Text(
                            text = item.freeTier,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(0.9f),
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = item.premiumTier,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (item.isEssentialFree) FriendEmerald else VipGold,
                            modifier = Modifier.weight(1.1f),
                            textAlign = TextAlign.End
                        )
                    }

                    // Expandable Details (Description + Implementation Status)
                    AnimatedVisibility(visible = isExpanded) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                                .padding(10.dp)
                        ) {
                            Text(
                                text = item.description,
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                lineHeight = 16.sp
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    val statusColor = when (item.status) {
                                        "Fully Working" -> FriendEmerald
                                        "Under Development" -> ReachCyan
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                    val statusVector = when (item.status) {
                                        "Fully Working" -> Icons.Filled.CheckCircle
                                        "Under Development" -> Icons.Filled.Construction
                                        else -> Icons.Outlined.Assignment
                                    }
                                    Icon(statusVector, contentDescription = null, tint = statusColor, modifier = Modifier.size(13.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Status: ${item.status}",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = statusColor
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (item.isEssentialFree) FriendEmerald.copy(alpha = 0.15f) else VipGold.copy(alpha = 0.15f)
                                ) {
                                    Text(
                                        text = if (item.isEssentialFree) "Essential Free" else "Creator Pro",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (item.isEssentialFree) FriendEmerald else VipGold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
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

private data class ComparisonRow(
    val id: String,
    val feature: String,
    val category: String,
    val description: String,
    val freeTier: String,
    val premiumTier: String,
    val status: String,
    val isEssentialFree: Boolean
)

// ==========================================
// SECTION C: YOUR PROGRESS & DAILY TRACKING
// ==========================================
@Composable
private fun YourProgressSection(
    currentUser: User,
    userPosts: List<Post>,
    isFansQualified: Boolean,
    isReachQualified: Boolean,
    isQualified: Boolean,
    fansProgressFloat: Float,
    reachProgressFloat: Float,
    expiryDateText: String,
    dailyHistory: List<DailyProgressRecord>,
    tasks: List<TaskItem>,
    achievements: List<AchievementItem>,
    onClaimLaunchVipStar: () -> Unit,
    onRenewVipStar: () -> Unit,
    onClaimTask: (String) -> Unit,
    onClaimAchievement: (String) -> Unit,
    earlyClaimStatus: EarlyClaimStatus,
    onClaimEarlyCredits: () -> Result<EarlyClaimResult>,
    sponsoredAdsRepository: SponsoredAdsRepository? = null,
    eligibleSponsoredAd: EligibleAdResult = EligibleAdResult(),
    isLoadingEligibleAd: Boolean = false,
    adRewardWallet: AdRewardWallet = AdRewardWallet(),
    adRewardTransactions: List<AdRewardTransaction> = emptyList(),
    onRefreshSponsoredAds: (String?) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var progressTab by remember { mutableStateOf("Progress") } // "Progress", "Milestones", or "Tasks"

    val statusBadgeTitle: String
    val statusBadgeColor: Color
    val statusDescription: String

    when {
        currentUser.vipStarActive && currentUser.premiumSource == "TRIAL" -> {
            statusBadgeTitle = "20-DAY TRIAL ACTIVE"
            statusBadgeColor = FriendEmerald
            statusDescription = "Premium trial valid until $expiryDateText • 100% Free"
        }
        currentUser.vipStarActive && currentUser.premiumSource == "TASKS" -> {
            statusBadgeTitle = "PREMIUM EARNED THROUGH TASKS"
            statusBadgeColor = FriendEmerald
            statusDescription = "Earned via 100 Fans & 500 Reach milestones • Valid until $expiryDateText"
        }
        currentUser.isLaunchRewardClaimed || currentUser.premiumTrialStartedAtMs > 0L -> {
            statusBadgeTitle = "TRIAL CONCLUDED — EARN TO RENEW"
            statusBadgeColor = Color(0xFFF59E0B)
            statusDescription = "Initial 20-day trial concluded. Meet both creator thresholds below to renew for 20 days."
        }
        else -> {
            statusBadgeTitle = "20-DAY FREE STARTER TRIAL AVAILABLE"
            statusBadgeColor = VipGold
            statusDescription = "Activate your introductory 20-day trial of distinguished creator aura."
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .testTag("section_your_progress"),
        contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Status Card
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(0.75.dp, VipGold.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth().testTag("premium_progress_status_card")
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            PremiumStarBadgeImage(size = 32.dp)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Premium Creator Aura",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = statusBadgeColor.copy(alpha = 0.15f)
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
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    // Threshold 1: 100 Fans
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Group, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Genuine Fans: ${currentUser.fansCount}/100",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = "${(fansProgressFloat * 100).toInt()}%",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Black,
                            color = if (isFansQualified) FriendEmerald else MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { fansProgressFloat },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = if (isFansQualified) FriendEmerald else MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    // Threshold 2: 500 Reach (Mandatory 500, never 1,000)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.TrendingUp, contentDescription = null, tint = StreakFlame, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Organic Reach: ${currentUser.totalReach}/500",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = "${(reachProgressFloat * 100).toInt()}%",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Black,
                            color = if (isReachQualified) FriendEmerald else StreakFlame
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { reachProgressFloat },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = if (isReachQualified) FriendEmerald else StreakFlame,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    // Remaining status text
                    val remainingText = when {
                        isQualified -> "Both thresholds satisfied! Tap below to claim 20-Day Free Premium."
                        !isFansQualified && !isReachQualified -> "Remaining: ${100 - currentUser.fansCount} Fans and ${500 - currentUser.totalReach} Reach to qualify for 20-Day Premium renewal."
                        !isFansQualified -> "Remaining: ${100 - currentUser.fansCount} Fans to qualify for 20-Day Premium renewal."
                        else -> "Remaining: ${500 - currentUser.totalReach} Reach to qualify for 20-Day Premium renewal."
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

                    Spacer(modifier = Modifier.height(14.dp))

                    // Action buttons
                    if (!currentUser.isLaunchRewardClaimed && !currentUser.vipStarActive) {
                        Button(
                            onClick = onClaimLaunchVipStar,
                            colors = ButtonDefaults.buttonColors(containerColor = VipGoldDark),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("activate_premium_trial_button")
                        ) {
                            PremiumStarBadgeImage(size = 18.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Activate 20-Day Free Starter Trial", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    } else if (!currentUser.vipStarActive) {
                        Button(
                            onClick = onRenewVipStar,
                            enabled = isQualified,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VipGoldDark,
                                disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("claim_premium_renewal_button")
                        ) {
                            PremiumStarBadgeImage(size = 18.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isQualified) "Claim 20-Day Free Premium Renewal" else "Earn 100 Fans & 500 Reach to Renew",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = if (isQualified) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = FriendEmerald.copy(alpha = 0.12f),
                            border = BorderStroke(0.75.dp, FriendEmerald.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                PremiumStarBadgeImage(size = 20.dp)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Premium Active: $expiryDateText",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = FriendEmerald
                                )
                            }
                        }
                    }
                }
            }
        }

        // Sub-tabs: Daily Growth, Milestones, Active Tasks
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                listOf(
                    "Progress" to "Daily Growth",
                    "Milestones" to "Milestones",
                    "Tasks" to "Tasks"
                ).forEach { (key, label) ->
                    val isSelected = progressTab == key
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent)
                            .clickable { progressTab = key }
                            .padding(vertical = 8.dp)
                            .testTag("progress_subtab_${key.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            fontSize = 11.5.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        if (progressTab == "Milestones") {
            item {
                CreatorMilestonesSection(
                    user = currentUser,
                    userPosts = userPosts,
                    achievements = achievements,
                    onClaimAchievement = onClaimAchievement,
                    modifier = Modifier.testTag("premium_milestones_section")
                )
            }
        } else if (progressTab == "Progress") {
            // Daily Progress Cards
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.CalendarToday, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Daily Growth Snapshot",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = FriendEmerald.copy(alpha = 0.15f)
                            ) {
                                Text(
                                    text = "Local Storage Active",
                                    fontSize = 10.sp,
                                    color = FriendEmerald,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            MetricBox(title = "Fans", value = currentUser.fansCount.toString(), color = MaterialTheme.colorScheme.primary)
                            MetricBox(title = "Reach", value = currentUser.totalReach.toString(), color = StreakFlame)
                            MetricBox(title = "Streak", value = "${currentUser.streakDays}d", color = StreakFlameLight)
                            MetricBox(title = "Missions", value = currentUser.completedTasksCount.toString(), color = VipGold)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "• Last Activity Date: ${currentUser.lastStreakActivityDate.ifEmpty { "Today" }}\n• Stored on device • Cloud sync requires Firebase Backend configuration.",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 16.sp
                        )
                    }
                }
            }

            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.History, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Date-wise Progress History",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            if (dailyHistory.isEmpty()) {
                item {
                    Text(
                        text = "History recording active starting today. Complete daily posts, streaks, and missions to see your growth log.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(dailyHistory) { record ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = record.dateString,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Streak: ${record.streakDays}d • Missions: ${record.completedTasksToday}",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "Fans: ${record.fansCount} • Reach: ${record.totalReach}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = if (record.isPremiumEligible) "Eligible for Premium" else "In Progress",
                                    fontSize = 10.5.sp,
                                    fontWeight = if (record.isPremiumEligible) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (record.isPremiumEligible) FriendEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        } else {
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
            // Early Credit Claim Option inside Tasks section
            item {
                EarlyCreditClaimCard(
                    currentUser = currentUser,
                    earlyClaimStatus = earlyClaimStatus,
                    onClaimEarly = onClaimEarlyCredits
                )
            }
            // Tasks Section
            items(tasks) { task ->
                TaskCard(
                    task = task,
                    onClaim = { onClaimTask(task.id) }
                )
            }
        }
    }
}

@Composable
private fun MetricBox(title: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontSize = 15.sp, fontWeight = FontWeight.Black, color = color)
    }
}

// ==========================================
// SECTION D: BADGES & SETTINGS
// ==========================================
@Composable
private fun BadgesAndSettingsSection(
    currentUser: User,
    expiryDateText: String,
    onToggleBadgeVisibility: (String, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val isVipBadgeVisible = currentUser.isBadgeVisible("vip_star")

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .testTag("section_badges_settings"),
        contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.WorkspacePremium, contentDescription = null, tint = VipGold, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Premium Badge Preferences",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Customize badge visibility on your public profile, feed comments, and video clips. Hiding a badge never removes your underlying benefits or active trial entitlement.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 17.sp
                    )
                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            PremiumStarBadgeImage(size = 24.dp)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Show Premium Star Badge",
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (isVipBadgeVisible) "Visible to community" else "Hidden from profile",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Switch(
                            checked = isVipBadgeVisible,
                            onCheckedChange = { visible ->
                                onToggleBadgeVisibility("vip_star", visible)
                            },
                            modifier = Modifier.testTag("toggle_premium_badge_visibility")
                        )
                    }
                }
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Settings, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Entitlement & Platform Details",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))

                    DetailRow(label = "Current Plan", value = if (currentUser.vipStarActive) "Premium Creator Tier" else "Free Creator Tier")
                    DetailRow(label = "Entitlement Source", value = currentUser.premiumSource.ifEmpty { "FREE" })
                    DetailRow(label = "Trial / Renewal Duration", value = "20 Days per grant")
                    DetailRow(label = "Entitlement Expiry", value = expiryDateText)
                    DetailRow(label = "Data Persistence", value = "Local Device Storage Active")
                    DetailRow(label = "Cloud Cross-Device Sync", value = "Requires Firebase Provisioning")
                }
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Security, contentDescription = null, tint = FriendEmerald, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Access Protection: Entitlements are validated through server and local cryptographic timestamp checks. Client controls cannot forge verified status.",
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 16.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
    }
}
