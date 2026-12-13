package com.example.model

enum class PostType {
    PHOTO,
    VIDEO,
    STAR_CLIP,
    REEL,
    STORY
}

enum class PostPrivacy(val label: String, val description: String, val iconEmoji: String) {
    PUBLIC("Public", "Visible to everyone on AKASH SOCIAL", "🌐"),
    PRIVATE("Private (Friends)", "Only mutual Fans & Friends can view", "👥"),
    CLOSE_FRIENDS("Close Friends", "Only your Close Friends circle can view", "💚");

    companion object {
        fun fromWire(raw: String?): PostPrivacy {
            return when (raw?.trim()?.uppercase()) {
                "PRIVATE" -> PRIVATE
                "CLOSE_FRIENDS" -> CLOSE_FRIENDS
                else -> PUBLIC
            }
        }
    }
}

enum class PremiumStatusState {
    TRIAL_ACTIVE,
    TRIAL_EXPIRED,
    EARNED_THROUGH_TASKS,
    FREE_TIER
}

data class ProfileBadgeItem(
    val id: String,
    val name: String,
    val description: String,
    val iconEmoji: String,
    val isEarned: Boolean,
    val isVisible: Boolean
)

data class DailyProgressRecord(
    val dateString: String,
    val timestampMs: Long,
    val fansCount: Int,
    val fansGainedToday: Int,
    val totalReach: Long,
    val reachGainedToday: Long,
    val streakDays: Int,
    val completedTasksToday: Int,
    val isPremiumEligible: Boolean
)

data class SocialField(
    val value: String = "",
    val isPublic: Boolean = false // Default all contact info and social links to PRIVATE
)

data class SocialLinksAndContact(
    val instagram: SocialField = SocialField("", isPublic = false),
    val linkedin: SocialField = SocialField("", isPublic = false),
    val google: SocialField = SocialField("", isPublic = false),
    val facebook: SocialField = SocialField("", isPublic = false),
    val phoneNumber: SocialField = SocialField("", isPublic = false)
)

