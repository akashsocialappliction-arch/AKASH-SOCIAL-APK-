package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.ui.Alignment
import com.example.model.*
import com.example.ui.MainTab
import com.example.ui.StarPulseViewModel
import com.example.ui.components.*
import com.example.ui.screens.*
import com.example.ui.theme.StarPulseTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        com.example.data.StarPulseRepository.initContext(applicationContext)
        enableEdgeToEdge()
        setContent {
            StarPulseTheme {
                StarPulseApp()
            }
        }
    }
}

@Composable
fun StarPulseApp(viewModel: StarPulseViewModel = viewModel()) {
    val context = LocalContext.current
    val currentTab by viewModel.currentTab.collectAsStateWithLifecycle()
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val creators by viewModel.creators.collectAsStateWithLifecycle()
    val posts by viewModel.posts.collectAsStateWithLifecycle()
    val tasks by viewModel.tasks.collectAsStateWithLifecycle()
    val achievements by viewModel.achievements.collectAsStateWithLifecycle()
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val groupChats by viewModel.groupChats.collectAsStateWithLifecycle()
    val groupChatMessages by viewModel.groupChatMessages.collectAsStateWithLifecycle()
    val activeChatMessages by viewModel.activeChatMessages.collectAsStateWithLifecycle()
    val activeCall by viewModel.activeCall.collectAsStateWithLifecycle()
    val liveStreams by viewModel.liveStreams.collectAsStateWithLifecycle()
    val adminUpdates by viewModel.adminUpdates.collectAsStateWithLifecycle()
    val reports by viewModel.reports.collectAsStateWithLifecycle()
    val isModeratorAuthenticated by viewModel.isModeratorAuthenticated.collectAsStateWithLifecycle()
    val spotlights by viewModel.spotlights.collectAsStateWithLifecycle()

    // Shimmer Loading & Multi-Account States
    val isFeedLoading by viewModel.isFeedLoading.collectAsStateWithLifecycle()
    val isProfileLoading by viewModel.isProfileLoading.collectAsStateWithLifecycle()
    val savedAccounts by viewModel.savedAccounts.collectAsStateWithLifecycle()
    val isAccountSwitcherOpen by viewModel.isAccountSwitcherOpen.collectAsStateWithLifecycle()
    val isCreateAccountOpen by viewModel.isCreateAccountOpen.collectAsStateWithLifecycle()

    // Auth & Onboarding State
    val isOnboardingActive by viewModel.isOnboardingActive.collectAsStateWithLifecycle()

    // Update Checker & Community Pop-ups States
    val updateCheckResult by viewModel.updateCheckResult.collectAsStateWithLifecycle()
    val updateManifest by viewModel.updateManifest.collectAsStateWithLifecycle()
    val isCommunityPopupsEnabled by viewModel.isCommunityPopupsEnabled.collectAsStateWithLifecycle()
    val communityPopupsFrequency by viewModel.communityPopupsFrequency.collectAsStateWithLifecycle()
    val hasPromptedCommunityConsent by viewModel.hasPromptedCommunityConsent.collectAsStateWithLifecycle()
    val activeCommunityPopup by viewModel.activeCommunityPopup.collectAsStateWithLifecycle()
    val isAppSettingsOpen by viewModel.isAppSettingsOpen.collectAsStateWithLifecycle()
    val notificationPreferences by viewModel.notificationPreferences.collectAsStateWithLifecycle()
    val partnerTypingMap by viewModel.partnerTypingMap.collectAsStateWithLifecycle()
    val privacySettings by viewModel.privacySettings.collectAsStateWithLifecycle()
    val blockedUserIds by viewModel.blockedUserIds.collectAsStateWithLifecycle()
    val restrictedUserIds by viewModel.restrictedUserIds.collectAsStateWithLifecycle()
    var isBlockedAccountsOpen by remember { mutableStateOf(false) }

    var hasNotificationPermission by remember {
        mutableStateOf(com.example.util.NotificationHelper.hasNotificationPermission(context))
    }
    val notificationPermissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        hasNotificationPermission = isGranted
    }

    // Secondary screen states
    val viewingCreatorId by viewModel.viewingCreatorId.collectAsStateWithLifecycle()
    val activeChatUserId by viewModel.activeChatUserId.collectAsStateWithLifecycle()
    val activeGroupId by viewModel.activeGroupId.collectAsStateWithLifecycle()
    val isViewingConversations by viewModel.isViewingConversations.collectAsStateWithLifecycle()
    val activeLiveStreamId by viewModel.activeLiveStreamId.collectAsStateWithLifecycle()
    val isViewingNotifications by viewModel.isViewingNotifications.collectAsStateWithLifecycle()
    val isViewingAdminUpdateCenter by viewModel.isViewingAdminUpdateCenter.collectAsStateWithLifecycle()
    val isViewingHelpSupport by viewModel.isViewingHelpSupport.collectAsStateWithLifecycle()
    val isViewingSpotlightModal by viewModel.isViewingSpotlightModal.collectAsStateWithLifecycle()
    val spotlightFilter by viewModel.spotlightFilter.collectAsStateWithLifecycle()
    val reportingTarget by viewModel.reportingTarget.collectAsStateWithLifecycle()
    val collaborations by viewModel.collaborations.collectAsStateWithLifecycle()
    val collaborationActionError by viewModel.collaborationActionError.collectAsStateWithLifecycle()
    val isViewingCollaborationsHub by viewModel.isViewingCollaborationsHub.collectAsStateWithLifecycle()
    val pendingCreatePrefill by viewModel.pendingCreatePrefill.collectAsStateWithLifecycle()
    val editingPostTarget by viewModel.editingPostTarget.collectAsStateWithLifecycle()
    val tagActionError by viewModel.tagActionError.collectAsStateWithLifecycle()
    val reshareTargetPost by viewModel.reshareTargetPost.collectAsStateWithLifecycle()
    val tagPeopleViewerPost by viewModel.tagPeopleViewerPost.collectAsStateWithLifecycle()
    val isRegisteredNonGuest = !currentUser.isGuest

    // Camera Studio (Reels & Stories CameraX Viewfinder)
    var isCameraStudioOpen by remember { mutableStateOf(false) }
    var activeCameraMode by remember { mutableStateOf(CameraMode.STORY) }

    // Music & AI Assistant states
    val audioTracks by viewModel.audioTracks.collectAsStateWithLifecycle()
    val localAudioTracks by viewModel.localAudioTracks.collectAsStateWithLifecycle()
    val spotifyAudioTracks by viewModel.spotifyAudioTracks.collectAsStateWithLifecycle()
    val currentPlayingTrack by viewModel.currentPlayingTrack.collectAsStateWithLifecycle()
    val isPlayingAudio by viewModel.isPlayingAudio.collectAsStateWithLifecycle()
    val currentAudioPositionMs by viewModel.currentAudioPositionMs.collectAsStateWithLifecycle()
    val audioDurationMs by viewModel.audioDurationMs.collectAsStateWithLifecycle()
    val audioVolume by viewModel.audioVolume.collectAsStateWithLifecycle()
    val isAudioMuted by viewModel.isAudioMuted.collectAsStateWithLifecycle()
    val audioTrimStartMs by viewModel.audioTrimStartMs.collectAsStateWithLifecycle()
    val audioTrimEndMs by viewModel.audioTrimEndMs.collectAsStateWithLifecycle()
    val activeAudioEffect by viewModel.activeAudioEffect.collectAsStateWithLifecycle()
    val audioPlaybackError by viewModel.audioPlaybackError.collectAsStateWithLifecycle()
    val playingAudioId by viewModel.playingAudioId.collectAsStateWithLifecycle()
    val selectedAudioForPost by viewModel.selectedAudioForPost.collectAsStateWithLifecycle()
    val isAudioPickerOpen by viewModel.isAudioPickerOpen.collectAsStateWithLifecycle()
    val socialNotes by viewModel.socialNotes.collectAsStateWithLifecycle()
    val stories by viewModel.stories.collectAsStateWithLifecycle()
    val isStoryStudioOpen by viewModel.isStoryStudioOpen.collectAsStateWithLifecycle()
    val activeStoryViewItem by viewModel.activeStoryViewItem.collectAsStateWithLifecycle()
    val isCreateNoteDialogOpen by viewModel.isCreateNoteDialogOpen.collectAsStateWithLifecycle()
    val selectedNoteForDetail by viewModel.selectedNoteForDetail.collectAsStateWithLifecycle()

    val ownerAdsAuthState by viewModel.ownerAdsAuthState.collectAsStateWithLifecycle()
    val isOwnerPasswordConfigured by viewModel.isOwnerPasswordConfigured.collectAsStateWithLifecycle()
    val adminAdCampaigns by viewModel.adminAdCampaigns.collectAsStateWithLifecycle()
    val isLoadingAdCampaigns by viewModel.isLoadingAdCampaigns.collectAsStateWithLifecycle()
    val adAnalyticsReport by viewModel.adAnalyticsReport.collectAsStateWithLifecycle()
    val isLoadingAdAnalytics by viewModel.isLoadingAdAnalytics.collectAsStateWithLifecycle()
    val eligibleSponsoredAd by viewModel.eligibleSponsoredAd.collectAsStateWithLifecycle()
    val isLoadingEligibleAd by viewModel.isLoadingEligibleAd.collectAsStateWithLifecycle()
    val adRewardWallet by viewModel.adRewardWallet.collectAsStateWithLifecycle()
    val adRewardTransactions by viewModel.adRewardTransactions.collectAsStateWithLifecycle()
    val adAssetUploadState by viewModel.adAssetUploadState.collectAsStateWithLifecycle()

    // Dedicated targets for shared audio picker & note/story studio state
    var audioPickerTarget by remember { mutableStateOf("POST") } // "POST", "PROFILE_FAV", "NOTE", "STORY"
    var noteMusicTrack by remember { mutableStateOf<AudioTrack?>(null) }
    var storyMusicTrack by remember { mutableStateOf<AudioTrack?>(null) }
    var editingNoteInitialText by remember { mutableStateOf("") }
    var storyStudioInitialMediaUri by remember { mutableStateOf<String?>(null) }

    // Filtered notes and stories respecting privacy, blocks, restrictions, relationships, and 24h expiration
    val visibleNotes = remember(socialNotes, currentUser, creators, blockedUserIds, restrictedUserIds) {
        socialNotes.filter { note ->
            if (note.authorId in blockedUserIds || note.authorId in restrictedUserIds) return@filter false
            if (note.authorId == currentUser.id) return@filter true
            val creator = creators.find { it.id == note.authorId }
            if (creator?.privacySettings?.isPrivateAccount == true && !creator.isFriend) return@filter false
            when (note.audience) {
                NoteAudience.PRIVATE -> false
                NoteAudience.FANS_FRIENDS -> creator?.isFriend == true || creator?.isCurrentUserFan == true || creator?.isFanOfCurrentUser == true
                NoteAudience.PUBLIC -> true
            }
        }
    }
    val visibleStories = remember(stories, currentUser, creators, blockedUserIds, restrictedUserIds) {
        val now = System.currentTimeMillis()
        stories.filter { story ->
            val creatorIds = story.allCreatorIds()
            if (creatorIds.any { it in blockedUserIds || it in restrictedUserIds }) return@filter false
            if (story.storyExpiresAtMs > 0L && now > story.storyExpiresAtMs) return@filter false
            if (story.includesCreator(currentUser.id)) return@filter true
            val allCreators = creatorIds.mapNotNull { cid -> creators.find { it.id == cid } }
            if (allCreators.any { it.privacySettings.isPrivateAccount && !it.isFriend }) return@filter false
            when (story.storyAudience) {
                StoryAudience.PRIVATE -> false
                StoryAudience.FANS_FRIENDS -> allCreators.any { it.isFriend || it.isCurrentUserFan || it.isFanOfCurrentUser }
                StoryAudience.PUBLIC -> true
            }
        }
    }

    val isAiHelpOpen by viewModel.isAiHelpOpen.collectAsStateWithLifecycle()
    val isAiThinking by viewModel.isAiThinking.collectAsStateWithLifecycle()
    val aiChatMessages by viewModel.aiChatMessages.collectAsStateWithLifecycle()
    val isAiMaximized by viewModel.isAiMaximized.collectAsStateWithLifecycle()
    val isGroundingEnabled by viewModel.isGroundingEnabled.collectAsStateWithLifecycle()
    val dailyProgressHistory by viewModel.dailyProgressHistory.collectAsStateWithLifecycle()

    // Search & Explore States (Prompt 7)
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val searchResults by viewModel.searchResults.collectAsStateWithLifecycle()
    val selectedExploreCategory by viewModel.selectedExploreCategory.collectAsStateWithLifecycle()
    val selectedExploreFilter by viewModel.selectedExploreFilter.collectAsStateWithLifecycle()
    val discoverWebInsight by viewModel.discoverWebInsight.collectAsStateWithLifecycle()
    val creatorAssistState by viewModel.creatorAssistState.collectAsStateWithLifecycle()
    val activeDetailPostId by viewModel.activeDetailPostId.collectAsStateWithLifecycle()
    val isFirstTimeTourVisible by viewModel.isFirstTimeTourVisible.collectAsStateWithLifecycle()
    val importedVideo by viewModel.importedVideo.collectAsStateWithLifecycle()
    val videoUploadState by viewModel.videoUploadState.collectAsStateWithLifecycle()
    val feedbackItems by viewModel.feedbackItems.collectAsStateWithLifecycle()
    val ownerFeedbackItems by viewModel.ownerFeedbackItems.collectAsStateWithLifecycle()
    val aiActivityEntries by viewModel.aiActivityEntries.collectAsStateWithLifecycle()
    val aiReviewAuditLogs by viewModel.aiReviewAuditLogs.collectAsStateWithLifecycle()
    val aiReviewPrivacyBoundary by viewModel.aiReviewPrivacyBoundary.collectAsStateWithLifecycle()
    val isSubmittingFeedback by viewModel.isSubmittingFeedback.collectAsStateWithLifecycle()
    val feedbackError by viewModel.feedbackError.collectAsStateWithLifecycle()
    val hardwareMediaCapabilities by viewModel.hardwareMediaCapabilities.collectAsStateWithLifecycle()
    var guestRestrictedActionName by remember { mutableStateOf<String?>(null) }

    val unreadNotifications = notifications.count { !it.isRead }
    val unreadMessages = conversations.sumOf { it.unreadCount }
    val hasLiveStreams = liveStreams.any { it.isLive }

    // System BackHandler
    BackHandler(
        enabled = activeCall != null ||
                activeLiveStreamId != null ||
                isCameraStudioOpen ||
                activeStoryViewItem != null ||
                isStoryStudioOpen ||
                reshareTargetPost != null ||
                tagPeopleViewerPost != null ||
                editingPostTarget != null ||
                isViewingCollaborationsHub ||
                isCreateNoteDialogOpen ||
                selectedNoteForDetail != null ||
                activeChatUserId != null ||
                activeGroupId != null ||
                isViewingConversations ||
                isViewingNotifications ||
                isViewingAdminUpdateCenter ||
                isViewingHelpSupport ||
                viewingCreatorId != null ||
                activeDetailPostId != null ||
                currentTab != MainTab.HOME
    ) {
        when {
            activeCall != null -> viewModel.endCall()
            activeLiveStreamId != null -> viewModel.closeLiveStream()
            isCameraStudioOpen -> isCameraStudioOpen = false
            activeStoryViewItem != null -> viewModel.closeStoryViewer()
            isStoryStudioOpen -> viewModel.closeStoryStudio()
            reshareTargetPost != null -> viewModel.closeReshareSheet()
            tagPeopleViewerPost != null -> viewModel.closeTagPeopleViewer()
            editingPostTarget != null -> viewModel.closeEditPost()
            isViewingCollaborationsHub -> viewModel.closeCollaborationsHub()
            isCreateNoteDialogOpen -> viewModel.closeCreateNoteDialog()
            selectedNoteForDetail != null -> viewModel.closeNoteDetail()
            activeChatUserId != null -> viewModel.closeChat()
            activeGroupId != null -> viewModel.closeGroupChat()
            isViewingConversations -> viewModel.closeConversationsList()
            isViewingNotifications -> viewModel.closeNotifications()
            isViewingAdminUpdateCenter -> viewModel.closeAdminUpdateCenter()
            isViewingHelpSupport -> viewModel.closeHelpSupport()
            viewingCreatorId != null -> viewModel.closeCreatorProfile()
            activeDetailPostId != null -> viewModel.closePostDetail()
            currentTab != MainTab.HOME -> viewModel.selectTab(MainTab.HOME)
        }
    }

    // Premium Glassmorphism Login Screen (Section 2 & 3)
    if (isOnboardingActive) {
        LoginScreen(
            initialUsername = viewModel.getRememberedUsername() ?: "",
            onLoginSuccess = { viewModel.completeOnboarding() },
            onLoginWithUsernamePassword = { u, p, rem -> viewModel.loginWithUsernameAndPasswordAsync(u, p, rem) },
            onRegisterWithUsernamePassword = { u, p, cats -> viewModel.registerWithUsernameAndPasswordAsync(u, p, cats) },
            isUsernameAvailable = { u -> viewModel.isUsernameAvailable(u) },
            onExploreAsGuest = { viewModel.exploreAsGuest() },
            onContinueWithGoogle = { viewModel.loginWithGoogle("Google Creator", "creator.google@gmail.com") },
            onContinueWithPhone = { phone, otp -> viewModel.loginWithPhone(phone, otp) }
        )
        return
    }

    // Call Overlay takes highest priority
    if (activeCall != null) {
        CallOverlayScreen(
            call = activeCall!!,
            onAnswer = { viewModel.answerCall() },
            onEndCall = { viewModel.endCall() },
            onDecline = { viewModel.declineCall() },
            onToggleMute = { viewModel.toggleMute() },
            onToggleSpeaker = { viewModel.toggleSpeaker() },
            onToggleCamera = { viewModel.toggleCamera() },
            onFlipCamera = { viewModel.flipCamera() },
            onPermissionDenied = { viewModel.setCallPermissionDenied(it) }
        )
        return
    }

    // Live Stream Viewer / Broadcast Studio takes second priority
    if (activeLiveStreamId != null) {
        val stream = liveStreams.find { it.id == activeLiveStreamId }
            ?: viewModel.getLiveStream(activeLiveStreamId!!)
            ?: LiveStream(
                id = activeLiveStreamId!!,
                creator = currentUser,
                title = "Live Broadcast with ${currentUser.name}",
                viewerCount = 0,
                isLive = true,
                isHost = activeLiveStreamId!!.startsWith("live_own_") || activeLiveStreamId == "own_stream"
            )
        LiveStreamScreen(
            stream = stream,
            currentUser = currentUser,
            onSendComment = { text -> viewModel.sendLiveComment(stream.id, text) },
            onSendSpark = { viewModel.sendLiveSpark(stream.id) },
            onToggleFan = { viewModel.toggleFan(stream.creator.id) },
            onClose = { viewModel.closeLiveStream() },
            onEndLive = { viewModel.endLiveStream(stream.id) }
        )
        return
    }

    // Camera Studio (Reels & Stories CameraX Viewfinder) takes third priority
    if (isCameraStudioOpen) {
        CameraCaptureScreen(
            initialMode = activeCameraMode,
            onMediaCaptured = { result ->
                isCameraStudioOpen = false
                if (result.mode == CameraMode.STORY) {
                    storyStudioInitialMediaUri = result.mediaUri
                    viewModel.openStoryStudio()
                } else {
                    val defaultCaption = if (result.caption.isNotBlank()) {
                        result.caption
                    } else {
                        "New Reel video recorded with CameraX! 🎬 #Reels #Creator"
                    }
                    viewModel.createPost(
                        type = PostType.REEL,
                        caption = defaultCaption,
                        hashtags = listOf("#Reels", "#AkashSocial"),
                        mentions = emptyList(),
                        durationSeconds = result.durationSeconds,
                        mediaUri = result.mediaUri
                    )
                }
            },
            onClose = { isCameraStudioOpen = false }
        )
        return
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            // Hide top bar if on full chat, story studio, or deep sub-screens
            if (!isStoryStudioOpen && !isViewingCollaborationsHub && activeChatUserId == null && activeGroupId == null && !isViewingConversations && !isViewingNotifications && !isViewingAdminUpdateCenter && !isViewingHelpSupport && viewingCreatorId == null) {
                StarPulseTopBar(
                    streakDays = currentUser.streakDays,
                    unreadMessages = unreadMessages,
                    unreadNotifications = unreadNotifications,
                    hasLiveStreams = hasLiveStreams,
                    onLogoClick = { viewModel.selectTab(MainTab.HOME) },
                    onStreakClick = { viewModel.selectTab(MainTab.TASKS) },
                    onPremiumClick = { viewModel.selectTab(MainTab.TASKS) },
                    isVipActive = currentUser.vipStarActive,
                    onNotificationsClick = { viewModel.openNotifications() },
                    onMessagesClick = {
                        if (currentUser.isGuest) {
                            guestRestrictedActionName = "access direct messages and chat with creators"
                        } else {
                            viewModel.openConversationsList()
                        }
                    },
                    onAdminClick = { viewModel.openAdminUpdateCenter() },
                    onSupportClick = { viewModel.openHelpSupport() },
                    onSettingsClick = { viewModel.openAppSettings() }
                )
            }
        },
        bottomBar = {
            // Hide bottom bar when inside chat, story studio, or sub-screens
            if (!isStoryStudioOpen && !isViewingCollaborationsHub && activeChatUserId == null && activeGroupId == null && !isViewingConversations && !isViewingNotifications && !isViewingAdminUpdateCenter && !isViewingHelpSupport && viewingCreatorId == null) {
                StarPulseBottomBar(
                    currentTab = currentTab,
                    onTabSelected = { viewModel.selectTab(it) }
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when {
                // Direct Messages (Active Chat)
                activeChatUserId != null -> {
                    val chatId = activeChatUserId!!
                    val partner = viewModel.getUserById(chatId)
                        ?: creators.find { it.id == chatId }
                        ?: creators.first()
                    val chatMessages = activeChatMessages[chatId] ?: emptyList()
                    val isPartnerTyping = partnerTypingMap[chatId] == true

                    LaunchedEffect(chatId) {
                        while (true) {
                            viewModel.syncPartnerTyping(chatId)
                            kotlinx.coroutines.delay(3000)
                        }
                    }

                    ChatScreen(
                        currentUserId = currentUser.id,
                        partner = partner,
                        messages = chatMessages,
                        isPartnerTyping = isPartnerTyping,
                        onTyping = { isTyping -> viewModel.sendTypingStatus(partner.id, isTyping) },
                        onSendMessage = { text -> viewModel.sendMessage(partner.id, text) },
                        onSendMediaMessage = { text, mediaUrl, mediaType ->
                            viewModel.sendMessage(partner.id, text, mediaUrl = mediaUrl, mediaType = mediaType)
                        },
                        onRetryMessage = { msgId -> viewModel.retryFailedMessage(partner.id, msgId) },
                        onStartCall = { user, type -> viewModel.startCall(user, type) },
                        onReportMessage = { msgId, text -> viewModel.promptReport("MESSAGE", msgId, text, partner.id) },
                        onReportUser = { userId -> viewModel.promptReport("USER", userId) },
                        onBlockUser = { userId -> viewModel.blockUser(userId) },
                        onBack = { viewModel.closeChat() },
                        onUploadMedia = { uri, kind -> viewModel.uploadPickedMedia(uri, kind) },
                        resolvePost = { postId -> posts.find { it.id == postId }?.takeIf { viewModel.canViewerSeePost(it) } },
                        onOpenPostDetail = { postId -> viewModel.openPostDetail(postId) }
                    )
                }

                // Group Chats (Active Group)
                activeGroupId != null -> {
                    val currentGroup = groupChats.find { it.id == activeGroupId }
                    if (currentGroup != null) {
                        val messages = groupChatMessages[activeGroupId] ?: emptyList()
                        GroupChatScreen(
                            currentUserId = currentUser.id,
                            group = currentGroup,
                            messages = messages,
                            allCreators = creators,
                            onSendMessage = { text -> viewModel.sendGroupMessage(currentGroup.id, text) },
                            onAddMember = { memberId -> viewModel.addGroupMember(currentGroup.id, memberId) },
                            onRemoveMember = { memberId -> viewModel.removeGroupMember(currentGroup.id, memberId) },
                            onLeaveGroup = {
                                viewModel.leaveGroup(currentGroup.id)
                                viewModel.closeGroupChat()
                            },
                            onBack = { viewModel.closeGroupChat() },
                            onSendMediaMessage = { text, mediaUrl, mediaType ->
                                viewModel.sendGroupMessage(currentGroup.id, text, mediaUrl = mediaUrl, mediaType = mediaType)
                            },
                            onUploadMedia = { uri, kind -> viewModel.uploadPickedMedia(uri, kind) },
                            onUpdateGroupDetails = { name, avatarUrl ->
                                viewModel.updateGroupChatDetails(currentGroup.id, name, avatarUrl)
                            },
                            resolvePost = { postId -> posts.find { it.id == postId }?.takeIf { viewModel.canViewerSeePost(it) } },
                            onOpenPostDetail = { postId -> viewModel.openPostDetail(postId) }
                        )
                    }
                }

                // Conversations List
                isViewingConversations -> {
                    ConversationsScreen(
                        currentUserId = currentUser.id,
                        conversations = conversations,
                        groupChats = groupChats,
                        creators = creators,
                        onSelectConversation = { userId -> viewModel.openChatWith(userId) },
                        onSelectGroup = { groupId -> viewModel.openGroupChat(groupId) },
                        onCreateGroup = { name, desc, emoji, members ->
                            viewModel.createGroupChat(name, desc, emoji, members)
                        },
                        onBack = { viewModel.closeConversationsList() },
                        currentUser = currentUser,
                        socialNotes = visibleNotes,
                        onOpenCreateNote = {
                            if (currentUser.isGuest) {
                                guestRestrictedActionName = "share social notes"
                            } else {
                                editingNoteInitialText = ""
                                noteMusicTrack = null
                                viewModel.openCreateNoteDialog()
                            }
                        },
                        onNoteClick = { note -> viewModel.openNoteDetail(note) },
                        onOwnNoteClick = { note -> viewModel.openNoteDetail(note) },
                        onUploadMedia = { uri, kind -> viewModel.uploadPickedMedia(uri, kind) },
                        onCreateGroupWithAvatar = { name, desc, emoji, members, avatarUrl ->
                            viewModel.createGroupChat(name, desc, emoji, members, avatarUrl)
                        }
                    )
                }

                // Collaborations Management Hub
                isViewingCollaborationsHub -> {
                    CollaborationManagementScreen(
                        currentUser = currentUser,
                        collaborations = collaborations,
                        actionError = collaborationActionError,
                        onClearError = { viewModel.clearCollaborationError() },
                        onAccept = { collabId ->
                            if (currentUser.isGuest) {
                                guestRestrictedActionName = "accept creator collaborations"
                            } else {
                                viewModel.respondToCollaboration(collabId, accept = true)
                            }
                        },
                        onDecline = { collabId ->
                            viewModel.respondToCollaboration(collabId, accept = false)
                        },
                        onCancelInvite = { collabId ->
                            viewModel.cancelCollaborationInvite(collabId)
                        },
                        onLeaveCollaboration = { collabId ->
                            viewModel.leaveCollaboration(collabId)
                        },
                        onOpenCreatorProfile = { creatorId ->
                            viewModel.closeCollaborationsHub()
                            if (creatorId == currentUser.id) {
                                viewModel.selectTab(MainTab.PROFILE)
                            } else {
                                viewModel.openCreatorProfile(creatorId)
                            }
                        },
                        onOpenPost = { postId ->
                            viewModel.closeCollaborationsHub()
                            viewModel.openPostDetail(postId)
                        },
                        onBack = { viewModel.closeCollaborationsHub() }
                    )
                }

                // Notifications Center
                isViewingNotifications -> {
                    NotificationsScreen(
                        notifications = notifications,
                        collaborations = collaborations,
                        onAcceptCollaboration = { collabId ->
                            if (currentUser.isGuest) {
                                guestRestrictedActionName = "accept creator collaborations"
                            } else {
                                viewModel.respondToCollaboration(collabId, accept = true)
                            }
                        },
                        onDeclineCollaboration = { collabId ->
                            viewModel.respondToCollaboration(collabId, accept = false)
                        },
                        onOpenCollaborationsHub = {
                            viewModel.closeNotifications()
                            viewModel.openCollaborationsHub()
                        },
                        onReshareFromNotif = { postId ->
                            val found = posts.find { it.id == postId } ?: stories.find { it.id == postId }
                            if (currentUser.isGuest) {
                                guestRestrictedActionName = "reshare posts and stories"
                            } else if (found != null) {
                                viewModel.closeNotifications()
                                viewModel.openReshareSheet(found)
                            }
                        },
                        onRemoveTagFromNotif = { postId ->
                            viewModel.removeMyTag(postId)
                        },
                        onBack = { viewModel.closeNotifications() },
                        onMarkAsRead = { notifId -> viewModel.markNotificationAsRead(notifId) },
                        onMarkAllAsRead = { viewModel.markAllNotificationsRead() },
                        onClearAll = { viewModel.clearAllNotifications() },
                        onNotificationClick = { notif ->
                            viewModel.markNotificationAsRead(notif.id)
                            viewModel.closeNotifications()
                            when {
                                notif.liveId != null -> {
                                    viewModel.openLiveStream(notif.liveId)
                                }
                                notif.type == NotifType.COLLAB_INVITE ||
                                    notif.type == NotifType.COLLAB_DECLINED ||
                                    notif.type == NotifType.COLLAB_LEFT -> {
                                    viewModel.openCollaborationsHub()
                                }
                                notif.type == NotifType.COLLAB_ACCEPTED -> {
                                    if (notif.postId != null) {
                                        viewModel.openPostDetail(notif.postId)
                                    } else {
                                        viewModel.openCollaborationsHub()
                                    }
                                }
                                notif.type == NotifType.TAG_STORY -> {
                                    val matchingStory = notif.postId?.let { sid ->
                                        visibleStories.find { it.id == sid } ?: stories.find { it.id == sid }
                                    }
                                    if (matchingStory != null && viewModel.canViewerSeePost(matchingStory)) {
                                        viewModel.openStoryViewer(matchingStory)
                                    } else if (notif.postId != null) {
                                        viewModel.openPostDetail(notif.postId)
                                    } else if (notif.actorUser != null) {
                                        viewModel.openCreatorProfile(notif.actorUser.id)
                                    } else {
                                        viewModel.selectTab(MainTab.HOME)
                                    }
                                }
                                notif.type == NotifType.TAG_REEL -> {
                                    if (notif.postId != null) {
                                        viewModel.openPostDetail(notif.postId)
                                    } else {
                                        viewModel.selectTab(MainTab.REELS)
                                    }
                                }
                                notif.type == NotifType.TAG_POST || notif.type == NotifType.TAG_RESHARE -> {
                                    if (notif.postId != null) {
                                        viewModel.openPostDetail(notif.postId)
                                    } else {
                                        viewModel.selectTab(MainTab.HOME)
                                    }
                                }
                                notif.actorUser != null && (notif.type == NotifType.FAN_GAINED || notif.type == NotifType.FRIEND_CONNECTED) -> {
                                    viewModel.openCreatorProfile(notif.actorUser.id)
                                }
                                notif.type == NotifType.MENTION -> {
                                    val targetPost = posts.find { it.id == notif.postId }
                                    if (targetPost?.type == PostType.REEL || targetPost?.type == PostType.STAR_CLIP) {
                                        viewModel.selectTab(MainTab.REELS)
                                    } else if (notif.postId != null) {
                                        viewModel.openPostDetail(notif.postId)
                                    } else if (notif.actorUser != null) {
                                        viewModel.openCreatorProfile(notif.actorUser.id)
                                    } else {
                                        viewModel.selectTab(MainTab.HOME)
                                    }
                                }
                                notif.type == NotifType.VIP_STAR || notif.type == NotifType.TASK_REWARD -> {
                                    viewModel.selectTab(MainTab.TASKS)
                                }
                                notif.type == NotifType.SYSTEM_ANNOUNCEMENT -> {
                                    viewModel.openAdminUpdateCenter()
                                }
                                notif.postId != null -> {
                                    viewModel.openPostDetail(notif.postId)
                                }
                                else -> {
                                    viewModel.selectTab(MainTab.HOME)
                                }
                            }
                        },
                        onOpenSettings = {
                            viewModel.closeNotifications()
                            viewModel.openAppSettings()
                        }
                    )
                }

                // Admin / Owner Update & Moderator Dashboard Center
                isViewingAdminUpdateCenter -> {
                    AdminUpdateCenterScreen(
                        updates = adminUpdates,
                        users = creators,
                        currentUser = currentUser,
                        posts = posts,
                        liveStreams = liveStreams,
                        reports = reports,
                        isAuthenticated = isModeratorAuthenticated,
                        onAuthenticate = { passcode -> viewModel.authenticateModerator(passcode) },
                        onLockSession = { viewModel.lockModeratorSession() },
                        isOwnerPasswordConfigured = isOwnerPasswordConfigured,
                        onSetupOwnerPassword = { newPw, confirmPw, cb ->
                            viewModel.setupOwnerControlPassword(newPw, confirmPw, cb)
                        },
                        onUnlockOwnerPanel = { pw, cb ->
                            viewModel.unlockOwnerControlPanel(pw, cb)
                        },
                        onResetOwnerPassword = { recKey, cb ->
                            viewModel.resetOwnerControlPassword(recKey, cb)
                        },
                        onChangeOwnerPassword = { curPw, newPw, confirmPw, cb ->
                            viewModel.changeOwnerControlPassword(curPw, newPw, confirmPw, cb)
                        },
                        onRefreshOwnerSecurityStatus = { viewModel.refreshOwnerSecurityState() },
                        onUpdateUserStats = { userId, fans, friends, reach, streak, missions, likes, shares, comments ->
                            viewModel.updateUserStats(userId, fans, friends, reach, streak, missions, likes, shares, comments)
                        },
                        onToggleUserVipStar = { userId -> viewModel.toggleUserVipStar(userId) },
                        onToggleUserCreator = { userId -> viewModel.toggleUserCreator(userId) },
                        onToggleUserModerator = { userId -> viewModel.toggleUserModerator(userId) },
                        onToggleUserVerification = { userId -> viewModel.toggleUserVerification(userId) },
                        onToggleUserBlock = { userId -> viewModel.toggleUserBlock(userId) },
                        onResetUserData = { userId -> viewModel.resetUserData(userId) },
                        onDeletePost = { postId -> viewModel.deletePost(postId) },
                        onTogglePinPost = { postId -> viewModel.togglePinPost(postId) },
                        onUpdatePostStats = { postId, likes, comments, shares, reposts ->
                            viewModel.updatePostStats(postId, likes, comments, shares, reposts)
                        },
                        onModerateLiveChat = { streamId, action, msgId ->
                            viewModel.moderateLiveChat(streamId, action, msgId)
                        },
                        onEndLiveStream = { streamId -> viewModel.endLiveStream(streamId) },
                        onDismissReport = { repId -> viewModel.dismissReport(repId) },
                        onResolveReport = { repId, action -> viewModel.resolveReport(repId, action) },
                        onToggleApprove = { updateId -> viewModel.toggleApproveAdminUpdate(updateId) },
                        manifest = updateManifest,
                        onSaveReleaseManifest = { newManifest -> viewModel.updateOwnerReleaseManifest(newManifest) },
                        sponsoredAdsRepository = viewModel.sponsoredAdsRepository,
                        ownerAdsAuthState = ownerAdsAuthState,
                        adminAdCampaigns = adminAdCampaigns,
                        isLoadingAdCampaigns = isLoadingAdCampaigns,
                        adAnalyticsReport = adAnalyticsReport,
                        isLoadingAdAnalytics = isLoadingAdAnalytics,
                        adAssetUploadState = adAssetUploadState,
                        onSetupOrLoginOwnerAds = { passkey, isSetup ->
                            viewModel.setupOrLoginOwnerAdsBackend(passkey, isSetup)
                        },
                        onRefreshOwnerCampaigns = { viewModel.refreshOwnerCampaigns() },
                        onSaveSponsoredAdCampaign = { draft, onRes ->
                            viewModel.saveSponsoredAdCampaign(draft, onRes)
                        },
                        onChangeSponsoredAdStatus = { campId, action, onRes ->
                            viewModel.changeSponsoredAdCampaignStatus(campId, action, onRes)
                        },
                        onLoadSponsoredAdAnalytics = { campId, range, startD, endD ->
                            viewModel.loadSponsoredAdAnalytics(campId, range, startD, endD)
                        },
                        feedbackItems = ownerFeedbackItems,
                        onRefreshFeedback = { viewModel.refreshOwnerFeedback() },
                        onUpdateFeedbackStatus = { feedbackId, status, ownerReply, onRes ->
                            viewModel.updateOwnerFeedbackStatus(feedbackId, status, ownerReply, onRes)
                        },
                        aiActivityEntries = aiActivityEntries,
                        aiReviewAuditLogs = aiReviewAuditLogs,
                        aiReviewPrivacyBoundary = aiReviewPrivacyBoundary,
                        onRefreshAiReview = { filterUid -> viewModel.loadOwnerAiActivityReview(filterUid) },
                        onBack = { viewModel.closeAdminUpdateCenter() }
                    )
                }

                // Help & Support Screen
                isViewingHelpSupport -> {
                    HelpSupportScreen(
                        onContactSupport = { ctx -> viewModel.openContactSupport(ctx) },
                        onOpenAiHelp = { viewModel.openAiHelp() },
                        onBack = { viewModel.closeHelpSupport() },
                        feedbackItems = feedbackItems,
                        isSubmittingFeedback = isSubmittingFeedback,
                        feedbackError = feedbackError,
                        onSubmitFeedback = { category, title, message, onDone ->
                            viewModel.submitFeedback(category, title, message, onDone)
                        },
                        onClearFeedbackError = { viewModel.clearFeedbackError() },
                        onRefreshFeedback = { viewModel.refreshMyFeedback() }
                    )
                }

                // Viewing Another Creator's Profile
                viewingCreatorId != null -> {
                    val targetUser = if (viewingCreatorId == currentUser.id) {
                        currentUser
                    } else {
                        creators.find { it.id == viewingCreatorId }
                            ?: savedAccounts.find { it.id == viewingCreatorId }
                            ?: posts.find { it.authorId == viewingCreatorId }?.let { p ->
                                com.example.model.User(
                                    id = p.authorId,
                                    name = p.authorName,
                                    username = p.authorUsername.removePrefix("@"),
                                    bio = "Creator on AKASH SOCIAL",
                                    avatarDrawableRes = p.authorAvatarRes,
                                    isCreator = p.authorHasCreatorBadge,
                                    isDeveloper = p.authorHasDeveloperBadge,
                                    vipStarActive = p.authorHasVipStar,
                                    fansCount = 145,
                                    postsCount = posts.count { it.authorId == p.authorId },
                                    videosCount = posts.count { it.authorId == p.authorId && (it.type == PostType.STAR_CLIP || it.type == PostType.REEL || it.type == PostType.VIDEO) },
                                    totalReach = posts.filter { it.authorId == p.authorId }.sumOf { it.reachCount }
                                )
                            }
                            ?: currentUser
                    }

                    val authorPosts = remember(posts, collaborations, targetUser.id, currentUser.id) {
                        viewModel.getPostsForProfile(targetUser.id)
                    }
                    val authorTaggedPosts = remember(posts, stories, targetUser.id, currentUser.id, blockedUserIds, restrictedUserIds) {
                        viewModel.getTaggedPostsForProfile(targetUser.id)
                    }
                    val targetUserNote = remember(visibleNotes, targetUser.id) {
                        visibleNotes.firstOrNull { it.authorId == targetUser.id }
                    }
                    ProfileScreen(
                        user = targetUser,
                        isCurrentUser = targetUser.id == currentUser.id,
                        userPosts = authorPosts,
                        taggedPosts = authorTaggedPosts,
                        onRemoveMyTag = { contentId -> viewModel.removeMyTag(contentId) },
                        onResharePost = { post ->
                            if (currentUser.isGuest) {
                                guestRestrictedActionName = "reshare posts and stories"
                            } else {
                                viewModel.openReshareSheet(post)
                            }
                        },
                        onOpenTaggedPeople = { post -> viewModel.openTagPeopleViewer(post) },
                        onOpenOriginalPost = { origId -> viewModel.openPostDetail(origId) },
                        savedAccounts = savedAccounts,
                        onSwitchAccount = { userId -> viewModel.switchAccount(userId) },
                        onCreateNewAccount = { name, username, bio, isCreator ->
                            viewModel.createNewAccount(name, username, bio, isCreator)
                        },
                        favouriteSong = targetUser.favouriteSong,
                        isPlayingFavouriteSong = isPlayingAudio && playingAudioId == targetUser.favouriteSong?.id,
                        onTogglePlayFavouriteSong = { track -> viewModel.toggleAudioPlay(track.id, context) },
                        onOpenMusicPicker = {
                            audioPickerTarget = "PROFILE_FAV"
                            viewModel.openAudioPicker()
                        },
                        onRemoveFavouriteSong = { viewModel.removeFavouriteSong() },
                        userNote = targetUserNote,
                        onOpenCreateNote = {
                            if (currentUser.isGuest) {
                                guestRestrictedActionName = "share social notes"
                            } else {
                                editingNoteInitialText = ""
                                noteMusicTrack = null
                                viewModel.openCreateNoteDialog()
                            }
                        },
                        onNoteClick = { note -> viewModel.openNoteDetail(note) },
                        isLoading = isProfileLoading,
                        onToggleFan = { userId ->
                            if (currentUser.isGuest) {
                                guestRestrictedActionName = "become a fan and build friendships"
                            } else {
                                viewModel.toggleFan(userId)
                            }
                        },
                        onStartCall = { user, type ->
                            if (currentUser.isGuest) {
                                guestRestrictedActionName = "start voice and video calls"
                            } else {
                                viewModel.startCall(user, type)
                            }
                        },
                        onOpenChat = { userId ->
                            if (currentUser.isGuest) {
                                guestRestrictedActionName = "send private direct messages"
                            } else {
                                viewModel.openChatWith(userId)
                            }
                        },
                        onOpenHelpSupport = { viewModel.openHelpSupport() },
                        onOpenAdminCenter = { viewModel.openAdminUpdateCenter() },
                        onOpenAiHelp = { viewModel.openAiHelp() },
                        onBlockUser = { userId -> viewModel.blockUser(userId) },
                        onReportUser = { userId -> viewModel.promptReport("USER", userId) },
                        onRestrictUser = { userId -> viewModel.restrictUser(userId) },
                        onMuteUser = { userId -> viewModel.muteUser(userId) },
                        onUpdateProfile = { name, username, bio, avatarUri, removeAvatar, socialLinks ->
                            viewModel.updateUserProfile(name, username, bio, avatarUri, removeAvatar, socialLinks)
                        },
                        onOpenPremium = { viewModel.selectTab(MainTab.TASKS) },
                        collaborations = collaborations,
                        onOpenCollaborationsHub = if (targetUser.id == currentUser.id) {
                            { viewModel.openCollaborationsHub() }
                        } else null,
                        onLeaveCollaboration = { collabId -> viewModel.leaveCollaboration(collabId) },
                        onEditPost = { post -> viewModel.openEditPost(post) },
                        onDeletePost = { postId -> viewModel.deletePost(postId) },
                        onCreatorClick = { cid ->
                            if (cid == currentUser.id) {
                                viewModel.closeCreatorProfile()
                                viewModel.selectTab(MainTab.PROFILE)
                            } else {
                                viewModel.openCreatorProfile(cid)
                            }
                        },
                        onBack = { viewModel.closeCreatorProfile() }
                    )
                }

                // Main Navigation Tabs
                else -> {
                    Crossfade(
                        targetState = currentTab,
                        animationSpec = tween(160),
                        label = "main_tab_crossfade",
                        modifier = Modifier.fillMaxSize()
                    ) { tab ->
                        val isImmersiveTab = tab == MainTab.REELS
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            Box(
                                modifier = if (isImmersiveTab) {
                                    Modifier.fillMaxSize()
                                } else {
                                    Modifier.widthIn(max = 680.dp).fillMaxSize()
                                }
                            ) {
                                when (tab) {
                                    MainTab.HOME -> {
                            HomeScreen(
                                currentUser = currentUser,
                                creators = creators,
                                posts = remember(posts, currentUser.id, currentUser.closeFriendsIds, creators, blockedUserIds, restrictedUserIds) {
                                    posts.filter {
                                        it.allCreatorIds().none { cid -> cid in blockedUserIds || cid in restrictedUserIds } &&
                                            viewModel.canViewerSeePost(it)
                                    }
                                },
                                spotlights = spotlights,
                                socialNotes = visibleNotes,
                                onOpenCreateNote = {
                                    if (currentUser.isGuest) {
                                        guestRestrictedActionName = "share social notes"
                                    } else {
                                        editingNoteInitialText = ""
                                        noteMusicTrack = null
                                        viewModel.openCreateNoteDialog()
                                    }
                                },
                                onNoteClick = { note -> viewModel.openNoteDetail(note) },
                                onOwnNoteClick = { note -> viewModel.openNoteDetail(note) },
                                stories = visibleStories,
                                onStoryClick = { story -> viewModel.openStoryViewer(story) },
                                onMentionClick = { username -> viewModel.openCreatorProfileByUsername(username) },
                                onSearchCreators = { q -> viewModel.getMentionSuggestions(q) },
                                isLoading = isFeedLoading,
                                onToggleFan = { userId ->
                                    if (currentUser.isGuest) {
                                        guestRestrictedActionName = "become a fan and build friendships"
                                    } else {
                                        viewModel.toggleFan(userId)
                                    }
                                },
                                onToggleLike = { postId -> viewModel.toggleLikePost(postId) },
                                onToggleSave = { postId -> viewModel.toggleSavePost(postId) },
                                onAddComment = { postId, text ->
                                    if (currentUser.isGuest) {
                                        guestRestrictedActionName = "leave comments on posts"
                                    } else {
                                        viewModel.addComment(postId, text)
                                    }
                                },
                                onCreatorClick = { userId -> viewModel.openCreatorProfile(userId) },
                                onOpenLiveStream = { streamId -> viewModel.openLiveStream(streamId) },
                                onStartLive = {
                                    if (currentUser.isGuest) {
                                        guestRestrictedActionName = "host live broadcasts"
                                    } else {
                                        viewModel.startOwnLiveStream("Live Broadcast with ${currentUser.name}")
                                    }
                                },
                                onRepostPost = { postId -> viewModel.repostPost(postId) },
                                onOpenSpotlightModal = { metric -> viewModel.openSpotlightModal(metric) },
                                onOpenAiHelp = { viewModel.openAiHelp() },
                                onReportPost = { postId -> viewModel.promptReport("POST", postId) },
                                onReportComment = { commentId, text, authorId -> viewModel.promptReport("COMMENT", commentId, text, authorId) },
                                onOpenStoryCamera = {
                                    if (currentUser.isGuest) {
                                        guestRestrictedActionName = "publish stories in Story Studio"
                                    } else {
                                        storyStudioInitialMediaUri = null
                                        storyMusicTrack = null
                                        viewModel.openStoryStudio()
                                    }
                                },
                                onOpenReelCamera = {
                                    activeCameraMode = CameraMode.REEL
                                    isCameraStudioOpen = true
                                },
                                onSharePost = { postId -> viewModel.sharePost(postId) },
                                onDirectMessagePost = { partnerId, postId ->
                                    viewModel.sharePostToFriend(partnerId, postId)
                                },
                                groupChats = groupChats,
                                onSendGroupPost = { groupId, postId ->
                                    viewModel.sharePostToGroup(groupId, postId)
                                },
                                onShareApp = {
                                    shareAppInvite(context)
                                },
                                onNavigateToCreate = { viewModel.selectTab(MainTab.CREATE) },
                                onEditPost = { post -> viewModel.openEditPost(post) },
                                onDeletePost = { postId -> viewModel.deletePost(postId) },
                                onOpenTaggedPeople = { post -> viewModel.openTagPeopleViewer(post) },
                                onResharePost = { post ->
                                    if (currentUser.isGuest) {
                                        guestRestrictedActionName = "reshare posts and stories"
                                    } else {
                                        viewModel.openReshareSheet(post)
                                    }
                                },
                                onRemoveMyTag = { postId -> viewModel.removeMyTag(postId) },
                                onOpenOriginalPost = { origId -> viewModel.openPostDetail(origId) }
                            )
                        }

                        MainTab.REELS -> {
                            val visiblePosts = remember(posts, currentUser.id, currentUser.closeFriendsIds, creators, blockedUserIds, restrictedUserIds) {
                                posts.filter {
                                    it.allCreatorIds().none { cid -> cid in blockedUserIds || cid in restrictedUserIds } &&
                                        viewModel.canViewerSeePost(it)
                                }
                            }
                            val reelsList = visiblePosts.filter { it.type == PostType.REEL || it.type == PostType.STAR_CLIP || it.type == PostType.VIDEO }
                            ReelsScreen(
                                reels = if (reelsList.isNotEmpty()) reelsList else visiblePosts,
                                currentUser = currentUser,
                                onToggleLike = { postId -> viewModel.toggleLikePost(postId) },
                                onToggleSave = { postId -> viewModel.toggleSavePost(postId) },
                                onToggleFan = { userId ->
                                    if (currentUser.isGuest) {
                                        guestRestrictedActionName = "become a fan and build friendships"
                                    } else {
                                        viewModel.toggleFan(userId)
                                    }
                                },
                                onAddComment = { postId, text ->
                                    if (currentUser.isGuest) {
                                        guestRestrictedActionName = "leave comments on Reels"
                                    } else {
                                        viewModel.addComment(postId, text)
                                    }
                                },
                                onSharePost = { postId -> viewModel.sharePost(postId) },
                                onCreatorClick = { userId -> viewModel.openCreatorProfile(userId) },
                                onUploadReel = { caption, videoUri, audio ->
                                    if (currentUser.isGuest) {
                                        guestRestrictedActionName = "upload and publish Reels"
                                    } else {
                                        viewModel.createPost(
                                            type = PostType.REEL,
                                            caption = caption,
                                            hashtags = listOf("#AkashSocial", "#Reels", "#ShortVideo"),
                                            mentions = emptyList(),
                                            mediaRes = null,
                                            durationSeconds = 30,
                                            mediaUri = videoUri
                                        )
                                    }
                                },
                                onOpenAudioPicker = {
                                    audioPickerTarget = "POST"
                                    viewModel.openAudioPicker()
                                },
                                onReportReel = { reelId -> viewModel.promptReport("REEL", reelId) },
                                selectedAudio = selectedAudioForPost,
                                onMentionClick = { username -> viewModel.openCreatorProfileByUsername(username) },
                                onSearchCreators = { q -> viewModel.getMentionSuggestions(q) },
                                creators = creators,
                                groupChats = groupChats,
                                onDirectMessagePost = { partnerId, postId -> viewModel.sharePostToFriend(partnerId, postId) },
                                onSendGroupPost = { groupId, postId -> viewModel.sharePostToGroup(groupId, postId) },
                                videoRepository = viewModel.videoRepository,
                                importedVideo = importedVideo,
                                videoUploadState = videoUploadState,
                                isRegisteredUser = isRegisteredNonGuest,
                                collaboratorCandidatesProvider = { q -> viewModel.searchCollaboratorCandidates(q) },
                                onUploadReelWithCollabs = { caption, videoUri, audio, collabIds ->
                                    if (currentUser.isGuest) {
                                        guestRestrictedActionName = "upload and publish Reels"
                                    } else {
                                        viewModel.createPost(
                                            type = PostType.REEL,
                                            caption = caption,
                                            hashtags = listOf("#AkashSocial", "#Reels", "#ShortVideo"),
                                            mentions = emptyList(),
                                            mediaRes = null,
                                            durationSeconds = 30,
                                            mediaUri = videoUri,
                                            invitedCollaboratorIds = collabIds
                                        )
                                    }
                                },
                                tagCandidatesProvider = { q -> viewModel.searchCollaboratorCandidates(q) },
                                buildMediaTagForUser = { u, idx, fx, fy -> viewModel.buildMediaTagForUser(u, idx, fx, fy) },
                                onUploadReelWithTags = { caption, videoUri, audio, collabIds, mediaTags ->
                                    if (currentUser.isGuest) {
                                        guestRestrictedActionName = "upload and publish Reels"
                                    } else {
                                        viewModel.createPost(
                                            type = PostType.REEL,
                                            caption = caption,
                                            hashtags = listOf("#AkashSocial", "#Reels", "#ShortVideo"),
                                            mentions = emptyList(),
                                            mediaRes = null,
                                            durationSeconds = 30,
                                            mediaUri = videoUri,
                                            invitedCollaboratorIds = collabIds,
                                            mediaTags = mediaTags
                                        )
                                    }
                                },
                                onOpenTaggedPeople = { post -> viewModel.openTagPeopleViewer(post) },
                                onReshareReel = { post ->
                                    if (currentUser.isGuest) {
                                        guestRestrictedActionName = "reshare reels and posts"
                                    } else {
                                        viewModel.openReshareSheet(post)
                                    }
                                },
                                onOpenOriginalPost = { origId -> viewModel.openPostDetail(origId) }
                            )
                        }

                        MainTab.DISCOVER -> {
                            val visiblePosts = remember(posts, currentUser.id, currentUser.closeFriendsIds, creators, blockedUserIds, restrictedUserIds) {
                                posts.filter {
                                    it.allCreatorIds().none { cid -> cid in blockedUserIds || cid in restrictedUserIds } &&
                                        viewModel.canViewerSeePost(it)
                                }
                            }
                            val explorePosts = remember(visiblePosts, selectedExploreCategory, selectedExploreFilter) {
                                viewModel.getExploreContentList()
                            }
                            DiscoverScreen(
                                creators = creators,
                                posts = visiblePosts,
                                spotlights = spotlights,
                                selectedSpotlightFilter = spotlightFilter,
                                onSetSpotlightFilter = { metric -> viewModel.setSpotlightFilter(metric) },
                                onToggleFan = { userId ->
                                    if (currentUser.isGuest) {
                                        guestRestrictedActionName = "become a fan and build friendships"
                                    } else {
                                        viewModel.toggleFan(userId)
                                    }
                                },
                                onCreatorClick = { userId -> viewModel.openCreatorProfile(userId) },
                                onPostClick = { postId -> viewModel.openPostDetail(postId) },
                                searchQuery = searchQuery,
                                searchResults = searchResults,
                                selectedCategory = selectedExploreCategory,
                                selectedFilterMode = selectedExploreFilter,
                                onUpdateSearchQuery = { query -> viewModel.updateSearchQuery(query) },
                                onClearSearch = { viewModel.clearSearch() },
                                onSelectCategory = { cat -> viewModel.setExploreCategory(cat) },
                                onSelectFilterMode = { mode -> viewModel.setExploreFilter(mode) },
                                explorePosts = explorePosts,
                                onToggleLikePost = { postId -> viewModel.toggleLikePost(postId) },
                                onToggleSavePost = { postId -> viewModel.toggleSavePost(postId) },
                                onAddComment = { postId, text ->
                                    if (currentUser.isGuest) {
                                        guestRestrictedActionName = "leave comments on posts"
                                    } else {
                                        viewModel.addComment(postId, text)
                                    }
                                },
                                onMentionClick = { username -> viewModel.openCreatorProfileByUsername(username) },
                                onSearchCreators = { q -> viewModel.getMentionSuggestions(q) },
                                discoverWebInsight = discoverWebInsight,
                                onRetryWebInsight = { viewModel.retryDiscoverWebInsight() },
                                onAskAkashAiWithQuery = { q -> viewModel.openAiWithQuery(q) },
                                onOpenTaggedPeople = { post -> viewModel.openTagPeopleViewer(post) },
                                onResharePost = { post ->
                                    if (currentUser.isGuest) {
                                        guestRestrictedActionName = "reshare posts and stories"
                                    } else {
                                        viewModel.openReshareSheet(post)
                                    }
                                },
                                onOpenOriginalPost = { origId -> viewModel.openPostDetail(origId) }
                            )
                        }

                        MainTab.CREATE -> {
                            CreatePostScreen(
                                currentUser = currentUser,
                                selectedAudio = selectedAudioForPost,
                                onOpenAudioPicker = {
                                    audioPickerTarget = "POST"
                                    viewModel.openAudioPicker()
                                },
                                onRemoveAudio = { viewModel.removeAudioFromPost() },
                                onStartLive = {
                                    if (currentUser.isGuest) {
                                        guestRestrictedActionName = "host live broadcasts"
                                    } else {
                                        viewModel.startOwnLiveStream("Live Broadcast with ${currentUser.name}")
                                    }
                                },
                                onPublish = { type, caption, tags, mentions, mediaRes, duration ->
                                    if (currentUser.isGuest) {
                                        guestRestrictedActionName = "publish posts and content"
                                    } else {
                                        viewModel.createPost(type, caption, tags, mentions, mediaRes, duration)
                                    }
                                },
                                onPublishWithMedia = { type, caption, tags, mentions, mediaRes, duration, mediaUri ->
                                    if (currentUser.isGuest) {
                                        guestRestrictedActionName = "publish posts and content"
                                    } else {
                                        viewModel.createPost(
                                            type = type,
                                            caption = caption,
                                            hashtags = tags,
                                            mentions = mentions,
                                            mediaRes = mediaRes,
                                            durationSeconds = duration,
                                            mediaUri = mediaUri
                                        )
                                    }
                                },
                                onPublishWithPrivacy = { type, caption, tags, mentions, mediaRes, duration, mediaUri, privacy ->
                                    if (currentUser.isGuest) {
                                        guestRestrictedActionName = "publish posts and content"
                                    } else {
                                        viewModel.createPost(
                                            type = type,
                                            caption = caption,
                                            hashtags = tags,
                                            mentions = mentions,
                                            mediaRes = mediaRes,
                                            durationSeconds = duration,
                                            mediaUri = mediaUri,
                                            privacy = privacy
                                        )
                                    }
                                },
                                onSaveDraft = { type, caption, tags, mentions, mediaRes, duration ->
                                    if (currentUser.isGuest) {
                                        guestRestrictedActionName = "save post drafts"
                                    } else {
                                        viewModel.saveDraft(type, caption, tags, mentions, mediaRes, duration)
                                    }
                                },
                                onSaveDraftWithMedia = { type, caption, tags, mentions, mediaRes, duration, mediaUri ->
                                    if (currentUser.isGuest) {
                                        guestRestrictedActionName = "save post drafts"
                                    } else {
                                        viewModel.saveDraft(
                                            type = type,
                                            caption = caption,
                                            hashtags = tags,
                                            mentions = mentions,
                                            mediaRes = mediaRes,
                                            durationSeconds = duration,
                                            mediaUri = mediaUri
                                        )
                                    }
                                },
                                onSaveDraftWithPrivacy = { type, caption, tags, mentions, mediaRes, duration, mediaUri, privacy ->
                                    if (currentUser.isGuest) {
                                        guestRestrictedActionName = "save post drafts"
                                    } else {
                                        viewModel.saveDraft(
                                            type = type,
                                            caption = caption,
                                            hashtags = tags,
                                            mentions = mentions,
                                            mediaRes = mediaRes,
                                            durationSeconds = duration,
                                            mediaUri = mediaUri,
                                            privacy = privacy
                                        )
                                    }
                                },
                                isCloseFriend = { userId -> viewModel.isCloseFriend(userId) },
                                onToggleCloseFriend = { userId -> viewModel.toggleCloseFriend(userId) },
                                onOpenAiStudio = { viewModel.openAiHelp() },
                                creators = creators,
                                onSearchCreators = { q -> viewModel.getMentionSuggestions(q) },
                                videoRepository = viewModel.videoRepository,
                                importedVideo = importedVideo,
                                videoUploadState = videoUploadState,
                                creatorAssistState = creatorAssistState,
                                onRunCreatorAssist = { mode, topic, draft, postType ->
                                    viewModel.runCreatorSearchAssist(mode, topic, draft, postType)
                                },
                                onClearCreatorAssist = { viewModel.clearCreatorSearchAssist() },
                                isRegisteredUser = isRegisteredNonGuest,
                                collaboratorCandidatesProvider = { q -> viewModel.searchCollaboratorCandidates(q) },
                                prefillData = pendingCreatePrefill,
                                onClearPrefill = { viewModel.clearCreatePrefill() },
                                onOpenCollaborationsHub = { viewModel.openCollaborationsHub() },
                                onPublishFull = { type, caption, tags, mentions, mediaRes, duration, mediaUri, mediaUris, privacy, collabIds ->
                                    if (currentUser.isGuest) {
                                        guestRestrictedActionName = "publish posts and content"
                                    } else {
                                        viewModel.createPost(
                                            type = type,
                                            caption = caption,
                                            hashtags = tags,
                                            mentions = mentions,
                                            mediaRes = mediaRes,
                                            durationSeconds = duration,
                                            mediaUri = mediaUri,
                                            privacy = privacy,
                                            mediaUris = mediaUris,
                                            invitedCollaboratorIds = collabIds
                                        )
                                    }
                                },
                                onSaveDraftFull = { type, caption, tags, mentions, mediaRes, duration, mediaUri, mediaUris, privacy, collabIds ->
                                    if (currentUser.isGuest) {
                                        guestRestrictedActionName = "save post drafts"
                                    } else {
                                        viewModel.saveDraft(
                                            type = type,
                                            caption = caption,
                                            hashtags = tags,
                                            mentions = mentions,
                                            mediaRes = mediaRes,
                                            durationSeconds = duration,
                                            mediaUri = mediaUri,
                                            privacy = privacy,
                                            mediaUris = mediaUris,
                                            collaboratorUserIds = collabIds
                                        )
                                    }
                                },
                                tagCandidatesProvider = { q -> viewModel.searchCollaboratorCandidates(q) },
                                buildMediaTagForUser = { u, idx, fx, fy -> viewModel.buildMediaTagForUser(u, idx, fx, fy) },
                                onPublishWithTags = { type, caption, tags, mentions, mediaRes, duration, mediaUri, mediaUris, privacy, collabIds, mediaTags ->
                                    if (currentUser.isGuest) {
                                        guestRestrictedActionName = "publish posts and content"
                                    } else {
                                        viewModel.createPost(
                                            type = type,
                                            caption = caption,
                                            hashtags = tags,
                                            mentions = mentions,
                                            mediaRes = mediaRes,
                                            durationSeconds = duration,
                                            mediaUri = mediaUri,
                                            privacy = privacy,
                                            mediaUris = mediaUris,
                                            invitedCollaboratorIds = collabIds,
                                            mediaTags = mediaTags
                                        )
                                    }
                                },
                                onSaveDraftWithTags = { type, caption, tags, mentions, mediaRes, duration, mediaUri, mediaUris, privacy, collabIds, mediaTags ->
                                    if (currentUser.isGuest) {
                                        guestRestrictedActionName = "save post drafts"
                                    } else {
                                        viewModel.saveDraft(
                                            type = type,
                                            caption = caption,
                                            hashtags = tags,
                                            mentions = mentions,
                                            mediaRes = mediaRes,
                                            durationSeconds = duration,
                                            mediaUri = mediaUri,
                                            privacy = privacy,
                                            mediaUris = mediaUris,
                                            collaboratorUserIds = collabIds,
                                            mediaTags = mediaTags
                                        )
                                    }
                                }
                            )
                        }

                        MainTab.TASKS -> {
                            UnifiedPremiumScreen(
                                currentUser = currentUser,
                                tasks = tasks,
                                achievements = achievements,
                                dailyHistory = dailyProgressHistory,
                                userPosts = posts.filter { it.authorId == currentUser.id },
                                sponsoredAdsRepository = viewModel.sponsoredAdsRepository,
                                eligibleSponsoredAd = eligibleSponsoredAd,
                                isLoadingEligibleAd = isLoadingEligibleAd,
                                adRewardWallet = adRewardWallet,
                                adRewardTransactions = adRewardTransactions,
                                onRefreshSponsoredAds = { excludeId -> viewModel.refreshSponsoredAdsForUser(excludeId) },
                                onClaimTask = { taskId -> viewModel.claimTaskReward(taskId) },
                                onClaimAchievement = { achId -> viewModel.claimAchievementReward(achId) },
                                onClaimLaunchVipStar = { viewModel.claimLaunchVipStar() },
                                onRenewVipStar = { viewModel.renewVipStar() },
                                onToggleBadgeVisibility = { badgeId, isVisible ->
                                    viewModel.toggleBadgeVisibility(badgeId, isVisible)
                                },
                                hardwareCapabilities = hardwareMediaCapabilities,
                                onBack = { viewModel.selectTab(MainTab.HOME) }
                            )
                        }

                        MainTab.PROFILE -> {
                            val myPosts = remember(posts, collaborations, currentUser.id) {
                                viewModel.getPostsForProfile(currentUser.id)
                            }
                            val myTaggedPosts = remember(posts, stories, currentUser.id, blockedUserIds, restrictedUserIds) {
                                viewModel.getTaggedPostsForProfile(currentUser.id)
                            }
                            val myNote = remember(visibleNotes, currentUser.id) {
                                visibleNotes.firstOrNull { it.authorId == currentUser.id }
                            }
                            ProfileScreen(
                                user = currentUser,
                                isCurrentUser = true,
                                userPosts = myPosts,
                                taggedPosts = myTaggedPosts,
                                onRemoveMyTag = { contentId -> viewModel.removeMyTag(contentId) },
                                onResharePost = { post ->
                                    if (currentUser.isGuest) {
                                        guestRestrictedActionName = "reshare posts and stories"
                                    } else {
                                        viewModel.openReshareSheet(post)
                                    }
                                },
                                onOpenTaggedPeople = { post -> viewModel.openTagPeopleViewer(post) },
                                onOpenOriginalPost = { origId -> viewModel.openPostDetail(origId) },
                                achievements = achievements,
                                onClaimAchievement = { achId -> viewModel.claimAchievementReward(achId) },
                                savedAccounts = savedAccounts,
                                onSwitchAccount = { userId -> viewModel.switchAccount(userId) },
                                onCreateNewAccount = { name, username, bio, isCreator ->
                                    viewModel.createNewAccount(name, username, bio, isCreator)
                                },
                                favouriteSong = currentUser.favouriteSong,
                                isPlayingFavouriteSong = isPlayingAudio && playingAudioId == currentUser.favouriteSong?.id,
                                onTogglePlayFavouriteSong = { track -> viewModel.toggleAudioPlay(track.id, context) },
                                onOpenMusicPicker = {
                                    audioPickerTarget = "PROFILE_FAV"
                                    viewModel.openAudioPicker()
                                },
                                onRemoveFavouriteSong = { viewModel.removeFavouriteSong() },
                                userNote = myNote,
                                onOpenCreateNote = {
                                    if (currentUser.isGuest) {
                                        guestRestrictedActionName = "share social notes"
                                    } else {
                                        editingNoteInitialText = ""
                                        noteMusicTrack = null
                                        viewModel.openCreateNoteDialog()
                                    }
                                },
                                onNoteClick = { note -> viewModel.openNoteDetail(note) },
                                isLoading = isProfileLoading,
                                onToggleFan = {},
                                onStartCall = { _, _ -> },
                                onOpenChat = {},
                                onOpenHelpSupport = { viewModel.openHelpSupport() },
                                onOpenAdminCenter = { viewModel.openAdminUpdateCenter() },
                                onOpenAiHelp = { viewModel.openAiHelp() },
                                onBlockUser = {},
                                onReportUser = {},
                                onRestrictUser = null,
                                onMuteUser = null,
                                onUpdateProfile = { name, username, bio, avatarUri, removeAvatar, socialLinks ->
                                    viewModel.updateUserProfile(name, username, bio, avatarUri, removeAvatar, socialLinks)
                                },
                                onLogout = { viewModel.logout() },
                                onLinkAccount = { viewModel.openLogin() },
                                onOpenPremium = { viewModel.selectTab(MainTab.TASKS) },
                                collaborations = collaborations,
                                onOpenCollaborationsHub = { viewModel.openCollaborationsHub() },
                                onLeaveCollaboration = { collabId -> viewModel.leaveCollaboration(collabId) },
                                onEditPost = { post -> viewModel.openEditPost(post) },
                                onDeletePost = { postId -> viewModel.deletePost(postId) },
                                onCreatorClick = { cid ->
                                    if (cid != currentUser.id) viewModel.openCreatorProfile(cid)
                                },
                                onBack = null
                            )
                        }
                    }
                            }
                        }
                    }
                }
            }

            // Advanced Story Studio Screen Overlay (9:16 Vertical Canvas, Music Balance, Text Editor)
            if (isStoryStudioOpen) {
                StoryStudioScreen(
                    currentUser = currentUser,
                    initialMediaUri = storyStudioInitialMediaUri,
                    onOpenMusicPicker = {
                        audioPickerTarget = "STORY"
                        viewModel.openAudioPicker()
                    },
                    selectedMusic = storyMusicTrack,
                    onRemoveMusic = { storyMusicTrack = null },
                    isPlayingMusic = isPlayingAudio && storyMusicTrack != null && playingAudioId == storyMusicTrack?.id,
                    onTogglePlayMusic = {
                        storyMusicTrack?.let { viewModel.toggleAudioPlay(it.id, context) }
                    },
                    onPublishStory = { caption, mediaUri, mediaRes, duration, audioTrack, audience, overlays, musicVol, origVol, isMuted ->
                        viewModel.createStory(
                            caption = caption,
                            mediaUri = mediaUri,
                            mediaRes = mediaRes,
                            durationSeconds = duration,
                            audioTrack = audioTrack,
                            audience = audience,
                            textOverlays = overlays,
                            musicVolume = musicVol,
                            originalAudioVolume = origVol,
                            isOriginalMuted = isMuted
                        )
                        storyMusicTrack = null
                        storyStudioInitialMediaUri = null
                    },
                    isRegisteredUser = isRegisteredNonGuest,
                    collaboratorCandidatesProvider = { q -> viewModel.searchCollaboratorCandidates(q) },
                    onPublishStoryWithCollabs = { caption, mediaUri, mediaRes, duration, audioTrack, audience, overlays, musicVol, origVol, isMuted, collabIds ->
                        viewModel.createStory(
                            caption = caption,
                            mediaUri = mediaUri,
                            mediaRes = mediaRes,
                            durationSeconds = duration,
                            audioTrack = audioTrack,
                            audience = audience,
                            textOverlays = overlays,
                            musicVolume = musicVol,
                            originalAudioVolume = origVol,
                            isOriginalMuted = isMuted,
                            invitedCollaboratorIds = collabIds
                        )
                        storyMusicTrack = null
                        storyStudioInitialMediaUri = null
                    },
                    tagCandidatesProvider = { q -> viewModel.searchCollaboratorCandidates(q) },
                    buildMediaTagForUser = { u, idx, fx, fy -> viewModel.buildMediaTagForUser(u, idx, fx, fy) },
                    onPublishStoryFull = { caption, mediaUri, mediaRes, duration, audioTrack, audience, overlays, musicVol, origVol, isMuted, collabIds, mediaTags ->
                        viewModel.createStory(
                            caption = caption,
                            mediaUri = mediaUri,
                            mediaRes = mediaRes,
                            durationSeconds = duration,
                            audioTrack = audioTrack,
                            audience = audience,
                            textOverlays = overlays,
                            musicVolume = musicVol,
                            originalAudioVolume = origVol,
                            isOriginalMuted = isMuted,
                            invitedCollaboratorIds = collabIds,
                            mediaTags = mediaTags
                        )
                        storyMusicTrack = null
                        storyStudioInitialMediaUri = null
                    },
                    onSaveDraft = { caption, mediaUri, duration, audioTrack ->
                        viewModel.createStory(
                            caption = caption,
                            mediaUri = mediaUri,
                            durationSeconds = duration,
                            audioTrack = audioTrack,
                            audience = StoryAudience.PRIVATE
                        )
                        storyMusicTrack = null
                        storyStudioInitialMediaUri = null
                    },
                    onClose = {
                        viewModel.closeStoryStudio()
                        storyMusicTrack = null
                        storyStudioInitialMediaUri = null
                    }
                )
            }

            // Story Viewer Modal (Full-screen Playback, Viewers List, Report, Music Sticker)
            if (activeStoryViewItem != null) {
                StoryViewerModal(
                    currentUser = currentUser,
                    stories = visibleStories,
                    initialStoryId = activeStoryViewItem?.id,
                    isPlayingMusic = isPlayingAudio,
                    onTogglePlayMusic = { track -> viewModel.toggleAudioPlay(track.id, context) },
                    onDeleteStory = { storyId -> viewModel.deleteStory(storyId) },
                    onReportStory = { storyId, authorId -> viewModel.promptReport("STORY", storyId, "Story", authorId) },
                    onCreatorClick = { creatorId ->
                        viewModel.closeStoryViewer()
                        viewModel.openCreatorProfile(creatorId)
                    },
                    onCollaboratorClick = { creatorId ->
                        viewModel.closeStoryViewer()
                        if (creatorId == currentUser.id) {
                            viewModel.selectTab(MainTab.PROFILE)
                        } else {
                            viewModel.openCreatorProfile(creatorId)
                        }
                    },
                    onOpenTaggedPeople = { story -> viewModel.openTagPeopleViewer(story) },
                    onReshareStory = { story ->
                        if (currentUser.isGuest) {
                            guestRestrictedActionName = "reshare stories"
                        } else {
                            viewModel.openReshareSheet(story)
                        }
                    },
                    onRemoveMyTag = { storyId -> viewModel.removeMyTag(storyId) },
                    onOpenOriginalPost = { origId -> viewModel.openPostDetail(origId) },
                    onDismiss = {
                        viewModel.closeStoryViewer()
                    }
                )
            }

            // Social Notes: Create / Edit Dialog
            if (isCreateNoteDialogOpen) {
                CreateNoteDialog(
                    initialText = editingNoteInitialText,
                    selectedMusic = noteMusicTrack,
                    onOpenAudioPicker = {
                        audioPickerTarget = "NOTE"
                        viewModel.openAudioPicker()
                    },
                    onRemoveMusic = { noteMusicTrack = null },
                    onPublish = { text, music, audience ->
                        viewModel.publishNote(text, music, audience)
                        editingNoteInitialText = ""
                        noteMusicTrack = null
                    },
                    onDismiss = {
                        viewModel.closeCreateNoteDialog()
                        editingNoteInitialText = ""
                        noteMusicTrack = null
                    }
                )
            }

            // Social Notes: Detail & Own Note Management Dialog
            val activeNoteDetail = selectedNoteForDetail
            if (activeNoteDetail != null) {
                if (activeNoteDetail.authorId == currentUser.id) {
                    OwnNoteManagementDialog(
                        note = activeNoteDetail,
                        onEdit = {
                            editingNoteInitialText = activeNoteDetail.text
                            noteMusicTrack = activeNoteDetail.musicTrack
                            viewModel.closeNoteDetail()
                            viewModel.openCreateNoteDialog()
                        },
                        onDelete = {
                            viewModel.deleteNote(activeNoteDetail.id)
                        },
                        onDismiss = { viewModel.closeNoteDetail() }
                    )
                } else {
                    NoteDetailDialog(
                        note = activeNoteDetail,
                        isPlayingMusic = isPlayingAudio && activeNoteDetail.musicTrack != null && playingAudioId == activeNoteDetail.musicTrack.id,
                        onTogglePlayMusic = { track -> viewModel.toggleAudioPlay(track.id, context) },
                        onViewProfile = { authorId ->
                            viewModel.closeNoteDetail()
                            viewModel.openCreatorProfile(authorId)
                        },
                        onDismiss = { viewModel.closeNoteDetail() }
                    )
                }
            }

            // Music / Audio Library Bottom Sheet
            if (isAudioPickerOpen) {
                MusicAudioSheet(
                    tracks = audioTracks,
                    localTracks = localAudioTracks,
                    spotifyTracks = spotifyAudioTracks,
                    currentTrack = currentPlayingTrack,
                    playingTrackId = playingAudioId,
                    isPlaying = isPlayingAudio,
                    currentPositionMs = currentAudioPositionMs,
                    durationMs = audioDurationMs,
                    volume = audioVolume,
                    isMuted = isAudioMuted,
                    trimStartMs = audioTrimStartMs,
                    trimEndMs = audioTrimEndMs,
                    activeEffect = activeAudioEffect,
                    playbackError = audioPlaybackError,
                    onPlayToggle = { trackId -> viewModel.toggleAudioPlay(trackId, context) },
                    onSeek = { pos -> viewModel.seekAudio(pos) },
                    onVolumeChange = { vol -> viewModel.setAudioVolume(vol) },
                    onToggleMute = { viewModel.toggleAudioMute() },
                    onSetTrimRange = { start, end -> viewModel.setAudioTrimRange(start, end) },
                    onSetAudioEffect = { effect -> viewModel.setAudioEffect(effect) },
                    onPreviewTrim = { trk, start, end -> viewModel.previewTrimmedAudio(trk, start, end, context) },
                    onImportLocalAudio = { uri -> viewModel.importLocalAudio(uri, context) },
                    onDeleteLocalAudio = { trackId -> viewModel.deleteLocalAudio(trackId) },
                    onOpenSpotifyTrack = { trk -> viewModel.openSpotifyTrack(context, trk) },
                    onSelectTrack = { track ->
                        when (audioPickerTarget) {
                            "PROFILE_FAV" -> {
                                viewModel.setFavouriteSong(track)
                                viewModel.closeAudioPicker()
                            }
                            "NOTE" -> {
                                noteMusicTrack = track
                                viewModel.closeAudioPicker()
                            }
                            "STORY" -> {
                                storyMusicTrack = track
                                viewModel.closeAudioPicker()
                            }
                            else -> {
                                viewModel.selectAudioForPost(track)
                            }
                        }
                    },
                    onSearch = { query, category -> viewModel.searchAudio(query, category) },
                    onClearError = { viewModel.clearAudioError() },
                    onDismiss = { viewModel.closeAudioPicker() }
                )
            }

            // Gemini AI Support Chatbot Bottom Sheet / Full Screen Dialog
            if (isAiHelpOpen) {
                GeminiAiHelpSheet(
                    messages = aiChatMessages,
                    isThinking = isAiThinking,
                    isMaximized = isAiMaximized,
                    isGroundingEnabled = isGroundingEnabled,
                    userId = currentUser.id,
                    isPremium = currentUser.vipStarActive,
                    onSendMessage = { text -> viewModel.sendAiQuestion(text) },
                    onRetry = { failedQuery -> viewModel.retryAiQuestion(failedQuery) },
                    onClearChat = { viewModel.clearAiChat() },
                    onToggleMaximize = { viewModel.toggleAiMaximize() },
                    onToggleGrounding = { enabled -> viewModel.setGroundingEnabled(enabled) },
                    onShareImageToPost = { img ->
                        val uriStr = img.localUri?.toString() ?: img.imageUrl
                        viewModel.setCreatePrefill(
                            CreatePrefillData(
                                type = PostType.PHOTO,
                                caption = img.prompt,
                                mediaUris = listOfNotNull(uriStr)
                            )
                        )
                        viewModel.closeAiHelp()
                        viewModel.selectTab(MainTab.CREATE)
                    },
                    onShareVideoToReel = { vid ->
                        val uriStr = vid.localUri?.toString() ?: vid.videoUrl
                        viewModel.setCreatePrefill(
                            CreatePrefillData(
                                type = PostType.REEL,
                                caption = vid.prompt,
                                mediaUris = listOfNotNull(uriStr)
                            )
                        )
                        viewModel.closeAiHelp()
                        viewModel.selectTab(MainTab.CREATE)
                    },
                    onAttachMusicToPost = { mus ->
                        viewModel.closeAiHelp()
                        viewModel.selectTab(MainTab.CREATE)
                    },
                    onDismiss = { viewModel.closeAiHelp() }
                )
            }

            // Creator Spotlight Modal
            if (isViewingSpotlightModal) {
                SpotlightDetailModal(
                    spotlights = spotlights,
                    selectedFilter = spotlightFilter,
                    onSetFilter = { metric -> viewModel.setSpotlightFilter(metric) },
                    onCreatorClick = { userId -> viewModel.openCreatorProfile(userId) },
                    onToggleFan = { userId -> viewModel.toggleFan(userId) },
                    onDismiss = { viewModel.closeSpotlightModal() }
                )
            }

            // Shared Post Detail Modal
            if (activeDetailPostId != null) {
                val detailPost = posts.find { it.id == activeDetailPostId }?.takeIf { viewModel.canViewerSeePost(it) }
                var detailCommentPost by remember { mutableStateOf<Post?>(null) }
                var detailSharePost by remember { mutableStateOf<Post?>(null) }
                Dialog(onDismissRequest = { viewModel.closePostDetail() }) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 680.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .padding(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Post Details", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                IconButton(onClick = { viewModel.closePostDetail() }) {
                                    Icon(Icons.Filled.Close, contentDescription = "Close")
                                }
                            }
                            if (detailPost != null) {
                                PostCard(
                                    post = detailPost,
                                    currentUserId = currentUser.id,
                                    onToggleLike = { viewModel.toggleLikePost(detailPost.id) },
                                    onToggleSave = { viewModel.toggleSavePost(detailPost.id) },
                                    onCommentClick = { detailCommentPost = detailPost },
                                    onShareClick = { detailSharePost = detailPost },
                                    onRepostClick = { viewModel.repostPost(detailPost.id) },
                                    onCreatorClick = {
                                        viewModel.closePostDetail()
                                        viewModel.openCreatorProfile(detailPost.authorId)
                                    },
                                    onCollaboratorClick = { cid ->
                                        viewModel.closePostDetail()
                                        if (cid == currentUser.id) {
                                            viewModel.selectTab(MainTab.PROFILE)
                                        } else {
                                            viewModel.openCreatorProfile(cid)
                                        }
                                    },
                                    onMentionClick = { username ->
                                        viewModel.closePostDetail()
                                        viewModel.openCreatorProfileByUsername(username)
                                    },
                                    onReport = { viewModel.promptReport("POST", detailPost.id) },
                                    onEditPost = { viewModel.openEditPost(detailPost) },
                                    onDeletePost = {
                                        viewModel.deletePost(detailPost.id)
                                        viewModel.closePostDetail()
                                    },
                                    onOpenTaggedPeople = { viewModel.openTagPeopleViewer(detailPost) },
                                    onReshareClick = {
                                        if (currentUser.isGuest) {
                                            guestRestrictedActionName = "reshare posts and stories"
                                        } else {
                                            viewModel.openReshareSheet(detailPost)
                                        }
                                    },
                                    onRemoveMyTag = { viewModel.removeMyTag(detailPost.id) },
                                    onOpenOriginalPost = { origId -> viewModel.openPostDetail(origId) },
                                    onToggleFan = {
                                        if (currentUser.isGuest) {
                                            guestRestrictedActionName = "become a fan and build friendships"
                                        } else {
                                            viewModel.toggleFan(detailPost.authorId)
                                        }
                                    }
                                )
                            } else {
                                Text(
                                    text = "This post is restricted or unavailable.",
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        }
                    }
                }
                detailCommentPost?.let { cp ->
                    val freshPost = posts.find { it.id == cp.id } ?: cp
                    CommentsBottomSheet(
                        post = freshPost,
                        onAddComment = { text ->
                            if (currentUser.isGuest) {
                                guestRestrictedActionName = "leave comments on posts"
                            } else {
                                viewModel.addComment(freshPost.id, text)
                            }
                        },
                        onReportComment = { cId, cText, aId -> viewModel.promptReport("COMMENT", cId, cText, aId) },
                        onSearchCreators = { q -> viewModel.getMentionSuggestions(q) },
                        onMentionClick = { u ->
                            detailCommentPost = null
                            viewModel.closePostDetail()
                            viewModel.openCreatorProfileByUsername(u)
                        },
                        onDismiss = { detailCommentPost = null }
                    )
                }
                detailSharePost?.let { sp ->
                    ShareMediaBottomSheet(
                        post = sp,
                        friends = creators,
                        groups = groupChats,
                        onSendDirectMessage = { partnerId, postId ->
                            if (currentUser.isGuest) {
                                guestRestrictedActionName = "share posts in direct messages"
                            } else {
                                viewModel.sharePostToFriend(partnerId, postId)
                            }
                        },
                        onSendGroupMessage = { groupId, postId ->
                            if (currentUser.isGuest) {
                                guestRestrictedActionName = "share posts in groups"
                            } else {
                                viewModel.sharePostToGroup(groupId, postId)
                            }
                        },
                        onNativeShareComplete = {
                            viewModel.sharePost(sp.id)
                            detailSharePost = null
                        },
                        onDismiss = { detailSharePost = null }
                    )
                }
            }

            // Safety Report Dialog & Confirmation Modals (Section 1 & 6)
            if (reportingTarget != null) {
                ReportDialog(
                    targetType = reportingTarget!!.type,
                    targetTitle = reportingTarget!!.title,
                    onConfirm = { reason, details -> viewModel.submitReport(reason, details) },
                    onDismiss = { viewModel.dismissReport() }
                )
            }

            val reportConfirmMsg by viewModel.reportConfirmationMessage.collectAsStateWithLifecycle()
            val reportErrorMsg by viewModel.reportErrorMessage.collectAsStateWithLifecycle()

            if (reportConfirmMsg != null) {
                ReportFeedbackDialog(
                    message = reportConfirmMsg!!,
                    isError = false,
                    onDismiss = { viewModel.clearReportConfirmation() }
                )
            }
            if (reportErrorMsg != null) {
                ReportFeedbackDialog(
                    message = reportErrorMsg!!,
                    isError = true,
                    onDismiss = { viewModel.clearReportError() }
                )
            }

            // Automatic Update Checker Dialogs (Section 6)
            when (val updateRes = updateCheckResult) {
                is UpdateCheckResult.Available -> {
                    UpdateAvailableDialog(
                        manifest = updateRes.manifest,
                        currentVersionName = updateRes.currentVersionName,
                        currentVersionCode = updateRes.currentVersionCode,
                        onDownload = { url -> openApkDownloadInBrowser(context, url) },
                        onLater = { viewModel.dismissUpdateLater() },
                        onDismiss = { viewModel.clearUpdateCheckResult() }
                    )
                }
                is UpdateCheckResult.Latest -> {
                    UpToDateDialog(
                        onDismiss = { viewModel.clearUpdateCheckResult() }
                    )
                }
                is UpdateCheckResult.Error -> {
                    UpdateErrorDialog(
                        errorMessage = updateRes.message,
                        onRetry = { viewModel.checkForUpdates(manualCheck = true) },
                        onDismiss = { viewModel.clearUpdateCheckResult() }
                    )
                }
                null -> {}
            }

            // Clean Startup: Unnecessary startup popups removed in favor of quiet in-app settings

            // App Settings Dialog
            if (isAppSettingsOpen) {
                AppSettingsDialog(
                    currentUser = currentUser,
                    isCommunityPopupsEnabled = isCommunityPopupsEnabled,
                    communityFrequency = communityPopupsFrequency,
                    onSetCommunityPopupsConsent = { enabled, freq -> viewModel.setCommunityPopupsConsent(enabled, freq) },
                    onCheckForUpdates = { viewModel.checkForUpdates(manualCheck = true) },
                    onSwitchAccount = { viewModel.openAccountSwitcher() },
                    onLogout = { viewModel.logout() },
                    onDismiss = { viewModel.closeAppSettings() },
                    onOpenFirstTimeTour = { viewModel.openFirstTimeTour() },
                    onDeleteAccount = { userId -> viewModel.deleteAccount(userId) },
                    notificationPreferences = notificationPreferences,
                    onUpdateNotificationPreferences = { prefs -> viewModel.updateNotificationPreferences(prefs) },
                    hasNotificationPermission = hasNotificationPermission,
                    onRequestNotificationPermission = {
                        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                            notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                        }
                    },
                    privacySettings = privacySettings,
                    onUpdatePrivacySettings = { prefs -> viewModel.updatePrivacySettings(prefs) },
                    onOpenBlockedAccounts = {
                        viewModel.closeAppSettings()
                        isBlockedAccountsOpen = true
                    },
                    onOpenCollaborationsHub = {
                        viewModel.closeAppSettings()
                        viewModel.openCollaborationsHub()
                    }
                )
            }

            // Edit Post & Collaborators Owner Sheet
            editingPostTarget?.let { targetPost ->
                val freshPost = posts.find { it.id == targetPost.id }
                    ?: stories.find { it.id == targetPost.id }
                    ?: targetPost
                EditPostSheet(
                    post = freshPost,
                    postCollaborations = collaborations.filter { it.contentId == freshPost.id },
                    isRegisteredUser = isRegisteredNonGuest,
                    candidatesProvider = { q -> viewModel.searchCollaboratorCandidates(q) },
                    onSaveEdit = { newCaption, newPrivacy ->
                        viewModel.editPost(
                            postId = freshPost.id,
                            newCaption = newCaption,
                            newHashtags = freshPost.hashtags,
                            newMentions = freshPost.mentions,
                            newPrivacy = newPrivacy
                        )
                        viewModel.closeEditPost()
                    },
                    onInviteCollaborator = { creator ->
                        viewModel.inviteCollaborator(freshPost.id, creator.id)
                    },
                    onCancelPendingInvite = { collab ->
                        viewModel.cancelCollaborationInvite(collab.id)
                    },
                    onUpdatePostTags = { newTags ->
                        viewModel.updatePostTags(freshPost.id, newTags)
                    },
                    onDismiss = { viewModel.closeEditPost() }
                )
            }

            // Tagged People Viewer Sheet (across Feed, Reels, Discover, Story, Profile)
            tagPeopleViewerPost?.let { target ->
                val freshTarget = posts.find { it.id == target.id }
                    ?: stories.find { it.id == target.id }
                    ?: target
                TaggedUsersModalSheet(
                    post = freshTarget,
                    currentUserId = currentUser.id,
                    canReshare = !currentUser.isGuest && viewModel.canResharePost(freshTarget).isSuccess,
                    creatorLookup = { uid -> creators.find { it.id == uid } },
                    onCreatorClick = { cid ->
                        viewModel.closeTagPeopleViewer()
                        viewModel.closeStoryViewer()
                        if (cid == currentUser.id) {
                            viewModel.selectTab(MainTab.PROFILE)
                        } else {
                            viewModel.openCreatorProfile(cid)
                        }
                    },
                    onReshareClick = { postToReshare ->
                        viewModel.closeTagPeopleViewer()
                        if (currentUser.isGuest) {
                            guestRestrictedActionName = "reshare posts and stories"
                        } else {
                            viewModel.openReshareSheet(postToReshare)
                        }
                    },
                    onRemoveMyTag = { contentId ->
                        viewModel.removeMyTag(contentId)
                    },
                    onEditTags = if (freshTarget.authorId == currentUser.id) {
                        { postToEdit ->
                            viewModel.closeTagPeopleViewer()
                            viewModel.openEditPost(postToEdit)
                        }
                    } else null,
                    onDismiss = { viewModel.closeTagPeopleViewer() }
                )
            }

            // Global Reshare Action Sheet (Share to Story 24h OR Main Feed)
            reshareTargetPost?.let { target ->
                val freshTarget = posts.find { it.id == target.id }
                    ?: stories.find { it.id == target.id }
                    ?: target
                ReshareActionSheet(
                    sourcePost = freshTarget,
                    canReshareResult = viewModel.canResharePost(freshTarget),
                    errorMessage = tagActionError,
                    onReshareToStory = { quoteCaption, audience ->
                        viewModel.resharePostToStory(freshTarget.id, quoteCaption, audience)
                    },
                    onReshareToFeed = { quoteCaption, privacy ->
                        viewModel.resharePostToFeed(freshTarget.id, quoteCaption, privacy)
                    },
                    onDismiss = { viewModel.closeReshareSheet() }
                )
            }

            // Collaboration Action Error Alert (when outside Collaborations Hub)
            if (!collaborationActionError.isNullOrBlank() && !isViewingCollaborationsHub) {
                AlertDialog(
                    onDismissRequest = { viewModel.clearCollaborationError() },
                    title = { Text("Collaboration Notice", fontWeight = FontWeight.Bold) },
                    text = { Text(collaborationActionError ?: "") },
                    confirmButton = {
                        TextButton(onClick = { viewModel.clearCollaborationError() }) {
                            Text("OK")
                        }
                    }
                )
            }

            if (!tagActionError.isNullOrBlank() && reshareTargetPost == null) {
                AlertDialog(
                    onDismissRequest = { viewModel.clearTagActionError() },
                    title = { Text("Tagging & Reshare Notice", fontWeight = FontWeight.Bold) },
                    text = { Text(tagActionError ?: "") },
                    confirmButton = {
                        TextButton(onClick = { viewModel.clearTagActionError() }) {
                            Text("OK")
                        }
                    }
                )
            }

            if (isBlockedAccountsOpen) {
                BlockedAccountsDialog(
                    blockedUserIds = blockedUserIds,
                    restrictedUserIds = restrictedUserIds,
                    allCreators = creators,
                    onUnblock = { userId -> viewModel.unblockUser(userId) },
                    onUnrestrict = { userId -> viewModel.unrestrictUser(userId) },
                    onDismiss = { isBlockedAccountsOpen = false }
                )
            }

            // Multi-Account Switcher & Creation Dialogs
            if (isAccountSwitcherOpen) {
                AccountSwitcherBottomSheet(
                    currentUserId = currentUser.id,
                    accounts = if (savedAccounts.isNotEmpty()) savedAccounts else listOf(currentUser),
                    onSwitchAccount = { userId -> viewModel.switchAccount(userId) },
                    onOpenCreateAccount = { viewModel.openCreateAccount() },
                    onDismiss = { viewModel.closeAccountSwitcher() }
                )
            }

            if (isCreateAccountOpen) {
                CreateAccountDialog(
                    onConfirm = { name, username, bio, isCreator ->
                        viewModel.createNewAccount(name, username, bio, isCreator)
                        viewModel.closeCreateAccount()
                    },
                    onDismiss = { viewModel.closeCreateAccount() }
                )
            }

            // Requirement 1: First-Time User Experience Interactive Tour
            if (isFirstTimeTourVisible) {
                FirstTimeTourDialog(
                    initialStep = viewModel.getTourProgressStep(),
                    onStepChanged = { step -> viewModel.setTourProgressStep(step) },
                    onDismiss = { dontShowAgain -> viewModel.dismissFirstTimeTour(dontShowAgain) }
                )
            }

            // Requirement 3: Guest Restricted Action Warning Modal
            if (guestRestrictedActionName != null) {
                GuestRestrictedActionDialog(
                    actionName = guestRestrictedActionName!!,
                    onRegister = {
                        guestRestrictedActionName = null
                        viewModel.openLogin()
                    },
                    onDismiss = {
                        guestRestrictedActionName = null
                    }
                )
            }

            // Floating Community Activity Notification (Section 8)
            if (activeCall == null && !isCameraStudioOpen && !isStoryStudioOpen && activeStoryViewItem == null && activeLiveStreamId == null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .padding(top = 10.dp)
                ) {
                    CommunityActivityFloatingPill(
                        event = activeCommunityPopup,
                        onDismiss = { viewModel.dismissActiveCommunityPopup() }
                    )
                }
            }

            // Floating AI Assistant Button (Prompt 10)
            if (activeCall == null && !isCameraStudioOpen && !isStoryStudioOpen && activeStoryViewItem == null && activeLiveStreamId == null && !isAiHelpOpen && activeChatUserId == null && activeGroupId == null) {
                FloatingAiButton(
                    onClick = { viewModel.openAiHelp() },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 16.dp, bottom = 18.dp)
                )
            }
        }
    }
}
