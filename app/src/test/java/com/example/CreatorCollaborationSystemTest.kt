package com.example

import android.content.Context
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.example.data.StarPulseRepository
import com.example.model.*
import com.example.ui.components.CollaboratorPickerSheet
import com.example.ui.screens.CollaborationManagementScreen
import com.example.ui.screens.CreatePostScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.PostCard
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
class CreatorCollaborationSystemTest {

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
    fun `repository full collaboration lifecycle shares single canonical post, engagements, and persists across restarts`() {
        val repo = StarPulseRepository()
        val aria = repo.registerWithUsernameAndPassword("collab_aria", "Pass1234!").getOrThrow()
        val devon = repo.registerWithUsernameAndPassword("collab_devon", "Pass1234!").getOrThrow()
        repo.registerWithUsernameAndPassword("collab_kiran", "Pass1234!").getOrThrow()

        // Aria logs in and creates a multi-photo carousel post inviting Devon
        repo.loginWithUsernameAndPassword("collab_aria", "Pass1234!").getOrThrow()
        repo.createPost(
            type = PostType.PHOTO,
            caption = "Golden hour carousel in Bhopal",
            hashtags = listOf("#Bhopal", "#Collab"),
            mentions = emptyList(),
            mediaUris = listOf("content://media/1", "content://media/2", "content://media/3"),
            invitedCollaboratorIds = listOf(devon.id)
        )

        val canonicalPost = repo.posts.value.first { it.caption == "Golden hour carousel in Bhopal" }
        assertEquals(3, canonicalPost.effectiveMediaUris.size)
        assertTrue("Collaborator should not appear until accepted", canonicalPost.collaborators.isEmpty())

        val createdCollab = repo.collaborations.value.first { it.contentId == canonicalPost.id }
        assertEquals(CollaborationStatus.PENDING, createdCollab.status)
        assertEquals(devon.id, createdCollab.invitedCreatorId)

        // Duplicate invite on same post + creator must fail cleanly
        val dupResult = repo.inviteCollaborator(canonicalPost.id, devon.id)
        assertTrue("Duplicate invitation must fail", dupResult.isFailure)

        // Before accepting, Devon's profile feed does not include the post
        assertFalse(repo.getPostsForProfile(devon.id).any { it.id == canonicalPost.id })

        // Devon logs in, sees the pending invite notification, and accepts
        repo.loginWithUsernameAndPassword("collab_devon", "Pass1234!").getOrThrow()
        assertTrue(
            repo.notifications.value.any {
                it.type == NotifType.COLLAB_INVITE && it.collaborationId == createdCollab.id
            }
        )
        val acceptRes = repo.respondToCollaboration(createdCollab.id, accept = true)
        assertTrue(acceptRes.isSuccess)
        assertEquals(CollaborationStatus.ACCEPTED, acceptRes.getOrThrow().status)

        // Verify SINGLE canonical post exists and appears on BOTH profiles
        val matchingPosts = repo.posts.value.filter { it.id == canonicalPost.id }
        assertEquals("Must never duplicate the post record", 1, matchingPosts.size)
        assertTrue(matchingPosts.first().isSharedCollaboration)
        assertTrue(repo.getPostsForProfile(aria.id).any { it.id == canonicalPost.id })
        assertTrue(repo.getPostsForProfile(devon.id).any { it.id == canonicalPost.id })

        // Non-owner co-creator CANNOT edit or delete original creator's post
        assertTrue(repo.editPost(canonicalPost.id, "Devon edit attempt", newPrivacy = PostPrivacy.PUBLIC).isFailure)
        repo.deletePost(canonicalPost.id)
        assertTrue("Co-creator delete must not remove original post", repo.posts.value.any { it.id == canonicalPost.id })

        // 3rd user Kiran likes and comments -> shared counts reflected everywhere
        repo.loginWithUsernameAndPassword("collab_kiran", "Pass1234!").getOrThrow()
        repo.toggleLikePost(canonicalPost.id)
        repo.addComment(canonicalPost.id, "Incredible 50/50 post!")

        // Switch back to Aria -> verify same single post has updated counts + COLLAB_ACCEPTED notification
        repo.loginWithUsernameAndPassword("collab_aria", "Pass1234!").getOrThrow()
        val ariaViewedPost = repo.getPostsForProfile(aria.id).first { it.id == canonicalPost.id }
        assertEquals(1, ariaViewedPost.likesCount)
        assertEquals(1, ariaViewedPost.commentsCount)
        assertTrue(
            repo.notifications.value.any {
                it.type == NotifType.COLLAB_ACCEPTED && it.collaborationId == createdCollab.id
            }
        )

        // Persistence across repository restart
        val restartedRepo = StarPulseRepository(context)
        val persisted = restartedRepo.posts.value.first { it.id == canonicalPost.id }
        assertEquals(1, persisted.likesCount)
        assertEquals(3, persisted.effectiveMediaUris.size)
        assertEquals(listOf(devon.id), persisted.collaborators.map { it.userId })

        // Devon leaves collaboration -> original creator's post stays intact
        restartedRepo.loginWithUsernameAndPassword("collab_devon", "Pass1234!").getOrThrow()
        val leaveRes = restartedRepo.leaveCollaboration(createdCollab.id)
        assertTrue(leaveRes.isSuccess)
        assertFalse(restartedRepo.getPostsForProfile(devon.id).any { it.id == canonicalPost.id })
        val ownerStillHasPost = restartedRepo.getPostsForProfile(aria.id).firstOrNull { it.id == canonicalPost.id }
        assertNotNull("Original creator post must stay intact after collaborator leaves", ownerStillHasPost)
        assertTrue(ownerStillHasPost!!.collaborators.isEmpty())
    }