data class User(
    val id: String,
    val name: String,
    val username: String,
    val bio: String,
    val avatarDrawableRes: Int? = null,
    val fansCount: Int = 0,
    val friendsCount: Int = 0,
    val postsCount: Int = 0,
    val videosCount: Int = 0,
    val totalReach: Long = 0L,
    val streakDays: Int = 0,
    val vipStarActive: Boolean = false,
    val vipStarExpiresInDays: Int = 20, // 20-day trial rule (cleaned up from conflicting 60-day constant)
    val isLaunchRewardClaimed: Boolean = false,
    val isCurrentUserFan: Boolean = false,
    val isFanOfCurrentUser: Boolean = false,
    val completedTasksCount: Int = 0,
    val missionsCount: Int = 0,
    val likesCount: Int = 0,
    val sharesCount: Int = 0,
    val commentsCount: Int = 0,
    val repostsCount: Int = 0,
    val engagementRate: String = "0.0%",
    val topTrendingPostReach: Long = 0L,
    val isBlocked: Boolean = false,
    val isDeveloper: Boolean = false,
    val isCreator: Boolean = false,
    val isModerator: Boolean = false,
    val isOwner: Boolean = false,
    val isVerified: Boolean = false,
    val avatarUri: String? = null,
    val doubleStreakTokensCount: Int = 0,
    val streakRestoreTokensCount: Int = 0,
    val isDoubleStreakBonusActiveToday: Boolean = false,
    val lastStreakActivityDate: String = "",
    val selectedCategories: List<String> = emptyList(),
    val isGuest: Boolean = false,
    val authProvider: String = "local",
    val phoneNumber: String? = null,
    val email: String? = null,
    val hiddenBadgeIds: List<String> = emptyList(),
    val premiumTrialStartedAtMs: Long = 0L,
    val premiumTrialExpiresAtMs: Long = 0L,
    val premiumTasksEarnedExpiresAtMs: Long = 0L,
    val premiumPaidExpiresAtMs: Long = 0L,
    val premiumMemberSinceMs: Long = 0L,
    val premiumSource: String = "NONE", // "PAID", "TASKS", "TRIAL", "NONE"
    val isOnline: Boolean = true,
    val isRestricted: Boolean = false,
    val isMuted: Boolean = false,
    val privacySettings: UserPrivacySettings = UserPrivacySettings(),
    val socialLinks: SocialLinksAndContact = SocialLinksAndContact(),
    val lastSeenMs: Long = 0L,
    val favouriteSong: AudioTrack? = null,
    val closeFriendsIds: List<String> = emptyList(),
    val authToken: String? = null
) {
    val isFriend: Boolean
        get() = isCurrentUserFan && isFanOfCurrentUser

    val displayUsername: String
        get() = username.removePrefix("@")

    fun isBadgeVisible(badgeId: String): Boolean = badgeId !in hiddenBadgeIds

    fun getEarnedBadges(): List<ProfileBadgeItem> {
        val list = mutableListOf<ProfileBadgeItem>()
        if (vipStarActive) {
            list.add(
                ProfileBadgeItem(
                    id = "vip_star",
                    name = "Premium Star Badge",
                    description = "Earned via tasks or active premium trial",
                    iconEmoji = "🌟",
                    isEarned = true,
                    isVisible = isBadgeVisible("vip_star")
                )
            )
        }
        if (isCreator) {
            list.add(
                ProfileBadgeItem(
                    id = "creator",
                    name = "Creator Badge",
                    description = "Recognized creator publishing content",
                    iconEmoji = "🎨",
                    isEarned = true,
                    isVisible = isBadgeVisible("creator")
                )
            )
        }
        if (isVerified) {
            list.add(
                ProfileBadgeItem(
                    id = "verified",
                    name = "Verified Creator",
                    description = "Platform-verified creator identity",
                    iconEmoji = "✓",
                    isEarned = true,
                    isVisible = isBadgeVisible("verified")
                )
            )
        }
        if (isDeveloper) {
            list.add(
                ProfileBadgeItem(
                    id = "developer",
                    name = "Developer Badge",
                    description = "Official platform engineer & builder",
                    iconEmoji = "⚡",
                    isEarned = true,
                    isVisible = isBadgeVisible("developer")
                )
            )
        }
        if (streakDays >= 3) {
            list.add(
                ProfileBadgeItem(
                    id = "streak_badge",
                    name = "Streak Champion ($streakDays Days)",
                    description = "Earned through continuous daily creator activity",
                    iconEmoji = "🔥",
                    isEarned = true,
                    isVisible = isBadgeVisible("streak_badge")
                )
            )
        }
        if (totalReach >= 100L) {
            list.add(
                ProfileBadgeItem(
                    id = "reach_badge",
                    name = "Reach Milestone (${totalReach}+ Reach)",
                    description = "Audience reach milestone achieved",
                    iconEmoji = "📈",
                    isEarned = true,
                    isVisible = isBadgeVisible("reach_badge")
                )
            )
        }
        return list
    }

    fun isPremiumActive(): Boolean {
        if (isOwner) return true
        if (!vipStarActive) return false
        val now = System.currentTimeMillis()
        val expiry = getPremiumExpiryTimestamp()
        return if (expiry > 0L) now < expiry else vipStarExpiresInDays > 0
    }

    fun getPremiumStartTimestamp(): Long {
        if (premiumMemberSinceMs > 0L) return premiumMemberSinceMs
        if (premiumTrialStartedAtMs > 0L) return premiumTrialStartedAtMs
        val expiry = getPremiumExpiryTimestamp()
        val durationMs = java.util.concurrent.TimeUnit.DAYS.toMillis(vipStarExpiresInDays.toLong().coerceAtLeast(20L))
        return if (expiry > durationMs) expiry - durationMs else System.currentTimeMillis()
    }

    fun getPremiumExpiryTimestamp(): Long {
        val now = System.currentTimeMillis()
        return when (premiumSource) {
            "PAID" -> if (premiumPaidExpiresAtMs > 0L) premiumPaidExpiresAtMs else (now + java.util.concurrent.TimeUnit.DAYS.toMillis(vipStarExpiresInDays.toLong().coerceAtLeast(30L)))
            "TASKS" -> if (premiumTasksEarnedExpiresAtMs > 0L) premiumTasksEarnedExpiresAtMs else (now + java.util.concurrent.TimeUnit.DAYS.toMillis(vipStarExpiresInDays.toLong().coerceAtLeast(20L)))
            "TRIAL" -> if (premiumTrialExpiresAtMs > 0L) premiumTrialExpiresAtMs else (now + java.util.concurrent.TimeUnit.DAYS.toMillis(vipStarExpiresInDays.toLong().coerceAtLeast(20L)))
            else -> {
                if (premiumTrialExpiresAtMs > 0L) premiumTrialExpiresAtMs
                else if (premiumTasksEarnedExpiresAtMs > 0L) premiumTasksEarnedExpiresAtMs
                else if (premiumPaidExpiresAtMs > 0L) premiumPaidExpiresAtMs
                else if (vipStarActive) now + java.util.concurrent.TimeUnit.DAYS.toMillis(vipStarExpiresInDays.toLong().coerceAtLeast(1L))
                else 0L
            }
        }
    }

    fun getPremiumRemainingDays(): Int {
        if (isOwner) return 365
        val expiry = getPremiumExpiryTimestamp()
        val now = System.currentTimeMillis()
        if (expiry > now) {
            val days = java.util.concurrent.TimeUnit.MILLISECONDS.toDays(expiry - now).toInt()
            return days.coerceAtLeast(1)
        }
        return if (vipStarActive) vipStarExpiresInDays.coerceAtLeast(0) else 0
    }

    fun getFormattedPremiumMemberSince(): String {
        if (isOwner) return "Lifetime"
        val ts = getPremiumStartTimestamp()
        val sdf = java.text.SimpleDateFormat("dd MMMM yyyy", java.util.Locale.US)
        return sdf.format(java.util.Date(ts))
    }

    fun getFormattedPremiumExpiryDate(): String {
        if (isOwner) return "Lifetime Access"
        val ts = getPremiumExpiryTimestamp()
        if (ts <= 0L) return "N/A"
        val sdf = java.text.SimpleDateFormat("dd MMMM yyyy", java.util.Locale.US)
        return sdf.format(java.util.Date(ts))
    }

    fun getPremiumMembershipTypeDisplay(): String {
        return when (premiumSource) {
            "LIFETIME" -> "Lifetime Owner Premium"
            "PAID" -> "Paid Premium Member"
            "TASKS" -> "Creator Tasks Earned Premium"
            "TRIAL" -> "20-Day Free Premium Trial"
            else -> if (isOwner) "Lifetime Owner Premium" else "Premium Member"
        }
    }

    fun getPremiumStatusState(): PremiumStatusState {
        val now = System.currentTimeMillis()
        return when {
            premiumSource == "PAID" && (premiumPaidExpiresAtMs == 0L || now < premiumPaidExpiresAtMs) -> PremiumStatusState.TRIAL_ACTIVE
            premiumSource == "TASKS" && (premiumTasksEarnedExpiresAtMs == 0L || now < premiumTasksEarnedExpiresAtMs) -> PremiumStatusState.EARNED_THROUGH_TASKS
            premiumSource == "TRIAL" && (premiumTrialExpiresAtMs > 0L && now < premiumTrialExpiresAtMs) -> PremiumStatusState.TRIAL_ACTIVE
            vipStarActive && (premiumTrialExpiresAtMs == 0L || now < premiumTrialExpiresAtMs) -> PremiumStatusState.TRIAL_ACTIVE
            premiumTrialStartedAtMs > 0L || isLaunchRewardClaimed || premiumMemberSinceMs > 0L -> PremiumStatusState.TRIAL_EXPIRED
            else -> PremiumStatusState.FREE_TIER
        }
    }
}

