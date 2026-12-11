package com.example.model

enum class AdAnalyticsRange(val apiKey: String, val label: String) {
    TODAY("today", "Today"),
    YESTERDAY("yesterday", "Yesterday"),
    LAST_7_DAYS("7d", "7 Days"),
    LAST_30_DAYS("30d", "30 Days"),
    ALL_TIME("all", "All Time"),
    CUSTOM("custom", "Custom")
}

object AdPolicyCategories {
    val SAFE_CATEGORIES = listOf(
        "Food & Dining",
        "Apparel & Fashion",
        "Technology",
        "Education",
        "Fitness & Wellness",
        "Entertainment",
        "Local Business",
        "Lifestyle",
        "Home & Living",
        "Travel & Hospitality"
    )

    private val PROHIBITED_KEYWORDS = setOf(
        "gambling", "betting", "casino", "poker", "lottery",
        "adult", "18+", "nsfw", "porn", "phishing", "scam",
        "fraud", "crypto_scam", "weapons", "firearms", "drugs",
        "narcotics", "tobacco", "vape", "malware", "deceptive"
    )

    fun isProhibited(category: String): Boolean {
        val lower = category.trim().lowercase()
        return PROHIBITED_KEYWORDS.any { lower.contains(it) }
    }
}

data class SponsoredAdCampaign(
    val id: String = "",
    val sponsorName: String = "",
    val sponsorLogoUrl: String = "",
    val category: String = "Local Business",
    val title: String = "",
    val description: String = "",
    val thumbnailUrl: String = "",
    val videoUrl: String = "",
    val videoDurationSeconds: Int = 15,
    val startAtMs: Long = 0L,
    val endAtMs: Long = 0L,
    val rewardAmount: Long = 25L,
    val completionPercentRequired: Int = 90,
    val minWatchSecondsRequired: Int = 12,
    val maxEligibleCompletions: Int = 100,
    val totalBudget: Long = 2500L,
    val remainingBudget: Long = 2500L,
    val perUserLimit: Int = 1,
    val dailyFrequencyCap: Int = 1,
    val status: String = "DRAFT",
    val effectiveStatus: String = "DRAFT",
    val verifiedCompletionsCount: Int = 0,
    val totalStartsCount: Int = 0,
    val totalDistributedRewards: Long = 0L,
    val createdAtMs: Long = 0L,
    val updatedAtMs: Long = 0L,
    val userCompletionsCount: Int = 0,
    val userTodayCompletionsCount: Int = 0,
    val userRemainingParticipations: Int = 1
) {
    val hasWatchConditionsMetText: String
        get() = "Watch at least $completionPercentRequired% (${minWatchSecondsRequired}s of ${videoDurationSeconds}s) to earn $rewardAmount Ad Coins"
}

data class EligibleAdResult(
    val campaign: SponsoredAdCampaign? = null,
    val eligibleCount: Int = 0,
    val otherEligibleCount: Int = 0,
    val reason: String = ""
)

data class AdWatchSession(
    val sessionId: String,
    val watchToken: String,
    val campaignId: String,
    val requiredWatchSeconds: Int,
    val rewardAmount: Long,
    val startedAtMs: Long
)

data class AdRewardTransaction(
    val id: String,
    val userId: String,
    val campaignId: String,
    val campaignTitle: String,
    val sponsorName: String,
    val amount: Long,
    val status: String,
    val sessionId: String,
    val createdAtMs: Long,
    val dateKeyIST: String
)

data class AdRewardWallet(
    val userId: String = "",
    val balance: Long = 0L,
    val lifetimeEarned: Long = 0L,
    val completedAdsCount: Int = 0,
    val lastRewardedAtMs: Long = 0L
)

data class AdDailyAnalyticsRow(
    val date: String,
    val starts: Int,
    val completions: Int,
    val uniqueViewers: Int,
    val repeatViewers: Int,
    val rewardsDistributed: Long
)

data class AdAnalyticsReport(
    val campaignId: String,
    val campaignTitle: String,
    val sponsorName: String,
    val campaignStatus: String,
    val startAtMs: Long,
    val endAtMs: Long,
    val timezone: String,
    val filterRange: String,
    val filterStartDate: String,
    val filterEndDate: String,
    val totalStarts: Int,
    val totalCompletions: Int,
    val uniqueViewers: Int,
    val repeatViewers: Int,
    val completionRatePercent: Double,
    val totalRewardsDistributed: Long,
    val lifetimeRewardsDistributed: Long,
    val remainingBudget: Long,
    val totalBudget: Long,
    val dailyBreakdown: List<AdDailyAnalyticsRow>
)

data class OwnerBackendAuthState(
    val ownerUserId: String = "user_akash_dev",
    val isConfigured: Boolean = false,
    val requiresSetup: Boolean = true,
    val hasRecoverySecret: Boolean = false,
    val hasEnvAdminSecret: Boolean = false,
    val backendReachable: Boolean = false,
    val isAuthenticated: Boolean = false,
    val tokenExpiresAtMs: Long = 0L,
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

sealed class AdAssetUploadState {
    object Idle : AdAssetUploadState()
    data class Uploading(val kind: String, val fileName: String, val progress: Float) : AdAssetUploadState()
    data class Success(val kind: String, val mediaUrl: String, val fileName: String, val durationSeconds: Int = 0) : AdAssetUploadState()
    data class Error(val kind: String, val message: String) : AdAssetUploadState()
}

data class CampaignDraftInput(
    val existingId: String? = null,
    val sponsorName: String = "",
    val sponsorLogoUrl: String = "",
    val category: String = "Local Business",
    val title: String = "",
    val description: String = "",
    val thumbnailUrl: String = "",
    val videoUrl: String = "",
    val videoDurationSeconds: Int = 15,
    val startAtMs: Long = System.currentTimeMillis(),
    val endAtMs: Long = System.currentTimeMillis() + 7L * 86_400_000L,
    val rewardAmount: Long = 25L,
    val completionPercentRequired: Int = 90,
    val minWatchSecondsRequired: Int = 13,
    val maxEligibleCompletions: Int = 100,
    val totalBudget: Long = 2500L,
    val perUserLimit: Int = 1,
    val dailyFrequencyCap: Int = 1,
    val publishImmediately: Boolean = true
)
