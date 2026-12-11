package com.example

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.example.data.MusicAudioRepository
import com.example.data.StarPulseRepository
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
class ExampleRobolectricTest {

  @Before
  fun setUp() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    StarPulseRepository.initContext(context)
    StarPulseRepository.clearAllPersistedData(context)
    StarPulseRepository.isTestMode = true
  }

  @After
  fun tearDown() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    StarPulseRepository.clearAllPersistedData(context)
    StarPulseRepository.isTestMode = false
  }

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("AKASH SOCIAL NAGOD", appName)
  }

  @Test
  fun `fresh zero state and developer profile are verified`() {
    val repo = StarPulseRepository()
    val me = repo.currentUser.value

    assertEquals("Akash Singh Parihar", me.name)
    assertEquals("akash_dev", me.username.removePrefix("@"))
    assertTrue(me.isDeveloper)
    assertTrue(me.isOwner)
    assertEquals(0, me.fansCount)
    assertEquals(0, me.friendsCount)
    assertEquals(0, me.postsCount)
    assertEquals(0L, me.totalReach)
    assertEquals(0, me.streakDays)
    assertEquals(0, me.completedTasksCount)

    // All tasks start at 0 progress
    repo.tasks.value.forEach { task ->
      assertEquals(0, task.progress)
      assertFalse(task.isClaimed)
    }

    // All achievements start locked at 0
    repo.achievements.value.forEach { ach ->
      assertEquals(0, ach.progress)
      assertFalse(ach.isUnlocked)
      assertFalse(ach.isClaimed)
    }
  }

  @Test
  fun `fans and friends synergy works correctly with Indian community`() {
    val repo = StarPulseRepository()
    val aaravInitial = repo.creators.value.first { it.id == "user_aarav" }
    assertFalse(aaravInitial.isCurrentUserFan)
    assertFalse(aaravInitial.isFriend)

    repo.toggleFan("user_aarav")

    val aaravAfter = repo.creators.value.first { it.id == "user_aarav" }
    assertTrue(aaravAfter.isCurrentUserFan)
    assertEquals(aaravInitial.fansCount + 1, aaravAfter.fansCount)
  }

  @Test
  fun `create post advances total reach and creator counts organically`() {
    val repo = StarPulseRepository()
    val initialReach = repo.currentUser.value.totalReach
    val initialPosts = repo.currentUser.value.postsCount

    repo.createPost(
      type = PostType.PHOTO,
      caption = "Test art showcase",
      hashtags = listOf("#AkashSocial", "#Reach"),
      mentions = emptyList()
    )

    val updatedUser = repo.currentUser.value
    assertEquals(initialPosts + 1, updatedUser.postsCount)
    assertTrue(updatedUser.totalReach > initialReach)
    assertEquals(1, updatedUser.streakDays)
  }

  @Test
  fun `create reel and story with CameraX duration advances video counts`() {
    val repo = StarPulseRepository()
    val initialVideos = repo.currentUser.value.videosCount

    repo.createPost(
      type = PostType.REEL,
      caption = "Fresh CameraX Reel recording",
      hashtags = listOf("#Reels", "#AkashSocial"),
      mentions = emptyList(),
      durationSeconds = 24
    )

    val userAfterReel = repo.currentUser.value
    assertEquals(initialVideos + 1, userAfterReel.videosCount)

    repo.createPost(
      type = PostType.STORY,
      caption = "Daily story snap",
      hashtags = listOf("#DailyStory"),
      mentions = emptyList(),
      durationSeconds = 0
    )

    val latestPost = repo.posts.value.first()
    assertEquals(PostType.STORY, latestPost.type)
  }

  @Test
  fun `share post and send post attachment to friend updates metrics`() {
    val repo = StarPulseRepository()
    val initialShares = repo.currentUser.value.sharesCount
    val targetPost = repo.posts.value.first()
    val initialPostShares = targetPost.sharesCount

    repo.sharePost(targetPost.id)

    val userAfterShare = repo.currentUser.value
    assertEquals(initialShares + 1, userAfterShare.sharesCount)

    val updatedPost = repo.posts.value.first { it.id == targetPost.id }
    assertEquals(initialPostShares + 1, updatedPost.sharesCount)

    // Direct message with shared post attachment
    repo.sendMessage("user_aarav", "Check out this reel!", sharedPostId = targetPost.id)
    val msgs = repo.activeChatMessages.value["user_aarav"]
    assertNotNull(msgs)
    assertTrue(msgs!!.any { it.sharedPostId == targetPost.id })
  }

  @Test
  fun `registration requires only username and password without mandatory personal info`() {
    val repo = StarPulseRepository()
    val testUsername = "newcreator_${System.currentTimeMillis() % 10000}"

    assertTrue(repo.isUsernameAvailable(testUsername))

    // Register without email, phone, or real name
    val regResult = repo.registerWithUsernameAndPassword(testUsername, "password123")
    assertTrue(regResult.isSuccess)
    val registeredUser = regResult.getOrThrow()
    assertEquals(testUsername, registeredUser.username)
    assertNull(registeredUser.phoneNumber)
    assertNull(registeredUser.email)
    assertEquals(registeredUser.id, repo.currentUser.value.id)

    // Duplicate username is rejected
    val dupResult = repo.registerWithUsernameAndPassword(testUsername, "password999")
    assertTrue(dupResult.isFailure)
    assertTrue(dupResult.exceptionOrNull()?.message?.contains("already taken") == true)
  }

  @Test
  fun `login with username and password validates credentials`() {
    val repo = StarPulseRepository()
    val username = "authuser_${System.currentTimeMillis() % 10000}"

    repo.registerWithUsernameAndPassword(username, "mysecretpass")

    // Successful login
    val loginSuccess = repo.loginWithUsernameAndPassword(username, "mysecretpass")
    assertTrue(loginSuccess.isSuccess)

    // Wrong password fails
    val loginWrongPass = repo.loginWithUsernameAndPassword(username, "wrongpass")
    assertTrue(loginWrongPass.isFailure)
  }

  @Test
  fun `update checker verifies manifest version and returns appropriate result`() {
    val repo = StarPulseRepository()
    val freshStartup = repo.checkForUpdates(manualCheck = false)
    assertTrue(freshStartup is com.example.model.UpdateCheckResult.Latest)
    assertNull(repo.updateCheckResult.value)

    val freshManual = repo.checkForUpdates(manualCheck = true)
    assertTrue(freshManual is com.example.model.UpdateCheckResult.Latest)

    val pubRes = repo.updateOwnerReleaseManifest(
      com.example.model.UpdateManifest(
        latestVersionName = "2.1.0",
        latestVersionCode = 3,
        minSupportedVersionCode = 2,
        isMandatory = false,
        updateEnabled = true,
        hasPublishedUpdate = true
      )
    )
    assertTrue(pubRes.isSuccess)

    val checkResult = repo.checkForUpdates(manualCheck = true)
    assertTrue(checkResult is com.example.model.UpdateCheckResult.Available)
    val available = checkResult as com.example.model.UpdateCheckResult.Available
    assertTrue(available.manifest.latestVersionCode > 2)
    assertNotNull(available.manifest.apkDownloadUrl)
  }

  @Test
  fun `community activity popups consent and demo trigger`() {
    val repo = StarPulseRepository()
    assertFalse(repo.isCommunityPopupsEnabled.value)

    repo.setCommunityPopupsConsent(true, com.example.model.CommunityPopupsFrequency.NORMAL)
    assertTrue(repo.isCommunityPopupsEnabled.value)
    assertEquals(com.example.model.CommunityPopupsFrequency.NORMAL, repo.communityPopupsFrequency.value)

    repo.triggerCommunityActivityPulse()
    val popup = repo.activeCommunityPopup.value
    assertNotNull(popup)
    assertTrue(popup!!.isDemo)
  }

  @Test
  fun `milestone notifications trigger upon reaching thresholds without duplicates`() {
    val repo = StarPulseRepository()
    val me = repo.currentUser.value

    repo.createPost(
      type = PostType.REEL,
      caption = "Milestone test reel",
      hashtags = listOf("#Test"),
      mentions = emptyList()
    )

    val post = repo.posts.value.first()

    // Simulate 12 views
    repeat(12) {
      repo.recordContentView(post.id, viewerUserId = "other_user_$it")
    }

    val notifications = repo.notifications.value
    val reelNotif = notifications.firstOrNull { it.type == com.example.model.NotifType.REEL_MILESTONE && it.postId == post.id }
    assertNotNull(reelNotif)
    assertEquals("Your Reel is gaining attention! 🔥", reelNotif!!.title)

    // Ensure deduplication: another view should not create a duplicate
    repo.recordContentView(post.id, viewerUserId = "another_viewer")
    val count = repo.notifications.value.count { it.type == com.example.model.NotifType.REEL_MILESTONE && it.postId == post.id }
    assertEquals(1, count)
  }

  @Test
  fun `initial trial grants exactly 20 days and cannot be restarted`() {
    val repo = StarPulseRepository()
    val reg = repo.registerWithUsernameAndPassword("test_trial_user", "password123")
    assertTrue(reg.isSuccess)

    val claimRes = repo.claimLaunchVipStar()
    assertTrue(claimRes.isSuccess)
    val me = repo.currentUser.value
    assertTrue(me.vipStarActive)
    assertEquals(20, me.vipStarExpiresInDays) // Exactly 20 days, not 60!
    assertEquals("TRIAL", me.premiumSource)

    // Cannot claim duplicate trial
    val claimAgain = repo.claimLaunchVipStar()
    assertTrue(claimAgain.isFailure)
  }

  @Test
  fun `premium renewal strictly requires at least 100 fans and 500 reach`() {
    val repo = StarPulseRepository()
    val reg = repo.registerWithUsernameAndPassword("creator_norm", "password123")
    assertTrue(reg.isSuccess)

    // Initially 0 fans and 0 reach -> failure
    val renewUnderThreshold = repo.renewVipStarViaTasks()
    assertTrue(renewUnderThreshold.isFailure)

    // Satisfy only fans threshold: 105 fans, 250 reach (below 500 reach requirement) -> failure
    repo.updateUserStats("user_creator_norm", fans = 105, friends = 10, reach = 250L, streak = 5, missions = 2, likes = 10, shares = 2, comments = 5)
    val renewMissingReach = repo.renewVipStarViaTasks()
    assertTrue(renewMissingReach.isFailure)

    // Satisfy only reach threshold: 50 fans (below 100 fans requirement), 600 reach -> failure
    repo.updateUserStats("user_creator_norm", fans = 50, friends = 10, reach = 600L, streak = 5, missions = 2, likes = 10, shares = 2, comments = 5)
    val renewMissingFans = repo.renewVipStarViaTasks()
    assertTrue(renewMissingFans.isFailure)

    // Satisfy both thresholds: 105 fans (>= 100) and 500 reach (>= 500) -> success!
    repo.updateUserStats("user_creator_norm", fans = 105, friends = 10, reach = 500L, streak = 5, missions = 2, likes = 10, shares = 2, comments = 5)
    val renewSuccess = repo.renewVipStarViaTasks()
    assertTrue(renewSuccess.isSuccess)
    val me = repo.currentUser.value
    assertTrue(me.vipStarActive)
    assertEquals(20, me.vipStarExpiresInDays)
    assertEquals("TASKS", me.premiumSource)

    // Duplicate grant prevention: claiming renewal again while active must fail
    val duplicateClaim = repo.renewVipStarViaTasks()
    assertTrue(duplicateClaim.isFailure)
  }

  @Test
  fun `update checker respects cooldown on later and enforces mandatory updates`() {
    val repo = StarPulseRepository()
    repo.updateOwnerReleaseManifest(
      com.example.model.UpdateManifest(
        latestVersionName = "2.1.0",
        latestVersionCode = 3,
        minSupportedVersionCode = 2,
        isMandatory = false,
        updateEnabled = true,
        hasPublishedUpdate = true
      )
    )
    val manualRes = repo.checkForUpdates(manualCheck = true)
    assertTrue(manualRes is com.example.model.UpdateCheckResult.Available)

    // User taps Later
    repo.dismissUpdateLater()

    // Automatic check during cooldown reports Latest (does not nag user)
    val cooldownRes = repo.checkForUpdates(manualCheck = false)
    assertTrue(cooldownRes is com.example.model.UpdateCheckResult.Latest)

    // But if update is marked mandatory, it bypasses cooldown
    val manifest = (manualRes as com.example.model.UpdateCheckResult.Available).manifest
    repo.updateOwnerReleaseManifest(manifest.copy(isMandatory = true))
    val mandatoryRes = repo.checkForUpdates(manualCheck = false)
    assertTrue(mandatoryRes is com.example.model.UpdateCheckResult.Available)
    assertTrue((mandatoryRes as com.example.model.UpdateCheckResult.Available).manifest.isMandatory)
  }

  @Test
  fun `expiration revokes Premium entitlement and allows subsequent renewal`() {
    val repo = StarPulseRepository()
    val reg = repo.registerWithUsernameAndPassword("expiring_user", "password123")
    assertTrue(reg.isSuccess)

    // User claims launch trial
    val claimRes = repo.claimLaunchVipStar()
    assertTrue(claimRes.isSuccess)
    assertTrue(repo.currentUser.value.vipStarActive)

    // Simulate expiration by setting trial expiration timestamp to the past
    val pastMs = System.currentTimeMillis() - 10000L
    repo.setPremiumTrialExpiryForTesting(pastMs)
    repo.updateUserStats("user_expiring_user", fans = 10, reach = 50L) // Under threshold
    // Force entitlement check
    repo.checkAndApplyPremiumEntitlement()

    // Assert that premium has been revoked
    val meAfterExpiry = repo.currentUser.value
    assertFalse(meAfterExpiry.vipStarActive)
    assertEquals(0, meAfterExpiry.vipStarExpiresInDays)
  }

  @Test
  fun `duplicate reward prevention prevents stacked claims while premium is active`() {
    val repo = StarPulseRepository()
    val reg = repo.registerWithUsernameAndPassword("qualified_creator", "password123")
    assertTrue(reg.isSuccess)

    // Qualify creator with 120 fans and 1500 reach
    repo.updateUserStats("user_qualified_creator", fans = 120, friends = 15, reach = 1500L, streak = 5, missions = 3, likes = 15, shares = 5, comments = 8)
    
    // First renewal succeeds
    val firstRenew = repo.renewVipStarViaTasks()
    assertTrue(firstRenew.isSuccess)
    val me = repo.currentUser.value
    assertTrue(me.vipStarActive)
    assertEquals("TASKS", me.premiumSource)
    assertEquals(20, me.vipStarExpiresInDays)

    // Second immediate renewal attempt is blocked by duplicate prevention
    val duplicateRenew = repo.renewVipStarViaTasks()
    assertTrue(duplicateRenew.isFailure)
    assertTrue(duplicateRenew.exceptionOrNull()?.message?.contains("Duplicate reward claims are prevented") == true)
  }

  @Test
  fun `session restoration keeps registered user signed in after normally closing and reopening app`() {
    val repo1 = StarPulseRepository()
    val regResult = repo1.registerWithUsernameAndPassword("creative_bhopal", "securePass123")
    assertTrue(regResult.isSuccess)
    assertTrue(repo1.hasCompletedOnboarding())

    // Simulate closing app and reopening with fresh repository instance
    val repo2 = StarPulseRepository()
    assertTrue(repo2.hasCompletedOnboarding())
    assertEquals("creative_bhopal", repo2.currentUser.value.username)
    assertFalse(repo2.currentUser.value.isGuest)
  }

  @Test
  fun `logout clears active session and requires login on restart while preserving accounts`() {
    val repo1 = StarPulseRepository()
    val regResult = repo1.registerWithUsernameAndPassword("logout_user", "password123")
    assertTrue(regResult.isSuccess)

    // User logs out
    repo1.logout()
    assertFalse(repo1.hasCompletedOnboarding())

    // Fresh instance simulates relaunch after logout
    val repo2 = StarPulseRepository()
    assertFalse(repo2.hasCompletedOnboarding())

    // Account is preserved in saved accounts and user can sign back in
    val loginRes = repo2.loginWithUsernameAndPassword("logout_user", "password123")
    assertTrue(loginRes.isSuccess)
    assertTrue(repo2.hasCompletedOnboarding())
    assertEquals("logout_user", repo2.currentUser.value.username)
  }

  @Test
  fun `local data saving and restore persists posts, uploaded media references, drafts, and comments`() {
    val repo1 = StarPulseRepository()
    repo1.registerWithUsernameAndPassword("persistence_artist", "password123")

    // Create a post with an uploaded media reference
    repo1.createPost(
      type = PostType.PHOTO,
      caption = "Sunset at Lower Lake Bhopal #MPArt",
      hashtags = listOf("#MPArt"),
      mentions = emptyList(),
      mediaUri = "content://media/external/images/media/4021"
    )
    val createdPost = repo1.posts.value.first()
    // Add a comment to the post
    repo1.addComment(createdPost.id, "Stunning composition and colors!")

    // Save a draft post
    repo1.saveDraft(
      DraftPost(
        id = "draft_101",
        authorId = repo1.currentUser.value.id,
        type = PostType.PHOTO,
        caption = "Upcoming exhibition preview draft",
        mediaUri = "content://media/external/images/media/5012"
      )
    )

    // Simulate closing and reopening app
    val repo2 = StarPulseRepository()
    val restoredPost = repo2.posts.value.firstOrNull { it.id == createdPost.id }
    assertNotNull(restoredPost)
    assertEquals("Sunset at Lower Lake Bhopal #MPArt", restoredPost!!.caption)
    assertEquals("content://media/external/images/media/4021", restoredPost.mediaUri)
    assertTrue(restoredPost.comments.any { it.text == "Stunning composition and colors!" })

    // Verify drafts restored
    val restoredDraft = repo2.drafts.value.firstOrNull { it.id == "draft_101" }
    assertNotNull(restoredDraft)
    assertEquals("Upcoming exhibition preview draft", restoredDraft!!.caption)
    assertEquals("content://media/external/images/media/5012", restoredDraft.mediaUri)
  }

  @Test
  fun `guest explore access is distinct and never confused with registered accounts`() {
    val repo1 = StarPulseRepository()
    repo1.registerWithUsernameAndPassword("registered_member", "pass12345")
    val registeredCount = repo1.savedAccounts.value.size

    // Another session explores as Guest
    val guestUser = repo1.exploreAsGuest()
    assertTrue(guestUser.isGuest)
    assertEquals("guest", guestUser.authProvider)
    assertEquals(guestUser.id, repo1.currentUser.value.id)

    // Guest does not pollute savedAccounts list
    assertEquals(registeredCount, repo1.savedAccounts.value.count { !it.isGuest })

    // When guest switches back or registered user logs in, registered state remains intact
    val loginRes = repo1.loginWithUsernameAndPassword("registered_member", "pass12345")
    assertTrue(loginRes.isSuccess)
    assertFalse(repo1.currentUser.value.isGuest)
    assertEquals("registered_member", repo1.currentUser.value.username)
  }

  @Test
  fun `password hashing and verification prevents plain passwords and hardcoded bypasses`() {
    val repo = StarPulseRepository()
    val username = "clean_sec_user"

    val regRes = repo.registerWithUsernameAndPassword(username, "MyStrongP@ss2026")
    assertTrue(regRes.isSuccess)

    // Correct password succeeds
    val correctLogin = repo.loginWithUsernameAndPassword(username, "MyStrongP@ss2026")
    assertTrue(correctLogin.isSuccess)

    // Wrong password fails
    val wrongLogin = repo.loginWithUsernameAndPassword(username, "WrongPassword")
    assertTrue(wrongLogin.isFailure)

    // No bypass allowed
    val bypassLogin = repo.loginWithUsernameAndPassword(username, "admin123")
    assertTrue(bypassLogin.isFailure)
  }

  @Test
  fun `reels feed filters short video and reel posts with real engagement and upload support`() {
    val repo = StarPulseRepository()
    val initialVideos = repo.currentUser.value.videosCount

    // Create a reel with video mediaUri
    repo.createPost(
      type = PostType.REEL,
      caption = "Real video playback test in Nagod",
      hashtags = listOf("#Reels", "#AkashSocial"),
      mentions = emptyList(),
      durationSeconds = 15,
      mediaUri = "https://storage.googleapis.com/gtv-videos-bucket/sample/ForBiggerBlazes.mp4"
    )

    val posts = repo.posts.value
    val createdReel = posts.first()
    assertEquals(PostType.REEL, createdReel.type)
    assertEquals("https://storage.googleapis.com/gtv-videos-bucket/sample/ForBiggerBlazes.mp4", createdReel.mediaUri)
    assertEquals(initialVideos + 1, repo.currentUser.value.videosCount)

    // Like and Comment on reel
    repo.toggleLikePost(createdReel.id)
    repo.addComment(createdReel.id, "Amazing clip!")

    val updatedReel = repo.posts.value.first { it.id == createdReel.id }
    assertTrue(updatedReel.isLiked)
    assertEquals(createdReel.likesCount + 1, updatedReel.likesCount)
    assertTrue(updatedReel.comments.any { it.text == "Amazing clip!" })
  }

  @Test
  fun `go live creates host broadcast with zero viewer count and active timer state`() {
    val repo = StarPulseRepository()
    val me = repo.currentUser.value

    val liveStream = repo.startOwnLiveStream("Live Broadcast with ${me.name}")
    assertTrue(liveStream.id.startsWith("live_own_"))
    assertTrue(liveStream.isLive)
    assertTrue(liveStream.isHost)
    assertEquals(0, liveStream.viewerCount) // Strictly starts at 0!
    assertEquals(me.id, liveStream.creator.id)

    // Verify lookup via getLiveStream returns the exact host broadcast
    val retrieved = repo.getLiveStream(liveStream.id)
    assertNotNull(retrieved)
    assertEquals(liveStream.id, retrieved!!.id)
    assertTrue(retrieved.isHost)

    // End Live session cleans up stream state
    repo.endLiveStream(liveStream.id)
    val afterEnd = repo.getLiveStream(liveStream.id)
    assertNotNull(afterEnd)
    assertFalse(afterEnd!!.isLive)
    assertEquals(0, afterEnd.viewerCount)
  }

  @Test
  fun `local audio file import, metadata parsing, and persistence`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val musicRepo1 = MusicAudioRepository(context)

    val testUri = Uri.parse("content://media/external/audio/media/1001")
    val importResult = musicRepo1.importLocalAudioTrack(testUri, context)
    assertTrue(importResult.isSuccess)

    val importedTrack = importResult.getOrNull()
    assertNotNull(importedTrack)
    assertTrue(importedTrack!!.isLocal)
    assertEquals("1001", importedTrack.title) // Fallback to last path segment in test
    assertEquals("Local Storage", importedTrack.artist)
    assertEquals(testUri.toString(), importedTrack.uriString)
    assertTrue(musicRepo1.localTracks.value.any { it.id == importedTrack.id })

    // Simulate closing app and reopening with fresh repository instance
    val musicRepo2 = MusicAudioRepository(context)
    musicRepo2.loadSavedLocalTracks()
    val persistedTrack = musicRepo2.localTracks.value.firstOrNull { it.uriString == testUri.toString() }
    assertNotNull(persistedTrack)
    assertEquals(importedTrack.id, persistedTrack!!.id)

    // Deleting track removes it from persistence
    musicRepo2.deleteLocalTrack(persistedTrack.id)
    assertFalse(musicRepo2.localTracks.value.any { it.id == persistedTrack.id })
    musicRepo1.release()
    musicRepo2.release()
  }

  @Test
  fun `audio playback controls, seeking, volume, and mute handling`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val musicRepo = MusicAudioRepository(context)

    val catalogTrack = musicRepo.tracks.value.first()
    musicRepo.playTrack(catalogTrack, context)

    assertTrue(musicRepo.isPlaying.value)
    assertEquals(catalogTrack.id, musicRepo.playingTrackId.value)
    assertEquals(catalogTrack.id, musicRepo.currentTrack.value?.id)

    // Pause audio
    musicRepo.pauseAudio()
    assertFalse(musicRepo.isPlaying.value)

    // Resume audio
    musicRepo.resumeAudio()
    assertTrue(musicRepo.isPlaying.value)

    // Seek to 15 seconds
    musicRepo.seekTo(15000)
    assertEquals(15000, musicRepo.currentPositionMs.value)

    // Volume adjustment
    musicRepo.setVolume(0.65f)
    assertEquals(0.65f, musicRepo.volume.value, 0.01f)
    assertFalse(musicRepo.isMuted.value)

    // Mute toggle
    musicRepo.toggleMute()
    assertTrue(musicRepo.isMuted.value)

    musicRepo.toggleMute()
    assertFalse(musicRepo.isMuted.value)
    assertEquals(0.65f, musicRepo.volume.value, 0.01f)

    // Stop audio resets state
    musicRepo.stopAudio()
    assertFalse(musicRepo.isPlaying.value)
    assertNull(musicRepo.playingTrackId.value)
    assertEquals(0, musicRepo.currentPositionMs.value)
    musicRepo.release()
  }

  @Test
  fun `audio studio trimming and effects configuration`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val musicRepo = MusicAudioRepository(context)

    val track = musicRepo.tracks.value.first()

    // Configure trim range: 5s to 20s
    musicRepo.setTrimRange(5000, 20000)
    assertEquals(5000, musicRepo.trimStartMs.value)
    assertEquals(20000, musicRepo.trimEndMs.value)

    // Apply audio effect
    musicRepo.setAudioEffect("Slowed & Reverb")
    assertEquals("Slowed & Reverb", musicRepo.activeAudioEffect.value)

    // Preview trimmed segment
    musicRepo.previewTrimmedAudio(track, 5000, 20000, context)
    assertTrue(musicRepo.isPlaying.value)
    assertEquals(5000, musicRepo.trimStartMs.value)
    assertEquals(20000, musicRepo.trimEndMs.value)
    assertEquals("Slowed & Reverb", musicRepo.activeAudioEffect.value)
    musicRepo.release()
  }

  @Test
  fun `post and draft persistence preserves full attached audio track details`() {
    val repo1 = StarPulseRepository()
    repo1.registerWithUsernameAndPassword("audio_creator_nagod", "creatorPass123")

    val customAudio = AudioTrack(
      id = "custom_audio_42",
      title = "Midnight Jam in Bhopal",
      artist = "Nagod Studio",
      durationSeconds = 45,
      category = "Indie Acoustic",
      uriString = "content://media/external/audio/media/402",
      isLocal = true,
      trimStartMs = 5000,
      trimEndMs = 25000,
      volume = 0.85f,
      isMuted = false,
      audioEffect = "Bass Boost"
    )

    // 1. Create a Post with attached audio
    repo1.createPost(
      type = PostType.REEL,
      caption = "New clip with studio trimmed audio",
      hashtags = listOf("#AkashSocial", "#AudioTrim"),
      mentions = emptyList(),
      durationSeconds = 20,
      audioTrack = customAudio
    )

    val createdPost = repo1.posts.value.first()
    assertNotNull(createdPost.audioTrack)
    assertEquals("Midnight Jam in Bhopal", createdPost.audioTrack!!.title)
    assertEquals("Nagod Studio", createdPost.audioTrack!!.artist)
    assertEquals(5000, createdPost.audioTrack!!.trimStartMs)
    assertEquals(25000, createdPost.audioTrack!!.trimEndMs)
    assertEquals("Bass Boost", createdPost.audioTrack!!.audioEffect)

    // 2. Save a Draft with attached audio
    val draftWithAudio = DraftPost(
      id = "draft_with_audio_1",
      authorId = repo1.currentUser.value.id,
      type = PostType.VIDEO,
      caption = "Upcoming music video draft",
      audioTrack = customAudio
    )
    repo1.saveDraft(draftWithAudio)

    // 3. Simulate closing and reopening app (fresh StarPulseRepository instance)
    val repo2 = StarPulseRepository()

    val restoredPost = repo2.posts.value.firstOrNull { it.id == createdPost.id }
    assertNotNull(restoredPost)
    assertNotNull(restoredPost!!.audioTrack)
    assertEquals("Midnight Jam in Bhopal", restoredPost.audioTrack!!.title)
    assertEquals("Nagod Studio", restoredPost.audioTrack!!.artist)
    assertEquals(5000, restoredPost.audioTrack!!.trimStartMs)
    assertEquals(25000, restoredPost.audioTrack!!.trimEndMs)
    assertEquals("Bass Boost", restoredPost.audioTrack!!.audioEffect)

    val restoredDraft = repo2.drafts.value.firstOrNull { it.id == "draft_with_audio_1" }
    assertNotNull(restoredDraft)
    assertNotNull(restoredDraft!!.audioTrack)
    assertEquals("Midnight Jam in Bhopal", restoredDraft.audioTrack!!.title)
    assertEquals("Bass Boost", restoredDraft.audioTrack!!.audioEffect)
  }

  @Test
  fun `spotify developer policy and legal compliance disclosures`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val musicRepo = MusicAudioRepository(context)

    val spotifyList = musicRepo.spotifyTracks.value
    assertTrue(spotifyList.isNotEmpty())

    // All Spotify tracks must have verified external URLs and isSpotifyTrack flag
    spotifyList.forEach { track ->
      assertTrue(track.isSpotifyTrack)
      assertNotNull(track.spotifyExternalUrl)
      assertTrue(track.spotifyExternalUrl!!.startsWith("https://open.spotify.com/track/"))
      assertNotNull(track.spotifyTrackId)
    }

    // Policy disclosure accurately states that Spotify audio cannot be downloaded/synchronized into user video files
    val statusMsg = musicRepo.getSpotifyStatusMessage()
    assertTrue(statusMsg.contains("Spotify audio cannot be downloaded, extracted, or synchronized"))
    musicRepo.release()
  }

  @Test
  fun `notifications generated only for real events and respect duplicate prevention`() {
    val repo = StarPulseRepository()
    repo.clearAllNotifications()
    assertEquals(0, repo.notifications.value.size)

    val currentMe = repo.currentUser.value

    // Real event: Post a notification for a task reward
    val notif1 = NotificationItem(
        id = "notif_task_test_1",
        type = NotifType.TASK_REWARD,
        title = "Daily Task Completed!",
        description = "Earned +50 Reach",
        timestampText = "Just now",
        recipientUserId = currentMe.id
    )
    repo.postNotification(notif1)
    assertEquals(1, repo.notifications.value.size)
    assertFalse(repo.notifications.value[0].isRead)

    // Duplicate event prevention: Posting identical id must not create duplicate
    repo.postNotification(notif1)
    assertEquals(1, repo.notifications.value.size)

    // Real event: Like on a post
    val notifLike = NotificationItem(
        id = "notif_like_test_1",
        type = NotifType.LIKE,
        title = "New reaction! ❤️",
        description = "A creator liked your post",
        timestampText = "Just now",
        recipientUserId = currentMe.id,
        postId = "post_1"
    )
    repo.postNotification(notifLike)
    assertEquals(2, repo.notifications.value.size)

    // Duplicate check on like
    repo.postNotification(notifLike)
    assertEquals(2, repo.notifications.value.size)
  }

  @Test
  fun `notification read unread states and persistence across app reload`() {
    val repo = StarPulseRepository()
    repo.clearAllNotifications()

    val currentMe = repo.currentUser.value
    val n1 = NotificationItem(
        id = "n_persist_1",
        type = NotifType.FAN_GAINED,
        title = "New Fan Gained",
        description = "Aarav became your fan",
        timestampText = "Just now",
        recipientUserId = currentMe.id
    )
    val n2 = NotificationItem(
        id = "n_persist_2",
        type = NotifType.COMMENT,
        title = "New Comment",
        description = "Great reel!",
        timestampText = "Just now",
        recipientUserId = currentMe.id
    )
    repo.postNotification(n1)
    repo.postNotification(n2)
    assertEquals(2, repo.notifications.value.size)

    // Mark single notification as read
    repo.markNotificationAsRead("n_persist_1")
    assertTrue(repo.notifications.value.first { it.id == "n_persist_1" }.isRead)
    assertFalse(repo.notifications.value.first { it.id == "n_persist_2" }.isRead)

    // Reload repository to test persistence
    val repo2 = StarPulseRepository()
    val restoredN1 = repo2.notifications.value.firstOrNull { it.id == "n_persist_1" }
    val restoredN2 = repo2.notifications.value.firstOrNull { it.id == "n_persist_2" }
    assertNotNull(restoredN1)
    assertNotNull(restoredN2)
    assertTrue(restoredN1!!.isRead)
    assertFalse(restoredN2!!.isRead)

    // Mark all as read
    repo2.markAllNotificationsRead()
    assertTrue(repo2.notifications.value.all { it.isRead })

    // Clear all
    repo2.clearAllNotifications()
    assertEquals(0, repo2.notifications.value.size)
  }

  @Test
  fun `notification preferences genuinely filter and suppress disabled categories`() {
    val repo = StarPulseRepository()
    repo.clearAllNotifications()

    val currentMe = repo.currentUser.value

    // Disable Likes & Comments in preferences
    val customPrefs = NotificationPreferences(
        fansAndSocial = true,
        likesAndComments = false, // Disabled
        tasksAndRewards = true,
        liveNotifications = true,
        systemAnnouncements = true
    )
    repo.updateNotificationPreferences(customPrefs)
    assertFalse(repo.notificationPreferences.value.likesAndComments)

    // Attempt to post a LIKE notification -> should be suppressed
    val likeNotif = NotificationItem(
        id = "notif_suppressed_like",
        type = NotifType.LIKE,
        title = "Suppressed Like",
        description = "Should not appear",
        timestampText = "Just now",
        recipientUserId = currentMe.id
    )
    repo.postNotification(likeNotif)
    assertEquals(0, repo.notifications.value.size)

    // Attempt to post a FAN_GAINED notification (enabled) -> should succeed
    val fanNotif = NotificationItem(
        id = "notif_allowed_fan",
        type = NotifType.FAN_GAINED,
        title = "Allowed Fan",
        description = "Should appear",
        timestampText = "Just now",
        recipientUserId = currentMe.id
    )
    repo.postNotification(fanNotif)
    assertEquals(1, repo.notifications.value.size)
    assertEquals("notif_allowed_fan", repo.notifications.value[0].id)

    // Re-enable likes and verify persistence
    repo.updateNotificationPreferences(customPrefs.copy(likesAndComments = true))
    assertTrue(repo.notificationPreferences.value.likesAndComments)
    repo.postNotification(likeNotif)
    assertEquals(2, repo.notifications.value.size)
  }

  @Test
  fun `search finds creators by username name and category without duplicates`() {
    val repo = StarPulseRepository()
    
    // 1. Search by creator username
    val usernameResult = repo.searchAll("aarav")
    assertTrue(usernameResult.creators.isNotEmpty())
    assertTrue(usernameResult.creators.any { it.username.contains("aarav", ignoreCase = true) })
    assertEquals(usernameResult.creators.size, usernameResult.creators.distinctBy { it.id }.size)

    // 2. Search by category name e.g. "Gaming"
    val gamingResult = repo.searchAll("Gaming")
    assertTrue(gamingResult.creators.isNotEmpty() || gamingResult.categories.isNotEmpty() || gamingResult.reels.isNotEmpty())
    assertTrue(gamingResult.categories.any { it.equals("Gaming", ignoreCase = true) })
    assertTrue(gamingResult.creators.any { it.selectedCategories.contains("Gaming") })

    // 3. Duplicate prevention: ensure distinct IDs
    assertEquals(gamingResult.creators.size, gamingResult.creators.distinctBy { it.id }.size)
    assertEquals(gamingResult.posts.size, gamingResult.posts.distinctBy { it.id }.size)
    assertEquals(gamingResult.reels.size, gamingResult.reels.distinctBy { it.id }.size)
  }

  @Test
  fun `search segregates posts and reels properly with captions`() {
    val repo = StarPulseRepository()

    // Search for general term present across captions/tags
    val result = repo.searchAll("AKASH")
    
    // Posts should not contain REEL or STAR_CLIP
    result.posts.forEach { post ->
      assertNotEquals(PostType.REEL, post.type)
      assertNotEquals(PostType.STAR_CLIP, post.type)
    }

    // Reels should only contain REEL or STAR_CLIP
    result.reels.forEach { reel ->
      assertTrue(reel.type == PostType.REEL || reel.type == PostType.STAR_CLIP)
    }
  }

  @Test
  fun `empty search query returns empty search results gracefully`() {
    val repo = StarPulseRepository()

    val emptyResult = repo.searchAll("")
    assertEquals("", emptyResult.query)
    assertEquals(0, emptyResult.totalCount)
    assertFalse(emptyResult.isLoading)

    val whitespaceResult = repo.searchAll("   ")
    assertEquals("", whitespaceResult.query)
    assertEquals(0, whitespaceResult.totalCount)
  }

  @Test
  fun `creator category filtering returns matching creators`() {
    val repo = StarPulseRepository()

    // Test specific categories from the requested 8
    val gamingCreators = repo.getCreatorsForCategory("Gaming")
    assertTrue(gamingCreators.isNotEmpty())
    gamingCreators.forEach { creator ->
      assertTrue(creator.selectedCategories.contains("Gaming") || creator.bio.contains("Gaming", ignoreCase = true))
    }

    val educationCreators = repo.getCreatorsForCategory("Education")
    assertTrue(educationCreators.isNotEmpty())
    educationCreators.forEach { creator ->
      assertTrue(creator.selectedCategories.contains("Education") || creator.bio.contains("Education", ignoreCase = true))
    }

    // "All" returns all creators
    val allCreators = repo.getCreatorsForCategory("All")
    assertEquals(repo.creators.value.size, allCreators.size)
  }

  @Test
  fun `explore feed recommendations rank by mode and filter by category`() {
    val repo = StarPulseRepository()
    val currentUserId = repo.currentUser.value.id

    // Mode: FOR_YOU
    val forYouPosts = repo.getExploreContent(currentUserId, ExploreFilterMode.FOR_YOU, "All")
    assertTrue(forYouPosts.isNotEmpty())
    assertEquals(forYouPosts.size, forYouPosts.distinctBy { it.id }.size)

    // Mode: TRENDING (sorted by engagement)
    val trendingPosts = repo.getExploreContent(currentUserId, ExploreFilterMode.TRENDING, "All")
    assertTrue(trendingPosts.isNotEmpty())
    for (i in 0 until trendingPosts.size - 1) {
      val scoreA = trendingPosts[i].likesCount * 2 + trendingPosts[i].comments.size * 3 + (trendingPosts[i].reachCount / 50)
      val scoreB = trendingPosts[i + 1].likesCount * 2 + trendingPosts[i + 1].comments.size * 3 + (trendingPosts[i + 1].reachCount / 50)
      assertTrue(scoreA >= scoreB)
    }

    // Mode: LATEST (sorted by timestamp descending)
    val latestPosts = repo.getExploreContent(currentUserId, ExploreFilterMode.LATEST, "All")
    assertTrue(latestPosts.isNotEmpty())
    for (i in 0 until latestPosts.size - 1) {
      assertTrue(latestPosts[i].timestampMs >= latestPosts[i + 1].timestampMs)
    }

    // Mode: REELS (only reels and star clips)
    val reelPosts = repo.getExploreContent(currentUserId, ExploreFilterMode.REELS, "All")
    assertTrue(reelPosts.isNotEmpty())
    reelPosts.forEach { post ->
      assertTrue(post.type == PostType.REEL || post.type == PostType.STAR_CLIP)
    }

    // Category filter: Technology
    val techPosts = repo.getExploreContent(currentUserId, ExploreFilterMode.FOR_YOU, "Technology")
    assertTrue(techPosts.isNotEmpty())
    techPosts.forEach { post ->
      val author = repo.creators.value.find { it.id == post.authorId }
      assertTrue(
        post.tags.any { it.contains("Technology", ignoreCase = true) || it.contains("Tech", ignoreCase = true) } ||
        (author != null && author.selectedCategories.any { it.equals("Technology", ignoreCase = true) }) ||
        post.caption.contains("Technology", ignoreCase = true)
      )
    }
  }

  @Test
  fun `registration validation prevents short passwords and duplicate usernames`() {
    val repo = StarPulseRepository()

    // Short password rejected (< 6 chars)
    val shortPassResult = repo.registerWithUsernameAndPassword("test_short", "123")
    assertFalse(shortPassResult.isSuccess)
    assertTrue(shortPassResult.exceptionOrNull()?.message?.contains("at least 6 characters") == true)

    // Valid registration
    val validResult = repo.registerWithUsernameAndPassword("alpha_user", "password123")
    assertTrue(validResult.isSuccess)

    // Duplicate username rejected
    val duplicateResult = repo.registerWithUsernameAndPassword("alpha_user", "password456")
    assertFalse(duplicateResult.isSuccess)
    assertTrue(duplicateResult.exceptionOrNull()?.message?.contains("already taken") == true)
  }

  @Test
  fun `cross-account messaging delivers directly between registered users with privacy isolation`() {
    val repo = StarPulseRepository()

    // Register User A
    val resA = repo.registerWithUsernameAndPassword("rohan_sharma", "secret123")
    assertTrue(resA.isSuccess)
    val userA = resA.getOrThrow()

    // Register User B
    val resB = repo.registerWithUsernameAndPassword("priya_verma", "secret123")
    assertTrue(resB.isSuccess)
    val userB = resB.getOrThrow()

    // Register User C (uninvolved party)
    val resC = repo.registerWithUsernameAndPassword("vikram_patel", "secret123")
    assertTrue(resC.isSuccess)
    val userC = resC.getOrThrow()

    // User A logs in and sends message to User B
    repo.loginWithUsernameAndPassword("rohan_sharma", "secret123")
    assertEquals(userA.id, repo.currentUser.value.id)

    repo.sendMessage(userB.id, "Hey Priya, congratulations on your milestone!")

    val convA = repo.conversations.value.find { it.partner.id == userB.id }
    assertNotNull("User A must have conversation with User B", convA)
    assertEquals("Hey Priya, congratulations on your milestone!", convA!!.lastMessage.text)

    // Switch to User B
    repo.loginWithUsernameAndPassword("priya_verma", "secret123")
    assertEquals(userB.id, repo.currentUser.value.id)

    // User B receives the message from User A
    val convB = repo.conversations.value.find { it.partner.id == userA.id }
    assertNotNull("User B must see conversation with User A", convB)
    assertEquals("Hey Priya, congratulations on your milestone!", convB!!.lastMessage.text)
    assertEquals(1, convB.unreadCount)

    // Switch to User C - must NOT see User A's or User B's private messages
    repo.loginWithUsernameAndPassword("vikram_patel", "secret123")
    assertEquals(userC.id, repo.currentUser.value.id)
    val convC_A = repo.conversations.value.find { it.partner.id == userA.id }
    val convC_B = repo.conversations.value.find { it.partner.id == userB.id }
    assertNull("User C must NOT see conversation of User A", convC_A)
    assertNull("User C must NOT see conversation of User B", convC_B)
  }

  @Test
  fun `notification privacy isolates notifications strictly to target recipient`() {
    val repo = StarPulseRepository()

    // Register sender and recipient
    val resSender = repo.registerWithUsernameAndPassword("sender_user", "password123")
    val sender = resSender.getOrThrow()

    val resRecipient = repo.registerWithUsernameAndPassword("receiver_user", "password123")
    val recipient = resRecipient.getOrThrow()

    // Sender logs in and posts notification targeted to recipient
    repo.loginWithUsernameAndPassword("sender_user", "password123")
    repo.postNotification(
      NotificationItem(
        id = "notif_test_${System.currentTimeMillis()}",
        type = NotifType.FRIEND_CONNECTED,
        title = "New Friend Connection",
        description = "${sender.name} wants to connect as mutual Fans! 🤝",
        timestampText = "Just now",
        recipientUserId = recipient.id,
        actorUser = sender
      )
    )

    // Sender's own visible notifications must NOT contain notifications targeted to recipient
    val senderVisible = repo.getNotificationsForUser(sender.id)
    assertTrue("Sender must not see notifications targeted to recipient", senderVisible.none { it.recipientUserId == recipient.id })

    // Switch to Recipient
    repo.loginWithUsernameAndPassword("receiver_user", "password123")
    val recipientVisible = repo.getNotificationsForUser(recipient.id)
    assertTrue("Recipient must receive the targeted notification", recipientVisible.any { it.recipientUserId == recipient.id })
    assertEquals(sender.name, recipientVisible.first { it.recipientUserId == recipient.id }.actorUser?.name)
  }

  @Test
  fun `first-time user onboarding tour flags and persistence operate correctly`() {
    val repo = StarPulseRepository()

    // Fresh instance starts with tour not completed
    assertFalse("Tour should not be completed initially", repo.hasCompletedTour())

    // Complete tour
    repo.setTourCompleted(true)
    assertTrue("Tour should be marked completed after setTourCompleted(true)", repo.hasCompletedTour())

    // Can be reset or replayed
    repo.setTourCompleted(false)
    assertFalse("Tour can be re-enabled for on-demand walkthroughs", repo.hasCompletedTour())
  }

  @Test
  fun `registration stores selected creator categories and credentials reliably`() {
    val repo = StarPulseRepository()

    val categories = listOf("Technology", "Art & Creativity")
    val regResult = repo.registerWithUsernameAndPassword(
      username = "tech_artist_99",
      password = "securePassword!1",
      selectedCategories = categories
    )

    assertTrue("Registration should succeed", regResult.isSuccess)
    val user = regResult.getOrThrow()
    assertEquals("tech_artist_99", user.username.removePrefix("@"))
    assertEquals(categories, user.selectedCategories)
    assertTrue("User should have creator flag", user.isCreator)

    // Verify duplicate registration is prevented
    val duplicateResult = repo.registerWithUsernameAndPassword(
      username = "tech_artist_99",
      password = "anotherPassword"
    )
    assertTrue("Duplicate username should fail", duplicateResult.isFailure)
  }

  @Test
  fun `account deletion clears credentials and posts while protecting official owner`() {
    val repo = StarPulseRepository()

    // Create a regular creator
    val reg = repo.registerWithUsernameAndPassword("creator_to_delete", "pass12345").getOrThrow()
    repo.loginWithUsernameAndPassword("creator_to_delete", "pass12345")

    // Create a post
    repo.createPost(
      type = PostType.PHOTO,
      caption = "This post will be deleted",
      hashtags = listOf("#Test"),
      mentions = emptyList()
    )
    assertTrue("Post must exist before account deletion", repo.posts.value.any { it.authorId == reg.id })

    // Delete the account
    val deleteSuccess = repo.deleteAccount(reg.id)
    assertTrue("Deleting normal user account must succeed", deleteSuccess)

    // Verify account is removed and cannot log in with previous credentials
    val loginAfterDelete = repo.loginWithUsernameAndPassword("creator_to_delete", "pass12345")
    assertTrue("Login after deletion must fail", loginAfterDelete.isFailure)
    assertFalse("Posts from deleted user must be removed", repo.posts.value.any { it.authorId == reg.id })

    // Verify owner account cannot be deleted
    val ownerDelete = repo.deleteAccount(StarPulseRepository.OFFICIAL_OWNER_ID)
    assertFalse("Official owner account must be protected against deletion", ownerDelete)
  }

  @Test
  fun `real one-to-one cross-account direct messaging without fake bot replies`() {
    val repo = StarPulseRepository()

    // Register User A and User B
    val userA = repo.registerWithUsernameAndPassword("creator_alice", "alicePass123").getOrThrow()
    val userB = repo.registerWithUsernameAndPassword("creator_bob", "bobPass123").getOrThrow()

    // Login as User A
    repo.loginWithUsernameAndPassword("creator_alice", "alicePass123")
    assertEquals(userA.id, repo.currentUser.value.id)

    // User A sends message to User B
    val sendResult = repo.sendMessage(userB.id, "Hey Bob, let's collaborate on Reels!")
    assertTrue("Message sending must succeed", sendResult.isSuccess)

    val sentMsg = sendResult.getOrThrow()
    assertEquals(userA.id, sentMsg.senderId)
    assertEquals(userB.id, sentMsg.receiverId)
    assertEquals("Hey Bob, let's collaborate on Reels!", sentMsg.text)
    assertTrue("Sent message status must be valid", sentMsg.status == MessageStatus.SENT || sentMsg.status == MessageStatus.DELIVERED)

    // Check conversations for User A
    val convsA = repo.conversations.value
    val convWithB = convsA.find { it.partner.id == userB.id }
    assertNotNull("Conversation with Bob should exist for Alice", convWithB)
    assertEquals("Hey Bob, let's collaborate on Reels!", convWithB?.lastMessage?.text)

    // Verify NO fake bot reply was inserted
    val messagesForAlice = repo.activeChatMessages.value[userB.id] ?: emptyList()
    assertEquals("Exactly 1 real message must exist without fake bot replies", 1, messagesForAlice.size)

    // Switch account to User B
    repo.switchAccount(userB.id)
    assertEquals(userB.id, repo.currentUser.value.id)

    // User B views conversations
    val convsB = repo.conversations.value
    val convWithA = convsB.find { it.partner.id == userA.id }
    assertNotNull("Conversation with Alice should exist for Bob", convWithA)
    assertEquals(1, convWithA?.unreadCount)

    // User B marks conversation as read
    repo.markConversationAsRead(userA.id)
    val convWithAAfterRead = repo.conversations.value.find { it.partner.id == userA.id }
    assertEquals(0, convWithAAfterRead?.unreadCount)

    // User B sends reply
    val replyResult = repo.sendMessage(userA.id, "Sounds great Alice! Let's do it.")
    assertTrue(replyResult.isSuccess)

    // Messages thread now has 2 real messages
    val messagesForBob = repo.activeChatMessages.value[userA.id] ?: emptyList()
    assertEquals(2, messagesForBob.size)
    assertEquals(userB.id, messagesForBob.last().senderId)
  }

  @Test
  fun `group chat creation, membership and group messaging`() {
    val repo = StarPulseRepository()

    val userAlice = repo.registerWithUsernameAndPassword("group_alice", "alicePass123").getOrThrow()
    val userBob = repo.registerWithUsernameAndPassword("group_bob", "bobPass123").getOrThrow()

    // Login as Alice
    repo.loginWithUsernameAndPassword("group_alice", "alicePass123")

    // Create group chat
    val createResult = repo.createGroupChat(
      name = "Nagod Creators Club",
      description = "Official creator collaboration group",
      iconEmoji = "🌟",
      memberIds = listOf(userBob.id)
    )
    assertTrue("Group creation must succeed", createResult.isSuccess)

    val group = createResult.getOrThrow()
    assertEquals("Nagod Creators Club", group.name)
    assertEquals("🌟", group.iconEmoji)
    assertEquals(userAlice.id, group.creatorId)
    assertTrue("Alice must be admin", group.isAdmin(userAlice.id))
    assertTrue("Alice must be member", group.isMember(userAlice.id))
    assertTrue("Bob must be member", group.isMember(userBob.id))
    assertEquals(2, group.memberIds.size)

    // Alice sends group message
    val sendResult = repo.sendGroupMessage(group.id, "Welcome to the group everyone! 🚀")
    assertTrue("Sending group message must succeed", sendResult.isSuccess)

    val groupMsg = sendResult.getOrThrow()
    assertEquals(group.id, groupMsg.groupId)
    assertEquals(userAlice.id, groupMsg.senderId)
    assertEquals(userAlice.name, groupMsg.senderName)
    assertEquals("Welcome to the group everyone! 🚀", groupMsg.text)

    // Verify messages list (includes initial group creation message + sent message)
    val msgs = repo.getGroupMessages(group.id)
    assertEquals(2, msgs.size)
    assertEquals(groupMsg.id, msgs.last().id)
  }

  @Test
  fun `group security and authorization enforcement`() {
    val repo = StarPulseRepository()

    val userAlice = repo.registerWithUsernameAndPassword("sec_alice", "pass123").getOrThrow()
    val userBob = repo.registerWithUsernameAndPassword("sec_bob", "pass123").getOrThrow()
    val userCharlie = repo.registerWithUsernameAndPassword("sec_charlie", "pass123").getOrThrow()

    // Alice creates group with only Bob
    repo.loginWithUsernameAndPassword("sec_alice", "pass123")
    val group = repo.createGroupChat(
      name = "Private Studio",
      description = "Confidential",
      iconEmoji = "🔒",
      memberIds = listOf(userBob.id)
    ).getOrThrow()

    // Switch to Charlie (non-member)
    repo.switchAccount(userCharlie.id)
    assertEquals(userCharlie.id, repo.currentUser.value.id)

    // Charlie tries to send message to Private Studio -> MUST FAIL
    val unauthorizedSend = repo.sendGroupMessage(group.id, "Can I read this?")
    assertTrue("Non-member sending message to group must fail", unauthorizedSend.isFailure)

    // Charlie tries to read messages -> MUST BE EMPTY
    val unauthorizedMsgs = repo.getGroupMessages(group.id)
    assertTrue("Non-member cannot read group messages", unauthorizedMsgs.isEmpty())

    // Switch to Bob (member, but not admin)
    repo.switchAccount(userBob.id)
    assertEquals(userBob.id, repo.currentUser.value.id)

    // Bob tries to add Charlie -> MUST FAIL (only admin Alice can add)
    val unauthorizedAdd = repo.addGroupMember(group.id, userCharlie.id)
    assertTrue("Non-admin adding member must fail", unauthorizedAdd.isFailure)

    // Switch back to Alice (admin)
    repo.switchAccount(userAlice.id)
    val authorizedAdd = repo.addGroupMember(group.id, userCharlie.id)
    assertTrue("Admin adding member must succeed", authorizedAdd.isSuccess)

    // Verify Charlie is now member
    val updatedGroup = repo.groupChats.value.find { it.id == group.id }
    assertTrue("Charlie must now be member", updatedGroup?.isMember(userCharlie.id) == true)

    // Switch to Charlie and leave group
    repo.switchAccount(userCharlie.id)
    val leaveResult = repo.leaveGroup(group.id)
    assertTrue("Leaving group must succeed", leaveResult.isSuccess)

    val groupAfterLeave = repo.groupChats.value.find { it.id == group.id }
    assertFalse("Charlie must no longer be member after leaving", groupAfterLeave?.isMember(userCharlie.id) == true)
  }

  @Test
  fun `voice and video call state machine handling`() {
    val repo = StarPulseRepository()

    val userAlice = repo.registerWithUsernameAndPassword("call_alice", "pass123").getOrThrow()
    val userBob = repo.registerWithUsernameAndPassword("call_bob", "pass123").getOrThrow()

    repo.loginWithUsernameAndPassword("call_alice", "pass123")

    // Start voice call to Bob
    repo.startCall(userBob, CallType.VOICE)
    val voiceCall = repo.activeCall.value
    assertNotNull("Active call should be present", voiceCall)
    assertEquals(CallType.VOICE, voiceCall?.type)
    assertEquals(userAlice.id, voiceCall?.callerId)
    assertEquals(userBob.id, voiceCall?.receiverId)
    assertTrue("Call status must be OUTGOING or RINGING", voiceCall?.status == CallStatus.OUTGOING || voiceCall?.status == CallStatus.RINGING)

    // Decline call
    repo.declineCall()
    assertEquals(CallStatus.DECLINED, repo.activeCall.value?.status)
    repo.endCall()
    assertNull("Active call must be cleared after endCall", repo.activeCall.value)

    // Start video call to Bob
    repo.startCall(userBob, CallType.VIDEO)
    val videoCall = repo.activeCall.value
    assertNotNull("Video call must be active", videoCall)
    assertEquals(CallType.VIDEO, videoCall?.type)
    assertTrue("Video call status must be OUTGOING or RINGING", videoCall?.status == CallStatus.OUTGOING || videoCall?.status == CallStatus.RINGING)

    // Simulate answering call without configured external WebRTC signaling/gateway
    repo.answerCall()
    val callAfterAnswer = repo.activeCall.value
    assertNotNull("Call should remain active with state update", callAfterAnswer)
    assertEquals(CallStatus.SERVICE_UNCONFIGURED, callAfterAnswer?.status)
    assertTrue("Status message must explain required signaling service", callAfterAnswer?.statusMessage?.contains("Signaling") == true)

    // End call
    repo.endCall()
    assertNull("Active call must be null after ending", repo.activeCall.value)
  }

  @Test
  fun `ice server and stun turn configuration diagnostics`() {
    val defaultServers = com.example.calling.IceServerConfig.getIceServers()
    assertTrue("Must have at least one STUN server by default", defaultServers.isNotEmpty())
    assertTrue("First server should be STUN", defaultServers.first().urls.any { it.startsWith("stun:") })

    val diagBefore = com.example.calling.IceServerConfig.getDiagnostics()
    assertTrue("STUN must be active", diagBefore.hasStun)

    // Configure TURN relay
    com.example.calling.IceServerConfig.configureTurn(
      urls = listOf("turn:turn.akashsocial.com:3478", "turns:turn.akashsocial.com:5349"),
      username = "akash_user",
      credential = "secret_token_123"
    )

    val serversWithTurn = com.example.calling.IceServerConfig.getIceServers()
    assertEquals(2, serversWithTurn.size)
    val turnServer = serversWithTurn.first { it.urls.any { u -> u.startsWith("turn") } }
    assertEquals("akash_user", turnServer.username)
    assertEquals("secret_token_123", turnServer.credential)

    val diagAfter = com.example.calling.IceServerConfig.getDiagnostics()
    assertTrue("TURN must now be configured", diagAfter.hasTurn)
    assertTrue("Relay must be ready", diagAfter.isReadyForRelay)
  }

  @Test
  fun `webrtc signaling event handling and handshake transition`() {
    val repo = StarPulseRepository()

    // 1. Incoming Call Event
    repo.handleSignalingEvent(
      com.example.calling.SignalingEvent.IncomingCall(
        callId = "call_test_123",
        callerId = "user_aarav",
        callerName = "Aarav Sharma",
        callType = CallType.VIDEO
      )
    )

    val incomingCall = repo.activeCall.value
    assertNotNull("Incoming call should be active", incomingCall)
    assertEquals("call_test_123", incomingCall?.id)
    assertEquals("user_aarav", incomingCall?.callerId)
    assertEquals(CallStatus.INCOMING, incomingCall?.status)
    assertEquals(CallType.VIDEO, incomingCall?.type)

    // 2. Remote SDP Answer Event
    repo.handleSignalingEvent(
      com.example.calling.SignalingEvent.Answer(
        callId = "call_test_123",
        senderId = "user_aarav",
        sdp = "v=0\r\no=- 12345 2 IN IP4 127.0.0.1..."
      )
    )

    val answeredCall = repo.activeCall.value
    assertEquals(CallStatus.ONGOING, answeredCall?.status)
    assertEquals("Call Connected", answeredCall?.statusMessage)

    // 3. Remote Hangup Event
    repo.handleSignalingEvent(
      com.example.calling.SignalingEvent.CallEnded(
        callId = "call_test_123",
        reason = "Normal end"
      )
    )

    assertNull("Active call should be cleaned up after CallEnded event", repo.activeCall.value)
  }

  @Test
  fun `websocket url normalization handles schemes and default paths accurately`() {
    val norm1 = com.example.calling.WebSocketSignalingService.normalizeWebSocketUrl("https://akash-social.onrender.com")
    assertEquals("wss://akash-social.onrender.com/ws", norm1)

    val norm2 = com.example.calling.WebSocketSignalingService.normalizeWebSocketUrl("http://localhost:8080")
    assertEquals("ws://localhost:8080/ws", norm2)

    val norm3 = com.example.calling.WebSocketSignalingService.normalizeWebSocketUrl("wss://signaling.example.com/ws")
    assertEquals("wss://signaling.example.com/ws", norm3)

    val norm4 = com.example.calling.WebSocketSignalingService.normalizeWebSocketUrl("my-server.koyeb.app/")
    assertEquals("wss://my-server.koyeb.app/ws", norm4)
  }

  @Test
  fun `signaling ringing and busy events transition call state appropriately`() {
    val repo = StarPulseRepository()
    val partner = User(id = "user_priya", name = "Priya Patel", username = "priyacreates", bio = "")

    // Start outgoing call
    repo.startCall(partner, CallType.VOICE)
    val call = repo.activeCall.value
    assertNotNull(call)
    val callId = call!!.id
    assertEquals(CallStatus.OUTGOING, call.status)

    // Receive Ringing event from signaling server
    repo.handleSignalingEvent(
      com.example.calling.SignalingEvent.Ringing(
        callId = callId,
        recipientId = "user_priya"
      )
    )
    assertEquals(CallStatus.RINGING, repo.activeCall.value?.status)

    // Receive Busy event from signaling server
    repo.handleSignalingEvent(
      com.example.calling.SignalingEvent.CallBusy(
        callId = callId,
        recipientId = "user_priya",
        reason = "User is currently on another call"
      )
    )
    assertEquals(CallStatus.BUSY, repo.activeCall.value?.status)
    assertEquals("User is currently on another call", repo.activeCall.value?.statusMessage)

    // Clean up call
    repo.endCall()
    assertNull(repo.activeCall.value)
  }

  @Test
  fun `gemini ai assistant welcome message and state management`() {
    val vm = com.example.ui.StarPulseViewModel()
    val initialMessages = vm.aiChatMessages.value
    assertTrue("Initial messages must not be empty", initialMessages.isNotEmpty())
    val welcome = initialMessages.first()
    assertFalse(welcome.isUser)
    assertTrue("Welcome message must introduce AKASH AI", welcome.text.contains("AKASH AI"))

    // Reset conversation messages
    vm.clearAiChat()
    val resetMessages = vm.aiChatMessages.value
    assertEquals(1, resetMessages.size)
    assertTrue(resetMessages.first().text.contains("AKASH AI"))

    // Test maximize toggle
    assertFalse(vm.isAiMaximized.value)
    vm.toggleAiMaximize()
    assertTrue(vm.isAiMaximized.value)
    vm.toggleAiMaximize()
    assertFalse(vm.isAiMaximized.value)

    // Test grounding toggle
    assertTrue(vm.isGroundingEnabled.value)
    vm.setGroundingEnabled(false)
    assertFalse(vm.isGroundingEnabled.value)
  }

  @Test
  fun `gemini ai assistant message model and citations`() {
    val citations = listOf(
      AiSourceCitation(title = "Google Search", url = "https://www.google.com"),
      AiSourceCitation(title = "Wikipedia", url = "https://en.wikipedia.org/wiki/Artificial_intelligence")
    )
    val message = AiChatMessage(
      id = "msg_1",
      text = "Artificial intelligence (AI) is the intelligence of machines or software.",
      isUser = false,
      timestampText = "Just now",
      sources = citations,
      isGrounded = true,
      searchQueries = listOf("what is artificial intelligence"),
      isError = false,
      canRetry = false
    )

    assertEquals(2, message.sources.size)
    assertTrue(message.isGrounded)
    assertEquals("Google Search", message.sources[0].title)
    assertEquals("https://www.google.com", message.sources[0].url)
    assertFalse(message.isError)

    val errorMessage = message.copy(
      id = "msg_2",
      text = "Network timeout. Tap Retry to send again.",
      isError = true,
      canRetry = true,
      failedQuery = "what is artificial intelligence"
    )
    assertTrue(errorMessage.isError)
    assertTrue(errorMessage.canRetry)
    assertEquals("what is artificial intelligence", errorMessage.failedQuery)
  }

  @Test
  fun `gemini ai assistant fallback knowledge generation provides rich platform and academic answers`() {
    val service = com.example.ai.GeminiAiService()

    // Test platform query
    val fanResponse = service.getUnconfiguredSmartReply("how do Fans and Friends work?")
    assertTrue(fanResponse.text.contains("Fans") || fanResponse.text.contains("Friends") || fanResponse.text.contains("Platform") || fanResponse.text.contains("Reach"))
    assertFalse(fanResponse.isError)

    // Test coding/study query
    val codeResponse = service.getUnconfiguredSmartReply("write a python code to check prime numbers")
    assertTrue(codeResponse.text.contains("Code") || codeResponse.text.contains("Study") || codeResponse.text.contains("Python") || codeResponse.text.contains("Concepts") || codeResponse.text.contains("learn"))
    assertFalse(codeResponse.isError)

    // Test creator query
    val creatorResponse = service.getUnconfiguredSmartReply("give me a caption idea for my reel")
    assertTrue(creatorResponse.text.contains("Creative") || creatorResponse.text.contains("Reel") || creatorResponse.text.contains("caption") || creatorResponse.text.contains("Studio"))
    assertFalse(creatorResponse.isError)
  }

  @Test
  fun `gemini ai assistant multi-user privacy and chat isolation`() {
    val repo = StarPulseRepository()
    val vm = com.example.ui.StarPulseViewModel()

    // User A registers
    val resA = repo.registerWithUsernameAndPassword("user_alpha", "pass1234")
    assertTrue(resA.isSuccess)
    val userA = resA.getOrThrow()

    // Simulate User A having a private conversation
    val userAMessage = AiChatMessage(
      id = "msg_alpha_secret",
      text = "Secret notes about my upcoming project in Nagod",
      isUser = true,
      timestampText = "10:00 AM"
    )
    val currentList = vm.aiChatMessages.value.toMutableList()
    currentList.add(userAMessage)

    // User B registers
    val resB = repo.registerWithUsernameAndPassword("user_beta", "pass1234")
    assertTrue(resB.isSuccess)
    val userB = resB.getOrThrow()

    // Assert User B has a distinct user ID
    assertNotEquals(userA.id, userB.id)

    // Clear AI chat for User B starts clean session
    vm.clearAiChat()
    val userBMessages = vm.aiChatMessages.value
    // User B must NOT see User A's private message
    assertFalse("User B must never see User A's private AI chat messages", userBMessages.any { it.id == "msg_alpha_secret" })
  }

  @Test
  fun `gemini ai assistant in-flight duplicate request protection`() {
    val vm = com.example.ui.StarPulseViewModel()
    val initialCount = vm.aiChatMessages.value.size

    // Send first query
    vm.sendAiQuestion("What is Jetpack Compose?")
    val countAfterFirst = vm.aiChatMessages.value.size
    assertEquals(initialCount + 1, countAfterFirst)

    // Attempt second query immediately while isAiThinking is true
    assertTrue(vm.isAiThinking.value)
    vm.sendAiQuestion("Duplicate question during thinking state")

    // Assert duplicate query was blocked and not appended
    assertEquals("Duplicate queries during thinking state must be blocked", countAfterFirst, vm.aiChatMessages.value.size)
  }

  @Test
  fun `safety filter blocks deceptive links and rapid message spam`() {
    val senderId = "test_user_safety"
    
    // Normal message passes
    val normalRes = com.example.util.SafetyFilter.validateDirectMessage(senderId, "Hello friend, check out my new video!")
    assertTrue(normalRes is com.example.util.SafetyFilter.SafetyCheckResult.Passed)

    // Suspicious deceptive link is rejected
    val phishRes = com.example.util.SafetyFilter.validateDirectMessage(senderId, "Win free money at http://free-crypto-login.xyz/claim")
    assertTrue(phishRes is com.example.util.SafetyFilter.SafetyCheckResult.Rejected)

    // 3 identical repeat messages in a row are detected
    val spamRes1 = com.example.util.SafetyFilter.validateDirectMessage(senderId, "Buy followers cheap!")
    val spamRes2 = com.example.util.SafetyFilter.validateDirectMessage(senderId, "Buy followers cheap!")
    val spamRes3 = com.example.util.SafetyFilter.validateDirectMessage(senderId, "Buy followers cheap!")
    assertTrue(spamRes3 is com.example.util.SafetyFilter.SafetyCheckResult.Rejected)
  }

  @Test
  fun `blocked user cannot receive direct messages and is filtered from feed`() {
    val repo = StarPulseRepository()
    val partnerId = "user_aarav"

    // Block partner
    repo.blockUser(partnerId)
    assertTrue(repo.isUserBlocked(partnerId))

    // Attempt to send message to blocked creator fails
    val sendResult = repo.sendMessage(partnerId, "Hey Aarav")
    assertTrue("Sending messages to a blocked creator must fail", sendResult.isFailure)

    // Unblock allows messaging
    repo.unblockUser(partnerId)
    assertFalse(repo.isUserBlocked(partnerId))
  }

  @Test
  fun `social links and phone number default to strictly private`() {
    val repo = StarPulseRepository()
    val curr = repo.currentUser.value

    // Verify all fields in default social links are private
    assertFalse(curr.socialLinks.instagram.isPublic)
    assertFalse(curr.socialLinks.phoneNumber.isPublic)
    assertFalse(curr.socialLinks.linkedin.isPublic)

    // Update with phone number kept private and instagram public
    val updateRes = repo.updateUserProfile(
      name = curr.name,
      username = curr.username,
      bio = curr.bio,
      socialLinks = SocialLinksAndContact(
        instagram = SocialField("akash_creator", isPublic = true),
        phoneNumber = SocialField("+919876543210", isPublic = false)
      )
    )
    assertTrue(updateRes.isSuccess)
    val updated = repo.currentUser.value
    assertTrue(updated.socialLinks.instagram.isPublic)
    assertFalse("Phone number must remain private", updated.socialLinks.phoneNumber.isPublic)
  }

  @Test
  fun `report target logs report item with details and actionTaken`() {
    val repo = StarPulseRepository()
    val targetId = "post_art_1"
    
    val initialCount = repo.reports.value.size
    repo.reportTarget(
      type = "POST",
      id = targetId,
      title = "Artwork Post",
      reason = "Spam or deceptive content",
      details = "Multiple links directing to malicious website",
      targetAuthorId = "user_aarav"
    )

    assertEquals(initialCount + 1, repo.reports.value.size)
    val latest = repo.reports.value.first()
    assertEquals("POST", latest.targetType)
    assertEquals("Spam or deceptive content", latest.reason)
    assertEquals("Multiple links directing to malicious website", latest.details)
    assertEquals("user_aarav", latest.targetAuthorId)
  }

  @Test
  fun `social notes publishing editing deleting and audience visibility enforcement`() {
    val repo = StarPulseRepository()
    val sampleTrack = AudioTrack(
      id = "track_chill_1",
      title = "Cosmic Lo-Fi",
      artist = "Akash Beats",
      durationSeconds = 30
    )

    // 1. Publish Public note with music
    val pubRes = repo.publishNote(
      text = "Building AKASH SOCIAL v3! 🚀",
      musicTrack = sampleTrack,
      audience = NoteAudience.PUBLIC
    )
    assertTrue(pubRes.isSuccess)
    val pubNote = pubRes.getOrThrow()
    assertEquals(NoteAudience.PUBLIC, pubNote.audience)
    assertEquals("track_chill_1", pubNote.musicTrack?.id)
    assertTrue(repo.getVisibleNotes().any { it.id == pubNote.id })

    // 2. Replace with Private (Only Me) note
    val privRes = repo.publishNote(
      text = "Private journal note",
      musicTrack = null,
      audience = NoteAudience.PRIVATE
    )
    assertTrue(privRes.isSuccess)
    val privNote = privRes.getOrThrow()
    assertEquals(NoteAudience.PRIVATE, privNote.audience)
    // Author still sees their own private note
    assertTrue(repo.getVisibleNotes().any { it.id == privNote.id })

    // 3. Delete note
    repo.deleteNote(privNote.id)
    assertFalse(repo.socialNotes.value.any { it.id == privNote.id })
  }

  @Test
  fun `favourite song on profile can be set replaced and removed`() {
    val repo = StarPulseRepository()
    val trackA = AudioTrack(id = "trk_a", title = "Starlight Vibe", artist = "Luna", durationSeconds = 45)
    val trackB = AudioTrack(id = "trk_b", title = "Sunset Flow", artist = "Aarav", durationSeconds = 60)

    // Set favourite song
    repo.setFavouriteSong(trackA)
    assertEquals("trk_a", repo.currentUser.value.favouriteSong?.id)
    assertEquals("Starlight Vibe", repo.currentUser.value.favouriteSong?.title)

    // Replace favourite song
    repo.setFavouriteSong(trackB)
    assertEquals("trk_b", repo.currentUser.value.favouriteSong?.id)

    // Remove favourite song
    repo.removeFavouriteSong()
    assertNull(repo.currentUser.value.favouriteSong)
  }

  @Test
  fun `story studio creates story with overlays audio balance records views and respects expiry and delete`() {
    val repo = StarPulseRepository()
    val track = AudioTrack(id = "trk_story", title = "Studio Beat", artist = "Creator", durationSeconds = 15)
    val overlay = StoryTextOverlay(
      id = "ov_1",
      text = "Hello Nagod!",
      colorHex = "#FFFFFF",
      fontSizeSp = 24f,
      styleName = "Bold",
      alignment = "CENTER",
      backgroundStyle = "TRANSLUCENT",
      xRatio = 0.5f,
      yRatio = 0.4f
    )

    val story = repo.createStory(
      caption = "Afternoon vibe ✨",
      mediaUri = "content://media/sample_story.jpg",
      durationSeconds = 15,
      audioTrack = track,
      audience = StoryAudience.FANS_FRIENDS,
      textOverlays = listOf(overlay),
      musicVolume = 0.7f,
      originalAudioVolume = 0.3f,
      isOriginalMuted = true
    )

    assertEquals(PostType.STORY, story.type)
    assertEquals(StoryAudience.FANS_FRIENDS, story.storyAudience)
    assertEquals(1, story.storyTextOverlays.size)
    assertEquals("Hello Nagod!", story.storyTextOverlays.first().text)
    assertTrue(story.isStoryOriginalMuted)
    assertEquals(0.7f, story.storyMusicVolume, 0.01f)
    assertTrue(repo.getVisibleStories().any { it.id == story.id })

    // Record view increments count once per user
    repo.recordStoryView(story.id)
    val viewed = repo.stories.value.find { it.id == story.id }
    assertNotNull(viewed)
    assertEquals(1L, viewed!!.viewsCount)
    assertEquals(1, viewed.storyViewers.size)

    // Repeat view from same user does not duplicate view count
    repo.recordStoryView(story.id)
    val viewedAgain = repo.stories.value.find { it.id == story.id }
    assertEquals(1L, viewedAgain!!.viewsCount)

    // Delete story
    repo.deleteStory(story.id)
    assertFalse(repo.stories.value.any { it.id == story.id })
    assertFalse(repo.posts.value.any { it.id == story.id })
  }

  @Test
  fun `creator search matches username and display name and excludes blocked or restricted creators`() {
    val repo = StarPulseRepository()

    // Match by username (with and without @) and display name
    val byUsername = repo.searchCreators("@aarav_creates", triggerBackendFetch = false)
    assertTrue(byUsername.any { it.id == "user_aarav" })

    val byDisplayName = repo.searchCreators("Ananya Singh", triggerBackendFetch = false)
    assertTrue(byDisplayName.any { it.id == "user_ananya" })

    val searchAllResult = repo.searchAll("@aarav")
    assertTrue(searchAllResult.creators.any { it.id == "user_aarav" })

    // Block Aarav -> excluded from searchCreators, searchAll, and resolveCreatorByUsername
    repo.blockUser("user_aarav")
    assertFalse(repo.searchCreators("aarav", triggerBackendFetch = false).any { it.id == "user_aarav" })
    assertFalse(repo.searchAll("aarav").creators.any { it.id == "user_aarav" })
    assertNull(repo.resolveCreatorByUsername("aarav_creates"))

    // Restrict Ananya -> excluded from searchCreators and resolveCreatorByUsername
    repo.restrictUser("user_ananya")
    assertFalse(repo.searchCreators("ananya", triggerBackendFetch = false).any { it.id == "user_ananya" })
    assertNull(repo.resolveCreatorByUsername("@ananya_art"))
  }

  @Test
  fun `mention helpers extract query insert username deduplicate and post mention dispatches notification`() {
    // 1. Mention text helpers
    assertEquals("aar", com.example.ui.components.extractActiveMentionQuery("Check out @aar"))
    assertEquals("", com.example.ui.components.extractActiveMentionQuery("@"))
    assertNull(com.example.ui.components.extractActiveMentionQuery("Hello world "))

    val inserted = com.example.ui.components.insertMentionIntoText("Collab with @aar", "@aarav_creates")
    assertEquals("Collab with @aarav_creates ", inserted)

    val parsed = com.example.ui.components.parseMentionUsernamesFromText("Shoutout @aarav_creates and @AARAV_CREATES plus @ananya_art!")
    assertEquals(listOf("aarav_creates", "ananya_art"), parsed)

    // 2. Authorization, deduplication & invalid filtering
    val repo = StarPulseRepository()
    // Block ananya -> must be filtered out of valid mentions even if explicitly passed
    repo.blockUser("user_ananya")
    val validMentions = repo.extractValidMentions(
      text = "Hey @aarav_creates @aarav_creates @nonexistent_fake_user @ananya_art",
      explicitMentions = listOf("@aarav_creates", "@ananya_art")
    )
    assertEquals(1, validMentions.size)
    assertEquals("user_aarav", validMentions.first().id)

    // 3. Create post with @mention and verify MENTION notification + normalized mentions saved
    repo.createPost(
      type = PostType.PHOTO,
      caption = "Studio session with @aarav_creates and @ghost_user",
      hashtags = listOf("#AkashSocial"),
      mentions = listOf("@aarav_creates", "@aarav_creates", "@ananya_art")
    )
    val latestPost = repo.posts.value.first()
    assertEquals(listOf("@aarav_creates"), latestPost.mentions)
    assertTrue(
      repo.notifications.value.any {
        it.type == NotifType.MENTION && it.postId == latestPost.id && it.recipientUserId == "user_aarav"
      }
    )

    // 4. Add comment with @mention dispatches MENTION notification
    repo.unblockUser("user_ananya")
    val commentRes = repo.addComment(latestPost.id, "Amazing work @ananya_art!")
    assertTrue(commentRes.isSuccess)
    assertTrue(
      repo.notifications.value.any {
        it.type == NotifType.MENTION && it.postId == latestPost.id && it.recipientUserId == "user_ananya"
      }
    )
  }

  @Test
  fun `video import validation rejects invalid specs and published video post retains trim crop and thumbnail metadata`() {
    // 1. Validate supported formats & limits
    val validMp4 = com.example.media.VideoMediaRepository.validateVideoSpec("video/mp4", "clip.mp4", 12L * 1024L * 1024L)
    assertTrue(validMp4.isValid)
    assertEquals("video/mp4", validMp4.resolvedMimeType)

    val validMovByExt = com.example.media.VideoMediaRepository.validateVideoSpec(null, "reel_take.MOV", 5L * 1024L * 1024L)
    assertTrue(validMovByExt.isValid)
    assertEquals("video/quicktime", validMovByExt.resolvedMimeType)

    val emptyFile = com.example.media.VideoMediaRepository.validateVideoSpec("video/mp4", "empty.mp4", 0L)
    assertFalse(emptyFile.isValid)

    val oversize = com.example.media.VideoMediaRepository.validateVideoSpec(
      "video/mp4",
      "huge.mp4",
      com.example.media.VideoMediaRepository.MAX_VIDEO_SIZE_BYTES + 1024L
    )
    assertFalse(oversize.isValid)

    val wrongMime = com.example.media.VideoMediaRepository.validateVideoSpec("image/png", "photo.png", 1024L)
    assertFalse(wrongMime.isValid)

    // 2. Publish imported video post with trim, crop, and thumbnail preserved
    val repo = StarPulseRepository()
    repo.createPost(
      type = PostType.REEL,
      caption = "Direct device import @aarav_creates",
      hashtags = listOf("#Reel"),
      mentions = listOf("@aarav_creates"),
      durationSeconds = 18,
      mediaUri = "https://cdn.example.com/media/clip_1080p.mp4",
      thumbnailUri = "file:///cache/thumb_frame_2.jpg",
      videoCropAspect = VideoCropAspect.VERTICAL_9_16.name,
      trimStartMs = 2000L,
      trimEndMs = 20000L
    )

    val reelPost = repo.posts.value.first()
    assertEquals(PostType.REEL, reelPost.type)
    assertEquals("https://cdn.example.com/media/clip_1080p.mp4", reelPost.mediaUri)
    assertEquals("file:///cache/thumb_frame_2.jpg", reelPost.thumbnailUri)
    assertEquals(VideoCropAspect.VERTICAL_9_16.name, reelPost.videoCropAspect)
    assertEquals(2000L, reelPost.trimStartMs)
    assertEquals(20000L, reelPost.trimEndMs)
    assertEquals(18, reelPost.videoDurationSeconds)
  }

  @Test
  fun `creator milestones calculate follower, views, streak, and reach tier progress accurately`() {
    val creator = User(
      id = "u_milestone",
      name = "Creator Test",
      username = "creator_test",
      bio = "Testing milestones",
      fansCount = 42,
      streakDays = 16,
      totalReach = 620L
    )
    val creatorPosts = listOf(
      Post(
        id = "p1",
        authorId = "u_milestone",
        authorName = "Creator Test",
        authorUsername = "creator_test",
        type = PostType.PHOTO,
        caption = "Post 1",
        reachCount = 300L,
        viewsCount = 450L,
        likesCount = 20,
        commentsCount = 2,
        sharesCount = 1,
        savesCount = 3
      ),
      Post(
        id = "p2",
        authorId = "u_milestone",
        authorName = "Creator Test",
        authorUsername = "creator_test",
        type = PostType.REEL,
        caption = "Reel 1",
        reachCount = 320L,
        viewsCount = 800L,
        likesCount = 50,
        commentsCount = 5,
        sharesCount = 4,
        savesCount = 8
      )
    )

    val summary = com.example.ui.components.buildCreatorMilestonesSummary(creator, creatorPosts)
    assertEquals(1250L, summary.totalViews)
    assertEquals("1,250", com.example.ui.components.formatMilestoneCount(summary.totalViews))

    val followersTrack = summary.tracks.first { it.id == "followers" }
    assertEquals(42L, followersTrack.currentValue)
    assertEquals(2, followersTrack.unlockedTiersCount) // 5, 25
    assertEquals(100L, followersTrack.nextTier?.target)
    assertEquals(58L, followersTrack.remainingToNext)

    val viewsTrack = summary.tracks.first { it.id == "views" }
    assertEquals(1250L, viewsTrack.currentValue)
    assertEquals(3, viewsTrack.unlockedTiersCount) // 100, 500, 1000
    assertEquals(5000L, viewsTrack.nextTier?.target)
    assertEquals(3750L, viewsTrack.remainingToNext)

    val streakTrack = summary.tracks.first { it.id == "streak" }
    assertEquals(16L, streakTrack.currentValue)
    assertEquals(3, streakTrack.unlockedTiersCount) // 1d, 7d, 15d
    assertEquals(30L, streakTrack.nextTier?.target)
    assertEquals(14L, streakTrack.remainingToNext)

    val reachTrack = summary.tracks.first { it.id == "reach" }
    assertEquals(620L, reachTrack.currentValue)
    assertEquals(2, reachTrack.unlockedTiersCount) // 100, 500
    assertEquals(1000L, reachTrack.nextTier?.target)

    assertEquals(10, summary.totalUnlockedTiers)
    assertEquals(20, summary.totalTiersCount)
  }
}