data class DraftPost(
    val id: String,
    val authorId: String,
    val type: PostType,
    val caption: String,
    val hashtags: List<String> = emptyList(),
    val mentions: List<String> = emptyList(),
    val mediaUri: String? = null,
    val mediaUris: List<String> = emptyList(),
    val savedAtText: String = "Just now",
    val audioTrack: AudioTrack? = null,
    val privacy: PostPrivacy = PostPrivacy.PUBLIC,
    val collaboratorUserIds: List<String> = emptyList(),
    val mediaTags: List<MediaTag> = emptyList()
)

enum class CollaborationStatus(val label: String) {
    PENDING("Pending"),
    ACCEPTED("Accepted"),
    DECLINED("Declined"),
    CANCELLED("Cancelled"),
    LEFT("Left")
}

data class CollaboratorSummary(
    val userId: String,
    val name: String,
    val username: String,
    val avatarRes: Int? = null,
    val avatarUri: String? = null,
    val hasVipStar: Boolean = false,
    val isVerified: Boolean = false
)

data class PostCollaboration(
    val id: String,
    val contentId: String,
    val contentType: PostType = PostType.PHOTO,
    val originalCreatorId: String,
    val originalCreatorName: String,
    val originalCreatorUsername: String,
    val originalCreatorAvatarRes: Int? = null,
    val originalCreatorAvatarUri: String? = null,
    val invitedCreatorId: String,
    val invitedCreatorName: String,
    val invitedCreatorUsername: String,
    val invitedCreatorAvatarRes: Int? = null,
    val invitedCreatorAvatarUri: String? = null,
    val contentPreview: String = "",
    val contentMediaUri: String? = null,
    val postPrivacy: PostPrivacy = PostPrivacy.PUBLIC,
    val status: CollaborationStatus = CollaborationStatus.PENDING,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = createdAtMs,
    val respondedAtMs: Long = 0L
)

enum class CollaborationFilterTab(val label: String) {
    ALL("All"),
    RECEIVED("Received"),
    SENT("Sent"),
    PENDING("Pending"),
    ACCEPTED("Accepted"),
    DECLINED("Declined"),
    CANCELLED("Cancelled")
}

