package com.example.credits

import android.content.Context
import android.content.SharedPreferences
import com.example.BuildConfig
import com.example.calling.WebSocketSignalingService
import com.example.model.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.TimeUnit

/**
 * Enterprise Credits & Monthly Allocation Engine for AKASH SOCIAL.
 *
 * Rules:
 * 1. Exact Monthly Allocations:
 *    - Free Users: 10,000 credits
 *    - Paid Premium Users: 50,00,000 credits (5,000,000)
 * 2. Generation Costs:
 *    - AI Image: 25 credits per successful generation
 *    - AI Video: 50 credits per successful generation
 *    - AI Music: 100 credits per successful generation
 *    - Agent Chat: 0 credits
 * 3. Monthly Refresh Schedule:
 *    - Automatically on the first day of every month at 12:00 AM Indian Standard Time (Asia/Kolkata).
 *    - Never refreshes daily. Never refreshes on every app launch.
 *    - Never resets credits on logout, reinstall, or device change.
 *    - Prevents duplicate monthly allocations.
 * 4. Dynamic Display:
 *    - Dynamically formats upcoming refresh: "Next Credit Refresh: 01 [Month] [Year], 12:00 AM IST"
 * 5. Early Monthly Claim:
 *    - Grants upcoming month's credits early.
 *    - Skips the 1st-day allocation of that claimed month.
 *    - Resumes normal allocations from following month.
 */
class UserCreditsManager(private val context: Context?) {

    companion object {
        const val FREE_MONTHLY_CREDITS = 10_000L
        const val PREMIUM_MONTHLY_CREDITS = 5_000_000L // 50 Lakh credits

        const val COST_IMAGE_GENERATION = 25L
        const val COST_VIDEO_GENERATION = 50L
        const val COST_MUSIC_GENERATION = 100L
        const val COST_CHAT_GENERATION = 0L

        val IST_ZONE: TimeZone = TimeZone.getTimeZone("Asia/Kolkata")

        private const val PREFS_NAME = "akash_user_credits_prefs"
        private const val KEY_ACCOUNT_PREFIX = "credit_account_"

        @Volatile
        private var instance: UserCreditsManager? = null

        fun getInstance(context: Context?): UserCreditsManager {
            return instance ?: synchronized(this) {
                instance ?: UserCreditsManager(context?.applicationContext).also { instance = it }
            }
        }

        fun getCurrentMonthKey(date: Date = Date()): String {
            val sdf = SimpleDateFormat("yyyy-MM", Locale.US)
            sdf.timeZone = IST_ZONE
            return sdf.format(date)
        }

        fun getNextMonthKey(date: Date = Date()): String {
            val cal = Calendar.getInstance(IST_ZONE)
            cal.time = date
            cal.add(Calendar.MONTH, 1)
            val sdf = SimpleDateFormat("yyyy-MM", Locale.US)
            sdf.timeZone = IST_ZONE
            return sdf.format(cal.time)
        }

        fun formatMonthDisplayName(monthKey: String): String {
            return try {
                val parser = SimpleDateFormat("yyyy-MM", Locale.US)
                parser.timeZone = IST_ZONE
                val date = parser.parse(monthKey) ?: return monthKey
                val formatter = SimpleDateFormat("MMMM yyyy", Locale.US)
                formatter.timeZone = IST_ZONE
                formatter.format(date)
            } catch (_: Exception) {
                monthKey
            }
        }

        /**
         * Calculates dynamic next credit refresh date & time:
         * Formatted as "Next Credit Refresh: 01 [Month] [Year], 12:00 AM IST"
         *
         * Searches starting from upcoming month (k = 1, 2, ...).
         * If the upcoming month has been claimed early or fulfilled,
         * automatically advances by one additional monthly allocation cycle
         * to the earliest future month that has not yet been fulfilled.
         */
        fun getNextCreditRefreshInfo(
            claimedMonths: List<String> = emptyList(),
            fulfilledMonths: List<String> = emptyList(),
            baseDate: Date = Date()
        ): NextRefreshInfo {
            var k = 1
            var targetCal: Calendar
            var targetMonthKey: String

            while (true) {
                targetCal = Calendar.getInstance(IST_ZONE).apply {
                    time = baseDate
                    set(Calendar.DAY_OF_MONTH, 1)
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                    add(Calendar.MONTH, k)
                }

                val sdf = SimpleDateFormat("yyyy-MM", Locale.US).apply { timeZone = IST_ZONE }
                targetMonthKey = sdf.format(targetCal.time)

                // If this upcoming month is not claimed and not fulfilled, this is our next scheduled allocation!
                if (!claimedMonths.contains(targetMonthKey) && !fulfilledMonths.contains(targetMonthKey)) {
                    break
                }
                k++
                if (k > 24) break // Safety guard
            }

            val formatter = SimpleDateFormat("dd MMMM yyyy, hh:mm a 'IST'", Locale.US).apply {
                timeZone = IST_ZONE
            }
            val formattedDate = "Next Credit Refresh: " + formatter.format(targetCal.time)
            val timestampMs = targetCal.timeInMillis
            val diffMs = (timestampMs - System.currentTimeMillis()).coerceAtLeast(0L)
            val days = TimeUnit.MILLISECONDS.toDays(diffMs)
            val hours = (TimeUnit.MILLISECONDS.toHours(diffMs) % 24)
            val minutes = (TimeUnit.MILLISECONDS.toMinutes(diffMs) % 60)
            val seconds = (TimeUnit.MILLISECONDS.toSeconds(diffMs) % 60)

            val countdownText = if (days > 0) {
                "${days}d ${hours}h ${minutes}m"
            } else {
                "${hours}h ${minutes}m ${seconds}s"
            }

            return NextRefreshInfo(
                formattedDate = formattedDate,
                targetMonthKey = targetMonthKey,
                targetMonthDisplayName = formatMonthDisplayName(targetMonthKey),
                timestampMs = timestampMs,
                countdownText = countdownText,
                daysRemaining = days,
                hoursRemaining = hours,
                minutesRemaining = minutes,
                secondsRemaining = seconds
            )
        }

        fun getNextCreditRefreshFormatted(date: Date = Date()): String {
            val acc = instance?._currentAccount?.value
            val claimed = acc?.claimedMonths ?: emptyList()
            val fulfilled = acc?.fulfilledMonths ?: emptyList()
            return getNextCreditRefreshInfo(claimed, fulfilled, date).formattedDate
        }

        fun getNextCreditRefreshFormatted(account: UserCreditAccount?, date: Date = Date()): String {
            val claimed = account?.claimedMonths ?: instance?._currentAccount?.value?.claimedMonths ?: emptyList()
            val fulfilled = account?.fulfilledMonths ?: instance?._currentAccount?.value?.fulfilledMonths ?: emptyList()
            return getNextCreditRefreshInfo(claimed, fulfilled, date).formattedDate
        }
    }

