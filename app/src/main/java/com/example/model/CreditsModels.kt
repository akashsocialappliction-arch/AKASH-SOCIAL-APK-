package com.example.model

/**
 * Data models for AKASH SOCIAL AI Credits System & Early Monthly Claim.
 *
 * Rules:
 * - Free account monthly allocation: 10,000 credits
 * - Paid Premium monthly allocation: 5,000,000 credits (50 Lakh)
 * - Initial account creation bonus: exactly 10,000 credits once per eligible account
 * - Early claim grants next calendar month's allocation immediately and skips that month's scheduled grant
 * - Next credit refresh dynamically formatted: "Next Credit Refresh: 01 [Month] [Year], 12:00 AM IST"
 */
enum class CreditTransactionType {
    INITIAL_BONUS,
    MONTHLY_ALLOCATION,
    EARLY_CLAIM,
    GENERATION_DEDUCTION,
    REFUND
}

data class CreditTransaction(
    val id: String,
    val type: CreditTransactionType,
    val amount: Long,
    val balanceBefore: Long,
    val balanceAfter: Long,
    val targetMonth: String? = null,
    val timestampMs: Long = System.currentTimeMillis(),
    val description: String = ""
)

data class UserCreditAccount(
    val userId: String,
    val balance: Long = 0L,
    val initialBonusClaimed: Boolean = false,
    val claimedMonths: List<String> = emptyList(),
    val fulfilledMonths: List<String> = emptyList(),
    val lastAllocationMonth: String = "",
    val creditsUsed: Long = 0L,
    val lastTransactionTimestampMs: Long = System.currentTimeMillis(),
    val isPremium: Boolean = false
)

data class NextRefreshInfo(
    val formattedDate: String,
    val targetMonthKey: String,
    val targetMonthDisplayName: String,
    val timestampMs: Long,
    val countdownText: String,
    val daysRemaining: Long,
    val hoursRemaining: Long,
    val minutesRemaining: Long,
    val secondsRemaining: Long
)

data class EarlyClaimStatus(
    val isEligible: Boolean,
    val nextMonthKey: String,
    val nextMonthDisplayName: String,
    val nextMonthAllocation: Long,
    val isAlreadyClaimed: Boolean,
    val currentBalance: Long,
    val statusMessage: String,
    val nextRefreshDateFormatted: String = "",
    val nextRefreshTimestampMs: Long = 0L,
    val countdownText: String = ""
)

data class EarlyClaimResult(
    val success: Boolean,
    val claimedMonth: String,
    val claimedMonthDisplayName: String,
    val creditsGranted: Long,
    val newBalance: Long,
    val message: String,
    val subMessage: String,
    val updatedNextRefreshDateFormatted: String = "",
    val updatedNextRefreshTimestampMs: Long = 0L,
    val updatedCountdownText: String = ""
)

/**
 * Detailed real-time summary for UI display in AI Super Studio and Tasks section.
 */
data class CreditSummary(
    val currentBalance: Long,
    val monthlyAllocation: Long,
    val creditsUsed: Long,
    val remainingCredits: Long,
    val nextRefreshDateFormatted: String,
    val isEarlyClaimed: Boolean,
    val earlyClaimStatusMessage: String,
    val nextRefreshTimestampMs: Long = 0L,
    val countdownText: String = ""
)