data class MediaTag(
    val userId: String,
    val username: String,
    val name: String,
    val avatarUri: String? = null,
    val avatarRes: Int? = null,
    val isVerified: Boolean = false,
    val hasVipStar: Boolean = false,
    val mediaIndex: Int = 0,
    val xFraction: Float? = null,
    val yFraction: Float? = null,
    val taggedByUserId: String = "",
    val createdAtMs: Long = System.currentTimeMillis()
)

data class ReshareAttribution(
    val postId: String,
    val authorId: String,
    val authorName: String,
    val authorUsername: String,
    val postType: PostType = PostType.PHOTO,
    val captionPreview: String = "",
    val mediaPreviewUri: String? = null
)

data class CreatePrefillData(
    val type: PostType = PostType.PHOTO,
    val caption: String = "",
    val mediaUris: List<String> = emptyList(),
    val hashtags: List<String> = emptyList(),
    val audioTrack: AudioTrack? = null,
    val mediaTags: List<MediaTag> = emptyList(),
    val resharedFromPostId: String? = null,
    val reshareAttribution: ReshareAttribution? = null
)

data class Comment(
    val id: String,
    val authorName: String,
    val authorUsername: String,
    val authorAvatarRes: Int? = null,
    val hasVipStar: Boolean = false,
    val text: String,
    val timestampText: String = "Just now",
    val likesCount: Int = 0,
    val isLiked: Boolean = false,
    val isPinned: Boolean = false,
    val authorId: String = ""
)

data class AudioTrack(
    val id: String,
    val title: String,
    val artist: String,
    val durationSeconds: Int = 30,
    val category: String = "Trending",
    val licenseInfo: String = "StarPulse Creator Royalty-Free License",
    val waveformPreview: List<Float> = listOf(0.3f, 0.6f, 0.9f, 0.5f, 0.8f, 0.4f, 0.7f, 0.95f, 0.6f, 0.4f, 0.8f, 0.5f),
    val uriString: String? = null,
    val isLocal: Boolean = false,
    val isPlayable: Boolean = true,
    val spotifyTrackId: String? = null,
    val spotifyPreviewUrl: String? = null,
    val spotifyExternalUrl: String? = null,
    val isSpotifyTrack: Boolean = false,
    val trimStartMs: Int = 0,
    val trimEndMs: Int = 0,
    val volume: Float = 1.0f,
    val isMuted: Boolean = false,
    val audioEffect: String = "Normal"
)

data class AiSourceCitation(
    val title: String,
    val url: String
)

data class AiChatMessage(
    val id: String,
    val text: String,
    val isUser: Boolean,
    val timestampText: String = "Just now",
    val isThinking: Boolean = false,
    val sources: List<AiSourceCitation> = emptyList(),
    val isGrounded: Boolean = false,
    val searchQueries: List<String> = emptyList(),
    val isError: Boolean = false,
    val canRetry: Boolean = false,
    val failedQuery: String? = null
)

data class ActivityRecommendation(
    val friendId: String,
    val friendName: String,
    val friendUsername: String,
    val friendAvatarRes: Int? = null,
    val activityText: String, // e.g. "Your friend liked this reel", "Your friend commented on this post"
    val activityType: String = "LIKE" // "LIKE", "COMMENT", "ENJOY"
)

enum class NoteAudience(val label: String, val iconEmoji: String) {
    FANS_FRIENDS("Fans & Friends", "👥"),
    PUBLIC("Worldwide / Public", "🌐"),
    PRIVATE("Private (Only Me)", "🔒")
}

data class SocialNote(
    val id: String,
    val authorId: String,
    val authorName: String,
    val authorUsername: String,
    val authorAvatarRes: Int? = null,
    val authorAvatarUri: String? = null,
    val authorHasVipStar: Boolean = false,
    val text: String,
    val musicTrack: AudioTrack? = null,
    val audience: NoteAudience = NoteAudience.FANS_FRIENDS,
    val timestampMs: Long = System.currentTimeMillis(),
    val timestampText: String = "Just now"
)

enum class StoryAudience(val label: String, val iconEmoji: String) {
    FANS_FRIENDS("Fans & Friends", "👥"),
    PUBLIC("Worldwide / Public", "🌐"),
    PRIVATE("Private (Only Me)", "🔒")
}

data class StoryTextOverlay(
    val id: String = java.util.UUID.randomUUID().toString(),
    val text: String,
    val colorHex: String = "#FFFFFF",
    val fontSizeSp: Float = 22f,
    val styleName: String = "Classic", // Classic, Bold, Neon, Typewriter, Cosmic
    val alignment: String = "CENTER", // LEFT, CENTER, RIGHT
    val backgroundStyle: String = "TRANSLUCENT", // NONE, TRANSLUCENT, SOLID
    val xRatio: Float = 0.5f,
    val yRatio: Float = 0.5f
)