    @Test
    fun `repository enforces cancel, decline, guest restriction, block rules, and privacy`() {
        val repo = StarPulseRepository()
        repo.registerWithUsernameAndPassword("guard_aria", "Pass1234!").getOrThrow()
        val devon = repo.registerWithUsernameAndPassword("guard_devon", "Pass1234!").getOrThrow()
        val stranger = repo.registerWithUsernameAndPassword("guard_stranger", "Pass1234!").getOrThrow()

        // Guest cannot invite collaborators
        repo.exploreAsGuest()
        assertFalse(repo.isRegisteredNonGuestUser())
        val guestInvite = repo.inviteCollaborator("any_post", devon.id)
        assertTrue(guestInvite.isFailure)

        // Aria creates a Reel and invites Devon, then cancels
        repo.loginWithUsernameAndPassword("guard_aria", "Pass1234!").getOrThrow()
        repo.createPost(PostType.REEL, "Reel cancel test", emptyList(), emptyList(), invitedCollaboratorIds = listOf(devon.id))
        val reel = repo.posts.value.first { it.caption == "Reel cancel test" }
        val invite1 = repo.collaborations.value.first { it.contentId == reel.id }
        assertTrue(repo.cancelCollaborationInvite(invite1.id).isSuccess)
        assertEquals(CollaborationStatus.CANCELLED, repo.collaborations.value.first { it.id == invite1.id }.status)

        // Aria re-invites Devon, Devon declines -> post stays Aria-only
        val invite2 = repo.inviteCollaborator(reel.id, devon.id).getOrThrow()
        repo.loginWithUsernameAndPassword("guard_devon", "Pass1234!").getOrThrow()
        val declineRes = repo.respondToCollaboration(invite2.id, accept = false)
        assertTrue(declineRes.isSuccess)
        assertEquals(CollaborationStatus.DECLINED, declineRes.getOrThrow().status)
        assertFalse(repo.getPostsForProfile(devon.id).any { it.id == reel.id })

        // Blocked creator cannot be searched or invited
        repo.loginWithUsernameAndPassword("guard_aria", "Pass1234!").getOrThrow()
        repo.blockUser(stranger.id)
        val searchHits = repo.searchCollaboratorCandidates("", triggerBackendFetch = false)
        assertFalse(searchHits.any { it.id == stranger.id })
        assertTrue(repo.inviteCollaborator(reel.id, stranger.id).isFailure)
    }

