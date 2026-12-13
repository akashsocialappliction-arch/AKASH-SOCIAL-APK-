package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.ui.draw.scale

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.model.*
import com.example.ui.components.*
import com.example.ui.theme.*

@Composable
fun HomeScreen(
    currentUser: User,
    creators: List<User>,
    posts: List<Post>,
    spotlights: List<CreatorSpotlight>,
    onToggleFan: (String) -> Unit,
    onToggleLike: (String) -> Unit,
    onToggleSave: (String) -> Unit,
    onAddComment: (String, String) -> Unit,
    onCreatorClick: (String) -> Unit,
    onOpenLiveStream: (String) -> Unit,
    onStartLive: (() -> Unit)? = null,
    onRepostPost: (String) -> Unit = {},
    onOpenSpotlightModal: (SpotlightMetric?) -> Unit,
    onOpenAiHelp: () -> Unit,
    onReportPost: (String) -> Unit,
    onReportComment: ((commentId: String, text: String, authorId: String) -> Unit)? = null,
    onOpenStoryCamera: () -> Unit = {},
    onOpenReelCamera: () -> Unit = {},
    onSharePost: (String) -> Unit = {},
    onDirectMessagePost: (String, String) -> Unit = { _, _ -> },
    groupChats: List<GroupChat> = emptyList(),
    onSendGroupPost: (String, String) -> Unit = { _, _ -> },
    onShareApp: () -> Unit = {},
    onNavigateToCreate: () -> Unit = {},
    socialNotes: List<SocialNote> = emptyList(),
    onOpenCreateNote: () -> Unit = {},
    onNoteClick: (SocialNote) -> Unit = {},
    onOwnNoteClick: (SocialNote) -> Unit = {},
    stories: List<Post> = emptyList(),
    onStoryClick: (Post) -> Unit = {},
    onMentionClick: (String) -> Unit = {},
    onSearchCreators: (String) -> List<User> = { q ->
        val clean = q.removePrefix("@").trim()
        creators.filter {
            clean.isEmpty() || it.displayUsername.contains(clean, ignoreCase = true) || it.name.contains(clean, ignoreCase = true)
        }
    },
    isLoading: Boolean = false,
    onEditPost: ((Post) -> Unit)? = null,
    onDeletePost: ((String) -> Unit)? = null,
    onOpenTaggedPeople: ((Post) -> Unit)? = null,
    onResharePost: ((Post) -> Unit)? = null,
    onRemoveMyTag: ((String) -> Unit)? = null,
    onOpenOriginalPost: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var activeCommentPostId by remember { mutableStateOf<String?>(null) }
    var activeSharePost by remember { mutableStateOf<Post?>(null) }
    var shareSnackbarVisible by remember { mutableStateOf(false) }
    var repostSnackbarVisible by remember { mutableStateOf(false) }

    val activeCommentPost = posts.find { it.id == activeCommentPostId }

    Box(modifier = modifier.fillMaxSize()) {
        if (isLoading) {
            FeedSkeletonLoading()
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("home_feed_list"),
                contentPadding = PaddingValues(vertical = 8.dp)
            ) {
            // Horizontal Creator Story / StarClips bar
            item {
                CreatorStoryBar(
                    currentUser = currentUser,
                    creators = creators,
                    stories = stories,
                    onStoryClick = onStoryClick,
                    onCreatorClick = onCreatorClick,
                    onOpenLive = { onOpenLiveStream("live_aarav") },
                    onOpenStoryCamera = onOpenStoryCamera,
                    onOpenReelCamera = onOpenReelCamera
                )
                Spacer(modifier = Modifier.height(10.dp))
            }

            // Creator Spotlight Spotlight Hero Banner
            if (spotlights.isNotEmpty()) {
                item {
                    val featuredSpotlight = spotlights.first()
                    SpotlightHeroCard(
                        spotlight = featuredSpotlight,
                        onCreatorClick = { onCreatorClick(featuredSpotlight.creator.id) },
                        onToggleFan = { onToggleFan(featuredSpotlight.creator.id) },
                        onSeeAll = { onOpenSpotlightModal(null) }
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                }
            }

            // AI Help Quick Banner
            item {
                AiHelpBanner(onClick = onOpenAiHelp)
                Spacer(modifier = Modifier.height(14.dp))
            }

            // Official APK Download & Social Friends Invite Card (Requirement 4)
            item {
                AppDownloadCard(
                    onShareApp = onShareApp
                )
                Spacer(modifier = Modifier.height(14.dp))
            }

            // Feed Posts
            items(posts, key = { it.id }) { post ->
                PostCard(
                    post = post,
                    currentUserId = currentUser.id,
                    onToggleLike = { onToggleLike(post.id) },
                    onToggleSave = { onToggleSave(post.id) },
                    onCommentClick = { activeCommentPostId = post.id },
                    onShareClick = {
                        activeSharePost = post
                        onSharePost(post.id)
                    },
                    onRepostClick = {
                        onRepostPost(post.id)
                        repostSnackbarVisible = true
                    },
                    onCreatorClick = { onCreatorClick(post.authorId) },
                    onCollaboratorClick = onCreatorClick,
                    onMentionClick = onMentionClick,
                    onReport = { onReportPost(post.id) },
                    onToggleFan = { onToggleFan(post.authorId) },
                    onEditPost = onEditPost?.let { cb -> { cb(post) } },
                    onDeletePost = onDeletePost?.let { cb -> { cb(post.id) } },
                    onOpenTaggedPeople = onOpenTaggedPeople?.let { cb -> { cb(post) } },
                    onReshareClick = onResharePost?.let { cb -> { cb(post) } },
                    onRemoveMyTag = onRemoveMyTag?.let { cb -> { cb(post.id) } },
                    onOpenOriginalPost = onOpenOriginalPost
                )
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

        // Interactive Share Media Bottom Sheet (Direct DM Share + Group Chat Share + System Share)
        if (activeSharePost != null) {
            ShareMediaBottomSheet(
                post = activeSharePost!!,
                friends = creators.filter { it.id != currentUser.id },
                groups = groupChats,
                onSendDirectMessage = { partnerId, postId ->
                    onDirectMessagePost(partnerId, postId)
                    onSharePost(postId)
                },
                onSendGroupMessage = { groupId, postId ->
                    onSendGroupPost(groupId, postId)
                    onSharePost(postId)
                },
                onNativeShareComplete = {
                    onSharePost(activeSharePost!!.id)
                },
                onDismiss = { activeSharePost = null }
            )
        }

        // Comments Bottom Sheet
        if (activeCommentPost != null) {
            CommentsBottomSheet(
                post = activeCommentPost,
                onAddComment = { text -> onAddComment(activeCommentPost.id, text) },
                onReportComment = onReportComment,
                onSearchCreators = onSearchCreators,
                onMentionClick = { username ->
                    activeCommentPostId = null
                    onMentionClick(username)
                },
                onDismiss = { activeCommentPostId = null }
            )
        }

        // Share Confirmation Banner
        if (shareSnackbarVisible) {
            Snackbar(
                action = {
                    TextButton(onClick = { shareSnackbarVisible = false }) {
                        Text("OK", color = VipGold)
                    }
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(16.dp)
            ) {
                Text("Post link copied & shared to your Friends!")
            }
        }

        // Repost Confirmation Banner
        if (repostSnackbarVisible) {
            Snackbar(
                action = {
                    TextButton(onClick = { repostSnackbarVisible = false }) {
                        Text("OK", color = ReachCyanGlow)
                    }
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(16.dp)
            ) {
                Text("Reposted to your Friends & Fans")
            }
        }
    }
}

@Composable
fun CreatorStoryBar(
    currentUser: User,
    creators: List<User>,
    stories: List<Post> = emptyList(),
    onStoryClick: (Post) -> Unit = {},
    onCreatorClick: (String) -> Unit,
    onOpenLive: () -> Unit,
    onOpenStoryCamera: () -> Unit = {},
    onOpenReelCamera: () -> Unit = {}
) {
    val myStory = remember(stories, currentUser.id) {
        stories.firstOrNull { it.includesCreator(currentUser.id) }
    }

    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Add Story (Your Story + Camera trigger)
        item {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clickable {
                        if (myStory != null) onStoryClick(myStory) else onOpenStoryCamera()
                    }
                    .testTag("story_current_user")
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .then(
                            if (myStory != null) {
                                Modifier.border(
                                    2.dp,
                                    Brush.linearGradient(listOf(StarPrimary, Color(0xFFEC4899), VipGold)),
                                    CircleShape
                                )
                            } else {
                                Modifier.border(
                                    1.dp,
                                    MaterialTheme.colorScheme.outlineVariant,
                                    CircleShape
                                )
                            }
                        )
                        .padding(3.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        UserAvatar(user = currentUser, size = 56.dp)
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                                .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape)
                                .clickable { onOpenStoryCamera() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = "Add Story",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(5.dp))
                Text(
                    text = if (myStory != null) "Your story" else "Add story",
                    fontSize = 11.sp,
                    fontWeight = if (myStory != null) FontWeight.SemiBold else FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        // New Reel Quick Action Button
        item {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clickable { onOpenReelCamera() }
                    .testTag("story_new_reel_button")
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .border(
                            1.5.dp,
                            Brush.linearGradient(listOf(StarPrimary, ReachCyanGlow)),
                            CircleShape
                        )
                        .padding(3.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Filled.Videocam,
                                contentDescription = "Record Reel",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "REEL",
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(5.dp))
                Text(
                    text = "New Reel",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        // Watch Live Item (Watch community streams)
        item {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clickable { onOpenLive() }
                    .testTag("story_watch_live_badge")
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .border(
                            1.5.dp,
                            Brush.linearGradient(listOf(Color(0xFFEF4444), StreakFlame)),
                            CircleShape
                        )
                        .padding(3.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFEF4444))
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = "LIVE",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFEF4444)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(5.dp))
                Text(
                    text = "Watch Live",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        // Community Creators
        items(creators, key = { it.id }) { creator ->
            val creatorStory = remember(stories, creator.id) {
                stories.firstOrNull { it.includesCreator(creator.id) }
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clickable {
                        if (creatorStory != null) onStoryClick(creatorStory)
                        else onCreatorClick(creator.id)
                    }
                    .testTag("story_creator_${creator.id}")
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .then(
                            when {
                                creatorStory != null -> Modifier.border(
                                    width = 2.dp,
                                    brush = Brush.linearGradient(listOf(StarPrimary, ReachCyanGlow, VipGold)),
                                    shape = CircleShape
                                )
                                creator.isFriend -> Modifier.border(
                                    width = 1.25.dp,
                                    color = FriendEmerald.copy(alpha = 0.65f),
                                    shape = CircleShape
                                )
                                else -> Modifier.border(
                                    width = 1.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant,
                                    shape = CircleShape
                                )
                            }
                        )
                        .padding(3.dp),
                    contentAlignment = Alignment.Center
                ) {
                    UserAvatar(user = creator, size = 56.dp)
                }
                Spacer(modifier = Modifier.height(5.dp))
                Text(
                    text = creator.name.split(" ").first(),
                    fontSize = 11.sp,
                    fontWeight = if (creatorStory != null) FontWeight.SemiBold else FontWeight.Normal,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
fun SpotlightHeroCard(
    spotlight: CreatorSpotlight,
    onCreatorClick: () -> Unit,
    onToggleFan: () -> Unit,
    onSeeAll: () -> Unit
) {
    val creator = spotlight.creator
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        border = androidx.compose.foundation.BorderStroke(
            0.75.dp,
            MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .testTag("spotlight_hero_card")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            // Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = VipGold.copy(alpha = 0.14f),
                        border = androidx.compose.foundation.BorderStroke(0.5.dp, VipGold.copy(alpha = 0.35f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                tint = VipGold,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "SPOTLIGHT",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = VipGold
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        Text(
                            text = spotlight.metric.badgeText,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                        )
                    }
                }

                TextButton(
                    onClick = onSeeAll,
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                ) {
                    Text(
                        text = "Explore all",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    Icon(
                        imageVector = Icons.Filled.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Creator Info & Reason
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onCreatorClick() }
            ) {
                UserAvatar(user = creator, size = 46.dp)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = creator.name,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.5.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (creator.isPremiumActive() && creator.isBadgeVisible("vip_star")) {
                            Spacer(modifier = Modifier.width(4.dp))
                            VerifiedBadge(size = 14.dp)
                        }
                    }
                    Text(
                        text = spotlight.spotlightTagline,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                FanFriendButton(
                    user = creator,
                    onToggleFan = onToggleFan,
                    compact = true
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Reason Why Featured
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "“${spotlight.reasonWhyFeatured}”",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 17.sp,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }
    }
}

@Composable
fun AiHelpBanner(onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = androidx.compose.foundation.BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .clickable { onClick() }
            .testTag("ai_help_home_banner")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            brush = Brush.linearGradient(listOf(StarPrimary, StarPrimaryVariant))
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = "AI Help",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "AKASH SOCIAL AI Assistant",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Ask about Fans, VIP Star, Streaks, Reach & music tools",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Icon(
                imageVector = Icons.Filled.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun PostCard(
    post: Post,
    currentUserId: String,
    onToggleLike: () -> Unit,
    onToggleSave: () -> Unit,
    onCommentClick: () -> Unit,
    onShareClick: () -> Unit,
    onRepostClick: () -> Unit = {},
    onCreatorClick: () -> Unit,
    onCollaboratorClick: (String) -> Unit = { onCreatorClick() },
    onMentionClick: (String) -> Unit = {},
    onReport: () -> Unit,
    onToggleFan: () -> Unit,
    onEditPost: (() -> Unit)? = null,
    onDeletePost: (() -> Unit)? = null,
    onOpenTaggedPeople: (() -> Unit)? = null,
    onReshareClick: (() -> Unit)? = null,
    onRemoveMyTag: (() -> Unit)? = null,
    onOpenOriginalPost: ((String) -> Unit)? = null
) {
    val likeScale by animateFloatAsState(
        targetValue = if (post.isLiked) 1.25f else 1.0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "post_like_scale"
    )
    val saveScale by animateFloatAsState(
        targetValue = if (post.isSaved) 1.22f else 1.0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "post_save_scale"
    )

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .testTag("post_card_${post.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            // Friends/Fans Activity Recommendation Pill
            if (post.activityRecommendation != null) {
                val act = post.activityRecommendation!!
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = androidx.compose.foundation.BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp)
                        .testTag("post_activity_pill_${post.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            modifier = Modifier
                                .size(20.dp)
                                .clickable { onCreatorClick() }
                        ) {
                            if (act.friendAvatarRes != null) {
                                Image(
                                    painter = painterResource(id = act.friendAvatarRes!!),
                                    contentDescription = act.friendName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(MaterialTheme.colorScheme.primary),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = act.friendName.take(1),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = when (act.activityType) {
                                "LIKE" -> Icons.Filled.Favorite
                                "COMMENT" -> Icons.Filled.ChatBubble
                                "ENJOY" -> Icons.Filled.PlayCircle
                                else -> Icons.Filled.Handshake
                            },
                            contentDescription = null,
                            tint = when (act.activityType) {
                                "LIKE" -> Color(0xFFEF4444)
                                "COMMENT" -> MaterialTheme.colorScheme.primary
                                "ENJOY" -> MaterialTheme.colorScheme.secondary
                                else -> FriendEmerald
                            },
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = when (act.activityType) {
                                "LIKE" -> "${act.friendName} liked this post"
                                "COMMENT" -> "${act.friendName} commented on this post"
                                "ENJOY" -> "${act.friendName} enjoyed this reel"
                                else -> "${act.friendName}: ${act.activityText}"
                            },
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Post Header
            var showPostOptionsMenu by remember { mutableStateOf(false) }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (post.isSharedCollaboration) {
                    CollaboratorHeaderRow(
                        post = post,
                        onCreatorClick = onCollaboratorClick,
                        darkSurface = false,
                        showBadge = true,
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clickable { onCreatorClick() }
                            .weight(1f)
                    ) {
                        UserAvatar(
                            user = User(
                                id = post.authorId,
                                name = post.authorName,
                                username = post.authorUsername,
                                bio = "",
                                fansCount = 0,
                                friendsCount = 0,
                                postsCount = 0,
                                videosCount = 0,
                                totalReach = 0,
                                streakDays = 0,
                                vipStarActive = post.authorHasVipStar,
                                isDeveloper = post.authorHasDeveloperBadge || post.authorId == "user_akash_dev",
                                isCreator = post.authorHasCreatorBadge || post.authorId == "user_akash_dev"
                            ),
                            size = 42.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = post.authorName,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.5.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (post.authorHasVipStar || post.authorId == "user_akash_dev") {
                                    Spacer(modifier = Modifier.width(5.dp))
                                    VerifiedBadge(size = 14.dp)
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = post.authorUsername,
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = " • ${post.timestampText}",
                                    fontSize = 11.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (post.privacy != PostPrivacy.PUBLIC) {
                                    Text(
                                        text = if (post.privacy == PostPrivacy.CLOSE_FRIENDS) " • Close Friends" else " • Friends",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (post.privacy == PostPrivacy.CLOSE_FRIENDS) FriendEmerald else ReachCyanGlow
                                    )
                                }
                            }
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Post Type Badge
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        Text(
                            text = when (post.type) {
                                PostType.PHOTO -> if (post.effectiveMediaUris.size > 1) "Carousel" else "Photo"
                                PostType.VIDEO -> "Video"
                                PostType.STAR_CLIP -> "StarClip"
                                PostType.REEL -> "Reel"
                                PostType.STORY -> "Story"
                            },
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }

                    val isAuthor = currentUserId == post.authorId
                    val isTaggedViewer = post.isUserTagged(currentUserId)
                    val hasRichMenu = (isAuthor && (onEditPost != null || onDeletePost != null)) ||
                        (isTaggedViewer && onRemoveMyTag != null) ||
                        onReshareClick != null ||
                        (post.mediaTags.isNotEmpty() && onOpenTaggedPeople != null)
                    Box {
                        IconButton(
                            onClick = {
                                if (hasRichMenu) {
                                    showPostOptionsMenu = true
                                } else {
                                    onReport()
                                }
                            },
                            modifier = Modifier.testTag("post_options_button_${post.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = "Options",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        DropdownMenu(
                            expanded = showPostOptionsMenu,
                            onDismissRequest = { showPostOptionsMenu = false }
                        ) {
                            if (isAuthor && onEditPost != null) {
                                DropdownMenuItem(
                                    text = { Text("Edit & Collaborators") },
                                    leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) },
                                    onClick = {
                                        showPostOptionsMenu = false
                                        onEditPost()
                                    },
                                    modifier = Modifier.testTag("post_menu_edit_${post.id}")
                                )
                            }
                            if (onReshareClick != null) {
                                DropdownMenuItem(
                                    text = { Text("Reshare to Story or Feed") },
                                    leadingIcon = { Icon(Icons.Filled.Repeat, contentDescription = null) },
                                    onClick = {
                                        showPostOptionsMenu = false
                                        onReshareClick()
                                    },
                                    modifier = Modifier.testTag("post_menu_reshare_${post.id}")
                                )
                            }
                            if (post.mediaTags.isNotEmpty() && onOpenTaggedPeople != null) {
                                DropdownMenuItem(
                                    text = { Text("Tagged People (${post.mediaTags.size})") },
                                    leadingIcon = { Icon(Icons.Filled.LocalOffer, contentDescription = null) },
                                    onClick = {
                                        showPostOptionsMenu = false
                                        onOpenTaggedPeople()
                                    },
                                    modifier = Modifier.testTag("post_menu_tagged_people_${post.id}")
                                )
                            }
                            if (isTaggedViewer && onRemoveMyTag != null) {
                                DropdownMenuItem(
                                    text = { Text("Remove My Tag", color = MaterialTheme.colorScheme.error) },
                                    leadingIcon = {
                                        Icon(Icons.Filled.PersonRemove, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                    },
                                    onClick = {
                                        showPostOptionsMenu = false
                                        onRemoveMyTag()
                                    },
                                    modifier = Modifier.testTag("post_menu_remove_tag_${post.id}")
                                )
                            }
                            if (isAuthor && onDeletePost != null) {
                                DropdownMenuItem(
                                    text = { Text("Delete Post", color = MaterialTheme.colorScheme.error) },
                                    leadingIcon = {
                                        Icon(Icons.Filled.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                    },
                                    onClick = {
                                        showPostOptionsMenu = false
                                        onDeletePost()
                                    },
                                    modifier = Modifier.testTag("post_menu_delete_${post.id}")
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("Report Post") },
                                leadingIcon = { Icon(Icons.Filled.Flag, contentDescription = null) },
                                onClick = {
                                    showPostOptionsMenu = false
                                    onReport()
                                }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            post.reshareAttribution?.let { attr ->
                ReshareAttributionCard(
                    attribution = attr,
                    onOpenOriginalPost = { origId -> onOpenOriginalPost?.invoke(origId) },
                    onCreatorClick = onCollaboratorClick
                )
                Spacer(modifier = Modifier.height(10.dp))
            }

            // Media Display
            if (!post.mediaUri.isNullOrBlank() &&
                (post.type == PostType.VIDEO || post.type == PostType.REEL || post.type == PostType.STAR_CLIP || post.type == PostType.STORY)
            ) {
                val cropAspect = try {
                    post.videoCropAspect?.let { VideoCropAspect.valueOf(it) } ?: VideoCropAspect.ORIGINAL
                } catch (_: Exception) {
                    VideoCropAspect.ORIGINAL
                }
                Box(modifier = Modifier.fillMaxWidth()) {
                    ExoVideoPreviewPlayer(
                        mediaUri = post.mediaUri,
                        trimStartMs = post.trimStartMs,
                        trimEndMs = post.trimEndMs,
                        cropAspect = cropAspect,
                        isMuted = false,
                        autoPlay = false,
                        thumbnailUri = post.thumbnailUri,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 200.dp, max = 320.dp)
                    )
                    if (post.mediaTags.isNotEmpty() && onOpenTaggedPeople != null) {
                        TaggedPeopleIndicatorPill(
                            tagCount = post.mediaTags.size,
                            pinsVisible = false,
                            onClick = onOpenTaggedPeople,
                            testTagValue = "tagged_indicator_pill_${post.id}",
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(8.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
            } else if (post.type == PostType.PHOTO && post.effectiveMediaUris.isNotEmpty()) {
                TaggedMediaFrame(
                    postId = post.id,
                    mediaUris = post.effectiveMediaUris,
                    mediaTags = post.mediaTags,
                    onCreatorClick = onCollaboratorClick,
                    onOpenTaggedList = { onOpenTaggedPeople?.invoke() },
                    height = if (post.effectiveMediaUris.size > 1) 260.dp else 236.dp
                )
                Spacer(modifier = Modifier.height(10.dp))
            } else if (post.mediaRes != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(236.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                ) {
                    Image(
                        painter = painterResource(id = post.mediaRes),
                        contentDescription = "Post Artwork",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    if (post.mediaTags.isNotEmpty() && onOpenTaggedPeople != null) {
                        TaggedPeopleIndicatorPill(
                            tagCount = post.mediaTags.size,
                            pinsVisible = false,
                            onClick = onOpenTaggedPeople,
                            testTagValue = "tagged_indicator_pill_${post.id}",
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(8.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
            } else if (post.type == PostType.STAR_CLIP || post.type == PostType.REEL || post.type == PostType.STORY) {
                // Short-form vertical preview canvas
                val typeLabel = when (post.type) {
                    PostType.REEL -> "Reel • ${if (post.videoDurationSeconds > 0) "${post.videoDurationSeconds}s" else "45s"}"
                    PostType.STORY -> "Story • ${if (post.videoDurationSeconds > 0) "${post.videoDurationSeconds}s" else "Moment"}"
                    else -> "StarClip • ${post.videoDurationSeconds}s"
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(188.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            brush = Brush.verticalGradient(
                                listOf(Color(0xFF0F172A), Color(0xFF1E293B))
                            )
                        )
                        .border(0.75.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.16f))
                                .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = "Play Media",
                                tint = Color.White,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = typeLabel,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color.White.copy(alpha = 0.88f)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
            }

            // Audio Track Pill (if sound attached)
            if (post.audioTrack != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = androidx.compose.foundation.BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MusicNote,
                            contentDescription = "Audio track",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "${post.audioTrack.title} • ${post.audioTrack.artist}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        Text(
                            text = "${post.audioTrack.durationSeconds}s",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Caption with clickable @mention links
            ClickableMentionText(
                text = post.caption,
                onMentionClick = onMentionClick,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 14.5.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    lineHeight = 20.sp
                )
            )

            // Hashtags
            if (post.hashtags.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    post.hashtags.forEach { tag ->
                        Text(
                            text = tag,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            if ((post.mediaTags.isNotEmpty() && onOpenTaggedPeople != null) || onReshareClick != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (post.mediaTags.isNotEmpty() && onOpenTaggedPeople != null) {
                        AssistChip(
                            onClick = onOpenTaggedPeople,
                            leadingIcon = {
                                Icon(Icons.Filled.LocalOffer, contentDescription = null, modifier = Modifier.size(14.dp))
                            },
                            label = {
                                Text(
                                    text = if (post.mediaTags.size == 1) {
                                        "@${post.mediaTags.first().username.removePrefix("@")}"
                                    } else {
                                        "${post.mediaTags.size} tagged"
                                    },
                                    fontSize = 11.5.sp
                                )
                            },
                            modifier = Modifier
                                .heightIn(min = 36.dp)
                                .testTag("post_tagged_chip_${post.id}")
                        )
                    }
                    if (onReshareClick != null) {
                        AssistChip(
                            onClick = onReshareClick,
                            leadingIcon = {
                                Icon(Icons.Filled.AutoStories, contentDescription = null, modifier = Modifier.size(14.dp))
                            },
                            label = { Text("Reshare", fontSize = 11.5.sp) },
                            modifier = Modifier
                                .heightIn(min = 36.dp)
                                .testTag("reshare_post_${post.id}")
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
            )
            Spacer(modifier = Modifier.height(8.dp))

            // Subtle Reach & Performance Telemetry Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.TrendingUp,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "${post.reachCount} reach",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }

                Text(
                    text = "${post.viewsCount} views",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text(
                    text = "${post.sharesCount} shares",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text(
                    text = "${post.savesCount} saves",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Action Buttons Row: Like, Comment, Share, Save
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Like Button
                    IconButton(
                        onClick = onToggleLike,
                        modifier = Modifier.testTag("like_post_${post.id}")
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (post.isLiked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                contentDescription = "Like",
                                tint = if (post.isLiked) Color.Red else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.scale(likeScale)
                            )
                        }
                    }
                    Text(
                        text = post.likesCount.toString(),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.width(10.dp))

                    // Comment Button
                    IconButton(
                        onClick = onCommentClick,
                        modifier = Modifier.testTag("comment_post_${post.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ChatBubbleOutline,
                            contentDescription = "Comment",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = post.commentsCount.toString(),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.width(10.dp))

                    // Share Button
                    IconButton(
                        onClick = onShareClick,
                        modifier = Modifier.testTag("share_post_${post.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Share,
                            contentDescription = "Share",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    // Repost / Retweet Button
                    IconButton(
                        onClick = onRepostClick,
                        modifier = Modifier.testTag("repost_post_${post.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Repeat,
                            contentDescription = "Repost",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = post.repostsCount.toString(),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Save / Bookmark Button
                IconButton(
                    onClick = onToggleSave,
                    modifier = Modifier.testTag("save_post_${post.id}")
                ) {
                    Icon(
                        imageVector = if (post.isSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                        contentDescription = "Save",
                        tint = if (post.isSaved) VipGold else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.scale(saveScale)
                    )
                }

            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommentsBottomSheet(
    post: Post,
    onAddComment: (String) -> Unit,
    onReportComment: ((commentId: String, text: String, authorId: String) -> Unit)? = null,
    onSearchCreators: (String) -> List<User> = { emptyList() },
    onMentionClick: (String) -> Unit = {},
    onDismiss: () -> Unit
) {
    var commentInput by remember { mutableStateOf("") }
    val activeMentionQuery = remember(commentInput) { extractActiveMentionQuery(commentInput) }
    val mentionSuggestions = remember(activeMentionQuery) {
        if (activeMentionQuery == null) emptyList() else onSearchCreators(activeMentionQuery)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.testTag("comments_bottom_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Comments (${post.comments.size})",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                IconButton(onClick = onDismiss) {
                    Icon(imageVector = Icons.Default.Close, contentDescription = "Close")
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Comments List
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 280.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (post.comments.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Be the first Fan to comment!",
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    items(post.comments) { comment ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(StarPrimary.copy(alpha = 0.3f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = comment.authorName.take(1),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = Color.White
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = comment.authorName,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    if (comment.hasVipStar) {
                                        Spacer(modifier = Modifier.width(4.dp))
                                        VerifiedBadge(size = 12.dp)
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = comment.timestampText,
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                ClickableMentionText(
                                    text = comment.text,
                                    onMentionClick = onMentionClick,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontSize = 13.sp,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        lineHeight = 17.sp
                                    )
                                )
                            }
                            if (onReportComment != null) {
                                IconButton(
                                    onClick = { onReportComment(comment.id, comment.text, comment.authorId) },
                                    modifier = Modifier
                                        .size(24.dp)
                                        .testTag("report_comment_${comment.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Flag,
                                        contentDescription = "Report Comment",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (activeMentionQuery != null && mentionSuggestions.isNotEmpty()) {
                MentionSuggestionsCard(
                    query = activeMentionQuery,
                    suggestions = mentionSuggestions,
                    onSelectCreator = { creator ->
                        commentInput = insertMentionIntoText(commentInput, creator.displayUsername)
                    }
                )
                Spacer(modifier = Modifier.height(8.dp))
            }

            // Add Comment Input
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = commentInput,
                    onValueChange = { commentInput = it },
                    placeholder = { Text("Comment or @mention a creator...", fontSize = 13.sp) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("add_comment_input"),
                    shape = RoundedCornerShape(24.dp),
                    singleLine = true
                )
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = {
                        if (commentInput.isNotBlank()) {
                            onAddComment(commentInput)
                            commentInput = ""
                        }
                    },
                    shape = RoundedCornerShape(20.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = StarPrimary),
                    modifier = Modifier.testTag("submit_comment_button")
                ) {
                    Text("Send")
                }
            }
        }
    }
}