data class StoryViewer(
    val viewerId: String,
    val viewerName: String,
    val viewerUsername: String,
    val viewerAvatarRes: Int? = null,
    val viewerAvatarUri: String? = null,
    val viewedAtMs: Long = System.currentTimeMillis()
)

data class Post(
    val id: String,
    val authorId: String,
    val authorName: String,
    val authorUsername: String,
    val authorAvatarRes: Int? = null,
    val authorAvatarUri: String? = null,
    val authorHasVipStar: Boolean = false,
    val authorHasCreatorBadge: Boolean = false,
    val authorHasDeveloperBadge: Boolean = false,
    val type: PostType,
    val caption: String,
    val hashtags: List<String> = emptyList(),
    val mentions: List<String> = emptyList(),
    val mediaRes: Int? = null,
    val mediaUri: String? = null,
    val audioTrack: AudioTrack? = null,
    val videoDurationSeconds: Int = 0,
    val reachCount: Long,
    val viewsCount: Long,
    val likesCount: Int,
    val commentsCount: Int,
    val sharesCount: Int,
    val savesCount: Int,
    val repostsCount: Int = 0,
    val isLiked: Boolean = false,
    val isSaved: Boolean = false,
    val timestampText: String = "10m ago",
    val comments: List<Comment> = emptyList(),
    val isPinned: Boolean = false,
    val timestampMs: Long = System.currentTimeMillis(),
    val activityRecommendation: ActivityRecommendation? = null,
    val storyAudience: StoryAudience = StoryAudience.FANS_FRIENDS,
    val storyTextOverlays: List<StoryTextOverlay> = emptyList(),
    val storyMusicVolume: Float = 1.0f,
    val storyOriginalAudioVolume: Float = 1.0f,
    val isStoryOriginalMuted: Boolean = false,
    val storyViewers: List<StoryViewer> = emptyList(),
    val storyExpiresAtMs: Long = 0L,
    val thumbnailUri: String? = null,
    val videoCropAspect: String? = null,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = 0L,
    val privacy: PostPrivacy = PostPrivacy.PUBLIC,
    val mediaUris: List<String> = emptyList(),
    val collaborators: List<CollaboratorSummary> = emptyList(),
    val likedByUserIds: List<String> = emptyList(),
    val mediaTags: List<MediaTag> = emptyList(),
    val resharedFromPostId: String? = null,
    val reshareAttribution: ReshareAttribution? = null
) {
    val isStory: Boolean get() = type == PostType.STORY
    val isStoryExpired: Boolean get() = isStory && storyExpiresAtMs > 0L && System.currentTimeMillis() > storyExpiresAtMs
    val effectiveMediaUris: List<String>
        get() = (mediaUris + listOfNotNull(mediaUri)).filter { it.isNotBlank() }.distinct()
    val isSharedCollaboration: Boolean get() = collaborators.isNotEmpty()
    fun includesCreator(userId: String): Boolean =
        userId.isNotBlank() && (authorId == userId || collaborators.any { it.userId == userId })
    fun allCreatorIds(): List<String> =
        (listOf(authorId) + collaborators.map { it.userId }).filter { it.isNotBlank() }.distinct()
    fun isLikedBy(userId: String): Boolean =
        if (likedByUserIds.isNotEmpty()) userId in likedByUserIds else isLiked
    fun taggedUserIds(): List<String> =
        mediaTags.map { it.userId }.filter { it.isNotBlank() }.distinct()
    fun tagsForPage(pageIndex: Int): List<MediaTag> =
        mediaTags.filter { it.mediaIndex == pageIndex }
    fun isUserTagged(userId: String): Boolean =
        userId.isNotBlank() && mediaTags.any { it.userId == userId }
    fun formattedHandleAttribution(): String {
        val primary = "@${authorUsername.removePrefix("@")}"
        if (collaborators.isEmpty()) return primary
        val coHandles = collaborators.joinToString(" & ") { "@${it.username.removePrefix("@")}" }
        return "$primary & $coHandles"
    }
}

val Post.tags: List<String> get() = hashtags
val Post.mediaResId: Int? get() = mediaRes
val Post.durationSeconds: Int get() = videoDurationSeconds
val Post.isLikedByCurrentUser: Boolean get() = isLiked
val Post.author: User
    get() = User(
        id = authorId,
        name = authorName,
        username = authorUsername,
        bio = "",
        vipStarActive = authorHasVipStar,
        isCreator = authorHasCreatorBadge,
        isDeveloper = authorHasDeveloperBadge
    )

enum class MessageStatus {
    SENDING,
    SENT,
    DELIVERED,
    READ,
    FAILED
}

data class Message(
    val id: String,
    val senderId: String,
    val receiverId: String = "",
    val text: String,
    val mediaRes: Int? = null,
    val mediaUrl: String? = null,
    val mediaType: String? = null,
    val sharedPostId: String? = null,
    val timestampText: String = "12:30 PM",
    val status: MessageStatus = MessageStatus.READ,
    val groupId: String? = null,
    val senderName: String? = null,
    val timestampMs: Long = System.currentTimeMillis()
)

