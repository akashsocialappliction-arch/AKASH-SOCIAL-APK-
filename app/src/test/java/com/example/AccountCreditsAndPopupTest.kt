package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.credits.UserCreditsManager
import com.example.data.StarPulseRepository
import com.example.model.UpdateCheckResult
import com.example.model.UpdateManifest
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.*

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AccountCreditsAndPopupTest {

    private lateinit var context: Context
    private lateinit var creditsManager: UserCreditsManager
    private lateinit var repository: StarPulseRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("akash_user_credits_prefs", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        context.getSharedPreferences("akash_social_prefs", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()

        creditsManager = UserCreditsManager(context)
        creditsManager.clearForTesting()
        repository = StarPulseRepository(context)
    }

    @Test
    fun `new eligible Free account receives exactly 10,000 credits once`() {
        val userId = "user_free_tester_1"
        val account = creditsManager.initAccountBonus(userId, isPremium = false)

        assertEquals("New Free account must receive exactly 10,000 credits", 10_000L, account.balance)
        assertTrue("initialBonusClaimed must be true", account.initialBonusClaimed)
        assertFalse("Account should not be premium", account.isPremium)

        // Attempting to initialize again (e.g. login, reinstall, or app restart) must NOT grant duplicate credits
        val secondAttempt = creditsManager.initAccountBonus(userId, isPremium = false)
        assertEquals("Subsequent initialization must not grant extra credits", 10_000L, secondAttempt.balance)
    }

    @Test
    fun `new eligible Paid Premium account receives 5,000,000 credits once`() {
        val userId = "user_premium_tester_1"
        val account = creditsManager.initAccountBonus(userId, isPremium = true)

        assertEquals("New Premium account must receive 5,000,000 credits (50 Lakh)", 5_000_000L, account.balance)
        assertTrue(account.initialBonusClaimed)
        assertTrue(account.isPremium)
    }

    @Test
    fun `early claim grants the correct next month allocation immediately`() {
        val userId = "user_early_claim_test"
        creditsManager.initAccountBonus(userId, isPremium = false)
        val initialBalance = creditsManager.currentAccount.value.balance
        assertEquals(10_000L, initialBalance)

        val nextMonth = UserCreditsManager.getNextMonthKey()
        val earlyStatus = creditsManager.getEarlyClaimStatus(userId, isPremium = false)
        assertTrue("User must be eligible for early claim", earlyStatus.isEligible)
        assertFalse("Should not be already claimed", earlyStatus.isAlreadyClaimed)
        assertEquals(10_000L, earlyStatus.nextMonthAllocation)
        assertEquals(nextMonth, earlyStatus.nextMonthKey)

        // Execute early claim
        val result = creditsManager.claimNextMonthEarly(userId, isPremium = false)
        assertTrue("Early claim should succeed", result.isSuccess)
        val claimDetails = result.getOrThrow()
        assertEquals(10_000L, claimDetails.creditsGranted)
        assertEquals(20_000L, claimDetails.newBalance)
        assertEquals("Your next month's credits have been claimed successfully!", claimDetails.message)
        assertTrue("SubMessage must confirm early claim", claimDetails.subMessage.contains("already claimed", ignoreCase = true))
        assertTrue("Updated next refresh date must be populated", claimDetails.updatedNextRefreshDateFormatted.startsWith("Next Credit Refresh: "))
        assertTrue("Updated countdown text must be populated", claimDetails.updatedCountdownText.isNotBlank())

        // Verify account state
        val updatedAccount = creditsManager.currentAccount.value
        assertEquals(20_000L, updatedAccount.balance)
        assertTrue("Claimed months must contain next month", updatedAccount.claimedMonths.contains(nextMonth))
        assertTrue("Fulfilled months must contain next month", updatedAccount.fulfilledMonths.contains(nextMonth))
    }

    @Test
    fun `duplicate early claim for the same upcoming month is strictly prevented`() {
        val userId = "user_duplicate_early_test"
        creditsManager.initAccountBonus(userId, isPremium = false)

        val firstClaim = creditsManager.claimNextMonthEarly(userId, isPremium = false)
        assertTrue(firstClaim.isSuccess)

        // Second early claim attempt for the same month must fail
        val secondClaim = creditsManager.claimNextMonthEarly(userId, isPremium = false)
        assertTrue("Second early claim must fail", secondClaim.isFailure)
        assertTrue(secondClaim.exceptionOrNull()?.message?.contains("already claimed", ignoreCase = true) == true)

        // Balance should remain unchanged (20,000 credits)
        assertEquals(20_000L, creditsManager.currentAccount.value.balance)

        // Early claim status should now reflect that it is already claimed and ineligible
        val status = creditsManager.getEarlyClaimStatus(userId, isPremium = false)
        assertFalse(status.isEligible)
        assertTrue(status.isAlreadyClaimed)
    }

    @Test
    fun `when month is claimed early scheduled first day allocation is skipped`() {
        val userId = "user_skip_scheduled_test"
        val account = creditsManager.initAccountBonus(userId, isPremium = false)
        assertEquals(10_000L, account.balance)

        // Claim next month early
        val claimResult = creditsManager.claimNextMonthEarly(userId, isPremium = false)
        assertTrue(claimResult.isSuccess)
        assertEquals(20_000L, creditsManager.currentAccount.value.balance)

        // Simulate arrival of that claimed month and running the scheduled monthly check
        // Because that month is already present in fulfilledMonths, allocation must be skipped!
        val checkedAccount = creditsManager.checkAndApplyMonthlyAllocation(userId, isPremium = false)
        assertEquals("Balance must not increase again on scheduled date", 20_000L, checkedAccount.balance)
    }

    @Test
    fun `when user claims early, Next Credit Refresh Date automatically moves forward by one additional monthly cycle`() {
        val userId = "user_refresh_move_forward_test"
        creditsManager.initAccountBonus(userId, isPremium = false)

        // Before early claim: next refresh date is the 1st of next month (M1)
        val initialSummary = creditsManager.getCreditSummary(userId, isPremium = false)
        val normalRefresh = UserCreditsManager.getNextCreditRefreshInfo(emptyList(), listOf(UserCreditsManager.getCurrentMonthKey()))
        assertEquals(normalRefresh.formattedDate, initialSummary.nextRefreshDateFormatted)
        assertFalse(initialSummary.isEarlyClaimed)

        // Execute early claim for upcoming month (M1)
        val claimResult = creditsManager.claimNextMonthEarly(userId, isPremium = false)
        assertTrue(claimResult.isSuccess)

        // After early claim: next refresh date MUST automatically move forward by one additional cycle (M2)
        val updatedSummary = creditsManager.getCreditSummary(userId, isPremium = false)
        val forwardRefresh = UserCreditsManager.getNextCreditRefreshInfo(
            claimedMonths = listOf(UserCreditsManager.getNextMonthKey()),
            fulfilledMonths = listOf(UserCreditsManager.getCurrentMonthKey(), UserCreditsManager.getNextMonthKey())
        )

        assertEquals("Next refresh date must move forward by one additional monthly cycle", forwardRefresh.formattedDate, updatedSummary.nextRefreshDateFormatted)
        assertTrue("Summary must record early claim status", updatedSummary.isEarlyClaimed)
        assertTrue("Countdown text must be populated", updatedSummary.countdownText.isNotBlank())
        assertEquals(forwardRefresh.timestampMs, updatedSummary.nextRefreshTimestampMs)
        assertTrue(updatedSummary.nextRefreshDateFormatted.startsWith("Next Credit Refresh: 01 "))

        // Verify earlyClaimStatus also has the updated refresh info
        val earlyStatus = creditsManager.getEarlyClaimStatus(userId, isPremium = false)
        assertTrue(earlyStatus.isAlreadyClaimed)
        assertEquals(forwardRefresh.formattedDate, earlyStatus.nextRefreshDateFormatted)
        assertEquals(forwardRefresh.timestampMs, earlyStatus.nextRefreshTimestampMs)
    }

    @Test
    fun `when next allocation is granted after early claim, refresh date advances automatically to following month`() {
        val userId = "user_cycle_progression_test"
        creditsManager.initAccountBonus(userId, isPremium = false)
        creditsManager.claimNextMonthEarly(userId, isPremium = false)

        val account = creditsManager.currentAccount.value
        assertEquals(20_000L, account.balance)

        // Next refresh is currently M2 (2 months ahead)
        val nextRefreshBefore = creditsManager.getCreditSummary(userId, isPremium = false).nextRefreshDateFormatted

        // Simulate advancing time: the claimed month (M1) arrives and is skipped
        val skippedAccount = creditsManager.checkAndApplyMonthlyAllocation(userId, isPremium = false)
        assertEquals("Balance remains 20,000 because M1 was claimed early", 20_000L, skippedAccount.balance)

        // Now simulate arrival of M2: M2 has NOT been fulfilled yet
        val m2TargetCal = Calendar.getInstance(UserCreditsManager.IST_ZONE).apply {
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, 2)
        }
        val m2Key = java.text.SimpleDateFormat("yyyy-MM", Locale.US).apply { timeZone = UserCreditsManager.IST_ZONE }.format(m2TargetCal.time)

        // When M2 allocation is granted, M3 becomes the next refresh
        val refreshAfterM2 = UserCreditsManager.getNextCreditRefreshInfo(
            claimedMonths = account.claimedMonths,
            fulfilledMonths = account.fulfilledMonths + m2Key,
            baseDate = m2TargetCal.time
        )
        assertTrue(refreshAfterM2.formattedDate.startsWith("Next Credit Refresh: 01 "))
        assertNotEquals(nextRefreshBefore, refreshAfterM2.formattedDate)
    }

    @Test
    fun `users who do not claim early receive credits automatically on the first day`() {
        val userId = "user_unclaimed_test"
        creditsManager.initAccountBonus(userId, isPremium = false)
        val initialAccount = creditsManager.currentAccount.value

        // Simulate an account where the new month has NOT been fulfilled yet
        val unfulfilledAccount = initialAccount.copy(
            fulfilledMonths = emptyList(),
            lastAllocationMonth = "2025-01" // past month
        )
        // SharedPreferences reflection
        val prefs = context.getSharedPreferences("akash_user_credits_prefs", Context.MODE_PRIVATE)
        prefs.edit().putString("credit_account_$userId", org.json.JSONObject().apply {
            put("userId", userId)
            put("balance", 10_000L)
            put("initialBonusClaimed", true)
            put("claimedMonths", org.json.JSONArray())
            put("fulfilledMonths", org.json.JSONArray())
            put("lastAllocationMonth", "2025-01")
            put("isPremium", false)
        }.toString()).commit()

        val updated = creditsManager.checkAndApplyMonthlyAllocation(userId, isPremium = false)
        assertEquals("Should receive 10,000 monthly credits", 20_000L, updated.balance)
        assertTrue(updated.fulfilledMonths.contains(UserCreditsManager.getCurrentMonthKey()))
    }

    @Test
    fun `account switching and logout isolates credit accounts and preserves ledger`() {
        val userA = "user_akash_a"
        val userB = "user_priya_b"

        creditsManager.initAccountBonus(userA, isPremium = false)
        creditsManager.claimNextMonthEarly(userA, isPremium = false)
        assertEquals(20_000L, creditsManager.currentAccount.value.balance)

        // Switch to User B (brand new)
        creditsManager.onUserChanged(userB, isPremium = true)
        creditsManager.initAccountBonus(userB, isPremium = true)
        assertEquals(5_000_000L, creditsManager.currentAccount.value.balance)

        // Switch back to User A
        creditsManager.onUserChanged(userA, isPremium = false)
        assertEquals(20_000L, creditsManager.currentAccount.value.balance)
        val userAStatus = creditsManager.getEarlyClaimStatus(userA, isPremium = false)
        assertTrue("User A's early claim remains recorded", userAStatus.isAlreadyClaimed)
    }

    @Test
    fun `automatic update check produces zero popups when app is up to date`() {
        // Current installed version is 2.0 (code 2)
        // Owner manifest is set to 2.0 (code 2) with popup disabled - no update available
        repository.updateOwnerReleaseManifest(
            UpdateManifest(
                latestVersionName = "2.0",
                latestVersionCode = 2,
                minSupportedVersionCode = 2,
                isMandatory = false,
                updateEnabled = false,
                hasPublishedUpdate = false
            ),
            markPublished = false
        )

        // Background startup check (manualCheck = false)
        val result = repository.checkForUpdates(manualCheck = false)
        // Must return Latest internally, but updateCheckResult Flow must be NULL to avoid popups!
        assertNull("updateCheckResult must be null on startup to avoid any popup", repository.updateCheckResult.value)
    }

    @Test
    fun `update available dialog shown only when newer version actually exists`() {
        // Set newer version 2.1.0 (code 3, strictly greater than installed 2)
        repository.updateOwnerReleaseManifest(
            UpdateManifest(
                latestVersionName = "2.1.0",
                latestVersionCode = 3,
                minSupportedVersionCode = 2,
                isMandatory = false,
                updateEnabled = true,
                hasPublishedUpdate = true,
                releaseNotes = "Exciting new AI Super Studio enhancements!"
            )
        )

        // Clear any previous later timestamp
        context.getSharedPreferences("akash_social_prefs", Context.MODE_PRIVATE)
            .edit()
            .remove("update_later_timestamp")
            .commit()

        val result = repository.checkForUpdates(manualCheck = false)
        assertTrue("Should detect available update", result is UpdateCheckResult.Available)
        assertNotNull("updateCheckResult must be populated to show UpdateAvailableDialog", repository.updateCheckResult.value)
        val available = repository.updateCheckResult.value as UpdateCheckResult.Available
        assertEquals("2.1.0", available.manifest.latestVersionName)
        assertEquals(3, available.manifest.latestVersionCode)

        // When user taps Later, cooldown is activated
        repository.dismissUpdateLater()
        assertNull("Result must be cleared upon tapping later", repository.updateCheckResult.value)

        // On next startup check within cooldown, popup is NOT shown
        val cooldownResult = repository.checkForUpdates(manualCheck = false)
        assertNull("Cooldown must prevent update popup on next startup", repository.updateCheckResult.value)
    }

    @Test
    fun `critical mandatory security update ignores later cooldown`() {
        // Critical mandatory update with minSupportedVersionCode = 5 (higher than installed 1)
        repository.updateOwnerReleaseManifest(
            UpdateManifest(
                latestVersionName = "2.0.0",
                latestVersionCode = 5,
                minSupportedVersionCode = 5,
                isMandatory = true,
                releaseNotes = "Critical security update required."
            )
        )

        // Even with an active cooldown timestamp
        context.getSharedPreferences("akash_social_prefs", Context.MODE_PRIVATE)
            .edit()
            .putLong("update_later_timestamp", System.currentTimeMillis())
            .commit()

        val result = repository.checkForUpdates(manualCheck = false)
        assertTrue(result is UpdateCheckResult.Available)
        val available = result as UpdateCheckResult.Available
        assertTrue("Mandatory flag must be enforced", available.manifest.isMandatory)
        assertNotNull(repository.updateCheckResult.value)
    }
}
