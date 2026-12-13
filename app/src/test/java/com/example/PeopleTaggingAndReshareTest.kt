package com.example

import android.content.Context
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.example.data.StarPulseRepository
import com.example.model.*
import com.example.ui.components.ReshareActionSheet
import com.example.ui.components.TaggedMediaFrame
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.theme.StarPulseTheme
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PeopleTaggingAndReshareTest {

    @get:Rule
    val composeRule = createComposeRule()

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
    fun `repository creates pins across photo carousel reel story, notifies diff on edit, enforces guards, removes self tag, and persists`() {
        val repo = StarPulseRepository()
        val aria = repo.registerWithUsernameAndPassword("tag_aria", "Pass1234!").getOrThrow()
        val devon = repo.registerWithUsernameAndPassword("tag_devon", "Pass1234!").getOrThrow()
        val kiran = repo.registerWithUsernameAndPassword("tag_kiran", "Pass1234!").getOrThrow()

        // Block Kiran ->Aria cannot tag Kiran
        repo.loginWithUsernameAndPassword("tag_aria", "Pass1234!").getOrThrow()
        repo.blockUser(kiran.id)

        // Coordinate clamping on buildMediaTagForUser
        val clampedTag = repo.buildMediaTagForUser(
            user = devon,
            mediaIndex = 1,
            xFraction = 0.01f, // clamped to 0.06f
            yFraction = 0.99f  // clamped to 0.94f
        )
        assertEquals(0.06f, clampedTag.xFraction!!, 0.001f)
        assertEquals(0.94f, clampedTag.yFraction!!, 0.001f)
        assertEquals(1, clampedTag.mediaIndex)

        // Attempt tagging both Devon (allowed) and Kiran (blocked) + Aria self-tag -> only Devon persists
        val blockedAttemptTag = MediaTag(userId = kiran.id, username = kiran.displayUsername, name = kiran.name)
        val selfTag = MediaTag(userId = aria.id, username = aria.displayUsername, name = aria.name)
        repo.createPost(
            type = PostType.PHOTO,
            caption = "Carousel with pin tags",
            hashtags = listOf("#Nagod"),
            mentions = emptyList(),
            mediaUris = listOf("content://photo/1", "content://photo/2"),
            mediaTags = listOf(clampedTag, blockedAttemptTag, selfTag)
        )
        val carousel = repo.posts.value.first { it.caption == "Carousel with pin tags" }
        assertEquals(listOf(devon.id), carousel.taggedUserIds())

        // Also tag Devon in a Reel and a 24h Story
        repo.createPost(
            type = PostType.REEL,
            caption = "Tagged Reel clip",
            hashtags = emptyList(),
            mentions = emptyList(),
            mediaTags = listOf(repo.buildMediaTagForUser(devon))
        )
        repo.createStory(
            caption = "Tagged Story shoutout",
            mediaTags = listOf(repo.buildMediaTagForUser(devon))
        )

        // Devon receives TAG_POST, TAG_REEL, and TAG_STORY notifications immediately
        repo.loginWithUsernameAndPassword("tag_devon", "Pass1234!").getOrThrow()
        val devonNotifTypes = repo.notifications.value.map { it.type }.toSet()
        assertTrue(NotifType.TAG_POST in devonNotifTypes)
        assertTrue(NotifType.TAG_REEL in devonNotifTypes)
        assertTrue(NotifType.TAG_STORY in devonNotifTypes)

        // Tagged profile feed for Devon contains both Carousel + Reel (not expiring Stories)
        val taggedForDevon = repo.getTaggedPostsForProfile(devon.id)
        assertEquals(2, taggedForDevon.size)

        // Non-owner Devon cannot edit tags on Aria's carousel
        assertTrue(repo.updatePostTags(carousel.id, emptyList()).isFailure)

        // Unblock Kiran, Aria edits carousel tags keeping Devon and adding Kiran -> only Kiran gets notified on diff
        repo.loginWithUsernameAndPassword("tag_aria", "Pass1234!").getOrThrow()
        repo.unblockUser(kiran.id)
        val editRes = repo.updatePostTags(
            carousel.id,
            listOf(
                clampedTag,
                repo.buildMediaTagForUser(kiran, mediaIndex = 0, xFraction = 0.45f, yFraction = 0.55f)
            )
        )
        assertTrue(editRes.isSuccess)
        assertEquals(setOf(devon.id, kiran.id), editRes.getOrThrow().taggedUserIds().toSet())

        repo.loginWithUsernameAndPassword("tag_kiran", "Pass1234!").getOrThrow()
        assertTrue(repo.notifications.value.any { it.type == NotifType.TAG_POST && it.postId == carousel.id })

        // Persistence check across repository restart
        val restarted = StarPulseRepository(context)
        val persistedCarousel = restarted.posts.value.first { it.id == carousel.id }
        assertEquals(setOf(devon.id, kiran.id), persistedCarousel.taggedUserIds().toSet())
        assertEquals(0.06f, persistedCarousel.mediaTags.first { it.userId == devon.id }.xFraction!!, 0.001f)

        // Devon removes own tag -> original creator's post & Kiran's tag stay intact
        restarted.loginWithUsernameAndPassword("tag_devon", "Pass1234!").getOrThrow()
        val removeRes = restarted.removeMyTag(carousel.id)
        assertTrue(removeRes.isSuccess)
        val postAfterRemoval = restarted.posts.value.first { it.id == carousel.id }
        assertEquals(listOf(kiran.id), postAfterRemoval.taggedUserIds())
        assertFalse(restarted.getTaggedPostsForProfile(devon.id).any { it.id == carousel.id })
        assertTrue(restarted.getPostsForProfile(aria.id).any { it.id == carousel.id })
    }

    @Test
    fun `repository reshares to story and feed with attribution and enforces privacy and guest rules`() {
        val repo = StarPulseRepository()
        val aria = repo.registerWithUsernameAndPassword("rs_aria", "Pass1234!").getOrThrow()
        val devon = repo.registerWithUsernameAndPassword("rs_devon", "Pass1234!").getOrThrow()

        // Aria creates a PUBLIC post, a PRIVATE post, a CLOSE_FRIENDS post, and a PRIVATE Story
        repo.loginWithUsernameAndPassword("rs_aria", "Pass1234!").getOrThrow()
        repo.createPost(
            type = PostType.PHOTO,
            caption = "Public festival moment",
            hashtags = listOf("#Festival"),
            mentions = emptyList(),
            mediaUri = "content://media/public.jpg",
            privacy = PostPrivacy.PUBLIC,
            mediaTags = listOf(repo.buildMediaTagForUser(devon))
        )
        val publicPost = repo.posts.value.first { it.caption == "Public festival moment" }

        repo.createPost(
            type = PostType.PHOTO,
            caption = "Private studio vault",
            hashtags = emptyList(),
            mentions = emptyList(),
            privacy = PostPrivacy.PRIVATE,
            mediaTags = listOf(repo.buildMediaTagForUser(devon))
        )
        val privatePost = repo.posts.value.first { it.caption == "Private studio vault" }

        repo.createPost(
            type = PostType.PHOTO,
            caption = "Close friends exclusive",
            hashtags = emptyList(),
            mentions = emptyList(),
            privacy = PostPrivacy.CLOSE_FRIENDS
        )
        val closePost = repo.posts.value.first { it.caption == "Close friends exclusive" }

        repo.createStory(
            caption = "My private diary story",
            audience = StoryAudience.PRIVATE
        )
        val privateStory = repo.stories.value.first { it.caption == "My private diary story" }

        // Guest cannot reshare
        repo.exploreAsGuest()
        assertTrue(repo.canResharePost(publicPost).isFailure)
        assertTrue(repo.resharePostToFeed(publicPost.id).isFailure)

        // Devon logs in -> blocked from resharing Aria's PRIVATE / CLOSE_FRIENDS posts and PRIVATE Story
        repo.loginWithUsernameAndPassword("rs_devon", "Pass1234!").getOrThrow()
        assertTrue(repo.canResharePost(privatePost, devon.id).isFailure)
        assertTrue(repo.resharePostToStory(privatePost.id).isFailure)
        assertTrue(repo.canResharePost(closePost, devon.id).isFailure)
        assertTrue(repo.canResharePost(privateStory, devon.id).isFailure)

        // Devon reshares Aria's PUBLIC post to Story AND to Main Feed
        assertTrue(repo.canResharePost(publicPost, devon.id).isSuccess)
        val storyReshare = repo.resharePostToStory(
            sourcePostId = publicPost.id,
            caption = "Backstage with Aria!",
            audience = StoryAudience.PUBLIC
        ).getOrThrow()
        assertEquals(PostType.STORY, storyReshare.type)
        assertEquals(publicPost.id, storyReshare.resharedFromPostId)
        assertEquals(aria.id, storyReshare.reshareAttribution?.authorId)
        assertEquals(StoryAudience.PUBLIC, storyReshare.storyAudience)

        val feedReshare = repo.resharePostToFeed(
            sourcePostId = publicPost.id,
            caption = "Sharing this highlight to Feed",
            privacy = PostPrivacy.PUBLIC
        ).getOrThrow()
        assertEquals(publicPost.id, feedReshare.resharedFromPostId)
        assertEquals(aria.id, feedReshare.reshareAttribution?.authorId)

        val updatedSrc = repo.posts.value.first { it.id == publicPost.id }
        assertEquals(2, updatedSrc.sharesCount)
        assertEquals(1, updatedSrc.repostsCount)

        // Aria receives TAG_RESHARE notifications and data survives restart
        repo.loginWithUsernameAndPassword("rs_aria", "Pass1234!").getOrThrow()
        assertEquals(2, repo.notifications.value.count { it.type == NotifType.TAG_RESHARE })

        val restarted = StarPulseRepository(context)
        val persistedFeedReshare = restarted.posts.value.first { it.id == feedReshare.id }
        assertEquals(publicPost.id, persistedFeedReshare.resharedFromPostId)
        assertEquals(aria.displayUsername, persistedFeedReshare.reshareAttribution?.authorUsername)
    }

    @Test
    fun `tagged media frame toggles coordinate pins on pill click and opens tagged details`() {
        var clickedCreatorId: String? = null
        var openedDetails = false
        val tag = MediaTag(
            userId = "u_devon",
            username = "devon_vis",
            name = "Devon Visuals",
            mediaIndex = 0,
            xFraction = 0.4f,
            yFraction = 0.5f
        )

        composeRule.setContent {
            StarPulseTheme {
                TaggedMediaFrame(
                    postId = "p_frame_1",
                    mediaUris = listOf("https://example.com/photo1.jpg"),
                    mediaTags = listOf(tag),
                    onCreatorClick = { clickedCreatorId = it },
                    onOpenTaggedList = { openedDetails = true }
                )
            }
        }
        composeRule.waitForIdle()

        // Pins initially hidden; tapping indicator pill reveals floating @devon_vis pin and Details pill
        composeRule.onNodeWithTag("media_tag_pin_u_devon").assertDoesNotExist()
        composeRule.onNodeWithTag("tagged_indicator_pill_p_frame_1").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("media_tag_pin_u_devon").assertIsDisplayed().performClick()
        assertEquals("u_devon", clickedCreatorId)

        composeRule.onNodeWithTag("tagged_view_all_pill_p_frame_1").assertIsDisplayed().performClick()
        assertTrue(openedDetails)
    }

    @Test
    fun `notifications screen tags filter renders tag notifications and triggers reshare and untag`() {
        val actor = User(id = "u_aria", name = "Aria Studio", username = "@aria", bio = "Creator")
        val tagNotif = NotificationItem(
            id = "notif_tag_1",
            type = NotifType.TAG_POST,
            title = "Aria Studio tagged you in a post",
            description = "Tap to view or reshare",
            timestampText = "Just now",
            actorUser = actor,
            postId = "post_t1",
            recipientUserId = "u_devon"
        )
        var resharedPostId: String? = null
        var removedTagPostId: String? = null

        composeRule.setContent {
            StarPulseTheme {
                NotificationsScreen(
                    notifications = listOf(tagNotif),
                    onBack = {},
                    onReshareFromNotif = { resharedPostId = it },
                    onRemoveTagFromNotif = { removedTagPostId = it }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("notif_filter_tags").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("tag_notif_reshare_post_t1").assertIsDisplayed().performClick()
        assertEquals("post_t1", resharedPostId)

        composeRule.onNodeWithTag("tag_notif_remove_post_t1").assertIsDisplayed().performClick()
        assertEquals("post_t1", removedTagPostId)
    }

    @Test
    fun `profile screen tagged tab displays tagged posts, invokes reshare and remove tag, and shows empty state`() {
        val devon = User(id = "u_devon", name = "Devon Visuals", username = "@devon", bio = "Creator", isCreator = true)
        val taggedPost = Post(
            id = "p_tagged_9",
            authorId = "u_aria",
            authorName = "Aria Studio",
            authorUsername = "@aria",
            type = PostType.PHOTO,
            caption = "Street portraits in Nagod",
            mediaUri = "https://example.com/street.jpg",
            mediaTags = listOf(MediaTag(userId = "u_devon", username = "devon", name = "Devon Visuals")),
            reachCount = 90L,
            viewsCount = 180L,
            likesCount = 12,
            commentsCount = 1,
            sharesCount = 0,
            savesCount = 2,
            timestampText = "2m ago"
        )
        var resharedId: String? = null
        var removedId: String? = null

        composeRule.setContent {
            StarPulseTheme {
                ProfileScreen(
                    user = devon,
                    isCurrentUser = true,
                    userPosts = emptyList(),
                    taggedPosts = listOf(taggedPost),
                    onToggleFan = {},
                    onStartCall = { _, _ -> },
                    onOpenChat = {},
                    onOpenHelpSupport = {},
                    onOpenAdminCenter = {},
                    onOpenAiHelp = {},
                    onBlockUser = {},
                    onReportUser = {},
                    onResharePost = { resharedId = it.id },
                    onRemoveMyTag = { removedId = it }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("profile_screen_list").performScrollToNode(hasTestTag("profile_tab_tagged"))
        composeRule.onNodeWithTag("profile_tab_tagged").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("profile_screen_list").performScrollToNode(hasTestTag("profile_tagged_card_p_tagged_9"))
        composeRule.onNodeWithTag("profile_tagged_card_p_tagged_9").assertIsDisplayed()

        composeRule.onNodeWithTag("profile_screen_list").performScrollToNode(hasTestTag("profile_tagged_reshare_p_tagged_9"))
        composeRule.onNodeWithTag("profile_tagged_reshare_p_tagged_9").performClick()
        assertEquals("p_tagged_9", resharedId)

        composeRule.onNodeWithTag("profile_screen_list").performScrollToNode(hasTestTag("profile_remove_tag_p_tagged_9"))
        composeRule.onNodeWithTag("profile_remove_tag_p_tagged_9").performClick()
        assertEquals("p_tagged_9", removedId)
    }

    @Test
    fun `reshare action sheet enforces blocked privacy banner and allows story and feed submissions`() {
        val restrictedPost = Post(
            id = "p_priv",
            authorId = "u_aria",
            authorName = "Aria",
            authorUsername = "@aria",
            type = PostType.PHOTO,
            caption = "Private vault",
            privacy = PostPrivacy.PRIVATE,
            reachCount = 1,
            viewsCount = 1,
            likesCount = 0,
            commentsCount = 0,
            sharesCount = 0,
            savesCount = 0,
            timestampText = "Now"
        )

        composeRule.setContent {
            StarPulseTheme {
                ReshareActionSheet(
                    sourcePost = restrictedPost,
                    canReshareResult = Result.failure(SecurityException("Private or Close Friends posts cannot be reshared publicly.")),
                    errorMessage = null,
                    onReshareToStory = { _, _ -> },
                    onReshareToFeed = { _, _ -> },
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("reshare_privacy_blocked_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("reshare_to_story_button").assertIsNotEnabled()
        composeRule.onNodeWithTag("reshare_to_feed_button").assertIsNotEnabled()
    }

    @Test
    fun `reshare action sheet submits both story and feed reshares when allowed`() {
        val publicPost = Post(
            id = "p_pub",
            authorId = "u_aria",
            authorName = "Aria",
            authorUsername = "@aria",
            type = PostType.PHOTO,
            caption = "Open studio",
            privacy = PostPrivacy.PUBLIC,
            reachCount = 10,
            viewsCount = 20,
            likesCount = 2,
            commentsCount = 0,
            sharesCount = 0,
            savesCount = 0,
            timestampText = "Now"
        )
        var storyCaption: String? = null
        var feedCaption: String? = null

        composeRule.setContent {
            StarPulseTheme {
                ReshareActionSheet(
                    sourcePost = publicPost,
                    canReshareResult = Result.success(Unit),
                    errorMessage = null,
                    onReshareToStory = { cap, _ -> storyCaption = cap },
                    onReshareToFeed = { cap, _ -> feedCaption = cap },
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("reshare_caption_input").performScrollTo().performTextInput("Big vibes")
        composeRule.onNodeWithTag("reshare_to_story_button").performScrollTo().performClick()
        assertEquals("Big vibes", storyCaption)

        composeRule.onNodeWithTag("reshare_to_feed_button").performScrollTo().performClick()
        assertEquals("Big vibes", feedCaption)
    }
}