data class Conversation(
    val id: String,
    val partner: User,
    val lastMessage: Message,
    val unreadCount: Int = 0,
    val isOnline: Boolean = true,
    val isPinned: Boolean = false
)

data class GroupChat(
    val id: String,
    val name: String,
    val description: String = "",
    val iconEmoji: String = "👥",
    val avatarUrl: String? = null,
    val creatorId: String,
    val adminIds: List<String> = emptyList(),
    val memberIds: List<String> = emptyList(),
    val lastMessage: Message? = null,
    val unreadCount: Int = 0,
    val createdAtMs: Long = System.currentTimeMillis(),
    val isPinned: Boolean = false
) {
    fun isAdmin(userId: String): Boolean = userId == creatorId || userId in adminIds
    fun isMember(userId: String): Boolean = userId in memberIds
}

data class TaskItem(
    val id: String,
    val title: String,
    val description: String,
    val progress: Int,
    val target: Int,
    val rewardTitle: String,
    val timeRemaining: String,
    val category: String,
    val isClaimed: Boolean = false
) {
    val isCompleted: Boolean
        get() = progress >= target
}

data class AchievementItem(
    val id: String,
    val title: String,
    val description: String,
    val iconEmoji: String,
    val progress: Int,
    val target: Int,
    val reward: String,
    val isUnlocked: Boolean = false,
    val isClaimed: Boolean = false
)

enum class CallType {
    VOICE,
    VIDEO
}

enum class CallStatus {
    IDLE,
    OUTGOING,
    RINGING,
    INCOMING,
    CONNECTING,
    ONGOING,
    MISSED,
    DECLINED,
    BUSY,
    DISCONNECTED,
    PERMISSION_DENIED,
    SERVICE_UNCONFIGURED
}

data class ActiveCall(
    val id: String = "call_${System.currentTimeMillis()}",
    val callerId: String = "",
    val receiverId: String = "",
    val partner: User,
    val type: CallType,
    val status: CallStatus,
    val durationSeconds: Int = 0,
    val isMuted: Boolean = false,
    val isSpeaker: Boolean = true,
    val isCameraOn: Boolean = true,
    val isFrontCamera: Boolean = true,
    val statusMessage: String? = null
)

data class LiveChatMessage(
    val id: String,
    val username: String,
    val message: String,
    val isVip: Boolean = false,
    val isSpark: Boolean = false,
    val isCreator: Boolean = false,
    val isModerator: Boolean = false,
    val isPinned: Boolean = false,
    val timestampText: String = "Just now"
)

data class LiveStream(
    val id: String,
    val creator: User,
    val title: String,
    val viewerCount: Int = 0,
    val isLive: Boolean = true,
    val isHost: Boolean = false,
    val tags: List<String> = emptyList(),
    val chatMessages: List<LiveChatMessage> = emptyList(),
    val pinnedAnnouncement: String? = null,
    val isChatMuted: Boolean = false
)

data class UserPrivacySettings(
    val isPrivateAccount: Boolean = false,
    val whoCanMessageMe: String = "EVERYONE", // "EVERYONE", "FRIENDS_FANS", "NOBODY"
    val whoCanComment: String = "EVERYONE",   // "EVERYONE", "FRIENDS_FANS", "NOBODY"
    val showOnlineStatus: Boolean = true,
    val sendReadReceipts: Boolean = true,
    val filterSensitiveContent: Boolean = true
)

enum class ReportCategory(val title: String, val description: String) {
    SPAM("Spam or Misleading", "Repeated, automated, or deceptive commercial content"),
    HARASSMENT("Harassment or Bullying", "Targeted harassment, hateful speech, or personal attacks"),
    INAPPROPRIATE("Inappropriate or Adult Content", "Sexually suggestive, explicit, or nudity content"),
    VIOLENCE("Violence or Dangerous Acts", "Physical violence, threats, harm, or dangerous activities"),
    SCAMS("Scams or Financial Fraud", "Phishing, fake giveaways, or deceptive financial schemes"),
    COPYRIGHT("Intellectual Property Violation", "Unattributed or stolen copyrighted content"),
    IMPERSONATION("Impersonation or Fake Identity", "Pretending to be someone else or creating fake accounts"),
    OTHER("Other Issue", "Other issues violating AKASH SOCIAL community safety policies")
}

