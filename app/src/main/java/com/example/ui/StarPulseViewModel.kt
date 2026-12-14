package com.example.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import android.net.Uri
import com.example.data.StarPulseRepository
import com.example.media.MediaCapabilitiesHelper
import com.example.model.*
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class MainTab {
    HOME,
    REELS,
    CREATE,
    DISCOVER,
    TASKS,
    PROFILE
}

data class SafetyReportTarget(
    val type: String, // "PROFILE", "POST", "REEL", "COMMENT", "MESSAGE"
    val id: String,
    val title: String = "",
    val authorId: String = ""
)

class StarPulseViewModel(
    application: Application
) : AndroidViewModel(application) {

    val repository: StarPulseRepository = StarPulseRepository.getInstance(application)

    constructor() : this(
        (StarPulseRepository.getAppContext() as? Application)
            ?: throw IllegalStateException("AkashApplication context not initialized")
    )

    constructor(repository: StarPulseRepository) : this(
        (StarPulseRepository.getAppContext() as? Application)
            ?: throw IllegalStateException("AkashApplication context not initialized")
    )

    // Shimmer / Skeleton Loading States for Feed and Profile
    private val _isFeedLoading = MutableStateFlow(true)
    val isFeedLoading: StateFlow<Boolean> = _isFeedLoading.asStateFlow()

    private val _isProfileLoading = MutableStateFlow(false)
    val isProfileLoading: StateFlow<Boolean> = _isProfileLoading.asStateFlow()

    val isBackendSyncing: StateFlow<Boolean> = repository.isBackendSyncing
    val lastBackendSyncStatus: StateFlow<String?> = repository.lastBackendSyncStatus

    // Multiple Accounts Management on this device
    val savedAccounts: StateFlow<List<User>> = repository.savedAccounts

    private val _isAccountSwitcherOpen = MutableStateFlow(false)
    val isAccountSwitcherOpen: StateFlow<Boolean> = _isAccountSwitcherOpen.asStateFlow()

    private val _isCreateAccountOpen = MutableStateFlow(false)
    val isCreateAccountOpen: StateFlow<Boolean> = _isCreateAccountOpen.asStateFlow()

    init {
        // Initial simulated network fetch with smooth perceived skeleton shimmer
        viewModelScope.launch {
            delay(120)
            _isFeedLoading.value = false
        }
    }

    // Main navigation tab
    private val _currentTab = MutableStateFlow(MainTab.HOME)
    val currentTab: StateFlow<MainTab> = _currentTab.asStateFlow()

    // Secondary screen states
    private val _viewingCreatorId = MutableStateFlow<String?>(null)
    val viewingCreatorId: StateFlow<String?> = _viewingCreatorId.asStateFlow()

    private val _activeChatUserId = MutableStateFlow<String?>(null)
    val activeChatUserId: StateFlow<String?> = _activeChatUserId.asStateFlow()

    private val _activeGroupId = MutableStateFlow<String?>(null)
    val activeGroupId: StateFlow<String?> = _activeGroupId.asStateFlow()

    val groupChats = repository.groupChats
    val groupChatMessages = repository.groupChatMessages

    private val _isViewingConversations = MutableStateFlow(false)
    val isViewingConversations: StateFlow<Boolean> = _isViewingConversations.asStateFlow()

    private val _activeLiveStreamId = MutableStateFlow<String?>(null)
    val activeLiveStreamId: StateFlow<String?> = _activeLiveStreamId.asStateFlow()

    private val _isViewingNotifications = MutableStateFlow(false)
    val isViewingNotifications: StateFlow<Boolean> = _isViewingNotifications.asStateFlow()

    private val _isViewingAdminUpdateCenter = MutableStateFlow(false)
    val isViewingAdminUpdateCenter: StateFlow<Boolean> = _isViewingAdminUpdateCenter.asStateFlow()

    private val _isViewingHelpSupport = MutableStateFlow(false)
    val isViewingHelpSupport: StateFlow<Boolean> = _isViewingHelpSupport.asStateFlow()

    private val _isViewingSpotlightModal = MutableStateFlow(false)
    val isViewingSpotlightModal: StateFlow<Boolean> = _isViewingSpotlightModal.asStateFlow()

    private val _spotlightFilter = MutableStateFlow<SpotlightMetric?>(null)
    val spotlightFilter: StateFlow<SpotlightMetric?> = _spotlightFilter.asStateFlow()

    // Safety, Privacy and Reporting (Sections 1, 2, 3)
    private val _reportingTarget = MutableStateFlow<SafetyReportTarget?>(null)
    val reportingTarget: StateFlow<SafetyReportTarget?> = _reportingTarget.asStateFlow()

    val blockedUserIds = repository.blockedUserIds
    val restrictedUserIds = repository.restrictedUserIds
    val mutedUserIds = repository.mutedUserIds
    val privacySettings = repository.privacySettings

    private val _reportConfirmationMessage = MutableStateFlow<String?>(null)
    val reportConfirmationMessage: StateFlow<String?> = _reportConfirmationMessage.asStateFlow()

    private val _reportErrorMessage = MutableStateFlow<String?>(null)
    val reportErrorMessage: StateFlow<String?> = _reportErrorMessage.asStateFlow()

    // Onboarding & Flow Control (Requirement 3, 5, 6)
    private val _isOnboardingActive = MutableStateFlow(!repository.hasCompletedOnboarding())
    val isOnboardingActive: StateFlow<Boolean> = _isOnboardingActive.asStateFlow()

    private val _isFirstTimeTourVisible = MutableStateFlow(false)
    val isFirstTimeTourVisible: StateFlow<Boolean> = _isFirstTimeTourVisible.asStateFlow()

    private val _isViewingCategories = MutableStateFlow(false)
    val isViewingCategories: StateFlow<Boolean> = _isViewingCategories.asStateFlow()

    // Home feed view mode: Social Feed vs Vertical Reels
    private val _isReelsMode = MutableStateFlow(false)
    val isReelsMode: StateFlow<Boolean> = _isReelsMode.asStateFlow()

    // --- Feature 1: Music & Audio Library ---
    val musicRepository = com.example.data.MusicAudioRepository()
    val audioTracks = musicRepository.tracks
    val localAudioTracks = musicRepository.localTracks
    val spotifyAudioTracks = musicRepository.spotifyTracks
    val playingAudioId = musicRepository.playingTrackId
    val currentPlayingTrack = musicRepository.currentTrack
    val isPlayingAudio = musicRepository.isPlaying
    val currentAudioPositionMs = musicRepository.currentPositionMs
    val audioDurationMs = musicRepository.durationMs
    val audioVolume = musicRepository.volume
    val isAudioMuted = musicRepository.isMuted
    val audioTrimStartMs = musicRepository.trimStartMs
    val audioTrimEndMs = musicRepository.trimEndMs
    val activeAudioEffect = musicRepository.activeAudioEffect
    val audioPlaybackError = musicRepository.playbackError

    val videoRepository = com.example.media.VideoMediaRepository(application)
    val importedVideo = videoRepository.importedVideo
    val videoUploadState = videoRepository.uploadState

    val sponsoredAdsRepository = com.example.ads.SponsoredAdsRepository(application)
    val ownerAdsAuthState = sponsoredAdsRepository.ownerAuthState
    val isOwnerPasswordConfigured: StateFlow<Boolean> = repository.isOwnerPasswordConfigured
    val adminAdCampaigns = sponsoredAdsRepository.adminCampaigns
    val isLoadingAdCampaigns = sponsoredAdsRepository.isLoadingCampaigns
    val adAnalyticsReport = sponsoredAdsRepository.analyticsReport
    val isLoadingAdAnalytics = sponsoredAdsRepository.isLoadingAnalytics
    val eligibleSponsoredAd = sponsoredAdsRepository.eligibleAdResult
    val isLoadingEligibleAd = sponsoredAdsRepository.isLoadingEligibleAd
    val adRewardWallet = sponsoredAdsRepository.adWallet
    val adRewardTransactions = sponsoredAdsRepository.adTransactions
    val adAssetUploadState = sponsoredAdsRepository.assetUploadState
    val sponsoredAdsError = sponsoredAdsRepository.lastError

    private val _selectedAudioForPost = MutableStateFlow<AudioTrack?>(null)
    val selectedAudioForPost: StateFlow<AudioTrack?> = _selectedAudioForPost.asStateFlow()

    private val _isAudioPickerOpen = MutableStateFlow(false)
    val isAudioPickerOpen: StateFlow<Boolean> = _isAudioPickerOpen.asStateFlow()

    // --- Feature 2: Gemini AI Support Assistant ---
    val geminiService = com.example.ai.GeminiAiService()

    private val _isAiHelpOpen = MutableStateFlow(false)
    val isAiHelpOpen: StateFlow<Boolean> = _isAiHelpOpen.asStateFlow()

    private val _isAiMaximized = MutableStateFlow(false)
    val isAiMaximized: StateFlow<Boolean> = _isAiMaximized.asStateFlow()

    private val _isGroundingEnabled = MutableStateFlow(true)
    val isGroundingEnabled: StateFlow<Boolean> = _isGroundingEnabled.asStateFlow()

    private val _isAiThinking = MutableStateFlow(false)
    val isAiThinking: StateFlow<Boolean> = _isAiThinking.asStateFlow()

    private val _aiChatMessages = MutableStateFlow<List<AiChatMessage>>(
        listOf(
            AiChatMessage(
                id = "ai_welcome",
                text = "✨ Namaste & Welcome! I am **AKASH AI — Your Smart AI Companion**.\n\nI am here to help you with:\n• 🌐 **General Knowledge & Live Facts** (Google Search grounding)\n• 📖 **Homework, Math, Science & Step-by-Step Coding**\n• ✍️ **Reels Captions, Story Scripts, Summaries & Translations**\n• 🤝 **AKASH SOCIAL Creator Guidance (Fans, Friends, Streaks, VIP Star)**\n\nAsk me anything in English, Hindi, or Hinglish!",
                isUser = false,
                timestampText = "Just now"
            )
        )
    )
    val aiChatMessages: StateFlow<List<AiChatMessage>> = _aiChatMessages.asStateFlow()
    private val userAiChatMap = mutableMapOf<String, List<AiChatMessage>>()
    private var lastActiveAiUserId: String = repository.currentUser.value.id

    // Expose repository state flows
    val currentUser = repository.currentUser
    val creators = repository.creators
    val posts = repository.posts
    val tasks = repository.tasks
    val achievements = repository.achievements
    val notifications = repository.notifications
    val notificationPreferences = repository.notificationPreferences
    val conversations = repository.conversations
    val activeChatMessages = repository.activeChatMessages
    val activeCall = repository.activeCall
    val liveStreams = repository.liveStreams
    val adminUpdates = repository.adminUpdates
    val spotlights = repository.spotlights
    val reports = repository.reports
    val isModeratorAuthenticated = repository.isModeratorAuthenticated
    val dailyProgressHistory = repository.dailyProgressHistory
    val socialNotes = repository.socialNotes
    val stories = repository.stories

    // Creator Collaboration System
    val collaborations: StateFlow<List<PostCollaboration>> = repository.collaborations
    val collaborationActionError: StateFlow<String?> = repository.collaborationActionError

    private val _isViewingCollaborationsHub = MutableStateFlow(false)
    val isViewingCollaborationsHub: StateFlow<Boolean> = _isViewingCollaborationsHub.asStateFlow()

    private val _pendingCreatePrefill = MutableStateFlow<CreatePrefillData?>(null)
    val pendingCreatePrefill: StateFlow<CreatePrefillData?> = _pendingCreatePrefill.asStateFlow()

    private val _editingPostTarget = MutableStateFlow<Post?>(null)
    val editingPostTarget: StateFlow<Post?> = _editingPostTarget.asStateFlow()

    val tagActionError: StateFlow<String?> = repository.tagActionError

    private val _reshareTargetPost = MutableStateFlow<Post?>(null)
    val reshareTargetPost: StateFlow<Post?> = _reshareTargetPost.asStateFlow()

    private val _tagPeopleViewerPost = MutableStateFlow<Post?>(null)
    val tagPeopleViewerPost: StateFlow<Post?> = _tagPeopleViewerPost.asStateFlow()

    // Feedback, AI Assistant Triage & Privacy-First Owner AI Review
    val feedbackItems = repository.feedbackItems
    val ownerFeedbackItems = repository.ownerFeedbackItems
    val aiActivityEntries = repository.aiActivityEntries
    val aiReviewAuditLogs = repository.aiReviewAuditLogs
    val aiReviewPrivacyBoundary = repository.aiReviewPrivacyBoundary

    private val _isSubmittingFeedback = MutableStateFlow(false)
    val isSubmittingFeedback: StateFlow<Boolean> = _isSubmittingFeedback.asStateFlow()

    private val _feedbackError = MutableStateFlow<String?>(null)
    val feedbackError: StateFlow<String?> = _feedbackError.asStateFlow()

    private val _hardwareMediaCapabilities = MutableStateFlow(MediaCapabilitiesHelper.probeDeviceVideoCapabilities())
    val hardwareMediaCapabilities: StateFlow<HardwareMediaCapabilities> = _hardwareMediaCapabilities.asStateFlow()

    private val _isTourPermanentlyDismissed = MutableStateFlow(repository.isTourPermanentlyDismissed())
    val isTourPermanentlyDismissed: StateFlow<Boolean> = _isTourPermanentlyDismissed.asStateFlow()

    private val _isStoryStudioOpen = MutableStateFlow(false)
    val isStoryStudioOpen: StateFlow<Boolean> = _isStoryStudioOpen.asStateFlow()

    private val _activeStoryViewItem = MutableStateFlow<Post?>(null)
    val activeStoryViewItem: StateFlow<Post?> = _activeStoryViewItem.asStateFlow()

    private val _isCreateNoteDialogOpen = MutableStateFlow(false)
    val isCreateNoteDialogOpen: StateFlow<Boolean> = _isCreateNoteDialogOpen.asStateFlow()

    private val _selectedNoteForDetail = MutableStateFlow<SocialNote?>(null)
    val selectedNoteForDetail: StateFlow<SocialNote?> = _selectedNoteForDetail.asStateFlow()

    // --- Automatic Update Checker & Manifest (Section 6) ---
    val updateCheckResult: StateFlow<UpdateCheckResult?> = repository.updateCheckResult
    val updateManifest: StateFlow<UpdateManifest> = repository.updateManifest

    // --- Optional Community Activity Pop-ups (Section 8) ---
    val isCommunityPopupsEnabled: StateFlow<Boolean> = repository.isCommunityPopupsEnabled
    val communityPopupsFrequency: StateFlow<CommunityPopupsFrequency> = repository.communityPopupsFrequency
    val hasPromptedCommunityConsent: StateFlow<Boolean> = repository.hasPromptedCommunityConsent
    val activeCommunityPopup: StateFlow<CommunityActivityEvent?> = repository.activeCommunityPopup

    // App Settings Dialog
    private val _isAppSettingsOpen = MutableStateFlow(false)
    val isAppSettingsOpen: StateFlow<Boolean> = _isAppSettingsOpen.asStateFlow()

    // --- Unified Search & Explore State (Prompt 7) ---
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _searchResults = MutableStateFlow(SearchResults())
    val searchResults: StateFlow<SearchResults> = _searchResults.asStateFlow()

    private val _isSearching = MutableStateFlow(false)
    val isSearching: StateFlow<Boolean> = _isSearching.asStateFlow()

    private val _selectedExploreCategory = MutableStateFlow("All")
    val selectedExploreCategory: StateFlow<String> = _selectedExploreCategory.asStateFlow()

    private val _selectedExploreFilter = MutableStateFlow(ExploreFilterMode.FOR_YOU)
    val selectedExploreFilter: StateFlow<ExploreFilterMode> = _selectedExploreFilter.asStateFlow()

    private val _activeDetailPostId = MutableStateFlow<String?>(null)
    val activeDetailPostId: StateFlow<String?> = _activeDetailPostId.asStateFlow()

    private val _discoverWebInsight = MutableStateFlow(DiscoverWebInsight())
    val discoverWebInsight: StateFlow<DiscoverWebInsight> = _discoverWebInsight.asStateFlow()

    private val _creatorAssistState = MutableStateFlow(CreatorSearchAssistResult())
    val creatorAssistState: StateFlow<CreatorSearchAssistResult> = _creatorAssistState.asStateFlow()

    private val discoverInsightCache = mutableMapOf<String, DiscoverWebInsight>()
    private var discoverInsightJob: Job? = null
    private var creatorAssistJob: Job? = null

    init {
        // User Privacy Isolation for AKASH AI Conversations (Prompt 11)
        viewModelScope.launch {
            repository.currentUser.collect { user ->
                if (user.id != lastActiveAiUserId) {
                    userAiChatMap[lastActiveAiUserId] = _aiChatMessages.value
                    val userHistory = userAiChatMap[user.id]
                    if (userHistory != null) {
                        _aiChatMessages.value = userHistory
                    } else {
                        val firstName = user.name.split(" ").firstOrNull() ?: "Creator"
                        val welcomeMsg = listOf(
                            AiChatMessage(
                                id = "ai_welcome_${user.id}",
                                text = "✨ Namaste $firstName! I am **AKASH AI — Your Smart AI Companion**.\n\nI am here to help you with:\n• 🌐 **General Knowledge & Live Facts** (Google Search grounding)\n• 📖 **Homework, Math, Science & Step-by-Step Coding**\n• ✍️ **Reels Captions, Story Scripts, Summaries & Translations**\n• 🤝 **AKASH SOCIAL Creator Guidance (Fans, Friends, Streaks, VIP Star)**\n\nAsk me anything in English, Hindi, or Hinglish!",
                                isUser = false,
                                timestampText = "Just now"
                            )
                        )
                        _aiChatMessages.value = welcomeMsg
                        userAiChatMap[user.id] = welcomeMsg
                    }
                    lastActiveAiUserId = user.id
                }
            }
        }

        // Automatic Feed shimmer resolution after initial load
        viewModelScope.launch {
            delay(900)
            _isFeedLoading.value = false
        }

        // Automatic version check on app start and periodic background check while active (Section 10)
        viewModelScope.launch {
            delay(2000)
            repository.checkForUpdates(manualCheck = false)
            while (true) {
                delay(30 * 60 * 1000L) // Check every 30 minutes in background without slowing the app
                repository.checkForUpdates(manualCheck = false)
            }
        }

        // Occasional Community Activity pulses (Section 8)
        viewModelScope.launch {
            while (true) {
                delay(45000)
                if (repository.isCommunityPopupsEnabled.value &&
                    repository.communityPopupsFrequency.value != CommunityPopupsFrequency.OFF &&
                    activeCall.value == null &&
                    activeLiveStreamId.value == null
                ) {
                    repository.triggerCommunityActivityPulse()
                }
            }
        }
    }

    fun selectTab(tab: MainTab) {
        _currentTab.value = tab
    }

    fun openCreatorProfile(userId: String) {
        _viewingCreatorId.value = userId
    }

    fun closeCreatorProfile() {
        _viewingCreatorId.value = null
    }

    fun openConversationsList() {
        _isViewingConversations.value = true
    }

    fun closeConversationsList() {
        _isViewingConversations.value = false
    }

    fun openChatWith(userId: String) {
        _activeChatUserId.value = userId
        _isViewingConversations.value = true
        repository.markConversationAsRead(userId)
    }

    fun closeChat() {
        _activeChatUserId.value = null
    }

    fun openGroupChat(groupId: String) {
        _activeGroupId.value = groupId
        _isViewingConversations.value = true
        repository.markGroupAsRead(groupId)
    }

    fun closeGroupChat() {
        _activeGroupId.value = null
    }

    fun openLiveStream(streamId: String) {
        _activeLiveStreamId.value = streamId
    }

    fun getLiveStream(streamId: String) = repository.getLiveStream(streamId)

    fun closeLiveStream() {
        _activeLiveStreamId.value = null
    }

    fun openNotifications() {
        _isViewingNotifications.value = true
    }

    fun closeNotifications() {
        _isViewingNotifications.value = false
    }

    fun openAdminUpdateCenter() {
        _isViewingAdminUpdateCenter.value = true
        refreshOwnerSecurityState()
    }

    fun closeAdminUpdateCenter() {
        _isViewingAdminUpdateCenter.value = false
    }

    fun openHelpSupport() {
        _isViewingHelpSupport.value = true
    }

    fun closeHelpSupport() {
        _isViewingHelpSupport.value = false
    }

    fun openSpotlightModal(metric: SpotlightMetric? = null) {
        _spotlightFilter.value = metric
        _isViewingSpotlightModal.value = true
    }

    fun closeSpotlightModal() {
        _isViewingSpotlightModal.value = false
    }

    fun setSpotlightFilter(metric: SpotlightMetric?) {
        _spotlightFilter.value = metric
    }

    fun promptReport(type: String, id: String, title: String = "", authorId: String = "") {
        _reportingTarget.value = SafetyReportTarget(type, id, title, authorId)
    }

    fun dismissReport() {
        _reportingTarget.value = null
    }

    // Repository delegates
    fun toggleFan(userId: String) = repository.toggleFan(userId)
    fun toggleLikePost(postId: String) = repository.toggleLikePost(postId)
    fun toggleSavePost(postId: String) = repository.toggleSavePost(postId)
    fun addComment(postId: String, text: String) = repository.addComment(postId, text)
    fun togglePinComment(postId: String, commentId: String) = repository.togglePinComment(postId, commentId)

    fun createPost(
        type: PostType,
        caption: String,
        hashtags: List<String>,
        mentions: List<String>,
        mediaRes: Int? = null,
        durationSeconds: Int = 0,
        mediaUri: String? = null,
        thumbnailUri: String? = null,
        videoCropAspect: String? = null,
        trimStartMs: Long = 0L,
        trimEndMs: Long = 0L,
        privacy: PostPrivacy = PostPrivacy.PUBLIC,
        mediaUris: List<String> = emptyList(),
        invitedCollaboratorIds: List<String> = emptyList(),
        mediaTags: List<MediaTag> = emptyList(),
        resharedFromPostId: String? = null,
        reshareAttribution: ReshareAttribution? = null
    ): Post {
        val audio = _selectedAudioForPost.value
        val activeImported = videoRepository.importedVideo.value
        val finalMediaUri = mediaUri ?: mediaUris.firstOrNull() ?: activeImported?.remoteMediaUrl ?: activeImported?.localUri
        val finalThumbUri = thumbnailUri ?: activeImported?.remoteThumbnailUrl ?: activeImported?.selectedThumbnailPath
        val finalCrop = videoCropAspect ?: activeImported?.cropAspect?.name
        val finalTrimStart = if (trimStartMs > 0L) trimStartMs else (activeImported?.trimStartMs ?: 0L)
        val finalTrimEnd = if (trimEndMs > 0L) trimEndMs else (activeImported?.trimEndMs ?: 0L)
        val finalDuration = if (durationSeconds > 0) durationSeconds else {
            activeImported?.let { ((it.trimEndMs - it.trimStartMs).coerceAtLeast(1000L) / 1000L).toInt() } ?: 0
        }

        val created = repository.createPost(
            type = type,
            caption = caption,
            hashtags = hashtags,
            mentions = mentions,
            mediaRes = mediaRes,
            durationSeconds = finalDuration,
            audioTrack = audio,
            mediaUri = finalMediaUri,
            thumbnailUri = finalThumbUri,
            videoCropAspect = finalCrop,
            trimStartMs = finalTrimStart,
            trimEndMs = finalTrimEnd,
            privacy = privacy,
            mediaUris = mediaUris,
            invitedCollaboratorIds = invitedCollaboratorIds,
            mediaTags = mediaTags,
            resharedFromPostId = resharedFromPostId,
            reshareAttribution = reshareAttribution
        )
        _selectedAudioForPost.value = null
        _pendingCreatePrefill.value = null
        videoRepository.clearImportedVideo()
        _currentTab.value = MainTab.HOME
        return created
    }

    fun saveDraft(
        type: PostType,
        caption: String,
        hashtags: List<String>,
        mentions: List<String>,
        mediaRes: Int? = null,
        durationSeconds: Int = 0,
        mediaUri: String? = null,
        privacy: PostPrivacy = PostPrivacy.PUBLIC,
        mediaUris: List<String> = emptyList(),
        collaboratorUserIds: List<String> = emptyList(),
        mediaTags: List<MediaTag> = emptyList()
    ) {
        val audio = _selectedAudioForPost.value
        val activeImported = videoRepository.importedVideo.value
        val finalUri = mediaUri ?: mediaUris.firstOrNull() ?: activeImported?.remoteMediaUrl ?: activeImported?.localUri
        val draft = com.example.model.DraftPost(
            id = "draft_${System.currentTimeMillis()}",
            authorId = currentUser.value.id,
            type = type,
            caption = caption,
            hashtags = hashtags,
            mentions = mentions,
            mediaUri = finalUri,
            mediaUris = mediaUris,
            audioTrack = audio,
            privacy = privacy,
            collaboratorUserIds = collaboratorUserIds,
            mediaTags = mediaTags,
            savedAtText = "Saved Just Now"
        )
        repository.saveDraft(draft)
        _selectedAudioForPost.value = null
        _pendingCreatePrefill.value = null
        videoRepository.clearImportedVideo()
        _currentTab.value = MainTab.HOME
    }

    // --- Creator Collaboration Controls ---
    fun openCollaborationsHub() {
        _isViewingCollaborationsHub.value = true
        viewModelScope.launch {
            repository.syncCollaborationsFromBackendAsync()
        }
    }

    fun closeCollaborationsHub() {
        _isViewingCollaborationsHub.value = false
    }

    fun setCreatePrefill(prefill: CreatePrefillData?) {
        _pendingCreatePrefill.value = prefill
    }

    fun clearCreatePrefill() {
        _pendingCreatePrefill.value = null
    }

    fun openEditPost(post: Post) {
        _editingPostTarget.value = post
    }

    fun closeEditPost() {
        _editingPostTarget.value = null
    }

    fun editPost(
        postId: String,
        newCaption: String,
        newHashtags: List<String> = emptyList(),
        newMentions: List<String> = emptyList(),
        newPrivacy: PostPrivacy = PostPrivacy.PUBLIC,
        newMediaUris: List<String>? = null,
        newMediaTags: List<MediaTag>? = null
    ): Result<Post> {
        val res = repository.editPost(postId, newCaption, newHashtags, newMentions, newPrivacy, newMediaUris, newMediaTags)
        if (res.isSuccess) {
            _editingPostTarget.value = res.getOrNull()
        }
        return res
    }

    fun searchCollaboratorCandidates(query: String): List<User> = repository.searchCollaboratorCandidates(query)

    fun inviteCollaborator(contentId: String, invitedUserId: String): Result<PostCollaboration> =
        repository.inviteCollaborator(contentId, invitedUserId)

    fun respondToCollaboration(collaborationId: String, accept: Boolean): Result<PostCollaboration> =
        repository.respondToCollaboration(collaborationId, accept)

    fun cancelCollaborationInvite(collaborationId: String): Result<PostCollaboration> =
        repository.cancelCollaborationInvite(collaborationId)

    fun leaveCollaboration(collaborationId: String): Result<PostCollaboration> =
        repository.leaveCollaboration(collaborationId)

    fun getPostsForProfile(userId: String): List<Post> = repository.getPostsForProfile(userId)

    fun getCollaborationsForContent(contentId: String): List<PostCollaboration> =
        repository.getCollaborationsForContent(contentId)

    fun clearCollaborationError() = repository.clearCollaborationError()

    // --- Instant People Tagging & Reshare Controls ---
    fun buildMediaTagForUser(
        user: User,
        mediaIndex: Int = 0,
        xFraction: Float? = null,
        yFraction: Float? = null
    ): MediaTag = repository.buildMediaTagForUser(user, mediaIndex, xFraction, yFraction)

    fun updatePostTags(contentId: String, newTags: List<MediaTag>): Result<Post> {
        val res = repository.updatePostTags(contentId, newTags)
        if (res.isSuccess) {
            val updated = res.getOrNull()
            if (_tagPeopleViewerPost.value?.id == contentId) _tagPeopleViewerPost.value = updated
            if (_editingPostTarget.value?.id == contentId) _editingPostTarget.value = updated
            if (_activeStoryViewItem.value?.id == contentId) _activeStoryViewItem.value = updated
        }
        return res
    }

    fun removeMyTag(contentId: String, targetUserId: String = currentUser.value.id): Result<Post> {
        val res = repository.removeMyTag(contentId, targetUserId)
        if (res.isSuccess) {
            val updated = res.getOrNull()
            if (_tagPeopleViewerPost.value?.id == contentId) _tagPeopleViewerPost.value = updated
            if (_activeStoryViewItem.value?.id == contentId) _activeStoryViewItem.value = updated
        }
        return res
    }

    fun getTaggedPostsForProfile(userId: String): List<Post> = repository.getTaggedPostsForProfile(userId)

    fun canResharePost(source: Post): Result<Unit> = repository.canResharePost(source)

    fun openReshareSheet(post: Post) {
        repository.clearTagActionError()
        _reshareTargetPost.value = post
    }

    fun closeReshareSheet() {
        repository.clearTagActionError()
        _reshareTargetPost.value = null
    }

    fun openTagPeopleViewer(post: Post) {
        _tagPeopleViewerPost.value = post
    }

    fun closeTagPeopleViewer() {
        _tagPeopleViewerPost.value = null
    }

    fun resharePostToStory(
        sourcePostId: String,
        caption: String = "",
        audience: StoryAudience = StoryAudience.FANS_FRIENDS
    ): Result<Post> {
        val res = repository.resharePostToStory(sourcePostId, caption, audience)
        if (res.isSuccess) {
            _reshareTargetPost.value = null
            _tagPeopleViewerPost.value = null
        }
        return res
    }

    fun resharePostToFeed(
        sourcePostId: String,
        caption: String = "",
        privacy: PostPrivacy = PostPrivacy.PUBLIC
    ): Result<Post> {
        val res = repository.resharePostToFeed(sourcePostId, caption, privacy)
        if (res.isSuccess) {
            _reshareTargetPost.value = null
            _tagPeopleViewerPost.value = null
            _currentTab.value = MainTab.HOME
        }
        return res
    }

    fun clearTagActionError() = repository.clearTagActionError()

    fun isRegisteredNonGuestUser(): Boolean = repository.isRegisteredNonGuestUser()

    fun claimTaskReward(taskId: String) = repository.claimTaskReward(taskId)
    fun claimAchievementReward(achId: String) = repository.claimAchievementReward(achId)
    fun claimLaunchVipStar() = repository.claimLaunchVipStar()
    fun renewVipStar() = repository.renewVipStar()
    fun activatePaidPremium(durationDays: Int = 30) = repository.activatePaidPremium(durationDays)

    fun toggleBadgeVisibility(badgeId: String, isVisible: Boolean) {
        val currentHidden = currentUser.value.hiddenBadgeIds.toMutableList()
        if (isVisible) {
            currentHidden.remove(badgeId)
        } else {
            if (badgeId !in currentHidden) {
                currentHidden.add(badgeId)
            }
        }
        repository.updateBadgeVisibility(currentHidden)
    }

    fun getUserById(userId: String): User? = repository.getUserById(userId)

    fun searchUsers(query: String): List<User> = repository.searchUsers(query)

    fun sendMessage(
        partnerId: String,
        text: String,
        sharedPostId: String? = null,
        mediaUrl: String? = null,
        mediaType: String? = null
    ) = repository.sendMessage(partnerId, text, sharedPostId, mediaUrl, mediaType)

    fun markConversationAsRead(partnerId: String) =
        repository.markConversationAsRead(partnerId)

    fun retryFailedMessage(partnerId: String, messageId: String) =
        repository.retryFailedMessage(partnerId, messageId)

    fun createGroupChat(
        name: String,
        description: String = "",
        iconEmoji: String = "👥",
        memberIds: List<String> = emptyList(),
        avatarUrl: String? = null
    ) = repository.createGroupChat(name, description, iconEmoji, memberIds, avatarUrl)

    fun updateGroupChatDetails(groupId: String, name: String? = null, avatarUrl: String? = null) =
        repository.updateGroupChatDetails(groupId, name, avatarUrl)

    fun sendGroupMessage(
        groupId: String,
        text: String,
        mediaUrl: String? = null,
        mediaType: String? = null,
        sharedPostId: String? = null
    ) = repository.sendGroupMessage(groupId, text, mediaUrl, mediaType, sharedPostId)

    suspend fun uploadPickedMedia(uri: Uri, kind: String = "chat"): Result<Pair<String, String>> {
        return videoRepository.uploadUriMedia(uri, currentUser.value.id, kind)
    }

    fun sharePostToFriend(friendId: String, postId: String, note: String = "") {
        val defaultNote = if (note.isNotBlank()) note else "Shared a post on AKASH SOCIAL"
        repository.sendMessage(friendId, text = defaultNote, sharedPostId = postId)
        repository.sharePost(postId)
    }

    fun sharePostToGroup(groupId: String, postId: String, note: String = "") {
        val defaultNote = if (note.isNotBlank()) note else "Shared a post on AKASH SOCIAL"
        repository.sendGroupMessage(groupId, text = defaultNote, sharedPostId = postId)
        repository.sharePost(postId)
    }

    fun isCloseFriend(userId: String): Boolean = repository.isCloseFriend(userId)

    fun toggleCloseFriend(userId: String): Result<Boolean> = repository.toggleCloseFriend(userId)

    fun canViewerSeePost(post: Post): Boolean = repository.canViewerSeePost(currentUser.value.id, post)

    fun addGroupMember(groupId: String, targetUserId: String) =
        repository.addGroupMember(groupId, targetUserId)

    fun removeGroupMember(groupId: String, targetUserId: String) =
        repository.removeGroupMember(groupId, targetUserId)

    fun leaveGroup(groupId: String) =
        repository.leaveGroup(groupId)

    fun getGroupMessages(groupId: String) =
        repository.getGroupMessages(groupId)

    fun startCall(partner: User, type: CallType) = repository.startCall(partner, type)
    fun answerCall() = repository.answerCall()
    fun declineCall() = repository.declineCall()
    fun endCall() = repository.endCall()
    fun setCallPermissionDenied(permission: String) = repository.setCallPermissionDenied(permission)
    fun toggleMute() = repository.toggleMute()
    fun toggleSpeaker() = repository.toggleSpeaker()
    fun toggleCamera() = repository.toggleCamera()
    fun flipCamera() = repository.flipCamera()

    fun sendLiveComment(streamId: String, text: String) = repository.sendLiveComment(streamId, text)
    fun sendLiveSpark(streamId: String) = repository.sendLiveSpark(streamId)
    fun startOwnLiveStream(title: String) {
        val stream = repository.startOwnLiveStream(title)
        _activeLiveStreamId.value = stream.id
    }
    fun endLiveStream(streamId: String) {
        repository.endLiveStream(streamId)
        if (_activeLiveStreamId.value == streamId) {
            _activeLiveStreamId.value = null
        }
    }
    fun joinLiveStream(streamId: String) = repository.joinLiveStream(streamId)
    fun leaveLiveStream(streamId: String) = repository.leaveLiveStream(streamId)
    fun deleteLiveMessage(streamId: String, messageId: String) = repository.deleteLiveMessage(streamId, messageId)
    fun setLivePinnedAnnouncement(streamId: String, announcement: String?) = repository.setLivePinnedAnnouncement(streamId, announcement)
    fun toggleLiveChatMute(streamId: String) = repository.toggleLiveChatMute(streamId)

    // Moderator & Owner Dashboard Controls & Security
    fun refreshOwnerSecurityState() {
        repository.isOwnerPasswordConfigured()
        if (!repository.isOwnerAccount()) return
        viewModelScope.launch {
            sponsoredAdsRepository.refreshOwnerAuthStatus()
        }
    }

    fun setupOwnerControlPassword(
        newPassword: String,
        confirmPassword: String,
        onResult: (Result<Unit>) -> Unit
    ) {
        if (!repository.isOwnerAccount()) {
            onResult(Result.failure(SecurityException("Only the verified Owner account can set the Owner password.")))
            return
        }
        val clean = newPassword.trim()
        val cleanConfirm = confirmPassword.trim()
        if (clean.length < 6) {
            onResult(Result.failure(IllegalArgumentException("Password must be at least 6 characters.")))
            return
        }
        if (clean != cleanConfirm) {
            onResult(Result.failure(IllegalArgumentException("Passwords do not match.")))
            return
        }
        val uid = currentUser.value.id
        viewModelScope.launch {
            val statusRes = sponsoredAdsRepository.refreshOwnerAuthStatus()
            val status = statusRes.getOrNull()
            if (status != null && status.isConfigured) {
                onResult(Result.failure(IllegalStateException("An Owner password is already configured on the server. Unlock with your password or use Authorized Recovery.")))
                return@launch
            }
            if (status != null) {
                val setupRes = sponsoredAdsRepository.setupOwnerPasskey(uid, clean, cleanConfirm)
                if (setupRes.isFailure) {
                    onResult(Result.failure(setupRes.exceptionOrNull() ?: IllegalStateException("Owner setup failed.")))
                    return@launch
                }
                repository.clearLocalOwnerPasswordAfterVerifiedRecovery()
                repository.setOwnerAuthToken(sponsoredAdsRepository.getOwnerAuthToken(), clean)
                sponsoredAdsRepository.refreshAdminCampaigns(uid)
                repository.refreshOwnerFeedbackFromBackend()
                repository.fetchOwnerAiActivityReview()
                onResult(Result.success(Unit))
            } else {
                // Backend unreachable: fall back to strict local PBKDF2 first-time setup only if unset locally
                val localRes = repository.setupOwnerControlPassword(clean, cleanConfirm)
                onResult(localRes)
            }
        }
    }

    fun unlockOwnerControlPanel(
        passcode: String,
        onResult: (Result<Unit>) -> Unit
    ) {
        if (!repository.isOwnerAccount()) {
            onResult(Result.failure(SecurityException("Access Denied: Verified Owner account required.")))
            return
        }
        val clean = passcode.trim()
        if (clean.isEmpty()) {
            onResult(Result.failure(IllegalArgumentException("Enter your Owner Control Panel password.")))
            return
        }
        val uid = currentUser.value.id
        viewModelScope.launch {
            val loginRes = sponsoredAdsRepository.loginOwnerPasskey(uid, clean)
            val backendReachable = sponsoredAdsRepository.ownerAuthState.value.backendReachable
            if (loginRes.isSuccess) {
                repository.setOwnerAuthToken(sponsoredAdsRepository.getOwnerAuthToken(), clean)
                sponsoredAdsRepository.refreshAdminCampaigns(uid)
                repository.refreshOwnerFeedbackFromBackend()
                repository.fetchOwnerAiActivityReview()
                onResult(Result.success(Unit))
            } else if (backendReachable) {
                onResult(Result.failure(loginRes.exceptionOrNull() ?: IllegalStateException("Incorrect Owner password.")))
            } else {
                val ok = repository.authenticateModerator(clean)
                if (ok) {
                    onResult(Result.success(Unit))
                } else {
                    onResult(Result.failure(IllegalStateException("Incorrect Owner password.")))
                }
            }
        }
    }

    fun resetOwnerControlPassword(
        recoverySecret: String,
        onResult: (Result<Unit>) -> Unit
    ) {
        if (!repository.isOwnerAccount()) {
            onResult(Result.failure(SecurityException("Only the verified Owner account can perform password recovery.")))
            return
        }
        val uid = currentUser.value.id
        viewModelScope.launch {
            val resetRes = sponsoredAdsRepository.resetOwnerPasskey(uid, recoverySecret.trim())
            if (resetRes.isSuccess) {
                repository.clearLocalOwnerPasswordAfterVerifiedRecovery()
                sponsoredAdsRepository.refreshOwnerAuthStatus()
                onResult(Result.success(Unit))
            } else {
                onResult(Result.failure(resetRes.exceptionOrNull() ?: IllegalStateException("Owner recovery authorization failed.")))
            }
        }
    }

    fun changeOwnerControlPassword(
        currentPassword: String,
        newPassword: String,
        confirmPassword: String,
        onResult: (Result<Unit>) -> Unit
    ) {
        if (!repository.isOwnerAccount()) {
            onResult(Result.failure(SecurityException("Only the verified Owner account can change this password.")))
            return
        }
        val cleanCur = currentPassword.trim()
        val cleanNew = newPassword.trim()
        val cleanConfirm = confirmPassword.trim()
        if (cleanNew.length < 6) {
            onResult(Result.failure(IllegalArgumentException("New password must be at least 6 characters.")))
            return
        }
        if (cleanNew != cleanConfirm) {
            onResult(Result.failure(IllegalArgumentException("New passwords do not match.")))
            return
        }
        if (cleanNew == cleanCur) {
            onResult(Result.failure(IllegalArgumentException("New password must differ from current password.")))
            return
        }
        val uid = currentUser.value.id
        viewModelScope.launch {
            val status = sponsoredAdsRepository.refreshOwnerAuthStatus().getOrNull()
            if (status != null && status.isConfigured) {
                if (sponsoredAdsRepository.getOwnerAuthToken().isNullOrBlank()) {
                    val loginAttempt = sponsoredAdsRepository.loginOwnerPasskey(uid, cleanCur)
                    if (loginAttempt.isFailure) {
                        onResult(Result.failure(loginAttempt.exceptionOrNull() ?: IllegalArgumentException("Current Owner password is incorrect.")))
                        return@launch
                    }
                }
                val chRes = sponsoredAdsRepository.changeOwnerPasskey(uid, cleanCur, cleanNew, cleanConfirm)
                if (chRes.isSuccess) {
                    repository.setOwnerAuthToken(sponsoredAdsRepository.getOwnerAuthToken(), cleanNew)
                    onResult(Result.success(Unit))
                } else {
                    onResult(Result.failure(chRes.exceptionOrNull() ?: IllegalStateException("Failed to change Owner password.")))
                }
            } else {
                val localRes = repository.changeOwnerControlPassword(cleanCur, cleanNew, cleanConfirm)
                onResult(localRes)
            }
        }
    }

    fun authenticateModerator(passcode: String): Boolean {
        val ok = repository.authenticateModerator(passcode)
        if (repository.isOwnerAccount() && passcode.isNotBlank()) {
            viewModelScope.launch {
                val statusRes = sponsoredAdsRepository.refreshOwnerAuthStatus().getOrNull()
                val authRes = if (statusRes?.requiresSetup == true) {
                    sponsoredAdsRepository.setupOwnerPasskey(currentUser.value.id, passcode)
                } else {
                    sponsoredAdsRepository.loginOwnerPasskey(currentUser.value.id, passcode)
                }
                if (authRes.isSuccess) {
                    repository.setOwnerAuthToken(sponsoredAdsRepository.getOwnerAuthToken(), passcode)
                    sponsoredAdsRepository.refreshAdminCampaigns(currentUser.value.id)
                    repository.refreshOwnerFeedbackFromBackend()
                    repository.fetchOwnerAiActivityReview()
                }
            }
        }
        return ok
    }

    fun lockModeratorSession() {
        repository.lockModeratorSession()
        repository.setOwnerAuthToken(null)
        sponsoredAdsRepository.lockOwnerSession()
    }
    fun updateUserStats(
        userId: String,
        fans: Int?,
        friends: Int?,
        reach: Long?,
        streak: Int?,
        missions: Int?,
        likes: Int? = null,
        shares: Int? = null,
        comments: Int? = null
    ) = repository.updateUserStats(userId, fans, friends, reach, streak, missions, likes, shares, comments)
    fun toggleUserVipStar(userId: String) = repository.toggleUserVipStar(userId)
    fun toggleUserCreator(userId: String) = repository.toggleUserCreator(userId)
    fun toggleUserModerator(userId: String) = repository.toggleUserModerator(userId)
    fun toggleUserVerification(userId: String) = repository.toggleUserVerification(userId)
    val partnerTypingMap: StateFlow<Map<String, Boolean>> = repository.partnerTypingMap

    fun sendTypingStatus(partnerId: String, isTyping: Boolean) {
        repository.sendTypingStatus(partnerId, isTyping)
    }

    fun syncPartnerTyping(partnerId: String) {
        repository.syncPartnerTyping(partnerId)
    }

    fun updateUserProfile(
        name: String,
        username: String,
        bio: String,
        avatarUri: String? = null,
        removeAvatar: Boolean = false,
        socialLinks: SocialLinksAndContact? = null,
        favouriteSong: AudioTrack? = null,
        removeFavouriteSong: Boolean = false
    ) = repository.updateUserProfile(name, username, bio, avatarUri, removeAvatar, socialLinks, favouriteSong, removeFavouriteSong)

    fun setFavouriteSong(track: AudioTrack) = repository.setFavouriteSong(track)
    fun removeFavouriteSong() = repository.removeFavouriteSong()

    fun openStoryStudio() {
        _isStoryStudioOpen.value = true
    }

    fun closeStoryStudio() {
        _isStoryStudioOpen.value = false
    }

    fun openStoryViewer(story: Post) {
        _activeStoryViewItem.value = story
        repository.recordStoryView(story.id)
    }

    fun closeStoryViewer() {
        _activeStoryViewItem.value = null
    }

    fun openCreateNoteDialog() {
        _isCreateNoteDialogOpen.value = true
    }

    fun closeCreateNoteDialog() {
        _isCreateNoteDialogOpen.value = false
    }

    fun openNoteDetail(note: SocialNote) {
        _selectedNoteForDetail.value = note
    }

    fun closeNoteDetail() {
        _selectedNoteForDetail.value = null
    }

    fun publishNote(text: String, musicTrack: AudioTrack? = null, audience: NoteAudience = NoteAudience.FANS_FRIENDS): Result<SocialNote> {
        val res = repository.publishNote(text, musicTrack, audience)
        if (res.isSuccess) {
            _isCreateNoteDialogOpen.value = false
        }
        return res
    }

    fun deleteNote(noteId: String) {
        repository.deleteNote(noteId)
        if (_selectedNoteForDetail.value?.id == noteId) {
            _selectedNoteForDetail.value = null
        }
    }

    fun createStory(
        caption: String,
        mediaUri: String? = null,
        mediaRes: Int? = null,
        durationSeconds: Int = 15,
        audioTrack: AudioTrack? = null,
        audience: StoryAudience = StoryAudience.FANS_FRIENDS,
        textOverlays: List<StoryTextOverlay> = emptyList(),
        musicVolume: Float = 1.0f,
        originalAudioVolume: Float = 1.0f,
        isOriginalMuted: Boolean = false,
        mediaUris: List<String> = emptyList(),
        invitedCollaboratorIds: List<String> = emptyList(),
        mediaTags: List<MediaTag> = emptyList(),
        resharedFromPostId: String? = null,
        reshareAttribution: ReshareAttribution? = null
    ): Post {
        val s = repository.createStory(
            caption = caption,
            mediaUri = mediaUri,
            mediaRes = mediaRes,
            durationSeconds = durationSeconds,
            audioTrack = audioTrack,
            audience = audience,
            textOverlays = textOverlays,
            musicVolume = musicVolume,
            originalAudioVolume = originalAudioVolume,
            isOriginalMuted = isOriginalMuted,
            mediaUris = mediaUris,
            invitedCollaboratorIds = invitedCollaboratorIds,
            mediaTags = mediaTags,
            resharedFromPostId = resharedFromPostId,
            reshareAttribution = reshareAttribution
        )
        _isStoryStudioOpen.value = false
        return s
    }

    fun deleteStory(storyId: String) {
        repository.deleteStory(storyId)
        if (_activeStoryViewItem.value?.id == storyId) {
            _activeStoryViewItem.value = null
        }
    }

    fun recordStoryView(storyId: String) = repository.recordStoryView(storyId)
    fun toggleUserBlock(userId: String) = repository.toggleUserBlock(userId)
    fun resetUserData(userId: String) = repository.resetUserData(userId)
    fun deletePost(postId: String) = repository.deletePost(postId)
    fun togglePinPost(postId: String) = repository.togglePinPost(postId)
    fun deleteComment(postId: String, commentId: String) = repository.deleteComment(postId, commentId)
    fun updatePostStats(postId: String, likes: Int, comments: Int, shares: Int, reposts: Int) =
        repository.updatePostStats(postId, likes, comments, shares, reposts)
    fun moderateLiveChat(streamId: String, action: String, messageId: String? = null) =
        repository.moderateLiveChat(streamId, action, messageId)
    fun dismissReport(reportId: String) = repository.dismissReport(reportId)
    fun resolveReport(reportId: String, actionTaken: String) = repository.resolveReport(reportId, actionTaken)
    fun repostPost(postId: String) = repository.repostPost(postId)
    fun sharePost(postId: String) = repository.sharePost(postId)

    fun toggleApproveAdminUpdate(updateId: String) = repository.toggleApproveAdminUpdate(updateId)
    fun blockUser(userId: String) = repository.blockUser(userId)
    fun unblockUser(userId: String) = repository.unblockUser(userId)
    fun muteUser(userId: String) = repository.muteUser(userId)
    fun unmuteUser(userId: String) = repository.unmuteUser(userId)
    fun restrictUser(userId: String) = repository.restrictUser(userId)
    fun unrestrictUser(userId: String) = repository.unrestrictUser(userId)
    fun updatePrivacySettings(settings: UserPrivacySettings) = repository.updatePrivacySettings(settings)

    fun submitReport(reason: String, details: String = "") {
        val target = _reportingTarget.value ?: return
        val res = when (target.type.uppercase()) {
            "PROFILE", "USER" -> repository.reportUser(target.id, reason, details)
            "POST" -> repository.reportPost(target.id, reason, details)
            "REEL" -> repository.reportReel(target.id, reason, details)
            "COMMENT" -> repository.reportComment(target.id, target.title, reason, details, target.authorId)
            "MESSAGE" -> repository.reportMessage(target.id, target.title, reason, details, target.authorId)
            else -> repository.reportTarget(target.type, target.id, target.title, reason, details, target.authorId)
        }
        _reportingTarget.value = null
        if (res.isSuccess) {
            _reportConfirmationMessage.value = res.getOrNull() ?: "Report submitted successfully."
        } else {
            _reportErrorMessage.value = res.exceptionOrNull()?.message ?: "Unable to submit report."
        }
    }

    fun reportTarget(reason: String) {
        submitReport(reason, "")
    }

    fun clearReportConfirmation() {
        _reportConfirmationMessage.value = null
    }

    fun clearReportError() {
        _reportErrorMessage.value = null
    }

    fun openContactSupport(context: Context) = repository.openContactSupport(context)

    // Music & Audio Actions
    fun openAudioPicker() {
        _isAudioPickerOpen.value = true
    }

    fun closeAudioPicker() {
        _isAudioPickerOpen.value = false
        musicRepository.stopAudio()
    }

    fun selectAudioForPost(track: AudioTrack) {
        _selectedAudioForPost.value = track
        _isAudioPickerOpen.value = false
        musicRepository.stopAudio()
    }

    fun removeAudioFromPost() {
        _selectedAudioForPost.value = null
    }

    fun toggleAudioPlay(trackId: String, context: Context? = null) {
        musicRepository.togglePlay(trackId, context)
    }

    fun searchAudio(query: String, category: String? = null) {
        musicRepository.filterTracks(query, category)
    }

    fun importLocalAudio(uri: Uri, context: Context): Result<AudioTrack> {
        return musicRepository.importLocalAudioTrack(uri, context)
    }

    fun deleteLocalAudio(trackId: String) {
        musicRepository.deleteLocalTrack(trackId)
    }

    fun seekAudio(positionMs: Int) {
        musicRepository.seekTo(positionMs)
    }

    fun setAudioVolume(vol: Float) {
        musicRepository.setVolume(vol)
    }

    fun toggleAudioMute() {
        musicRepository.toggleMute()
    }

    fun setAudioTrimRange(startMs: Int, endMs: Int) {
        musicRepository.setTrimRange(startMs, endMs)
    }

    fun setAudioEffect(effect: String) {
        musicRepository.setAudioEffect(effect)
    }

    fun previewTrimmedAudio(track: AudioTrack, startMs: Int, endMs: Int, context: Context) {
        musicRepository.previewTrimmedAudio(track, startMs, endMs, context)
    }

    fun openSpotifyTrack(context: Context, track: AudioTrack) {
        musicRepository.openSpotifyTrack(context, track)
    }

    fun clearAudioError() {
        musicRepository.clearPlaybackError()
    }

    // AKASH AI Assistant Actions
    fun openAiHelp() {
        _isAiHelpOpen.value = true
    }

    fun closeAiHelp() {
        _isAiHelpOpen.value = false
    }

    fun toggleAiMaximize() {
        _isAiMaximized.value = !_isAiMaximized.value
    }

    fun setAiMaximized(max: Boolean) {
        _isAiMaximized.value = max
    }

    fun setGroundingEnabled(enabled: Boolean) {
        _isGroundingEnabled.value = enabled
    }

    fun sendAiQuestion(question: String) {
        val q = question.trim()
        if (q.isBlank()) return
        if (_isAiThinking.value) return // Prevent accidental duplicate in-flight requests

        val userMsg = AiChatMessage(
            id = "user_${System.currentTimeMillis()}",
            text = q,
            isUser = true,
            timestampText = "Just now"
        )
        val historyToSend = _aiChatMessages.value
        _aiChatMessages.value = _aiChatMessages.value + userMsg
        _isAiThinking.value = true

        viewModelScope.launch {
            val me = repository.currentUser.value
            val result = geminiService.askAssistant(
                userMessage = q,
                history = historyToSend,
                useGrounding = _isGroundingEnabled.value,
                userId = me.id,
                username = me.displayUsername
            )
            _isAiThinking.value = false
            val aiMsg = AiChatMessage(
                id = "ai_${System.currentTimeMillis()}",
                text = result.text,
                isUser = false,
                timestampText = "Just now",
                sources = result.sources,
                isGrounded = result.isGrounded,
                searchQueries = result.searchQueries,
                isError = result.isError,
                canRetry = result.isError,
                failedQuery = if (result.isError) q else null
            )
            _aiChatMessages.value = _aiChatMessages.value + aiMsg
            userAiChatMap[repository.currentUser.value.id] = _aiChatMessages.value
            if (!result.isError) {
                repository.logAiActivityToBackend(
                    source = "AI_CHAT",
                    promptText = q,
                    responseText = result.text,
                    isGrounded = result.isGrounded
                )
            }
        }
    }

    fun retryAiQuestion(failedQuery: String) {
        if (_isAiThinking.value) return
        _aiChatMessages.value = _aiChatMessages.value.filterNot { it.failedQuery == failedQuery }
        sendAiQuestion(failedQuery)
    }

    fun clearAiChat() {
        val user = repository.currentUser.value
        val firstName = user.name.split(" ").firstOrNull() ?: "Creator"
        val resetMessages = listOf(
            AiChatMessage(
                id = "ai_welcome_${System.currentTimeMillis()}",
                text = "✨ Chat reset! I am **AKASH AI — Your Smart AI Companion**.\n\nWhat topic, question, or creative idea would you like to explore today, $firstName?",
                isUser = false,
                timestampText = "Just now"
            )
        )
        _aiChatMessages.value = resetMessages
        userAiChatMap[user.id] = resetMessages
    }

    // --- Onboarding & Auth Actions (Requirement 3, 5, 6) ---

    fun completeOnboarding() {
        repository.setOnboardingCompleted(true)
        _isOnboardingActive.value = false
    }

    fun loginWithGoogle(accountName: String?, email: String?) {
        repository.loginWithGoogle(accountName, email)
        _isOnboardingActive.value = false
    }

    fun loginWithPhone(phoneNumber: String, otp: String) {
        repository.loginWithPhone(phoneNumber, otp)
        _isOnboardingActive.value = false
    }

    fun loginWithFacebook(accountName: String?) {
        repository.loginWithFacebook(accountName)
        _isOnboardingActive.value = false
    }

    fun exploreAsGuest(customUsername: String? = null, customName: String? = null) {
        repository.exploreAsGuest(customUsername, customName)
        _isOnboardingActive.value = false
    }

    fun linkGuestAccount(provider: String, identifier: String) {
        repository.linkGuestAccount(provider, identifier)
    }

    fun openCategoriesScreen() {
        _isViewingCategories.value = true
    }

    fun closeCategoriesScreen() {
        _isViewingCategories.value = false
    }

    fun saveCategories(categories: List<String>) {
        repository.updateUserCategories(categories)
        _isViewingCategories.value = false
    }

    fun setReelsMode(isReels: Boolean) {
        _isReelsMode.value = isReels
    }

    // Activity tracking & milestone checks (Requirements 8, 9, 10)
    fun recordContentView(postId: String) {
        repository.recordContentView(postId)
    }

    fun markNotificationAsRead(notifId: String) {
        repository.markNotificationAsRead(notifId)
    }

    fun markAllNotificationsRead() {
        repository.markAllNotificationsRead()
    }

    fun clearAllNotifications() {
        repository.clearAllNotifications()
    }

    fun updateNotificationPreferences(prefs: NotificationPreferences) {
        repository.updateNotificationPreferences(prefs)
    }

    fun addCommentReply(postId: String, commentId: String, text: String) {
        repository.addCommentReply(postId, commentId, text)
    }

    // --- Account Switching & Creation ---
    fun openAccountSwitcher() {
        _isAccountSwitcherOpen.value = true
    }

    fun closeAccountSwitcher() {
        _isAccountSwitcherOpen.value = false
    }

    fun openCreateAccount() {
        _isCreateAccountOpen.value = true
    }

    fun closeCreateAccount() {
        _isCreateAccountOpen.value = false
    }

    fun switchAccount(userId: String) {
        viewModelScope.launch {
            _isProfileLoading.value = true
            repository.switchAccount(userId)
            delay(500)
            _isProfileLoading.value = false
        }
    }

    fun createNewAccount(name: String, username: String, bio: String, isCreator: Boolean) {
        viewModelScope.launch {
            _isProfileLoading.value = true
            repository.createAccount(name, username, bio, isCreator)
            delay(500)
            _isProfileLoading.value = false
        }
    }

    // --- Shimmer Refresh & Multi-Device Sync Triggers ---
    fun refreshFeed() {
        viewModelScope.launch {
            _isFeedLoading.value = true
            try {
                repository.connectSignalingIfSignedIn(forceReconnect = false)
                repository.syncFromBackendAsync()
            } finally {
                _isFeedLoading.value = false
            }
        }
    }

    fun syncBackendNow(onComplete: ((Result<Unit>) -> Unit)? = null) {
        viewModelScope.launch {
            val result = repository.syncFromBackendAsync()
            onComplete?.invoke(result)
        }
    }

    fun reconnectSignalingAndSync(onComplete: ((Result<Unit>) -> Unit)? = null) {
        viewModelScope.launch {
            repository.connectSignalingIfSignedIn(forceReconnect = true)
            val result = repository.syncFromBackendAsync()
            onComplete?.invoke(result)
        }
    }

    fun refreshProfile() {
        viewModelScope.launch {
            _isProfileLoading.value = true
            try {
                repository.syncFromBackendAsync()
            } finally {
                _isProfileLoading.value = false
            }
        }
    }

    // --- Update Checker Actions (Section 6) ---
    fun checkForUpdates(manualCheck: Boolean = false) {
        viewModelScope.launch {
            repository.checkForUpdates(manualCheck = manualCheck)
        }
    }

    fun dismissUpdateLater() {
        repository.dismissUpdateLater()
    }

    fun clearUpdateCheckResult() {
        repository.clearUpdateCheckResult()
    }

    fun updateOwnerReleaseManifest(newManifest: UpdateManifest, markPublished: Boolean = true): Result<Unit> {
        return repository.updateOwnerReleaseManifest(newManifest, markPublished)
    }

    // --- Community Pop-ups Actions (Section 8) ---
    fun setCommunityPopupsConsent(enabled: Boolean, frequency: CommunityPopupsFrequency = CommunityPopupsFrequency.NORMAL) {
        repository.setCommunityPopupsConsent(enabled, frequency)
    }

    fun dismissActiveCommunityPopup() {
        repository.dismissActiveCommunityPopup()
    }

    // --- App Settings Dialog Controls ---
    fun openAppSettings() {
        _isAppSettingsOpen.value = true
    }

    fun closeAppSettings() {
        _isAppSettingsOpen.value = false
    }

    // --- Authentication Actions (Section 2, 3, 4) ---
    fun loginWithUsernameAndPassword(username: String, password: String, rememberMe: Boolean = true): Result<User> {
        val result = repository.loginWithUsernameAndPassword(username, password, rememberMe)
        if (result.isSuccess) {
            _isOnboardingActive.value = false
        }
        return result
    }

    suspend fun loginWithUsernameAndPasswordAsync(
        username: String,
        password: String,
        rememberMe: Boolean = true
    ): Result<User> {
        val result = repository.loginWithUsernameAndPasswordAsync(username, password, rememberMe)
        if (result.isSuccess) {
            _isOnboardingActive.value = false
        }
        return result
    }

    fun registerWithUsernameAndPassword(
        username: String,
        password: String,
        selectedCategories: List<String> = emptyList()
    ): Result<User> {
        val result = repository.registerWithUsernameAndPassword(username, password, selectedCategories)
        if (result.isSuccess) {
            _isOnboardingActive.value = false
            if (!repository.hasCompletedTour() && !repository.isTourPermanentlyDismissed()) {
                _isFirstTimeTourVisible.value = true
            }
        }
        return result
    }

    suspend fun registerWithUsernameAndPasswordAsync(
        username: String,
        password: String,
        selectedCategories: List<String> = emptyList()
    ): Result<User> {
        val result = repository.registerWithUsernameAndPasswordAsync(username, password, selectedCategories)
        if (result.isSuccess) {
            _isOnboardingActive.value = false
            if (!repository.hasCompletedTour() && !repository.isTourPermanentlyDismissed()) {
                _isFirstTimeTourVisible.value = true
            }
        }
        return result
    }

    fun openFirstTimeTour() {
        _isFirstTimeTourVisible.value = true
    }

    fun dismissFirstTimeTour(dontShowAgain: Boolean = false) {
        repository.setTourCompleted(true)
        if (dontShowAgain) {
            repository.setTourPermanentlyDismissed(true)
            _isTourPermanentlyDismissed.value = true
        }
        _isFirstTimeTourVisible.value = false
    }

    fun hasCompletedTour(): Boolean {
        return repository.hasCompletedTour()
    }

    fun getTourProgressStep(): Int = repository.getTourProgressStep()

    fun setTourProgressStep(step: Int) = repository.setTourProgressStep(step)

    fun isUsernameAvailable(username: String): Boolean {
        return repository.isUsernameAvailable(username)
    }

    fun getRememberedUsername(): String? {
        return repository.getRememberedUsername()
    }

    fun logout() {
        repository.logout()
        _isOnboardingActive.value = true
    }

    fun deleteAccount(userId: String): Boolean {
        val success = repository.deleteAccount(userId)
        if (success && currentUser.value.id == userId) {
            _isOnboardingActive.value = true
        }
        return success
    }

    fun openLogin() {
        _isOnboardingActive.value = true
    }

    // --- Creator Search & Mentions ---
    fun searchCreators(query: String): List<User> = repository.searchCreators(query)

    fun getMentionSuggestions(query: String): List<User> {
        return repository.searchCreators(query).filter { repository.isUserAuthorizedForMention(it) }
    }

    fun resolveCreatorByUsername(username: String): User? = repository.resolveCreatorByUsername(username)

    fun openCreatorProfileByUsername(username: String) {
        val creator = repository.resolveCreatorByUsername(username)
        if (creator != null) {
            if (creator.id == currentUser.value.id) {
                closeCreatorProfile()
                selectTab(MainTab.PROFILE)
            } else {
                openCreatorProfile(creator.id)
            }
        }
    }

    // --- Search & Explore Actions (Prompt 7 + Google Search Grounding) ---
    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
        discoverInsightJob?.cancel()
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            _searchResults.value = SearchResults(query = "")
            _discoverWebInsight.value = DiscoverWebInsight()
            _isSearching.value = false
            return
        }
        _isSearching.value = true
        repository.searchCreators(query, triggerBackendFetch = true)
        val results = repository.searchAll(query)
        _searchResults.value = results
        _isSearching.value = false

        if (trimmed.length < 2) {
            _discoverWebInsight.value = DiscoverWebInsight()
            return
        }

        val cacheKey = trimmed.lowercase()
        val cached = discoverInsightCache[cacheKey]
        if (cached != null) {
            _discoverWebInsight.value = cached
            return
        }

        _discoverWebInsight.value = DiscoverWebInsight(query = trimmed, isLoading = true)
        discoverInsightJob = viewModelScope.launch {
            delay(550)
            val me = repository.currentUser.value
            val insight = geminiService.fetchDiscoverWebInsight(
                query = trimmed,
                userId = me.id,
                username = me.displayUsername
            )
            if (insight.summary.isNotBlank()) {
                discoverInsightCache[cacheKey] = insight
            }
            if (_searchQuery.value.trim().equals(trimmed, ignoreCase = true)) {
                _discoverWebInsight.value = insight
            }
        }
    }

    fun retryDiscoverWebInsight(query: String = _searchQuery.value) {
        val trimmed = query.trim()
        if (trimmed.length < 2) return
        discoverInsightCache.remove(trimmed.lowercase())
        discoverInsightJob?.cancel()
        _discoverWebInsight.value = DiscoverWebInsight(query = trimmed, isLoading = true)
        discoverInsightJob = viewModelScope.launch {
            val me = repository.currentUser.value
            val insight = geminiService.fetchDiscoverWebInsight(
                query = trimmed,
                userId = me.id,
                username = me.displayUsername
            )
            if (insight.summary.isNotBlank()) {
                discoverInsightCache[trimmed.lowercase()] = insight
            }
            if (_searchQuery.value.trim().equals(trimmed, ignoreCase = true)) {
                _discoverWebInsight.value = insight
            }
        }
    }

    fun openAiWithQuery(query: String) {
        val clean = query.trim()
        _isAiHelpOpen.value = true
        if (clean.isNotEmpty() && !_isAiThinking.value) {
            sendAiQuestion(clean)
        }
    }

    fun runCreatorSearchAssist(
        mode: CreatorAssistMode,
        topic: String,
        draftCaption: String = "",
        postType: String = "POST"
    ) {
        val cleanTopic = topic.trim().ifBlank { draftCaption.trim() }
        if (cleanTopic.isBlank()) {
            _creatorAssistState.value = CreatorSearchAssistResult(
                mode = mode,
                errorMessage = "Write a topic or a few words in your caption first."
            )
            return
        }
        creatorAssistJob?.cancel()
        _creatorAssistState.value = CreatorSearchAssistResult(
            mode = mode,
            isLoading = true
        )
        creatorAssistJob = viewModelScope.launch {
            val me = repository.currentUser.value
            val res = geminiService.fetchCreatorSearchAssist(
                mode = mode,
                topic = cleanTopic,
                draftCaption = draftCaption,
                postType = postType,
                userId = me.id,
                username = me.displayUsername
            )
            _creatorAssistState.value = res
        }
    }

    fun clearCreatorSearchAssist() {
        creatorAssistJob?.cancel()
        _creatorAssistState.value = CreatorSearchAssistResult()
    }

    fun clearSearch() {
        discoverInsightJob?.cancel()
        _searchQuery.value = ""
        _searchResults.value = SearchResults(query = "")
        _discoverWebInsight.value = DiscoverWebInsight()
        _isSearching.value = false
    }

    fun setExploreCategory(category: String) {
        _selectedExploreCategory.value = category
    }

    fun setExploreFilter(filterMode: ExploreFilterMode) {
        _selectedExploreFilter.value = filterMode
    }

    fun openPostDetail(postId: String) {
        val visible = repository.getPostByIdVisible(postId)
        if (visible != null) {
            _activeDetailPostId.value = postId
        } else {
            _reportErrorMessage.value = "This post is restricted to Friends or Close Friends, or no longer available."
        }
    }

    fun closePostDetail() {
        _activeDetailPostId.value = null
    }

    fun getExploreContentList(): List<Post> {
        return repository.getExploreContent(
            userId = currentUser.value.id,
            filterMode = _selectedExploreFilter.value,
            category = _selectedExploreCategory.value
        )
    }

    fun getCreatorsForSelectedCategory(): List<User> {
        return repository.getCreatorsForCategory(_selectedExploreCategory.value)
    }

    // --- Feedback, AI Assistant Triage & Privacy-First Owner AI Review ---
    fun submitFeedback(
        category: String,
        title: String,
        message: String,
        onResult: (Result<FeedbackItem>) -> Unit = {}
    ) {
        if (_isSubmittingFeedback.value) return
        _feedbackError.value = null
        _isSubmittingFeedback.value = true
        viewModelScope.launch {
            val res = repository.submitFeedbackToBackend(category, title, message)
            _isSubmittingFeedback.value = false
            if (res.isFailure) {
                _feedbackError.value = res.exceptionOrNull()?.message ?: "Failed to submit feedback."
            }
            onResult(res)
        }
    }

    fun clearFeedbackError() {
        _feedbackError.value = null
    }

    fun refreshMyFeedback() {
        viewModelScope.launch {
            repository.refreshMyFeedbackFromBackend()
        }
    }

    fun refreshOwnerFeedback() {
        viewModelScope.launch {
            repository.refreshOwnerFeedbackFromBackend()
        }
    }

    fun updateOwnerFeedbackStatus(
        feedbackId: String,
        status: FeedbackStatus,
        ownerReply: String,
        onResult: (Result<FeedbackItem>) -> Unit = {}
    ) {
        viewModelScope.launch {
            val res = repository.updateOwnerFeedbackStatus(feedbackId, status, ownerReply)
            onResult(res)
        }
    }

    fun loadOwnerAiActivityReview(
        filterUserId: String = "",
        onResult: (Result<List<AiActivityEntry>>) -> Unit = {}
    ) {
        viewModelScope.launch {
            val res = repository.fetchOwnerAiActivityReview(filterUserId)
            onResult(res)
        }
    }

    // --- Sponsored Ads Owner & User Flows ---
    fun refreshSponsoredAdsForUser(excludeCampaignId: String? = null) {
        val uid = currentUser.value.id
        viewModelScope.launch {
            sponsoredAdsRepository.refreshAdWallet(uid)
            sponsoredAdsRepository.refreshEligibleCampaign(uid, excludeCampaignId)
        }
    }

    fun setupOrLoginOwnerAdsBackend(passkey: String, isSetup: Boolean) {
        val uid = currentUser.value.id
        viewModelScope.launch {
            val res = if (isSetup) {
                sponsoredAdsRepository.setupOwnerPasskey(uid, passkey)
            } else {
                sponsoredAdsRepository.loginOwnerPasskey(uid, passkey)
            }
            if (res.isSuccess) {
                repository.setOwnerAuthToken(sponsoredAdsRepository.getOwnerAuthToken(), passkey)
                sponsoredAdsRepository.refreshAdminCampaigns(uid)
                repository.refreshOwnerFeedbackFromBackend()
                repository.fetchOwnerAiActivityReview()
            }
        }
    }

    fun refreshOwnerCampaigns() {
        val uid = currentUser.value.id
        viewModelScope.launch {
            sponsoredAdsRepository.refreshOwnerAuthStatus()
            sponsoredAdsRepository.refreshAdminCampaigns(uid)
        }
    }

    fun saveSponsoredAdCampaign(input: CampaignDraftInput, onResult: (Result<SponsoredAdCampaign>) -> Unit = {}) {
        val uid = currentUser.value.id
        viewModelScope.launch {
            val res = sponsoredAdsRepository.saveCampaign(input, uid)
            onResult(res)
        }
    }

    fun changeSponsoredAdCampaignStatus(campaignId: String, action: String, onResult: (Result<SponsoredAdCampaign>) -> Unit = {}) {
        val uid = currentUser.value.id
        viewModelScope.launch {
            val res = sponsoredAdsRepository.changeCampaignStatus(campaignId, action, uid)
            onResult(res)
        }
    }

    fun loadSponsoredAdAnalytics(
        campaignId: String,
        range: AdAnalyticsRange,
        customStartDate: String = "",
        customEndDate: String = ""
    ) {
        val uid = currentUser.value.id
        viewModelScope.launch {
            sponsoredAdsRepository.fetchCampaignAnalytics(campaignId, range, uid, customStartDate, customEndDate)
        }
    }

    override fun onCleared() {
        super.onCleared()
        musicRepository.release()
    }
}