    @Test
    fun `create post screen allows searching and selecting registered collaborators and restricts guests`() {
        val currentUser = User(id = "u_aria", name = "Aria Studio", username = "@aria_studio", bio = "Creator", isCreator = true)
        val candidate = User(id = "u_devon", name = "Devon Visuals", username = "@devon_vis", bio = "Director", isCreator = true)
        var capturedCollaborators: List<String> = emptyList()

        composeRule.setContent {
            StarPulseTheme {
                CreatePostScreen(
                    currentUser = currentUser,
                    selectedAudio = null,
                    onOpenAudioPicker = {},
                    onRemoveAudio = {},
                    onPublish = { _, _, _, _, _, _ -> },
                    creators = listOf(candidate),
                    isRegisteredUser = true,
                    collaboratorCandidatesProvider = { listOf(candidate) },
                    onPublishFull = { _, _, _, _, _, _, _, _, _, collabIds ->
                        capturedCollaborators = collabIds
                    }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("add_collaboration_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("collaborator_picker_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("collab_invite_button_${candidate.id}").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("collaborator_picker_close_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("selected_collab_chip_${candidate.id}").assertExists()
        composeRule.onNodeWithTag("caption_input_field").performScrollTo().performTextInput("Collab shoot!")
        composeRule.onNodeWithTag("publish_post_button").performClick()
        composeRule.waitForIdle()

        assertEquals(listOf(candidate.id), capturedCollaborators)
    }

    @Test
    fun `guest user sees collaboration restriction banner in collaborator picker`() {
        composeRule.setContent {
            StarPulseTheme {
                CollaboratorPickerSheet(
                    isRegisteredUser = false,
                    candidatesProvider = { emptyList() },
                    selectedOrPendingIds = emptySet(),
                    onInviteOrSelect = {},
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("collab_guest_restricted_banner").assertIsDisplayed()
    }

    @Test
    fun `notifications screen renders collaboration filter and inline accept decline buttons`() {
        val actor = User(id = "u_aria", name = "Aria Studio", username = "@aria", bio = "Creator")
        val pendingCollab = PostCollaboration(
            id = "collab_1",
            contentId = "post_1",
            contentType = PostType.PHOTO,
            originalCreatorId = "u_aria",
            originalCreatorName = "Aria Studio",
            originalCreatorUsername = "aria",
            invitedCreatorId = "u_devon",
            invitedCreatorName = "Devon Visuals",
            invitedCreatorUsername = "devon",
            status = CollaborationStatus.PENDING
        )
        val notif = NotificationItem(
            id = "notif_1",
            type = NotifType.COLLAB_INVITE,
            title = "Aria Studio invited you to collaborate on a post.",
            description = "Tap Accept to co-author 50/50",
            timestampText = "Just now",
            actorUser = actor,
            postId = "post_1",
            collaborationId = "collab_1",
            recipientUserId = "u_devon"
        )
        var acceptedId: String? = null
        var declinedId: String? = null

        composeRule.setContent {
            StarPulseTheme {
                NotificationsScreen(
                    notifications = listOf(notif),
                    onBack = {},
                    collaborations = listOf(pendingCollab),
                    onAcceptCollaboration = { acceptedId = it },
                    onDeclineCollaboration = { declinedId = it }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("notif_filter_collaborations").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("collab_notif_accept_collab_1").assertIsDisplayed().performClick()
        assertEquals("collab_1", acceptedId)

        composeRule.onNodeWithTag("collab_notif_decline_collab_1").assertIsDisplayed().performClick()
        assertEquals("collab_1", declinedId)
    }

    @Test
    fun `collaboration management screen tabs and leave confirmation dialog work`() {
        val currentUser = User(id = "u_devon", name = "Devon Visuals", username = "@devon", bio = "Creator")
        val pendingReceived = PostCollaboration(
            id = "c_pending",
            contentId = "p_1",
            contentType = PostType.PHOTO,
            originalCreatorId = "u_aria",
            originalCreatorName = "Aria",
            originalCreatorUsername = "aria",
            invitedCreatorId = "u_devon",
            invitedCreatorName = "Devon Visuals",
            invitedCreatorUsername = "devon",
            status = CollaborationStatus.PENDING,
            contentPreview = "Pending photo collab"
        )
        val acceptedCollab = PostCollaboration(
            id = "c_accepted",
            contentId = "p_2",
            contentType = PostType.REEL,
            originalCreatorId = "u_aria",
            originalCreatorName = "Aria",
            originalCreatorUsername = "aria",
            invitedCreatorId = "u_devon",
            invitedCreatorName = "Devon Visuals",
            invitedCreatorUsername = "devon",
            status = CollaborationStatus.ACCEPTED,
            contentPreview = "Accepted reel collab"
        )
        var leftCollabId: String? = null

        composeRule.setContent {
            StarPulseTheme {
                CollaborationManagementScreen(
                    currentUser = currentUser,
                    collaborations = listOf(pendingReceived, acceptedCollab),
                    actionError = null,
                    onClearError = {},
                    onAccept = {},
                    onDecline = {},
                    onCancelInvite = {},
                    onLeaveCollaboration = { leftCollabId = it },
                    onOpenCreatorProfile = {},
                    onOpenPost = {},
                    onBack = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("collab_filter_tab_accepted").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("collab_card_c_accepted").assertIsDisplayed()
        composeRule.onNodeWithTag("collab_hub_leave_c_accepted").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("confirm_leave_collab_button").performClick()
        composeRule.waitForIdle()
        assertEquals("c_accepted", leftCollabId)
    }

    @Test
    fun `home post card renders 50_50 collaboration header, clickable handles, and carousel pager`() {
        val sharedPost = Post(
            id = "post_shared_1",
            authorId = "u_aria",
            authorName = "Aria Studio",
            authorUsername = "@aria",
            collaborators = listOf(
                CollaboratorSummary(
                    userId = "u_devon",
                    name = "Devon Visuals",
                    username = "devon"
                )
            ),
            type = PostType.PHOTO,
            caption = "50/50 Carousel Collab!",
            mediaUri = "https://example.com/1.jpg",
            mediaUris = listOf("https://example.com/1.jpg", "https://example.com/2.jpg"),
            reachCount = 120L,
            viewsCount = 240L,
            likesCount = 15,
            commentsCount = 3,
            sharesCount = 2,
            savesCount = 4,
            timestampText = "Just now"
        )
        val clickedCreators = mutableListOf<String>()

        composeRule.setContent {
            StarPulseTheme {
                PostCard(
                    post = sharedPost,
                    currentUserId = "u_aria",
                    onToggleLike = {},
                    onToggleSave = {},
                    onCommentClick = {},
                    onShareClick = {},
                    onCreatorClick = {},
                    onCollaboratorClick = { clickedCreators.add(it) },
                    onReport = {},
                    onToggleFan = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("collab_header_post_shared_1").assertIsDisplayed()
        composeRule.onNodeWithTag("collab_50_50_badge").assertIsDisplayed()
        composeRule.onNodeWithTag("carousel_media_pager").assertIsDisplayed()
        composeRule.onNodeWithTag("carousel_page_indicator").assertIsDisplayed()

        composeRule.onNodeWithTag("collab_handle_primary_u_aria").performClick()
        composeRule.onNodeWithTag("collab_handle_co_u_devon").performClick()
        assertEquals(listOf("u_aria", "u_devon"), clickedCreators)
    }

    @Test
    fun `profile screen shows collaborations hub button and leave option for co-creator`() {
        val devon = User(id = "u_devon", name = "Devon Visuals", username = "@devon", bio = "Creator", isCreator = true)
        val sharedPost = Post(
            id = "p_shared",
            authorId = "u_aria",
            authorName = "Aria Studio",
            authorUsername = "@aria",
            collaborators = listOf(
                CollaboratorSummary(userId = "u_devon", name = "Devon Visuals", username = "devon")
            ),
            type = PostType.PHOTO,
            caption = "Co-authored showcase",
            reachCount = 80L,
            viewsCount = 140L,
            likesCount = 9,
            commentsCount = 2,
            sharesCount = 1,
            savesCount = 3,
            timestampText = "1m ago"
        )
        val activeCollab = PostCollaboration(
            id = "collab_active",
            contentId = "p_shared",
            contentType = PostType.PHOTO,
            originalCreatorId = "u_aria",
            originalCreatorName = "Aria Studio",
            originalCreatorUsername = "aria",
            invitedCreatorId = "u_devon",
            invitedCreatorName = "Devon Visuals",
            invitedCreatorUsername = "devon",
            status = CollaborationStatus.ACCEPTED
        )
        var hubOpened = false
        var leftCollabId: String? = null

        composeRule.setContent {
            StarPulseTheme {
                ProfileScreen(
                    user = devon,
                    isCurrentUser = true,
                    userPosts = listOf(sharedPost),
                    onToggleFan = {},
                    onStartCall = { _, _ -> },
                    onOpenChat = {},
                    onOpenHelpSupport = {},
                    onOpenAdminCenter = {},
                    onOpenAiHelp = {},
                    onBlockUser = {},
                    onReportUser = {},
                    collaborations = listOf(activeCollab),
                    onOpenCollaborationsHub = { hubOpened = true },
                    onLeaveCollaboration = { leftCollabId = it }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("profile_collaborations_button").performScrollTo().performClick()
        assertTrue(hubOpened)

        composeRule.onNodeWithTag("profile_screen_list").performScrollToNode(hasTestTag("profile_post_card_p_shared"))
        composeRule.onNodeWithTag("profile_post_card_p_shared").assertIsDisplayed()
        composeRule.onNodeWithTag("profile_screen_list").performScrollToNode(hasTestTag("profile_leave_collab_p_shared"))
        composeRule.onNodeWithTag("profile_leave_collab_p_shared").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("profile_confirm_leave_collab").performClick()
        composeRule.waitForIdle()
        assertEquals("collab_active", leftCollabId)
    }
}