data class ReportItem(
    val id: String,
    val targetType: String, // "PROFILE", "POST", "REEL", "COMMENT", "MESSAGE"
    val targetId: String,
    val targetTitle: String,
    val reason: String,
    val details: String = "",
    val reporterId: String = "",
    val reporterUsername: String = "@community_member",
    val targetAuthorId: String = "",
    val timestampText: String = "Just now",
    val timestampMs: Long = System.currentTimeMillis(),
    val statusText: String = "Pending Review",
    val actionTaken: String? = null
)

data class ModerationActionItem(
    val id: String,
    val reportId: String,
    val targetType: String,
    val targetId: String,
    val actionType: String, // "DISMISSED", "CONTENT_REMOVED", "USER_WARNED", "USER_SUSPENDED"
    val reason: String,
    val moderatorId: String = "admin_akash",
    val timestampMs: Long = System.currentTimeMillis()
)

enum class NotifType {
    FAN_GAINED,
    FRIEND_CONNECTED,
    REACH_MILESTONE,
    STORY_MILESTONE,
    REEL_MILESTONE,
    STREAK_MILESTONE,
    VIP_STAR,
    LIKE,
    COMMENT,
    COMMENT_REPLY,
    MENTION,
    CALL_MISSED,
    INCOMING_CALL,
    LIVE_STARTED,
    DIRECT_MESSAGE,
    GROUP_MESSAGE,
    TASK_REWARD,
    SECURITY_ALERT,
    SYSTEM_ANNOUNCEMENT,
    COLLAB_INVITE,
    COLLAB_ACCEPTED,
    COLLAB_DECLINED,
    COLLAB_LEFT,
    TAG_POST,
    TAG_REEL,
    TAG_STORY,
    TAG_RESHARE
}

data class NotificationPreferences(
    val fansAndSocial: Boolean = true,
    val likesAndComments: Boolean = true,
    val tasksAndRewards: Boolean = true,
    val liveNotifications: Boolean = true,
    val systemAnnouncements: Boolean = true,
    val directMessages: Boolean = true,
    val callAlerts: Boolean = true,
    val showMessagePreviews: Boolean = true
)

data class NotificationItem(
    val id: String,
    val type: NotifType,
    val title: String,
    val description: String,
    val timestampText: String,
    val actorUser: User? = null,
    val postId: String? = null,
    val liveId: String? = null,
    val taskId: String? = null,
    val isRead: Boolean = false,
    val recipientUserId: String = "",
    val threshold: Int = 0,
    val createdAtEpochMs: Long = System.currentTimeMillis(),
    val collaborationId: String? = null
)

data class AdminUpdateItem(
    val id: String,
    val title: String,
    val category: String, // "Suggested Improvement", "Feature Idea", "Bug Report", "Performance Optimization", "Proposed UI Change"
    val description: String,
    val impactSummary: String,
    val isApproved: Boolean = false,
    val isMajorChange: Boolean = false,
    val statusText: String = "Pending Owner Review"
)

enum class SpotlightMetric(val label: String, val badgeText: String) {
    HIGH_REACH("Breakthrough Reach", "🚀 10K+ Reach"),
    TOP_ENGAGEMENT("Audience Magnet", "⚡ High Engagement"),
    STREAK_MASTER("Streak Legend", "🔥 Streak Master"),
    TASK_CHAMPION("Task Finisher", "🎯 All Tasks Done"),
    RISING_STAR("Rising Creator", "🌟 VIP Star Member")
}

data class CreatorSpotlight(
    val id: String,
    val creator: User,
    val metric: SpotlightMetric,
    val reasonWhyFeatured: String,
    val spotlightTagline: String,
    val topArtworkRes: Int? = null,
    val spotlightScore: Int = 98
)

data class UpdateManifest(
    val latestVersionName: String = "2.0",
    val latestVersionCode: Int = 2,
    val apkDownloadUrl: String = "https://ais-pre-nbduqyjp2ctwlyv7a2wxcb-764182476745.asia-southeast1.run.app/AKASH_SOCIAL_RELEASE.apk",
    val releaseNotes: String = "• Verified 20-day creator starter trial & automatic tasks\n• Fans (100) & Reach (500) automated renewal recognition\n• Genuine cloud data persistence & background APK update checker",
    val minSupportedVersionCode: Int = 1,
    val isMandatory: Boolean = false,
    val updateEnabled: Boolean = false,
    val hasPublishedUpdate: Boolean = false,
    val apkChecksum: String? = null
)

sealed class UpdateCheckResult {
    data class Available(
        val manifest: UpdateManifest,
        val currentVersionName: String = "1.0.0",
        val currentVersionCode: Int = 1
    ) : UpdateCheckResult()
    object Latest : UpdateCheckResult()
    data class Error(val message: String) : UpdateCheckResult()
}

enum class CommunityPopupsFrequency {
    OFF,
    LOW,
    NORMAL
}

data class CommunityActivityEvent(
    val id: String,
    val message: String,
    val isDemo: Boolean = true,
    val timestampMs: Long = System.currentTimeMillis()
)

