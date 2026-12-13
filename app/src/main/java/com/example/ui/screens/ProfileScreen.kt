package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.model.*
import com.example.ui.components.*
import com.example.ui.theme.*

@Composable
fun ProfileScreen(
    user: User,
    isCurrentUser: Boolean,
    userPosts: List<Post>,
    onToggleFan: (String) -> Unit,
    onStartCall: (User, CallType) -> Unit,
    onOpenChat: (String) -> Unit,
    onOpenHelpSupport: () -> Unit,
    onOpenAdminCenter: () -> Unit,
    onOpenAiHelp: () -> Unit,
    onBlockUser: (String) -> Unit,
    onReportUser: (String) -> Unit,
    onRestrictUser: ((String) -> Unit)? = null,
    onMuteUser: ((String) -> Unit)? = null,
    onUpdateProfile: (name: String, username: String, bio: String, avatarUri: String?, removeAvatar: Boolean, socialLinks: SocialLinksAndContact) -> Result<Unit> = { _, _, _, _, _, _ -> Result.success(Unit) },
    onOpenCategories: () -> Unit = {},
    onLinkAccount: () -> Unit = {},
    savedAccounts: List<User> = emptyList(),
    onSwitchAccount: (String) -> Unit = {},
    onCreateNewAccount: (String, String, String, Boolean) -> Unit = { _, _, _, _ -> },
    favouriteSong: AudioTrack? = null,
    isPlayingFavouriteSong: Boolean = false,
    onTogglePlayFavouriteSong: (AudioTrack) -> Unit = {},
    onOpenMusicPicker: () -> Unit = {},
    onRemoveFavouriteSong: () -> Unit = {},
    userNote: SocialNote? = null,
    onOpenCreateNote: () -> Unit = {},
    onNoteClick: (SocialNote) -> Unit = {},
    isLoading: Boolean = false,
    onBack: (() -> Unit)? = null,
    onLogout: (() -> Unit)? = null,
    onOpenPremium: (() -> Unit)? = null,
    achievements: List<AchievementItem> = emptyList(),
    onClaimAchievement: ((String) -> Unit)? = null,
    collaborations: List<PostCollaboration> = emptyList(),
    onOpenCollaborationsHub: (() -> Unit)? = null,
    onLeaveCollaboration: ((String) -> Unit)? = null,
    onEditPost: ((Post) -> Unit)? = null,
    onDeletePost: ((String) -> Unit)? = null,
    onCreatorClick: ((String) -> Unit)? = null,
    taggedPosts: List<Post> = emptyList(),
    onRemoveMyTag: ((String) -> Unit)? = null,
    onResharePost: ((Post) -> Unit)? = null,
    onOpenTaggedPeople: ((Post) -> Unit)? = null,
    onOpenOriginalPost: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableStateOf("Posts") } // "Posts", "Clips", "Tagged", "Milestones", "Analytics"
    var isEditingProfile by remember { mutableStateOf(false) }
    var isAccountSwitcherOpen by remember { mutableStateOf(false) }
    var isCreateAccountOpen by remember { mutableStateOf(false) }
    var isLogoutConfirmationOpen by remember { mutableStateOf(false) }
    var showPremiumDetailsDialog by remember { mutableStateOf(false) }
    var leaveConfirmCollab by remember { mutableStateOf<PostCollaboration?>(null) }
    val context = LocalContext.current

    if (isLoading) {
        ProfileSkeletonLoading(modifier = modifier)
        return
    }

    if (isEditingProfile) {
        EditProfileDialog(
            user = user,
            onSave = onUpdateProfile,
            onOpenMusicPicker = onOpenMusicPicker,
            selectedFavouriteSong = user.favouriteSong ?: favouriteSong,
            onRemoveFavouriteSong = onRemoveFavouriteSong,
            onDismiss = { isEditingProfile = false }
        )
    }

    if (isAccountSwitcherOpen) {
        AccountSwitcherBottomSheet(
            currentUserId = user.id,
            accounts = if (savedAccounts.isNotEmpty()) savedAccounts else listOf(user),
            onSwitchAccount = onSwitchAccount,
            onOpenCreateAccount = { isCreateAccountOpen = true },
            onDismiss = { isAccountSwitcherOpen = false }
        )
    }

    if (isCreateAccountOpen) {
        CreateAccountDialog(
            onConfirm = { name, username, bio, isCreator ->
                onCreateNewAccount(name, username, bio, isCreator)
            },
            onDismiss = { isCreateAccountOpen = false }
        )
    }

    if (showPremiumDetailsDialog) {
        PremiumMembershipDetailsDialog(
            user = user,
            isCurrentUser = isCurrentUser,
            onManageOrRenew = onOpenPremium,
            onDismiss = { showPremiumDetailsDialog = false }
        )
    }

    // Filter posts according to active tab
    val filteredPosts = remember(selectedTab, userPosts, taggedPosts) {
        when (selectedTab) {
            "Clips" -> userPosts.filter { it.type == PostType.STAR_CLIP || it.type == PostType.REEL || it.type == PostType.VIDEO }
            "Posts" -> userPosts.filter { it.type == PostType.PHOTO || it.type == PostType.STORY || (it.type != PostType.STAR_CLIP && it.type != PostType.REEL) }
            "Tagged" -> taggedPosts
            else -> userPosts
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("profile_screen_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Back Button if secondary screen
        if (onBack != null) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("profile_back_button")
                    ) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                    Text(
                        text = user.username.removePrefix("@"),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    if (!isCurrentUser) {
                        var showProfileMenu by remember { mutableStateOf(false) }
                        Box {
                            IconButton(onClick = { showProfileMenu = true }) {
                                Icon(Icons.Default.MoreVert, contentDescription = "Options")
                            }
                            DropdownMenu(
                                expanded = showProfileMenu,
                                onDismissRequest = { showProfileMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Report Profile") },
                                    leadingIcon = { Icon(Icons.Filled.Flag, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                                    onClick = {
                                        showProfileMenu = false
                                        onReportUser(user.id)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(if (user.isBlocked) "Unblock Account" else "Block Account") },
                                    leadingIcon = { Icon(Icons.Filled.Block, contentDescription = null) },
                                    onClick = {
                                        showProfileMenu = false
                                        onBlockUser(user.id)
                                    }
                                )
                                if (onRestrictUser != null) {
                                    DropdownMenuItem(
                                        text = { Text(if (user.isRestricted) "Unrestrict Account" else "Restrict Account") },
                                        leadingIcon = { Icon(Icons.Filled.Shield, contentDescription = null) },
                                        onClick = {
                                            showProfileMenu = false
                                            onRestrictUser(user.id)
                                        }
                                    )
                                }
                                if (onMuteUser != null) {
                                    DropdownMenuItem(
                                        text = { Text(if (user.isMuted) "Unmute Account" else "Mute Account") },
                                        leadingIcon = { Icon(Icons.Filled.VolumeMute, contentDescription = null) },
                                        onClick = {
                                            showProfileMenu = false
                                            onMuteUser(user.id)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Blocked Account Notice Banner if user is blocked
        if (user.isBlocked && !isCurrentUser) {
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth().testTag("profile_blocked_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Filled.Block, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "You have blocked this account.",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                        TextButton(onClick = { onBlockUser(user.id) }) {
                            Text("Unblock", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }

        // Profile Header Card
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                border = androidx.compose.foundation.BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_header_card")
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    // Avatar & Badges Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Box(contentAlignment = Alignment.BottomEnd) {
                            UserAvatar(user = user, size = 68.dp)
                            if (userNote != null) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    border = androidx.compose.foundation.BorderStroke(0.75.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                                    shadowElevation = 2.dp,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .offset(x = 10.dp, y = (-12).dp)
                                        .clickable { onNoteClick(userNote) }
                                        .testTag("profile_note_bubble")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (userNote.musicTrack != null) {
                                            Icon(
                                                imageVector = Icons.Filled.MusicNote,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(11.dp)
                                            )
                                            Spacer(modifier = Modifier.width(3.dp))
                                        }
                                        Text(
                                            text = userNote.text.take(20) + if (userNote.text.length > 20) "..." else "",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            } else if (isCurrentUser) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primary,
                                    border = androidx.compose.foundation.BorderStroke(1.5.dp, MaterialTheme.colorScheme.surfaceContainerLow),
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clickable { onOpenCreateNote() }
                                        .testTag("profile_add_note_badge")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Filled.Add, contentDescription = "Add Note", tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(14.dp))
                                    }
                                }
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .padding(start = 8.dp)
                                .horizontalScroll(rememberScrollState())
                        ) {
                            StreakChip(streakDays = user.streakDays)
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Name, Single Clickable Blue Verification Tick, and Username
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = user.name,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (user.isPremiumActive() && user.isBadgeVisible("vip_star")) {
                            Spacer(modifier = Modifier.width(6.dp))
                            VerifiedBadge(
                                size = 18.dp,
                                onClick = { showPremiumDetailsDialog = true }
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = if (isCurrentUser) Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { isAccountSwitcherOpen = true }
                            .padding(vertical = 2.dp)
                        else Modifier
                    ) {
                        Text(
                            text = "@${user.username.removePrefix("@")}",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (isCurrentUser) {
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Filled.ArrowDropDown,
                                contentDescription = "Switch Account",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Bio
                    Text(
                        text = user.bio,
                        fontSize = 13.5.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.9f),
                        lineHeight = 19.sp
                    )

                    // Clickable Premium Membership Status Banner
                    if (user.isPremiumActive() && user.isBadgeVisible("vip_star")) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = androidx.compose.foundation.BorderStroke(
                                0.75.dp,
                                Brush.linearGradient(listOf(ReachCyanGlow.copy(alpha = 0.65f), StarPrimaryLight.copy(alpha = 0.45f)))
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("premium_membership_bio_badge")
                                .clickable { showPremiumDetailsDialog = true }
                        ) {
                            Row(
                                modifier = Modifier
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Verified,
                                    contentDescription = "Verified Premium Member",
                                    tint = ReachCyanGlow,
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "PREMIUM MEMBER OF AKASH SOCIAL",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = ReachCyanGlow,
                                        letterSpacing = 0.3.sp
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "Member of AKASH SOCIAL since ${user.getFormattedPremiumMemberSince()}",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Default.ChevronRight,
                                    contentDescription = "View Membership Details",
                                    tint = ReachCyanGlow.copy(alpha = 0.85f),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    // Profile Favourite Song Section (Genuine Royalty-Free Music Feature)
                    val activeSong = user.favouriteSong ?: favouriteSong
                    if (activeSong != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = androidx.compose.foundation.BorderStroke(
                                0.75.dp,
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("profile_favourite_song_card")
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        IconButton(
                                            onClick = { onTogglePlayFavouriteSong(activeSong) },
                                            modifier = Modifier.testTag("profile_fav_song_play_btn")
                                        ) {
                                            Icon(
                                                imageVector = if (isPlayingFavouriteSong) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                                contentDescription = if (isPlayingFavouriteSong) "Pause" else "Play",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Filled.MusicNote,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.secondary,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "FAVOURITE SONG",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.secondary,
                                            letterSpacing = 0.5.sp
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "• 100% Cleared",
                                            fontSize = 9.5.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = activeSong.title,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = "${activeSong.artist} • ${activeSong.durationSeconds / 60}:${(activeSong.durationSeconds % 60).toString().padStart(2, '0')}",
                                        fontSize = 11.5.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                                if (isCurrentUser) {
                                    IconButton(
                                        onClick = onOpenMusicPicker,
                                        modifier = Modifier.testTag("profile_fav_song_edit_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Edit,
                                            contentDescription = "Change Favourite Song",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = onRemoveFavouriteSong,
                                        modifier = Modifier.testTag("profile_fav_song_remove_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Close,
                                            contentDescription = "Remove Favourite Song",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Social Links & Contact Information Section
                    val social = user.socialLinks
                    val visibleLinks = remember(social, isCurrentUser) {
                        val list = mutableListOf<Triple<String, String, Boolean>>()
                        if (isCurrentUser) {
                            if (social.instagram.value.isNotBlank()) list.add(Triple("Instagram", social.instagram.value, social.instagram.isPublic))
                            if (social.linkedin.value.isNotBlank()) list.add(Triple("LinkedIn", social.linkedin.value, social.linkedin.isPublic))
                            if (social.google.value.isNotBlank()) list.add(Triple("Google", social.google.value, social.google.isPublic))
                            if (social.facebook.value.isNotBlank()) list.add(Triple("Facebook", social.facebook.value, social.facebook.isPublic))
                            if (social.phoneNumber.value.isNotBlank()) list.add(Triple("Phone", social.phoneNumber.value, social.phoneNumber.isPublic))
                        } else {
                            // Public profile visitors: ONLY public fields are visible!
                            if (social.instagram.isPublic && social.instagram.value.isNotBlank()) list.add(Triple("Instagram", social.instagram.value, true))
                            if (social.linkedin.isPublic && social.linkedin.value.isNotBlank()) list.add(Triple("LinkedIn", social.linkedin.value, true))
                            if (social.google.isPublic && social.google.value.isNotBlank()) list.add(Triple("Google", social.google.value, true))
                            if (social.facebook.isPublic && social.facebook.value.isNotBlank()) list.add(Triple("Facebook", social.facebook.value, true))
                            if (social.phoneNumber.isPublic && social.phoneNumber.value.isNotBlank()) list.add(Triple("Phone", social.phoneNumber.value, true))
                        }
                        list
                    }

                    if (visibleLinks.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("profile_social_links_section")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                visibleLinks.forEach { (platform, value, isPublic) ->
                                    Surface(
                                        shape = RoundedCornerShape(20.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        border = androidx.compose.foundation.BorderStroke(
                                            1.dp,
                                            if (isPublic) ReachCyanGlow.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                                        ),
                                        modifier = Modifier.clickable {
                                            try {
                                                val intent = if (platform == "Phone") {
                                                    android.content.Intent(android.content.Intent.ACTION_DIAL, android.net.Uri.parse("tel:${value.trim()}"))
                                                } else {
                                                    val url = if (value.startsWith("http://") || value.startsWith("https://")) value
                                                    else if (platform == "Instagram") "https://instagram.com/${value.removePrefix("@")}"
                                                    else if (platform == "LinkedIn") "https://linkedin.com/in/$value"
                                                    else if (platform == "Facebook") "https://facebook.com/$value"
                                                    else "https://$value"
                                                    android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))
                                                }
                                                context.startActivity(intent)
                                            } catch (_: Exception) {}
                                        }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = when (platform) {
                                                    "Instagram" -> Icons.Outlined.PhotoCamera
                                                    "LinkedIn" -> Icons.Outlined.WorkOutline
                                                    "Google" -> Icons.Outlined.Public
                                                    "Facebook" -> Icons.Outlined.Group
                                                    "Phone" -> Icons.Outlined.Phone
                                                    else -> Icons.Outlined.Link
                                                },
                                                contentDescription = platform,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = if (platform == "Phone") value else "@${value.removePrefix("@").take(16)}",
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            if (isCurrentUser) {
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Icon(
                                                    imageVector = if (isPublic) Icons.Outlined.Public else Icons.Outlined.Lock,
                                                    contentDescription = null,
                                                    tint = if (isPublic) ReachCyanGlow else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(11.dp)
                                                )
                                                Spacer(modifier = Modifier.width(2.dp))
                                                Text(
                                                    text = if (isPublic) "Public" else "Private",
                                                    fontSize = 9.5.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = if (isPublic) ReachCyanGlow else MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // PRIMARY STATS: Fans | Friends | Posts | Reach
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = androidx.compose.foundation.BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp, horizontal = 8.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // FANS STAT
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = user.fansCount.toString(),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Fans",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .width(0.75.dp)
                                    .height(26.dp)
                                    .background(MaterialTheme.colorScheme.outlineVariant)
                            )

                            // FRIENDS STAT
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = user.friendsCount.toString(),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    color = FriendEmerald
                                )
                                Text(
                                    text = "Friends",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .width(0.75.dp)
                                    .height(26.dp)
                                    .background(MaterialTheme.colorScheme.outlineVariant)
                            )

                            // POSTS STAT
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = user.postsCount.toString(),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Posts",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .width(0.75.dp)
                                    .height(26.dp)
                                    .background(MaterialTheme.colorScheme.outlineVariant)
                            )

                            // TOTAL REACH STAT
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "${user.totalReach}",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    color = ReachCyanGlow
                                )
                                Text(
                                    text = "Total Reach",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Profile Actions
                    if (isCurrentUser) {
                        // Current User Options
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { isEditingProfile = true },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("profile_edit_button")
                                 ) {
                                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Edit Profile", fontSize = 12.sp)
                                }

                                OutlinedButton(
                                    onClick = onOpenAiHelp,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("profile_ai_help_button")
                                ) {
                                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("AI Help", fontSize = 12.sp)
                                }

                                OutlinedButton(
                                    onClick = onOpenHelpSupport,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("profile_help_support_button")
                                ) {
                                    Icon(Icons.AutoMirrored.Outlined.HelpOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Support", fontSize = 12.sp)
                                }
                            }

                            if (onOpenCollaborationsHub != null) {
                                val pendingCollabCount = remember(collaborations, user.id) {
                                    collaborations.count {
                                        it.status == CollaborationStatus.PENDING &&
                                            (it.invitedCreatorId == user.id || it.originalCreatorId == user.id)
                                    }
                                }
                                FilledTonalButton(
                                    onClick = onOpenCollaborationsHub,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("profile_collaborations_button")
                                ) {
                                    Icon(Icons.Filled.Handshake, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (pendingCollabCount > 0) "Collaborations ($pendingCollabCount Pending)" else "Collaborations Hub",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            if (user.isGuest) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Filled.AccountCircle,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = "Guest Mode Active",
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 13.sp,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                        Text(
                                            text = "You are exploring AKASH SOCIAL as a guest. Register or sign in to save your profile permanently, earn verified badges, and unlock all creator features.",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Button(
                                            onClick = onLinkAccount,
                                            shape = RoundedCornerShape(10.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = MaterialTheme.colorScheme.primary
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("guest_upgrade_button")
                                        ) {
                                            Icon(Icons.AutoMirrored.Filled.Login, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Sign In / Register Account", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }

                            // Switch Account / Multi-Profile on Device
                            OutlinedButton(
                                onClick = { isAccountSwitcherOpen = true },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surface
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("switch_account_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.SwitchAccount,
                                    contentDescription = null,
                                    tint = ReachCyanGlow,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Switch Account / Multi-Profile (${if (savedAccounts.isNotEmpty()) savedAccounts.size else 1})",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            if (user.isOwner || user.id == "user_akash_dev") {
                                Button(
                                    onClick = onOpenAdminCenter,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFFD97706)
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("profile_admin_center_button")
                                ) {
                                    Icon(Icons.Filled.Shield, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Secure Owner Control Panel", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                }
                            }

                            if (onLogout != null) {
                                OutlinedButton(
                                    onClick = { isLogoutConfirmationOpen = true },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        contentColor = MaterialTheme.colorScheme.error
                                    ),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("profile_logout_button")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Log Out", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    } else {
                        // Other Creator Profile Actions: "Be a Fan", Message, Voice/Video Call
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FanFriendButton(
                                user = user,
                                onToggleFan = { onToggleFan(user.id) },
                                modifier = Modifier.weight(1f)
                            )

                            FilledTonalIconButton(
                                onClick = { onOpenChat(user.id) },
                                shape = RoundedCornerShape(12.dp),
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                                ),
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("message_user_${user.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ChatBubbleOutline,
                                    contentDescription = "Message",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            FilledTonalIconButton(
                                onClick = { onStartCall(user, CallType.VOICE) },
                                shape = RoundedCornerShape(12.dp),
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                                ),
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("call_voice_${user.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Call,
                                    contentDescription = "Voice Call",
                                    tint = ReachCyanGlow,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            FilledTonalIconButton(
                                onClick = { onStartCall(user, CallType.VIDEO) },
                                shape = RoundedCornerShape(12.dp),
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                                ),
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("call_video_${user.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Videocam,
                                    contentDescription = "Video Call",
                                    tint = StreakFlameLight,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Creator Analytics Card
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                border = androidx.compose.foundation.BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("creator_analytics_card")
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.Analytics,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Creator Activity & Growth",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Streak", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${user.streakDays} Days", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = StreakFlameLight)
                        }
                        Column {
                            Text("Missions Done", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${user.completedTasksCount}", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = VipGold)
                        }
                        Column {
                            Text("Top Reach", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${user.topTrendingPostReach}", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = ReachCyanGlow)
                        }
                        Column {
                            Text("Engagement", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(user.engagementRate, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = FriendEmerald)
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Likes", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${user.likesCount}", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
                        }
                        Column {
                            Text("Comments", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${user.commentsCount}", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
                        }
                        Column {
                            Text("Shares", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${user.sharesCount}", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
                        }
                        Column {
                            Text("Reposts", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${user.repostsCount}", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }
        }

        // Official App Download & Friends Invite Card (Requirement 4)
        item {
            AppDownloadCard()
        }

        // Content Tabs
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = androidx.compose.foundation.BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf("Posts", "Clips", "Tagged", "Milestones", "Analytics").forEach { tab ->
                        val isSelected = selectedTab == tab
                        val label = if (tab == "Tagged" && taggedPosts.isNotEmpty()) {
                            "Tagged (${taggedPosts.size})"
                        } else {
                            tab
                        }
                        Box(
                            modifier = Modifier
                                .defaultMinSize(minWidth = 74.dp, minHeight = 40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent)
                                .clickable { selectedTab = tab }
                                .padding(horizontal = 12.dp, vertical = 9.dp)
                                .testTag("profile_tab_${tab.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                fontSize = 11.5.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // Published Items or Tab Content
        if (selectedTab == "Milestones") {
            item {
                CreatorMilestonesSection(
                    user = user,
                    userPosts = userPosts,
                    achievements = if (isCurrentUser) achievements else emptyList(),
                    onClaimAchievement = if (isCurrentUser) onClaimAchievement else null,
                    modifier = Modifier.testTag("profile_milestones_tab_content")
                )
            }
        } else if (selectedTab == "Analytics") {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    border = androidx.compose.foundation.BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth().testTag("profile_analytics_tab_content")
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.TrendingUp,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Audience Reach & Media Performance",
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "• Total Content Reach: ${user.totalReach} accounts reached\n" +
                                   "• Community Fans: ${user.fansCount} • Mutual Friends: ${user.friendsCount}\n" +
                                   "• Published Posts: ${userPosts.count { it.type == PostType.PHOTO || it.type == PostType.STORY }}\n" +
                                   "• Published StarClips & Reels: ${userPosts.count { it.type == PostType.STAR_CLIP || it.type == PostType.REEL || it.type == PostType.VIDEO }}\n" +
                                   "• Creator Activity Streak: ${user.streakDays} Days Active\n" +
                                   "• VIP Star Status: ${if (user.vipStarActive) "Active (Verified)" else "Inactive"}",
                            fontSize = 13.sp,
                            lineHeight = 22.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else if (filteredPosts.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp)
                        .then(if (selectedTab == "Tagged") Modifier.testTag("profile_tagged_empty") else Modifier),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = when (selectedTab) {
                                "Clips" -> Icons.Outlined.Movie
                                "Tagged" -> Icons.Outlined.LocalOffer
                                else -> Icons.Outlined.PhotoLibrary
                            },
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.size(34.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = when (selectedTab) {
                                "Clips" -> "No StarClips or Reels published yet"
                                "Tagged" -> "No tagged posts or moments yet"
                                else -> "No posts published yet"
                            },
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(filteredPosts, key = { "${selectedTab}_${it.id}" }) { post ->
                val matchingAcceptedCollab = remember(collaborations, post.id, user.id) {
                    collaborations.firstOrNull {
                        it.contentId == post.id &&
                            it.invitedCreatorId == user.id &&
                            it.status == CollaborationStatus.ACCEPTED
                    }
                }
                val isTaggedCard = selectedTab == "Tagged"
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = androidx.compose.foundation.BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(if (isTaggedCard) "profile_tagged_card_${post.id}" else "profile_post_card_${post.id}")
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        if (post.isSharedCollaboration) {
                            CollaboratorHeaderRow(
                                post = post,
                                onCreatorClick = { cid -> onCreatorClick?.invoke(cid) },
                                darkSurface = false,
                                showBadge = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 8.dp)
                            )
                        } else if (isTaggedCard) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 8.dp)
                                    .clickable { onCreatorClick?.invoke(post.authorId) }
                            ) {
                                MiniCreatorAvatar(
                                    name = post.authorName,
                                    avatarUri = post.authorAvatarUri,
                                    size = 28.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Tagged by @${post.authorUsername.removePrefix("@")}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = ReachCyanGlow
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                                ) {
                                    Text(
                                        text = if (post.effectiveMediaUris.size > 1 && post.type == PostType.PHOTO) {
                                            "CAROUSEL (${post.effectiveMediaUris.size})"
                                        } else {
                                            post.type.name.replace('_', ' ')
                                        },
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                    )
                                }
                                if (post.isSharedCollaboration) {
                                    CollabAttributionBadge(compact = true)
                                }
                                if (post.mediaTags.isNotEmpty() && !isTaggedCard) {
                                    Text(
                                        text = "${post.mediaTags.size} tagged",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = ReachCyanGlow
                                    )
                                }
                            }
                            ReachBadge(reach = post.reachCount)
                        }
                        post.reshareAttribution?.let { attr ->
                            Spacer(modifier = Modifier.height(8.dp))
                            ReshareAttributionCard(
                                attribution = attr,
                                onOpenOriginalPost = { origId -> onOpenOriginalPost?.invoke(origId) },
                                onCreatorClick = { cid -> onCreatorClick?.invoke(cid) }
                            )
                        }
                        if (post.type == PostType.PHOTO && post.effectiveMediaUris.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            TaggedMediaFrame(
                                postId = post.id,
                                mediaUris = post.effectiveMediaUris,
                                mediaTags = post.mediaTags,
                                onCreatorClick = { cid -> onCreatorClick?.invoke(cid) },
                                onOpenTaggedList = { onOpenTaggedPeople?.invoke(post) },
                                height = 180.dp
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = post.caption,
                            fontSize = 13.5.sp,
                            lineHeight = 19.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Outlined.FavoriteBorder, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(13.dp))
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text("${post.likesCount}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Outlined.ChatBubbleOutline, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(13.dp))
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text("${post.commentsCount}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Outlined.Share, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(13.dp))
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text("${post.sharesCount}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text("• ${post.timestampText}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(
                                onClick = { sharePostExternally(context, post) },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("share_profile_post_${post.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Share,
                                    contentDescription = "Share",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        if (isTaggedCard && (onResharePost != null || (isCurrentUser && onRemoveMyTag != null))) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (onResharePost != null) {
                                    TextButton(
                                        onClick = { onResharePost(post) },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("profile_tagged_reshare_${post.id}")
                                    ) {
                                        Icon(Icons.Filled.Repeat, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Reshare", fontSize = 12.sp)
                                    }
                                }
                                if (isCurrentUser && onRemoveMyTag != null && post.isUserTagged(user.id)) {
                                    TextButton(
                                        onClick = { onRemoveMyTag(post.id) },
                                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("profile_remove_tag_${post.id}")
                                    ) {
                                        Icon(Icons.Filled.PersonRemove, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Remove My Tag", fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                        if (isCurrentUser && !isTaggedCard) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (post.authorId == user.id && onEditPost != null) {
                                    TextButton(
                                        onClick = { onEditPost(post) },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("profile_edit_post_${post.id}")
                                    ) {
                                        Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Edit & Collabs", fontSize = 12.sp)
                                    }
                                }
                                if (post.authorId != user.id && matchingAcceptedCollab != null && onLeaveCollaboration != null) {
                                    TextButton(
                                        onClick = { leaveConfirmCollab = matchingAcceptedCollab },
                                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("profile_leave_collab_${post.id}")
                                    ) {
                                        Icon(Icons.Filled.ExitToApp, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Leave Collab", fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    leaveConfirmCollab?.let { target ->
        AlertDialog(
            onDismissRequest = { leaveConfirmCollab = null },
            icon = {
                Icon(
                    imageVector = Icons.Filled.ExitToApp,
                    contentDescription = "Leave collaboration",
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = { Text("Leave Collaboration?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    text = "Removing yourself from this collaboration removes your attribution and hides this post from your profile, while keeping the original post intact on @${target.originalCreatorUsername}'s profile.",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onLeaveCollaboration?.invoke(target.id)
                        leaveConfirmCollab = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("profile_confirm_leave_collab")
                ) {
                    Text("Leave Collaboration", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { leaveConfirmCollab = null },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    if (isLogoutConfirmationOpen) {
        AlertDialog(
            onDismissRequest = { isLogoutConfirmationOpen = false },
            icon = {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Logout,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(28.dp)
                )
            },
            title = {
                Text(
                    text = "Log Out of AKASH SOCIAL?",
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp
                )
            },
            text = {
                Text(
                    text = "Are you sure you want to log out? Your creator profile, posts, reels, and streaks remain securely stored on this device.",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 18.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        isLogoutConfirmationOpen = false
                        onLogout?.invoke()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_logout_button")
                ) {
                    Text("Log Out", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { isLogoutConfirmationOpen = false },
                    modifier = Modifier.testTag("cancel_logout_button")
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
fun EditProfileDialog(
    user: User,
    onSave: (String, String, String, String?, Boolean, SocialLinksAndContact) -> Result<Unit>,
    onDismiss: () -> Unit,
    onOpenMusicPicker: () -> Unit = {},
    selectedFavouriteSong: AudioTrack? = null,
    onRemoveFavouriteSong: () -> Unit = {}
) {
    var name by remember { mutableStateOf(user.name) }
    var username by remember { mutableStateOf(user.username.removePrefix("@")) }
    var bio by remember { mutableStateOf(user.bio) }
    var avatarUri by remember { mutableStateOf(user.avatarUri) }
    var removeAvatar by remember { mutableStateOf(false) }

    // Social Links & Contact State
    var showSocialSection by remember { mutableStateOf(false) }
    var instagramValue by remember { mutableStateOf(user.socialLinks.instagram.value) }
    var instagramIsPublic by remember { mutableStateOf(user.socialLinks.instagram.isPublic) }

    var linkedinValue by remember { mutableStateOf(user.socialLinks.linkedin.value) }
    var linkedinIsPublic by remember { mutableStateOf(user.socialLinks.linkedin.isPublic) }

    var googleValue by remember { mutableStateOf(user.socialLinks.google.value) }
    var googleIsPublic by remember { mutableStateOf(user.socialLinks.google.isPublic) }

    var facebookValue by remember { mutableStateOf(user.socialLinks.facebook.value) }
    var facebookIsPublic by remember { mutableStateOf(user.socialLinks.facebook.isPublic) }

    var phoneValue by remember { mutableStateOf(user.socialLinks.phoneNumber.value) }
    var phoneIsPublic by remember { mutableStateOf(user.socialLinks.phoneNumber.isPublic) }

    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            avatarUri = uri.toString()
            removeAvatar = false
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Edit Profile", fontSize = 18.sp, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Profile Picture Preview & Change
                Box(contentAlignment = Alignment.BottomEnd) {
                    if (!removeAvatar && !avatarUri.isNullOrEmpty()) {
                        AsyncImage(
                            model = avatarUri,
                            contentDescription = "Profile Picture",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(76.dp)
                                .clip(CircleShape)
                        )
                    } else {
                        UserAvatar(user = if (removeAvatar) user.copy(avatarUri = null) else user, size = 76.dp)
                    }

                    Surface(
                        shape = CircleShape,
                        color = StarPrimary,
                        modifier = Modifier
                            .size(28.dp)
                            .clickable {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.PhotoCamera,
                                contentDescription = "Change Photo",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                    ) {
                        Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Choose Photo", fontSize = 12.sp)
                    }

                    if (!removeAvatar && (!avatarUri.isNullOrEmpty() || !user.avatarUri.isNullOrEmpty())) {
                        TextButton(
                            onClick = {
                                avatarUri = null
                                removeAvatar = true
                            },
                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                        ) {
                            Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Remove", fontSize = 12.sp)
                        }
                    }
                }

                Text(
                    text = "Supported: JPG, PNG, WEBP (<10MB). Powered by secure Android Photo Picker.",
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Display Name Field
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        errorMessage = null
                    },
                    label = { Text("Display Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("edit_profile_name_input")
                )

                // Username Field
                OutlinedTextField(
                    value = username,
                    onValueChange = {
                        username = it.removePrefix("@")
                        errorMessage = null
                    },
                    label = { Text("Username (without @)") },
                    supportingText = { Text("Unique username on AKASH SOCIAL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("edit_profile_username_input")
                )

                // Bio Field
                OutlinedTextField(
                    value = bio,
                    onValueChange = {
                        bio = it
                        errorMessage = null
                    },
                    label = { Text("Bio") },
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth().testTag("edit_profile_bio_input")
                )

                // --- Optional Favourite Song on Profile ---
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = androidx.compose.foundation.BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth().testTag("edit_profile_fav_song_section")
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Filled.MusicNote, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Favourite Song on Profile",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Featured song from our 100% royalty-free legal music catalogue.",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        if (selectedFavouriteSong != null) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = androidx.compose.foundation.BorderStroke(0.75.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.MusicNote,
                                        contentDescription = null,
                                        tint = ReachCyanGlow,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = selectedFavouriteSong.title,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1
                                        )
                                        Text(
                                            text = selectedFavouriteSong.artist,
                                            fontSize = 10.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                    }
                                    TextButton(onClick = onOpenMusicPicker) {
                                        Text("Change", fontSize = 11.sp)
                                    }
                                    IconButton(onClick = onRemoveFavouriteSong) {
                                        Icon(Icons.Filled.Close, contentDescription = "Remove", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        } else {
                            OutlinedButton(
                                onClick = onOpenMusicPicker,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Filled.MusicNote, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Select Favourite Song", fontSize = 12.sp)
                            }
                        }
                    }
                }

                // --- Optional Social Links & Contact Information Card ---
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = androidx.compose.foundation.BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showSocialSection = !showSocialSection }
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.Link, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Social Links & Contact Info",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Icon(
                                imageVector = if (showSocialSection) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                                contentDescription = if (showSocialSection) "Collapse" else "Expand",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (showSocialSection) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Privacy Protection: All fields default to Private. Private links are never shared, never visible to visitors, and omitted from public APIs. Toggle to Public only if you want the link displayed on your profile.",
                                fontSize = 10.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                lineHeight = 15.sp
                            )
                            Spacer(modifier = Modifier.height(10.dp))

                            SocialEditField(
                                label = "Instagram Username / URL",
                                leadingIcon = Icons.Outlined.PhotoCamera,
                                value = instagramValue,
                                isPublic = instagramIsPublic,
                                onValueChange = { instagramValue = it },
                                onTogglePublic = { instagramIsPublic = it },
                                tag = "instagram"
                            )

                            SocialEditField(
                                label = "LinkedIn Profile URL / Handle",
                                leadingIcon = Icons.Outlined.WorkOutline,
                                value = linkedinValue,
                                isPublic = linkedinIsPublic,
                                onValueChange = { linkedinValue = it },
                                onTogglePublic = { linkedinIsPublic = it },
                                tag = "linkedin"
                            )

                            SocialEditField(
                                label = "Google Profile / Shareable Link",
                                leadingIcon = Icons.Outlined.Public,
                                value = googleValue,
                                isPublic = googleIsPublic,
                                onValueChange = { googleValue = it },
                                onTogglePublic = { googleIsPublic = it },
                                tag = "google"
                            )

                            SocialEditField(
                                label = "Facebook Profile URL / Handle",
                                leadingIcon = Icons.Outlined.Group,
                                value = facebookValue,
                                isPublic = facebookIsPublic,
                                onValueChange = { facebookValue = it },
                                onTogglePublic = { facebookIsPublic = it },
                                tag = "facebook"
                            )

                            SocialEditField(
                                label = "Contact Phone Number",
                                leadingIcon = Icons.Outlined.Phone,
                                value = phoneValue,
                                isPublic = phoneIsPublic,
                                onValueChange = { phoneValue = it },
                                onTogglePublic = { phoneIsPublic = it },
                                tag = "phone"
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Outlined.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Security: Platform ownership and verified status are cryptographically protected and cannot be altered via profile editing.",
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (errorMessage != null) {
                    Text(
                        text = errorMessage ?: "",
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    isSaving = true
                    val updatedSocial = SocialLinksAndContact(
                        instagram = SocialField(instagramValue.trim(), instagramIsPublic),
                        linkedin = SocialField(linkedinValue.trim(), linkedinIsPublic),
                        google = SocialField(googleValue.trim(), googleIsPublic),
                        facebook = SocialField(facebookValue.trim(), facebookIsPublic),
                        phoneNumber = SocialField(phoneValue.trim(), phoneIsPublic)
                    )
                    val result = onSave(name, username, bio, avatarUri, removeAvatar, updatedSocial)
                    isSaving = false
                    if (result.isSuccess) {
                        onDismiss()
                    } else {
                        errorMessage = result.exceptionOrNull()?.localizedMessage ?: "Failed to update profile."
                    }
                },
                enabled = !isSaving && name.isNotBlank() && username.isNotBlank(),
                modifier = Modifier.testTag("edit_profile_save_button")
            ) {
                Text(if (isSaving) "Saving..." else "Save Changes")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("edit_profile_cancel_button")
            ) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun SocialEditField(
    label: String,
    leadingIcon: androidx.compose.ui.graphics.vector.ImageVector,
    value: String,
    isPublic: Boolean,
    onValueChange: (String) -> Unit,
    onTogglePublic: (Boolean) -> Unit,
    tag: String
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(label, fontSize = 12.sp) },
            leadingIcon = { Icon(leadingIcon, contentDescription = null, modifier = Modifier.size(18.dp)) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("edit_social_${tag}_input")
        )
        Spacer(modifier = Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (isPublic) Icons.Filled.Public else Icons.Filled.Lock,
                    contentDescription = null,
                    tint = if (isPublic) ReachCyanGlow else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = if (isPublic) "Public (Visible to everyone)" else "Private (Only visible to you)",
                    fontSize = 11.sp,
                    color = if (isPublic) ReachCyanGlow else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = isPublic,
                onCheckedChange = onTogglePublic,
                modifier = Modifier
                    .scale(0.8f)
                    .testTag("toggle_public_${tag}")
            )
        }
    }
}
