package com.example

import android.content.Context
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.example.ads.SponsoredAdsRepository
import com.example.data.StarPulseRepository
import com.example.model.*
import com.example.ui.screens.AdminUpdateCenterScreen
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
class OwnerSecuritySetupTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private var serverProcess: Process? = null
    private var serverPort: Int = 0
    private var tempDbDir: File? = null

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        StarPulseRepository.clearAllPersistedData(context)
        context.getSharedPreferences("akash_social_zero_state_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("akash_sponsored_ads_prefs", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @After
    fun tearDown() {
        serverProcess?.destroyForcibly()
        serverProcess = null
        tempDbDir?.deleteRecursively()
        tempDbDir = null
    }

    private fun startRealServerWithRecoverySecret(recoverySecret: String): SponsoredAdsRepository {
        val sock = ServerSocket(0)
        serverPort = sock.localPort
        sock.close()

        val tmp = java.nio.file.Files.createTempDirectory("akash_owner_sec_").toFile()
        tempDbDir = tmp

        val candidates = listOf(File("app"), File("."), File(".."))
        val appDir = candidates.firstOrNull { File(it, "signaling_server.py").exists() }
            ?: throw IllegalStateException("signaling_server.py not found in working tree")

        File(appDir, "signaling_server.py").copyTo(File(tmp, "signaling_server.py"), overwrite = true)
        File(appDir, "sponsored_ads_engine.py").copyTo(File(tmp, "sponsored_ads_engine.py"), overwrite = true)
        File(appDir, "social_platform_engine.py").copyTo(File(tmp, "social_platform_engine.py"), overwrite = true)

        val pb = ProcessBuilder("python3", "-u", File(tmp, "signaling_server.py").absolutePath)
        pb.directory(tmp)
        pb.environment()["SIGNALING_PORT"] = serverPort.toString()
        pb.environment()["OWNER_RECOVERY_SECRET"] = recoverySecret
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
        assertTrue("Python signaling_server.py should boot on port $serverPort", ready)

        return SponsoredAdsRepository(context) { path ->
            "http://127.0.0.1:$serverPort$path"
        }
    }

    private fun sampleOwnerUser(): User = User(
        id = "user_akash_dev",
        name = "Akash Singh Parihar",
        username = "akash_dev",
        bio = "Creator & Owner",
        isOwner = true,
        isVerified = true
    )

    private fun sampleNormalUser(): User = User(
        id = "user_aarav",
        name = "Aarav Sharma",
        username = "aarav_creates",
        bio = "Creator",
        isOwner = false
    )

    @Test
    fun `unconfigured Owner sees dedicated Manual Password Setup UI and never asks for unknown old password`() {
        val owner = sampleOwnerUser()
        var setupCalledWith: Pair<String, String>? = null

        composeRule.setContent {
            StarPulseTheme {
                AdminUpdateCenterScreen(
                    updates = emptyList(),
                    users = listOf(owner, sampleNormalUser()),
                    currentUser = owner,
                    posts = emptyList(),
                    liveStreams = emptyList(),
                    reports = emptyList(),
                    isAuthenticated = false,
                    isOwnerPasswordConfigured = false,
                    ownerAdsAuthState = OwnerBackendAuthState(backendReachable = false, isConfigured = false),
                    onAuthenticate = { false },
                    onLockSession = {},
                    onSetupOwnerPassword = { pw, confirm, cb ->
                        setupCalledWith = pw to confirm
                        cb(Result.success(Unit))
                    },
                    onUpdateUserStats = { _, _, _, _, _, _, _, _, _ -> },
                    onToggleUserVipStar = {},
                    onToggleUserBlock = {},
                    onResetUserData = {},
                    onDeletePost = {},
                    onTogglePinPost = {},
                    onUpdatePostStats = { _, _, _, _, _ -> },
                    onModerateLiveChat = { _, _, _ -> },
                    onEndLiveStream = {},
                    onDismissReport = {},
                    onResolveReport = { _, _ -> },
                    onToggleApprove = {},
                    onBack = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Owner Password Setup").assertIsDisplayed()
        composeRule.onNodeWithTag("owner_setup_new_password_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("owner_setup_confirm_password_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("owner_setup_submit_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("admin_pin_input").assertDoesNotExist()

        // Mismatch keeps submit disabled
        composeRule.onNodeWithTag("owner_setup_new_password_input").performScrollTo().performTextInput("AkashSecret!26")
        composeRule.onNodeWithTag("owner_setup_confirm_password_input").performScrollTo().performTextInput("Different!26")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("owner_setup_submit_button").performScrollTo().assertIsNotEnabled()

        // Matching >= 6 chars enables submit and invokes manual setup callback
        composeRule.onNodeWithTag("owner_setup_confirm_password_input").performScrollTo().performTextReplacement("AkashSecret!26")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("owner_setup_submit_button").performScrollTo().assertIsEnabled()
        composeRule.onNodeWithTag("owner_setup_submit_button").performClick()
        composeRule.waitForIdle()

        assertEquals("AkashSecret!26" to "AkashSecret!26", setupCalledWith)
    }

    @Test
    fun `normal non-Owner user is blocked from Owner Control Panel setup unlock and reset`() {
        val nonOwner = sampleNormalUser()

        composeRule.setContent {
            StarPulseTheme {
                AdminUpdateCenterScreen(
                    updates = emptyList(),
                    users = listOf(sampleOwnerUser(), nonOwner),
                    currentUser = nonOwner,
                    posts = emptyList(),
                    liveStreams = emptyList(),
                    reports = emptyList(),
                    isAuthenticated = false,
                    isOwnerPasswordConfigured = false,
                    onAuthenticate = { false },
                    onLockSession = {},
                    onUpdateUserStats = { _, _, _, _, _, _, _, _, _ -> },
                    onToggleUserVipStar = {},
                    onToggleUserBlock = {},
                    onResetUserData = {},
                    onDeletePost = {},
                    onTogglePinPost = {},
                    onUpdatePostStats = { _, _, _, _, _ -> },
                    onModerateLiveChat = { _, _, _ -> },
                    onEndLiveStream = {},
                    onDismissReport = {},
                    onResolveReport = { _, _ -> },
                    onToggleApprove = {},
                    onBack = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Owner Access Required").assertIsDisplayed()
        composeRule.onNodeWithTag("owner_setup_new_password_input").assertDoesNotExist()
        composeRule.onNodeWithTag("admin_pin_input").assertDoesNotExist()
        composeRule.onNodeWithTag("owner_recovery_secret_input").assertDoesNotExist()

        // Repository level RBAC check as well
        val repo = StarPulseRepository(context)
        assertTrue(repo.registerWithUsernameAndPassword("aarav_test", "pass12345").isSuccess)
        val res = repo.setupOwnerControlPassword("TryTakeover99", "TryTakeover99")
        assertTrue(res.isFailure)
        assertTrue(res.exceptionOrNull() is SecurityException)
    }

    @Test
    fun `manual password hashes with PBKDF2, persists across fresh repository restarts, and rejects wrong passwords`() {
        val firstRepo = StarPulseRepository(context)
        assertTrue(firstRepo.isOwnerAccount())
        assertFalse(firstRepo.isOwnerPasswordConfigured())

        // Weak or mismatched password rejected
        assertTrue(firstRepo.setupOwnerControlPassword("123", "123").isFailure)
        assertTrue(firstRepo.setupOwnerControlPassword("OwnerVault!26", "Mismatch!26").isFailure)

        // Manual setup succeeds
        val setup = firstRepo.setupOwnerControlPassword("OwnerVault!26", "OwnerVault!26")
        assertTrue(setup.isSuccess)
        assertTrue(firstRepo.isOwnerPasswordConfigured())
        assertTrue(firstRepo.isModeratorAuthenticated.value)

        // Verify stored preference contains PBKDF2 hash and NEVER plaintext password
        val prefs = context.getSharedPreferences("akash_social_zero_state_prefs", Context.MODE_PRIVATE)
        val storedHash = prefs.getString("owner_control_password_hash", "") ?: ""
        assertTrue("Hash should use PBKDF2 format ($storedHash)", storedHash.startsWith("pbkdf2$"))
        assertFalse("Plaintext password must never be saved", storedHash.contains("OwnerVault!26"))

        // Lock session and simulate full app restart with a fresh StarPulseRepository instance
        firstRepo.lockModeratorSession()
        val restartedRepo = StarPulseRepository(context)
        assertTrue("Fresh repository must remember Owner password is configured", restartedRepo.isOwnerPasswordConfigured())
        assertFalse("Session must remain locked on restart until authenticated", restartedRepo.isModeratorAuthenticated.value)

        // Wrong password must fail
        assertFalse(restartedRepo.authenticateModerator("WrongPass!00"))
        assertFalse(restartedRepo.isModeratorAuthenticated.value)

        // Exact manually configured password must unlock
        assertTrue(restartedRepo.authenticateModerator("OwnerVault!26"))
        assertTrue(restartedRepo.isModeratorAuthenticated.value)

        // Authenticated password change updates hash and invalidates previous password
        val chRes = restartedRepo.changeOwnerControlPassword("OwnerVault!26", "UpdatedVault!99", "UpdatedVault!99")
        assertTrue(chRes.isSuccess)
        restartedRepo.lockModeratorSession()
        assertFalse(restartedRepo.authenticateModerator("OwnerVault!26"))
        assertTrue(restartedRepo.authenticateModerator("UpdatedVault!99"))
    }

    @Test
    fun `authorized backend recovery removes inaccessible password and allows fresh manual setup over real server`() = runBlocking {
        val adsRepo = startRealServerWithRecoverySecret("recovery-master-key-2026")
        val appRepo = StarPulseRepository(context)

        // Pre-seed unknown legacy password on backend & client
        val legacySetup = adsRepo.setupOwnerPasskey("user_akash_dev", "unknown_old_pw_777", "unknown_old_pw_777")
        assertTrue(legacySetup.isSuccess)
        appRepo.setOwnerAuthToken(adsRepo.getOwnerAuthToken(), "unknown_old_pw_777")

        val statusBefore = adsRepo.refreshOwnerAuthStatus().getOrThrow()
        assertTrue(statusBefore.isConfigured)
        assertTrue(statusBefore.hasRecoverySecret)

        // Wrong recovery secret is strictly rejected
        val wrongReset = adsRepo.resetOwnerPasskey("user_akash_dev", "wrong-key")
        assertTrue(wrongReset.isFailure)

        // Authorized recovery secret clears old hash without inventing any replacement password
        val okReset = adsRepo.resetOwnerPasskey("user_akash_dev", "recovery-master-key-2026")
        assertTrue(okReset.isSuccess)
        appRepo.clearLocalOwnerPasswordAfterVerifiedRecovery()
        assertFalse(appRepo.isOwnerPasswordConfigured())

        val statusAfterReset = adsRepo.refreshOwnerAuthStatus().getOrThrow()
        assertTrue(statusAfterReset.requiresSetup)
        assertFalse(statusAfterReset.isConfigured)

        // Owner manually sets personal password and persists across fresh repository instances
        val manualSetup = adsRepo.setupOwnerPasskey("user_akash_dev", "AkashPersonal!2026", "AkashPersonal!2026")
        assertTrue(manualSetup.isSuccess)
        appRepo.setOwnerAuthToken(adsRepo.getOwnerAuthToken(), "AkashPersonal!2026")
        assertTrue(appRepo.isOwnerPasswordConfigured())

        // Old unknown password must fail on server and local client
        assertTrue(adsRepo.loginOwnerPasskey("user_akash_dev", "unknown_old_pw_777").isFailure)
        appRepo.lockModeratorSession()
        adsRepo.lockOwnerSession()
        assertFalse(appRepo.authenticateModerator("unknown_old_pw_777"))

        // Re-login with newly created manual password succeeds on both server and restarted local repo
        val relogin = adsRepo.loginOwnerPasskey("user_akash_dev", "AkashPersonal!2026")
        assertTrue(relogin.isSuccess)
        val freshAppRepo = StarPulseRepository(context)
        assertTrue(freshAppRepo.authenticateModerator("AkashPersonal!2026"))

        // Authenticated change password updates server and invalidates previous password
        val chRes = adsRepo.changeOwnerPasskey("user_akash_dev", "AkashPersonal!2026", "AkashRotated!888", "AkashRotated!888")
        assertTrue(chRes.isSuccess)
        assertTrue(adsRepo.loginOwnerPasskey("user_akash_dev", "AkashPersonal!2026").isFailure)
        assertTrue(adsRepo.loginOwnerPasskey("user_akash_dev", "AkashRotated!888").isSuccess)
    }
}