enum class ExploreFilterMode(val label: String) {
    FOR_YOU("For You"),
    TRENDING("Trending"),
    LATEST("Latest"),
    REELS("Reels")
}

data class SearchResults(
    val query: String = "",
    val creators: List<User> = emptyList(),
    val posts: List<Post> = emptyList(),
    val reels: List<Post> = emptyList(),
    val categories: List<String> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null
) {
    val totalCount: Int
        get() = creators.size + posts.size + reels.size + categories.size

    val isEmpty: Boolean
        get() = query.isNotBlank() && totalCount == 0 && !isLoading
}

enum class VideoCropAspect(val label: String, val ratio: Float?) {
    ORIGINAL("Original", null),
    VERTICAL_9_16("9:16 Reel", 9f / 16f),
    SQUARE_1_1("1:1 Square", 1f),
    PORTRAIT_4_5("4:5 Portrait", 4f / 5f)
}

data class ImportedVideoMedia(
    val localUri: String,
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val thumbnailPaths: List<String> = emptyList(),
    val selectedThumbnailPath: String? = null,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = durationMs,
    val cropAspect: VideoCropAspect = VideoCropAspect.ORIGINAL,
    val isMuted: Boolean = false,
    val remoteMediaUrl: String? = null,
    val remoteThumbnailUrl: String? = null
)

enum class FeedbackStatus(val wireValue: String, val displayLabel: String) {
    SUBMITTED("submitted", "Submitted"),
    UNDER_REVIEW("under_review", "Under Review"),
    ACCEPTED("accepted", "Accepted"),
    PLANNED("planned", "Planned"),
    IN_DEVELOPMENT("in_development", "In Development"),
    RELEASED("released", "Released"),
    NOT_PLANNED("not_planned", "Not Planned");

    companion object {
        fun fromWire(raw: String?): FeedbackStatus {
            val clean = raw?.trim()?.lowercase() ?: "submitted"
            return values().firstOrNull { it.wireValue == clean } ?: SUBMITTED
        }
    }
}

data class AiFeedbackReply(
    val category: String = "GENERAL",
    val summary: String = "",
    val helpfulReply: String = "",
    val followUpQuestion: String = "",
    val isAiGenerated: Boolean = true,
    val aiAssistantBadge: String = "AI Assistant Response",
    val isGrounded: Boolean = false,
    val searchQueries: List<String> = emptyList(),
    val sources: List<AiSourceCitation> = emptyList()
)

enum class CreatorAssistMode(val wireValue: String, val label: String) {
    HASHTAGS("HASHTAGS", "Trending #Tags"),
    CAPTION_FACT_CHECK("CAPTION_FACT_CHECK", "Fact-Check Caption"),
    REEL_SCRIPT("REEL_SCRIPT", "Reel Script"),
    STUDIO_BOOST("STUDIO_BOOST", "Search Context Boost")
}

data class DiscoverWebInsight(
    val query: String = "",
    val summary: String = "",
    val isGrounded: Boolean = false,
    val searchQueries: List<String> = emptyList(),
    val sources: List<AiSourceCitation> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

data class CreatorSearchAssistResult(
    val mode: CreatorAssistMode = CreatorAssistMode.HASHTAGS,
    val suggestedText: String = "",
    val hashtags: List<String> = emptyList(),
    val isGrounded: Boolean = false,
    val searchQueries: List<String> = emptyList(),
    val sources: List<AiSourceCitation> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

data class FeedbackItem(
    val id: String,
    val userId: String,
    val username: String,
    val displayName: String,
    val category: String,
    val title: String,
    val message: String,
    val status: FeedbackStatus = FeedbackStatus.SUBMITTED,
    val aiReply: AiFeedbackReply? = null,
    val ownerReply: String = "",
    val reviewedBy: String = "",
    val createdAtMs: Long = 0L,
    val updatedAtMs: Long = 0L,
    val createdAtText: String = "Just now"
)

data class AiActivityEntry(
    val id: String,
    val userId: String,
    val username: String,
    val source: String,
    val promptPreview: String,
    val responsePreview: String,
    val isGrounded: Boolean = false,
    val timestampMs: Long = 0L,
    val timestampText: String = ""
)

data class AiReviewAuditEntry(
    val id: String,
    val ownerId: String,
    val action: String,
    val filterUserId: String = "ALL",
    val timestampMs: Long = 0L,
    val timestampText: String = ""
)

data class HardwareMediaCapabilities(
    val supports4kResolution: Boolean = false,
    val supportsHevc10BitHdr: Boolean = false,
    val encoderNames4k: List<String> = emptyList(),
    val encoderNamesHdr: List<String> = emptyList(),
    val pipelineSummary: String = "Checking device video encoders..."
)