    private val prefs: SharedPreferences? by lazy {
        context?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    private val coroutineScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    private var activeUserId: String = "user_akash_dev"
    private var activeIsPremium: Boolean = false

    private val _currentAccount = MutableStateFlow(
        UserCreditAccount(
            userId = activeUserId,
            balance = FREE_MONTHLY_CREDITS,
            initialBonusClaimed = true,
            claimedMonths = emptyList(),
            fulfilledMonths = listOf(getCurrentMonthKey()),
            lastAllocationMonth = getCurrentMonthKey(),
            creditsUsed = 0L,
            isPremium = false
        )
    )
    val currentAccount: StateFlow<UserCreditAccount> = _currentAccount.asStateFlow()

    private val _earlyClaimStatus = MutableStateFlow(
        run {
            val nextMonth = getNextMonthKey()
            val nextMonthName = formatMonthDisplayName(nextMonth)
            val refreshInfo = getNextCreditRefreshInfo(emptyList(), listOf(getCurrentMonthKey()))
            EarlyClaimStatus(
                isEligible = true,
                nextMonthKey = nextMonth,
                nextMonthDisplayName = nextMonthName,
                nextMonthAllocation = FREE_MONTHLY_CREDITS,
                isAlreadyClaimed = false,
                currentBalance = FREE_MONTHLY_CREDITS,
                statusMessage = "Eligible to claim next month's credits now!",
                nextRefreshDateFormatted = refreshInfo.formattedDate,
                nextRefreshTimestampMs = refreshInfo.timestampMs,
                countdownText = refreshInfo.countdownText
            )
        }
    )
    val earlyClaimStatus: StateFlow<EarlyClaimStatus> = _earlyClaimStatus.asStateFlow()

    private val _creditSummary = MutableStateFlow(
        run {
            val refreshInfo = getNextCreditRefreshInfo(emptyList(), listOf(getCurrentMonthKey()))
            CreditSummary(
                currentBalance = FREE_MONTHLY_CREDITS,
                monthlyAllocation = FREE_MONTHLY_CREDITS,
                creditsUsed = 0L,
                remainingCredits = FREE_MONTHLY_CREDITS,
                nextRefreshDateFormatted = refreshInfo.formattedDate,
                isEarlyClaimed = false,
                earlyClaimStatusMessage = "Eligible to claim next month's credits now!",
                nextRefreshTimestampMs = refreshInfo.timestampMs,
                countdownText = refreshInfo.countdownText
            )
        }
    )
    val creditSummary: StateFlow<CreditSummary> = _creditSummary.asStateFlow()

    private fun getProxyEndpoint(path: String): String {
        val rawSignalingUrl = try { BuildConfig.SIGNALING_SERVER_URL } catch (_: Throwable) { null }
            ?: System.getenv("SIGNALING_SERVER_URL")
            ?: "ws://10.0.2.2:8080/ws"
        val signalingUrl = WebSocketSignalingService.normalizeWebSocketUrl(rawSignalingUrl)
        return if (signalingUrl.startsWith("wss://", ignoreCase = true)) {
            signalingUrl.replace("wss://", "https://").replace("/ws", path)
        } else {
            signalingUrl.replace("ws://", "http://").replace("/ws", path)
        }
    }

    fun onUserChanged(userId: String, isPremium: Boolean) {
        activeUserId = userId
        activeIsPremium = isPremium
        loadUserCreditAccount(userId, isPremium)
    }

    @Synchronized
    fun loadUserCreditAccount(userId: String, isPremium: Boolean): UserCreditAccount {
        if (userId.isBlank() || userId.equals("guest", ignoreCase = true)) {
            val guestAccount = UserCreditAccount(
                userId = "guest",
                balance = 0L,
                initialBonusClaimed = false,
                creditsUsed = 0L,
                isPremium = false
            )
            _currentAccount.value = guestAccount
            updateEarlyClaimStatus(guestAccount, isPremium)
            updateCreditSummary(guestAccount, isPremium)
            return guestAccount
        }

        val jsonStr = prefs?.getString(KEY_ACCOUNT_PREFIX + userId, null)
        val account = if (jsonStr != null) {
            parseAccountJson(userId, jsonStr, isPremium)
        } else {
            val currentMonth = getCurrentMonthKey()
            val initialBalance = if (isPremium) PREMIUM_MONTHLY_CREDITS else FREE_MONTHLY_CREDITS
            val newAcc = UserCreditAccount(
                userId = userId,
                balance = initialBalance,
                initialBonusClaimed = true,
                claimedMonths = emptyList(),
                fulfilledMonths = listOf(currentMonth),
                lastAllocationMonth = currentMonth,
                creditsUsed = 0L,
                isPremium = isPremium
            )
            saveAccountLocally(newAcc)
            newAcc
        }

        // Automatic monthly check strictly on 1st day of month (Asia/Kolkata)
        val updatedWithMonthly = checkAndApplyMonthlyAllocationInternal(account, isPremium)
        _currentAccount.value = updatedWithMonthly
        updateEarlyClaimStatus(updatedWithMonthly, isPremium)
        updateCreditSummary(updatedWithMonthly, isPremium)

        // Sync with backend in background
        syncWithBackend(userId)

        return updatedWithMonthly
    }

    /**
     * Initializes exactly 10,000 credits for a newly registered eligible Free account.
     * Guaranteed to execute only ONCE per account. Never gives duplicate bonuses.
     */
    @Synchronized
    fun initAccountBonus(userId: String, isPremium: Boolean): UserCreditAccount {
        if (userId.isBlank() || userId.equals("guest", ignoreCase = true)) {
            return _currentAccount.value
        }

        val existing = prefs?.getString(KEY_ACCOUNT_PREFIX + userId, null)
        if (existing != null) {
            val parsed = parseAccountJson(userId, existing, isPremium)
            if (parsed.initialBonusClaimed) {
                _currentAccount.value = parsed
                updateEarlyClaimStatus(parsed, isPremium)
                updateCreditSummary(parsed, isPremium)
                return parsed
            }
        }

        val currentMonth = getCurrentMonthKey()
        val allocation = if (isPremium) PREMIUM_MONTHLY_CREDITS else FREE_MONTHLY_CREDITS
        val newAccount = UserCreditAccount(
            userId = userId,
            balance = allocation,
            initialBonusClaimed = true,
            claimedMonths = emptyList(),
            fulfilledMonths = listOf(currentMonth),
            lastAllocationMonth = currentMonth,
            creditsUsed = 0L,
            lastTransactionTimestampMs = System.currentTimeMillis(),
            isPremium = isPremium
        )

        saveAccountLocally(newAccount)
        _currentAccount.value = newAccount
        updateEarlyClaimStatus(newAccount, isPremium)
        updateCreditSummary(newAccount, isPremium)

        // Notify server of initial creation bonus
        coroutineScope.launch {
            try {
                val endpoint = getProxyEndpoint("/api/credits/init")
                val payload = JSONObject().apply {
                    put("userId", userId)
                    put("isPremium", isPremium)
                    put("amount", allocation)
                }
                val req = Request.Builder()
                    .url(endpoint)
                    .post(payload.toString().toRequestBody("application/json".toMediaType()))
                    .build()
                httpClient.newCall(req).execute().close()
            } catch (_: Exception) {}
        }

        return newAccount
    }

    /**
     * Deducts exact credits for a successful AI generation.
     * - Image: 25
     * - Video: 50
     * - Music: 100
     * - Chat: 0
     */
    @Synchronized
    fun deductCreditsForGeneration(userId: String = activeUserId, type: String): Result<Long> {
        val cost = when (type.lowercase()) {
            "image" -> COST_IMAGE_GENERATION
            "video" -> COST_VIDEO_GENERATION
            "music" -> COST_MUSIC_GENERATION
            "chat" -> COST_CHAT_GENERATION
            else -> COST_IMAGE_GENERATION
        }
        if (cost == 0L) return Result.success(_currentAccount.value.balance)

        val account = loadUserCreditAccount(userId, activeIsPremium)
        if (account.balance < cost) {
            return Result.failure(IllegalStateException("Insufficient credits: generation requires $cost credits, but available balance is ${account.balance}."))
        }

        val newBalance = account.balance - cost
        val newCreditsUsed = account.creditsUsed + cost
        val updated = account.copy(
            balance = newBalance,
            creditsUsed = newCreditsUsed,
            lastTransactionTimestampMs = System.currentTimeMillis()
        )
        saveAccountLocally(updated)
        _currentAccount.value = updated
        updateEarlyClaimStatus(updated, activeIsPremium)
        updateCreditSummary(updated, activeIsPremium)

        // Sync deduction with backend
        coroutineScope.launch {
            try {
                val endpoint = getProxyEndpoint("/api/credits/deduct")
                val payload = JSONObject().apply {
                    put("userId", userId)
                    put("type", type.lowercase())
                    put("amount", cost)
                }
                val req = Request.Builder()
                    .url(endpoint)
                    .post(payload.toString().toRequestBody("application/json".toMediaType()))
                    .build()
                httpClient.newCall(req).execute().close()
            } catch (_: Exception) {}
        }

        return Result.success(newBalance)
    }

    /**
     * Computes the real-time eligibility for claiming the next month's credits early.
     */
    fun getEarlyClaimStatus(userId: String = activeUserId, isPremium: Boolean = activeIsPremium): EarlyClaimStatus {
        val account = if (userId == activeUserId) _currentAccount.value else loadUserCreditAccount(userId, isPremium)
        val nextMonth = getNextMonthKey()
        val nextMonthName = formatMonthDisplayName(nextMonth)
        val allocation = if (isPremium) PREMIUM_MONTHLY_CREDITS else FREE_MONTHLY_CREDITS

        val isAlreadyClaimed = account.claimedMonths.contains(nextMonth) || account.fulfilledMonths.contains(nextMonth)
        val isGuest = userId.isBlank() || userId.equals("guest", ignoreCase = true)
        val isEligible = !isAlreadyClaimed && !isGuest

        val refreshInfo = getNextCreditRefreshInfo(account.claimedMonths, account.fulfilledMonths)

        val statusMessage = when {
            isGuest -> "Log in or register to claim AI credits."
            isAlreadyClaimed -> "Your next scheduled monthly credit allocation ($nextMonthName) is already claimed. Your following monthly allocation will arrive on ${refreshInfo.formattedDate.replace("Next Credit Refresh: ", "")} (${refreshInfo.countdownText} remaining)."
            else -> "Get your next month's AI credits right now!"
        }

        val status = EarlyClaimStatus(
            isEligible = isEligible,
            nextMonthKey = nextMonth,
            nextMonthDisplayName = nextMonthName,
            nextMonthAllocation = allocation,
            isAlreadyClaimed = isAlreadyClaimed,
            currentBalance = account.balance,
            statusMessage = statusMessage,
            nextRefreshDateFormatted = refreshInfo.formattedDate,
            nextRefreshTimestampMs = refreshInfo.timestampMs,
            countdownText = refreshInfo.countdownText
        )
        if (userId == activeUserId) {
            _earlyClaimStatus.value = status
            updateCreditSummary(account, isPremium)
        }
        return status
    }

    fun getCreditSummary(userId: String = activeUserId, isPremium: Boolean = activeIsPremium): CreditSummary {
        val account = if (userId == activeUserId) _currentAccount.value else loadUserCreditAccount(userId, isPremium)
        val allocation = if (isPremium) PREMIUM_MONTHLY_CREDITS else FREE_MONTHLY_CREDITS
        val earlyStatus = getEarlyClaimStatus(userId, isPremium)
        val refreshInfo = getNextCreditRefreshInfo(account.claimedMonths, account.fulfilledMonths)

        return CreditSummary(
            currentBalance = account.balance,
            monthlyAllocation = allocation,
            creditsUsed = account.creditsUsed,
            remainingCredits = account.balance,
            nextRefreshDateFormatted = refreshInfo.formattedDate,
            isEarlyClaimed = earlyStatus.isAlreadyClaimed,
            earlyClaimStatusMessage = earlyStatus.statusMessage,
            nextRefreshTimestampMs = refreshInfo.timestampMs,
            countdownText = refreshInfo.countdownText
        )
    }

    /**
     * Executes the early claim transaction atomically with full idempotency.
     */
    @Synchronized
    fun claimNextMonthEarly(userId: String = activeUserId, isPremium: Boolean = activeIsPremium): Result<EarlyClaimResult> {
        if (userId.isBlank() || userId.equals("guest", ignoreCase = true)) {
            return Result.failure(IllegalStateException("Guests cannot claim monthly credits."))
        }

        val current = loadUserCreditAccount(userId, isPremium)
        val nextMonth = getNextMonthKey()
        val nextMonthName = formatMonthDisplayName(nextMonth)
        val allocation = if (isPremium) PREMIUM_MONTHLY_CREDITS else FREE_MONTHLY_CREDITS

        // Idempotency: prevent double claim
        if (current.claimedMonths.contains(nextMonth) || current.fulfilledMonths.contains(nextMonth)) {
            return Result.failure(
                IllegalStateException(
                    "Your next scheduled monthly credit allocation is already claimed. Your following monthly allocation will resume normally."
                )
            )
        }

        val newBalance = current.balance + allocation
        val updatedClaimedMonths = (current.claimedMonths + nextMonth).distinct()
        val updatedFulfilledMonths = (current.fulfilledMonths + nextMonth).distinct()

        val updatedAccount = current.copy(
            balance = newBalance,
            claimedMonths = updatedClaimedMonths,
            fulfilledMonths = updatedFulfilledMonths,
            lastTransactionTimestampMs = System.currentTimeMillis()
        )

        saveAccountLocally(updatedAccount)
        _currentAccount.value = updatedAccount
        updateEarlyClaimStatus(updatedAccount, isPremium)
        updateCreditSummary(updatedAccount, isPremium)

        val refreshInfo = getNextCreditRefreshInfo(updatedClaimedMonths, updatedFulfilledMonths)

        // Sync early claim with backend server
        coroutineScope.launch {
            try {
                val endpoint = getProxyEndpoint("/api/credits/claim-early")
                val payload = JSONObject().apply {
                    put("userId", userId)
                    put("isPremium", isPremium)
                    put("claimedMonth", nextMonth)
                    put("amount", allocation)
                }
                val req = Request.Builder()
                    .url(endpoint)
                    .post(payload.toString().toRequestBody("application/json".toMediaType()))
                    .build()
                httpClient.newCall(req).execute().close()
            } catch (_: Exception) {}
        }

        val result = EarlyClaimResult(
            success = true,
            claimedMonth = nextMonth,
            claimedMonthDisplayName = nextMonthName,
            creditsGranted = allocation,
            newBalance = newBalance,
            message = "Your next month's credits have been claimed successfully!",
            subMessage = "Your next scheduled monthly credit allocation ($nextMonthName) is already claimed. Your following monthly allocation will arrive on ${refreshInfo.formattedDate.replace("Next Credit Refresh: ", "")} (${refreshInfo.countdownText} remaining).",
            updatedNextRefreshDateFormatted = refreshInfo.formattedDate,
            updatedNextRefreshTimestampMs = refreshInfo.timestampMs,
            updatedCountdownText = refreshInfo.countdownText
        )
        return Result.success(result)
    }

    /**
     * Automatic check on the 1st of each calendar month at 12:00 AM IST.
     * Skips allocation if the month was already claimed early; otherwise grants normal monthly credits.
     */
    @Synchronized
    fun checkAndApplyMonthlyAllocation(userId: String = activeUserId, isPremium: Boolean = activeIsPremium): UserCreditAccount {
        val account = loadUserCreditAccount(userId, isPremium)
        val updated = checkAndApplyMonthlyAllocationInternal(account, isPremium)
        _currentAccount.value = updated
        updateEarlyClaimStatus(updated, isPremium)
        updateCreditSummary(updated, isPremium)
        return updated
    }

    private fun checkAndApplyMonthlyAllocationInternal(account: UserCreditAccount, isPremium: Boolean): UserCreditAccount {
        if (account.userId.isBlank() || account.userId.equals("guest", ignoreCase = true)) {
            return account
        }

        val currentMonth = getCurrentMonthKey()
        // If current month's allocation was already fulfilled or claimed early, skip!
        if (account.fulfilledMonths.contains(currentMonth)) {
            return account
        }

        val allocation = if (isPremium) PREMIUM_MONTHLY_CREDITS else FREE_MONTHLY_CREDITS
        val newBalance = account.balance + allocation
        val updatedFulfilled = (account.fulfilledMonths + currentMonth).distinct()

        val updated = account.copy(
            balance = newBalance,
            fulfilledMonths = updatedFulfilled,
            lastAllocationMonth = currentMonth,
            creditsUsed = 0L, // reset monthly usage on new scheduled allocation
            lastTransactionTimestampMs = System.currentTimeMillis()
        )
        saveAccountLocally(updated)
        return updated
    }

    private fun updateEarlyClaimStatus(account: UserCreditAccount, isPremium: Boolean) {
        val nextMonth = getNextMonthKey()
        val nextMonthName = formatMonthDisplayName(nextMonth)
        val allocation = if (isPremium) PREMIUM_MONTHLY_CREDITS else FREE_MONTHLY_CREDITS

        val isAlreadyClaimed = account.claimedMonths.contains(nextMonth) || account.fulfilledMonths.contains(nextMonth)
        val isGuest = account.userId.isBlank() || account.userId.equals("guest", ignoreCase = true)
        val isEligible = !isAlreadyClaimed && !isGuest

        val refreshInfo = getNextCreditRefreshInfo(account.claimedMonths, account.fulfilledMonths)

        val statusMessage = when {
            isGuest -> "Log in or register to claim AI credits."
            isAlreadyClaimed -> "Your next scheduled monthly credit allocation ($nextMonthName) is already claimed. Your following monthly allocation will arrive on ${refreshInfo.formattedDate.replace("Next Credit Refresh: ", "")} (${refreshInfo.countdownText} remaining)."
            else -> "Get your next month's AI credits right now!"
        }

        _earlyClaimStatus.value = EarlyClaimStatus(
            isEligible = isEligible,
            nextMonthKey = nextMonth,
            nextMonthDisplayName = nextMonthName,
            nextMonthAllocation = allocation,
            isAlreadyClaimed = isAlreadyClaimed,
            currentBalance = account.balance,
            statusMessage = statusMessage,
            nextRefreshDateFormatted = refreshInfo.formattedDate,
            nextRefreshTimestampMs = refreshInfo.timestampMs,
            countdownText = refreshInfo.countdownText
        )
    }

    private fun updateCreditSummary(account: UserCreditAccount, isPremium: Boolean) {
        val allocation = if (isPremium) PREMIUM_MONTHLY_CREDITS else FREE_MONTHLY_CREDITS
        val earlyStatus = _earlyClaimStatus.value
        val refreshInfo = getNextCreditRefreshInfo(account.claimedMonths, account.fulfilledMonths)

        _creditSummary.value = CreditSummary(
            currentBalance = account.balance,
            monthlyAllocation = allocation,
            creditsUsed = account.creditsUsed,
            remainingCredits = account.balance,
            nextRefreshDateFormatted = refreshInfo.formattedDate,
            isEarlyClaimed = earlyStatus.isAlreadyClaimed,
            earlyClaimStatusMessage = earlyStatus.statusMessage,
            nextRefreshTimestampMs = refreshInfo.timestampMs,
            countdownText = refreshInfo.countdownText
        )
    }

    private fun saveAccountLocally(account: UserCreditAccount) {
        val json = JSONObject().apply {
            put("userId", account.userId)
            put("balance", account.balance)
            put("initialBonusClaimed", account.initialBonusClaimed)
            put("claimedMonths", JSONArray(account.claimedMonths))
            put("fulfilledMonths", JSONArray(account.fulfilledMonths))
            put("lastAllocationMonth", account.lastAllocationMonth)
            put("creditsUsed", account.creditsUsed)
            put("lastTransactionTimestampMs", account.lastTransactionTimestampMs)
            put("isPremium", account.isPremium)
        }
        prefs?.edit()?.putString(KEY_ACCOUNT_PREFIX + account.userId, json.toString())?.commit()
    }

    private fun parseAccountJson(userId: String, jsonStr: String, isPremium: Boolean): UserCreditAccount {
        return try {
            val json = JSONObject(jsonStr)
            val claimedArr = json.optJSONArray("claimedMonths") ?: JSONArray()
            val claimed = (0 until claimedArr.length()).map { claimedArr.getString(it) }

            val fulfilledArr = json.optJSONArray("fulfilledMonths") ?: JSONArray()
            val fulfilled = (0 until fulfilledArr.length()).map { fulfilledArr.getString(it) }

            UserCreditAccount(
                userId = userId,
                balance = json.optLong("balance", 0L),
                initialBonusClaimed = json.optBoolean("initialBonusClaimed", false),
                claimedMonths = claimed,
                fulfilledMonths = fulfilled,
                lastAllocationMonth = json.optString("lastAllocationMonth", ""),
                creditsUsed = json.optLong("creditsUsed", 0L),
                lastTransactionTimestampMs = json.optLong("lastTransactionTimestampMs", System.currentTimeMillis()),
                isPremium = isPremium
            )
        } catch (_: Exception) {
            UserCreditAccount(userId = userId, isPremium = isPremium)
        }
    }

    private fun syncWithBackend(userId: String) {
        coroutineScope.launch {
            try {
                val endpoint = getProxyEndpoint("/api/credits/status?userId=$userId")
                val req = Request.Builder().url(endpoint).get().build()
                val resp = httpClient.newCall(req).execute()
                if (resp.isSuccessful) {
                    val body = resp.body?.string() ?: return@launch
                    val json = JSONObject(body)
                    if (json.optString("status") == "ok") {
                        val serverBalance = json.optLong("balance", -1L)
                        val serverUsed = json.optLong("creditsUsed", 0L)
                        if (serverBalance >= 0L) {
                            val curr = _currentAccount.value
                            if (curr.userId == userId && (serverBalance != curr.balance || serverUsed != curr.creditsUsed)) {
                                val synced = curr.copy(balance = serverBalance, creditsUsed = serverUsed)
                                saveAccountLocally(synced)
                                _currentAccount.value = synced
                                updateEarlyClaimStatus(synced, curr.isPremium)
                                updateCreditSummary(synced, curr.isPremium)
                            }
                        }
                    }
                }
            } catch (_: Exception) {}
        }
    }

    fun clearForTesting() {
        prefs?.edit()?.clear()?.commit()
    }
}
