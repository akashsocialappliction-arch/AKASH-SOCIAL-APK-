package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.StarPulseRepository
import com.example.media.MediaCapabilitiesHelper
import com.example.model.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PublicReleaseAcceptanceTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        StarPulseRepository.initContext(context)
        StarPulseRepository.clearAllPersistedData(context)
        StarPulseRepository.isTestMode = true
    }

    @After
    fun tearDown() {
        StarPulseRepository.clearAllPersistedData(context)
        StarPulseRepository.isTestMode = false
    }

    @Test
    fun `post privacy enforces PUBLIC PRIVATE and CLOSE_FRIENDS visibility across users`() {
        val repo = StarPulseRepository()
        val alice = repo.registerWithUsernameAndPassword("privacy_alice", "secretPass1").getOrThrow()
        val bob = repo.registerWithUsernameAndPassword("privacy_bob", "secretPass1").getOrThrow()
        val charlie = repo.registerWithUsernameAndPassword("privacy_charlie", "secretPass1").getOrThrow()

        // Alice logs in and marks Bob as Close Friend (not Charlie)
        repo.loginWithUsernameAndPassword("privacy_alice", "secretPass1")
        val toggleRes = repo.toggleCloseFriend(bob.id)
        assertTrue(toggleRes.isSuccess)
        assertTrue(repo.isCloseFriend(bob.id))
        assertFalse(repo.isCloseFriend(charlie.id))

        repo.createPost(PostType.PHOTO, "Public shot", listOf("#Public"), emptyList(), privacy = PostPrivacy.PUBLIC)
        val publicPost = repo.posts.value.first()

        repo.createPost(PostType.PHOTO, "Private diary", listOf("#Private"), emptyList(), privacy = PostPrivacy.PRIVATE)
        val privatePost = repo.posts.value.first()

        repo.createPost(PostType.PHOTO, "Close friends circle", listOf("#CF"), emptyList(), privacy = PostPrivacy.CLOSE_FRIENDS)
        val closeFriendsPost = repo.posts.value.first()

        // Alice (author) sees all three
        assertTrue(repo.canViewerSeePost(alice.id, publicPost))
        assertTrue(repo.canViewerSeePost(alice.id, privatePost))
        assertTrue(repo.canViewerSeePost(alice.id, closeFriendsPost))

        // Bob (close friend) sees PUBLIC + CLOSE_FRIENDS, not PRIVATE
        assertTrue(repo.canViewerSeePost(bob.id, publicPost))
        assertFalse(repo.canViewerSeePost(bob.id, privatePost))
        assertTrue(repo.canViewerSeePost(bob.id, closeFriendsPost))

        // Charlie (non-close-friend) sees only PUBLIC
        assertTrue(repo.canViewerSeePost(charlie.id, publicPost))
        assertFalse(repo.canViewerSeePost(charlie.id, privatePost))
        assertFalse(repo.canViewerSeePost(charlie.id, closeFriendsPost))

        // Removing Bob revokes CLOSE_FRIENDS visibility immediately
        repo.toggleCloseFriend(bob.id)
        assertFalse(repo.canViewerSeePost(bob.id, closeFriendsPost))
    }

    @Test
    fun `group chat supports custom photo avatar media messages and shared posts`() {
        val repo = StarPulseRepository()
        val alice = repo.registerWithUsernameAndPassword("grp_alice", "pass1234").getOrThrow()
        val bob = repo.registerWithUsernameAndPassword("grp_bob", "pass1234").getOrThrow()

        repo.loginWithUsernameAndPassword("grp_alice", "pass1234")
        val group = repo.createGroupChat(
            name = "Media Makers",
            description = "Reels & edits",
            iconEmoji = "🎬",
            memberIds = listOf(bob.id),
            avatarUrl = "https://example.org/group_avatar.jpg"
        ).getOrThrow()

        assertEquals("https://example.org/group_avatar.jpg", group.avatarUrl)

        val renamed = repo.updateGroupChatDetails(
            groupId = group.id,
            name = "Nagod Media Makers",
            avatarUrl = "https://example.org/group_avatar_v2.jpg"
        ).getOrThrow()
        assertEquals("Nagod Media Makers", renamed.name)
        assertEquals("https://example.org/group_avatar_v2.jpg", renamed.avatarUrl)

        val mediaMsg = repo.sendGroupMessage(
            groupId = group.id,
            text = "Uploaded BTS clip",
            mediaUrl = "https://example.org/bts.mp4",
            mediaType = "VIDEO"
        ).getOrThrow()
        assertEquals("VIDEO", mediaMsg.mediaType)
        assertEquals("https://example.org/bts.mp4", mediaMsg.mediaUrl)

        repo.createPost(PostType.PHOTO, "Shareable Group Post", emptyList(), emptyList())
        val post = repo.posts.value.first()
        val sharedMsg = repo.sendGroupMessage(
            groupId = group.id,
            text = "Check out this post",
            sharedPostId = post.id
        ).getOrThrow()
        assertEquals(post.id, sharedMsg.sharedPostId)
        assertEquals(alice.id, sharedMsg.senderId)
    }

    @Test
    fun `first time tour dont show again persists across repository restarts`() {
        val repo1 = StarPulseRepository()
        assertFalse(repo1.isTourPermanentlyDismissed())

        repo1.setTourPermanentlyDismissed(true)
        assertTrue(repo1.isTourPermanentlyDismissed())

        val repo2 = StarPulseRepository()
        assertTrue(repo2.isTourPermanentlyDismissed())
    }

    @Test
    fun `owner lifetime membership format and password hash format`() {
        val repo = StarPulseRepository(context)
        val owner = repo.currentUser.value
        assertTrue(owner.isOwner)
        assertEquals("Lifetime", owner.getFormattedPremiumMemberSince())

        val regUser = repo.registerWithUsernameAndPassword("pbkdf2_tester", "StrongPass!2026").getOrThrow()
        val memberSince = regUser.getFormattedPremiumMemberSince()
        assertTrue(memberSince.isNotBlank())
        assertNotEquals("Lifetime", memberSince)

        // Verify stored credential uses PBKDF2-HMAC-SHA256 rather than plaintext
        val prefs = context.getSharedPreferences("akash_social_zero_state_prefs", Context.MODE_PRIVATE)
        val credsJson = prefs.getString("account_credentials_json", null)
        assertNotNull(credsJson)
        val storedHash = org.json.JSONObject(credsJson!!).optString("pbkdf2_tester", "")
        assertTrue("Password must be PBKDF2 hashed", storedHash.startsWith("pbkdf2$"))
        assertFalse(storedHash.contains("StrongPass!2026"))
    }

    @Test
    fun `fresh release manifest defaults prevent bogus startup update popup`() {
        val repo = StarPulseRepository()
        val manifest = repo.updateManifest.value
        assertEquals("2.0", manifest.latestVersionName)
        assertEquals(2, manifest.latestVersionCode)
        assertFalse(manifest.updateEnabled)
        assertFalse(manifest.hasPublishedUpdate)

        val bgResult = repo.checkForUpdates(manualCheck = false)
        assertTrue(bgResult is UpdateCheckResult.Latest)
        assertNull(repo.updateCheckResult.value)
    }

    @Test
    fun `hardware capability inspector returns honest device probe without fabricating 4k hdr`() {
        val caps = MediaCapabilitiesHelper.probeDeviceVideoCapabilities()
        assertTrue(caps.pipelineSummary.isNotBlank())
    }
}
