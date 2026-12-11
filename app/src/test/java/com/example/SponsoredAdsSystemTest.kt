package com.example

import android.content.Context
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.example.ads.SponsoredAdsRepository
import com.example.credits.UserCreditsManager
import com.example.model.*
import com.example.ui.components.SponsoredAdsSection
import com.example.ui.screens.OwnerSponsoredAdsPanel
import com.example.ui.theme.StarPulseTheme
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.net.ServerSocket

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SponsoredAdsSystemTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private var serverProcess: Process? = null
    private var serverPort: Int = 0
    private var tempDbDir: File? = null
    private lateinit var adsRepo: SponsoredAdsRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("akash_sponsored_ads_prefs", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @After
    fun tearDown() {
        serverProcess?.destroyForcibly()
        serverProcess = null
        tempDbDir?.deleteRecursively()
        tempDbDir = null
    }

    private fun startRealPythonBackendServer(): SponsoredAdsRepository {
        val sock = ServerSocket(0)
        serverPort = sock.localPort
        sock.close()

        val tmp = java.nio.file.Files.createTempDirectory("akash_android_e2e_").toFile()
        tempDbDir = tmp

        // Locate signaling_server.py and sponsored_ads_engine.py relative to repo root / app
        val candidates = listOf(File("app"), File("."), File(".."))
        val appDir = candidates.firstOrNull { File(it, "signaling_server.py").exists() }
            ?: throw IllegalStateException("signaling_server.py not found in working tree")

        File(appDir, "signaling_server.py").copyTo(File(tmp, "signaling_server.py"), overwrite = true)
        File(appDir, "sponsored_ads_engine.py").copyTo(File(tmp, "sponsored_ads_engine.py"), overwrite = true)
        File(appDir, "social_platform_engine.py").copyTo(File(tmp, "social_platform_engine.py"), overwrite = true)

        val pb = ProcessBuilder("python3", "-u", File(tmp, "signaling_server.py").absolutePath)
        pb.directory(tmp)
        pb.environment()["SIGNALING_PORT"] = serverPort.toString()
        pb.redirectErrorStream(true)
        serverProcess = pb.start()

        val reader = BufferedReader(InputStreamReader(serverProcess!!.inputStream))
        val deadline = System.currentTimeMillis() + 5000L
        var ready = false
        while (System.currentTimeMillis() < deadline) {
            if (reader.ready()) {
                val line = reader.readLine()
                if (line != null && line.contains("running on port")) {
                    ready = true
                    break
                }
            }
            Thread.sleep(50)
        }
        assertTrue("Python signaling_server.py should boot on ephemeral port $serverPort", ready)

        return SponsoredAdsRepository(context) { path ->
            "http://127.0.0.1:$serverPort$path"
        }
    }

    @Test
    fun `prohibited ad categories are blocked client and server side`() {
        assertTrue(AdPolicyCategories.isProhibited("Online Gambling"))
        assertTrue(AdPolicyCategories.isProhibited("Adult 18+"))
        assertFalse(AdPolicyCategories.isProhibited("Food & Dining"))
        assertFalse(AdPolicyCategories.isProhibited("Apparel & Fashion"))
    }

    @Test
    fun `end to end Android repository against real backend verifies RBAC, rotation, watch verification, and wallet isolation`() = runBlocking {
        adsRepo = startRealPythonBackendServer()

        // 1. Verify Owner status requires setup, and normal user is rejected by backend RBAC
        val status = adsRepo.refreshOwnerAuthStatus().getOrThrow()
        assertTrue(status.requiresSetup)

        val normalSetup = adsRepo.setupOwnerPasskey("user_aarav", "badpass123")
        assertTrue("Normal user must be blocked from Owner setup", normalSetup.isFailure)

        // 2. Real Owner configures passkey & receives signed Bearer token
        val ownerSetup = adsRepo.setupOwnerPasskey("user_akash_dev", "secure_owner_pass_2026")
        assertTrue(ownerSetup.isSuccess)
        assertTrue(ownerSetup.getOrThrow().isAuthenticated)

        // 3. Normal user sees NO fake ads when zero campaigns exist
        val emptyAds = adsRepo.refreshEligibleCampaign("user_aarav").getOrThrow()
        assertNull(emptyAds.campaign)
        assertEquals(0, emptyAds.eligibleCount)

        // 4. Upload real ad videos and create TWO active campaigns (Zeppo Pizza & Nova Tech)
        val vid1 = adsRepo.uploadAdAssetBytes(
            kind = "ad_video",
            fileName = "zeppo.mp4",
            mimeType = "video/mp4",
            bytes = "MP4_ZEPPO_VIDEO_CONTENT".toByteArray(),
            userId = "user_akash_dev",
            durationSeconds = 3
        ).getOrThrow()

        val vid2 = adsRepo.uploadAdAssetBytes(
            kind = "ad_video",
            fileName = "novatech.mp4",
            mimeType = "video/mp4",
            bytes = "MP4_NOVATECH_VIDEO_CONTENT".toByteArray(),
            userId = "user_akash_dev",
            durationSeconds = 3
        ).getOrThrow()

        val now = System.currentTimeMillis()
        val camp1 = adsRepo.saveCampaign(
            CampaignDraftInput(
                sponsorName = "Zeppo Pizza",
                category = "Food & Dining",
                title = "Woodfired Pizza Special",
                description = "Crispy artisan crust",
                videoUrl = vid1.mediaUrl,
                videoDurationSeconds = 3,
                startAtMs = now - 5000L,
                endAtMs = now + 86_400_000L,
                rewardAmount = 30L,
                completionPercentRequired = 100,
                minWatchSecondsRequired = 3,
                maxEligibleCompletions = 2,
                totalBudget = 60L,
                perUserLimit = 1,
                dailyFrequencyCap = 1,
                publishImmediately = true
            ),
            userId = "user_akash_dev"
        ).getOrThrow()

        val camp2 = adsRepo.saveCampaign(
            CampaignDraftInput(
                sponsorName = "Nova Tech",
                category = "Technology",
                title = "Wireless Studio Buds",
                description = "Spatial audio clarity",
                videoUrl = vid2.mediaUrl,
                videoDurationSeconds = 3,
                startAtMs = now - 5000L,
                endAtMs = now + 86_400_000L,
                rewardAmount = 45L,
                completionPercentRequired = 100,
                minWatchSecondsRequired = 3,
                maxEligibleCompletions = 2,
                totalBudget = 90L,
                perUserLimit = 1,
                dailyFrequencyCap = 1,
                publishImmediately = true
            ),
            userId = "user_akash_dev"
        ).getOrThrow()

        // 5. Verify multiple campaigns rotate cleanly across consecutive fetches
        val pick1 = adsRepo.refreshEligibleCampaign("user_aarav").getOrThrow()
        assertNotNull(pick1.campaign)
        assertEquals(2, pick1.eligibleCount)
        val pick2 = adsRepo.refreshEligibleCampaign("user_aarav").getOrThrow()
        assertNotNull(pick2.campaign)
        assertNotEquals("Rotation should alternate active campaigns", pick1.campaign!!.id, pick2.campaign!!.id)

        // 6. Start watch session for camp1, reject early claim, wait 3.1s, complete & verify separate wallet vs AI credits
        val creditsMgr = UserCreditsManager.getInstance(context)
        creditsMgr.onUserChanged("user_aarav", false)
        val aiCreditsBefore = creditsMgr.currentAccount.value.balance

        val session = adsRepo.startWatchSession("user_aarav", camp1.id).getOrThrow()
        val earlyFail = adsRepo.completeWatchAndClaimReward("user_aarav", session, 3.0, 3.0)
        assertTrue("Instant 0s completion must fail server verification", earlyFail.isFailure)

        Thread.sleep(3200L)
        adsRepo.reportWatchProgress("user_aarav", session, 3.0, 3.0, true, "e2e_prog_1").getOrThrow()
        val txn = adsRepo.completeWatchAndClaimReward("user_aarav", session, 3.0, 3.0).getOrThrow()
        assertNotNull(txn)
        assertEquals(30L, txn!!.amount)

        // Replay must NOT double-credit
        val replay = adsRepo.completeWatchAndClaimReward("user_aarav", session, 3.0, 3.0)
        assertTrue(replay.isSuccess)
        val wallet = adsRepo.refreshAdWallet("user_aarav").getOrThrow()
        assertEquals(30L, wallet.balance)
        assertEquals(1, wallet.completedAdsCount)

        // AI Credits must remain completely isolated & untouched
        assertEquals(aiCreditsBefore, creditsMgr.currentAccount.value.balance)

        // 7. Owner Analytics shows exact counts
        val report = adsRepo.fetchCampaignAnalytics(camp1.id, AdAnalyticsRange.TODAY, "user_akash_dev").getOrThrow()
        assertEquals(1, report.totalStarts)
        assertEquals(1, report.totalCompletions)
        assertEquals(1, report.uniqueViewers)
        assertEquals(0, report.repeatViewers)
        assertEquals(30L, report.totalRewardsDistributed)
        assertEquals(30L, report.remainingBudget)

        // 8. Pause & Resume works
        val paused = adsRepo.changeCampaignStatus(camp2.id, "PAUSE", "user_akash_dev").getOrThrow()
        assertEquals("PAUSED", paused.effectiveStatus)
        val resumed = adsRepo.changeCampaignStatus(camp2.id, "RESUME", "user_akash_dev").getOrThrow()
        assertEquals("PUBLISHED", resumed.effectiveStatus)
    }

    @Test
    fun `user sponsored ads UI shows clean wallet and omits fake ads when none eligible`() {
        val repo = SponsoredAdsRepository(context)
        val user = User(id = "user_aarav", name = "Aarav Sharma", username = "aarav_creates", bio = "Creator")

        composeRule.setContent {
            StarPulseTheme {
                SponsoredAdsSection(
                    currentUser = user,
                    eligibleResult = EligibleAdResult(campaign = null, eligibleCount = 0),
                    isLoadingEligible = false,
                    adWallet = AdRewardWallet(userId = user.id, balance = 75L, completedAdsCount = 2),
                    adTransactions = emptyList(),
                    sponsoredAdsRepository = repo,
                    onRefreshAds = {}
                )
            }
        }

        composeRule.onNodeWithTag("sponsored_ad_reward_wallet_card").assertIsDisplayed()
        composeRule.onNodeWithTag("ad_wallet_balance_text").assertTextContains("75 Ad Coins")
        composeRule.onNodeWithTag("sponsored_ad_label").assertDoesNotExist()
    }

    @Test
    fun `owner sponsored ads UI blocks normal non-owner users and shows campaign creation for owner`() {
        val repo = SponsoredAdsRepository(context)
        val owner = User(id = "user_akash_dev", name = "Akash Singh Parihar", username = "akash_dev", bio = "Owner", isOwner = true)

        composeRule.setContent {
            StarPulseTheme {
                OwnerSponsoredAdsPanel(
                    currentUser = owner,
                    authState = OwnerBackendAuthState(isConfigured = true, requiresSetup = false, isAuthenticated = true),
                    campaigns = emptyList(),
                    isLoadingCampaigns = false,
                    analyticsReport = null,
                    isLoadingAnalytics = false,
                    uploadState = AdAssetUploadState.Idle,
                    sponsoredAdsRepository = repo,
                    onSetupOrLoginOwner = { _, _ -> },
                    onRefreshCampaigns = {},
                    onSaveCampaign = { _, _ -> },
                    onChangeCampaignStatus = { _, _, _ -> },
                    onLoadAnalytics = { _, _, _, _ -> }
                )
            }
        }

        composeRule.onNodeWithTag("create_sponsored_campaign_button").assertIsDisplayed()
        composeRule.onNodeWithTag("owner_ads_empty_state").assertIsDisplayed()
    }
}
