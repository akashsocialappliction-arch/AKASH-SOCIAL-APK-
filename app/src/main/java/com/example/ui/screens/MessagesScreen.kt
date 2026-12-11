package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.example.model.*
import com.example.ui.components.ExoVideoPreviewPlayer
import com.example.ui.components.NotesShelfRow
import com.example.ui.components.UserAvatar
import com.example.ui.components.VerifiedBadge
import com.example.ui.theme.*
import kotlinx.coroutines.launch

enum class ConversationsTab {
    DIRECT,
    GROUPS
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConversationsScreen(
    currentUserId: String,
    conversations: List<Conversation>,
    groupChats: List<GroupChat>,
    creators: List<User>,
    onSelectConversation: (String) -> Unit,
    onSelectGroup: (String) -> Unit,
    onCreateGroup: (name: String, description: String, emoji: String, memberIds: List<String>) -> Unit,
    onBack: () -> Unit,
    currentUser: User? = null,
    socialNotes: List<SocialNote> = emptyList(),
    onOpenCreateNote: () -> Unit = {},
    onNoteClick: (SocialNote) -> Unit = {},
    onOwnNoteClick: (SocialNote) -> Unit = {},
    onUploadMedia: (suspend (Uri, String) -> Result<Pair<String, String>>)? = null,
    onCreateGroupWithAvatar: ((name: String, description: String, emoji: String, memberIds: List<String>, avatarUrl: String?) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    var selectedTab by remember { mutableStateOf(ConversationsTab.DIRECT) }
    var showCreateGroupDialog by remember { mutableStateOf(false) }
    val resolvedCurrentUser = currentUser ?: creators.find { it.id == currentUserId }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("conversations_screen")
    ) {
        // Top Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("conversations_back_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Text(
                text = "Messages & Groups",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )

            if (selectedTab == ConversationsTab.GROUPS) {
                FilledTonalButton(
                    onClick = { showCreateGroupDialog = true },
                    modifier = Modifier.testTag("create_group_top_button"),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("New Group", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Segmented Tabs: Direct Messages vs Group Chats
        PrimaryTabRow(
            selectedTabIndex = selectedTab.ordinal,
            modifier = Modifier.fillMaxWidth()
        ) {
            val totalDirectUnread = conversations.sumOf { it.unreadCount }
            val totalGroupUnread = groupChats.sumOf { it.unreadCount }

            Tab(
                selected = selectedTab == ConversationsTab.DIRECT,
                onClick = { selectedTab = ConversationsTab.DIRECT },
                text = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Direct Messages", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        if (totalDirectUnread > 0) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Badge(containerColor = StreakFlame) {
                                Text("$totalDirectUnread", fontSize = 10.sp)
                            }
                        }
                    }
                },
                modifier = Modifier.testTag("tab_direct_messages")
            )
            Tab(
                selected = selectedTab == ConversationsTab.GROUPS,
                onClick = { selectedTab = ConversationsTab.GROUPS },
                text = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Group Chats", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        if (totalGroupUnread > 0) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Badge(containerColor = StreakFlame) {
                                Text("$totalGroupUnread", fontSize = 10.sp)
                            }
                        }
                    }
                },
                modifier = Modifier.testTag("tab_group_chats")
            )
        }

        when (selectedTab) {
            ConversationsTab.DIRECT -> {
                DirectMessagesList(
                    currentUserId = currentUserId,
                    currentUser = resolvedCurrentUser,
                    socialNotes = socialNotes,
                    conversations = conversations,
                    availableCreators = creators,
                    onSelectConversation = onSelectConversation,
                    onOpenCreateNote = onOpenCreateNote,
                    onNoteClick = onNoteClick,
                    onOwnNoteClick = onOwnNoteClick
                )
            }
            ConversationsTab.GROUPS -> {
                GroupChatsList(
                    groupChats = groupChats,
                    onSelectGroup = onSelectGroup,
                    onCreateGroupClick = { showCreateGroupDialog = true }
                )
            }
        }
    }

    if (showCreateGroupDialog) {
        CreateGroupDialog(
            currentUserId = currentUserId,
            availableCreators = creators.filter { it.id != currentUserId },
            onUploadMedia = onUploadMedia,
            onConfirm = { name, desc, emoji, memberIds, avatarUrl ->
                if (onCreateGroupWithAvatar != null) {
                    onCreateGroupWithAvatar(name, desc, emoji, memberIds, avatarUrl)
                } else {
                    onCreateGroup(name, desc, emoji, memberIds)
                }
                showCreateGroupDialog = false
            },
            onDismiss = { showCreateGroupDialog = false }
        )
    }
}

@Composable
private fun DirectMessagesList(
    currentUserId: String,
    currentUser: User?,
    socialNotes: List<SocialNote>,
    conversations: List<Conversation>,
    availableCreators: List<User>,
    onSelectConversation: (String) -> Unit,
    onOpenCreateNote: () -> Unit,
    onNoteClick: (SocialNote) -> Unit,
    onOwnNoteClick: (SocialNote) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    val cleanQuery = searchQuery.trim()

    Column(modifier = Modifier.fillMaxSize()) {
        // User Search Bar (Requirement 3.A)
        Surface(
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search registered users to message...", fontSize = 13.sp) },
                leadingIcon = {
                    Icon(Icons.Filled.Search, contentDescription = "Search Users", tint = ReachCyanGlow)
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Filled.Close, contentDescription = "Clear", modifier = Modifier.size(16.dp))
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("user_search_input"),
                shape = RoundedCornerShape(20.dp),
                singleLine = true
            )
        }

        if (cleanQuery.isEmpty() && currentUser != null) {
            NotesShelfRow(
                currentUser = currentUser,
                notes = socialNotes,
                onOpenCreateNote = onOpenCreateNote,
                onNoteClick = onNoteClick,
                onOwnNoteClick = onOwnNoteClick
            )
        }

        if (cleanQuery.isNotEmpty()) {
            val matchedUsers = availableCreators.filter { user ->
                user.id != currentUserId && (
                    user.username.contains(cleanQuery, ignoreCase = true) ||
                    user.name.contains(cleanQuery, ignoreCase = true) ||
                    user.bio.contains(cleanQuery, ignoreCase = true)
                )
            }

            if (matchedUsers.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Outlined.PersonSearch,
                            contentDescription = null,
                            modifier = Modifier.size(48.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "No registered user found for \"$searchQuery\"",
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Text(
                            text = "Registered Creators (${matchedUsers.size})",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = ReachCyanGlow,
                            modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)
                        )
                    }
                    items(matchedUsers, key = { it.id }) { user ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = androidx.compose.foundation.BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("search_user_card_${user.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box {
                                    UserAvatar(user = user, size = 44.dp)
                                    if (user.isOnline) {
                                        Box(
                                            modifier = Modifier
                                                .size(11.dp)
                                                .align(Alignment.BottomEnd)
                                                .clip(CircleShape)
                                                .background(FriendEmerald)
                                                .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(12.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = user.name,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        if (user.vipStarActive) {
                                            Spacer(modifier = Modifier.width(4.dp))
                                            VerifiedBadge(size = 13.dp)
                                        }
                                    }
                                    Text(
                                        text = "@${user.username}",
                                        fontSize = 12.sp,
                                        color = ReachCyanGlow
                                    )
                                    if (user.bio.isNotBlank()) {
                                        Text(
                                            text = user.bio,
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                Button(
                                    onClick = { onSelectConversation(user.id) },
                                    shape = RoundedCornerShape(20.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = StarPrimary),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("search_user_message_button_${user.id}")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Message", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // Normal conversation history
            if (conversations.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ChatBubbleOutline,
                            contentDescription = null,
                            modifier = Modifier.size(54.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "No direct messages yet",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Search users above or become mutual Fans to start direct conversations.",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(conversations, key = { it.id }) { conv ->
                        val partner = conv.partner
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = androidx.compose.foundation.BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectConversation(partner.id) }
                                .testTag("conversation_item_${partner.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box {
                                    UserAvatar(user = partner, size = 48.dp)
                                    if (conv.isOnline) {
                                        Box(
                                            modifier = Modifier
                                                .size(12.dp)
                                                .align(Alignment.BottomEnd)
                                                .clip(CircleShape)
                                                .background(FriendEmerald)
                                                .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(12.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = partner.name,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        if (partner.isFriend) {
                                            Spacer(modifier = Modifier.width(5.dp))
                                            Icon(
                                                imageVector = Icons.Filled.Handshake,
                                                contentDescription = "Mutual Friend",
                                                tint = FriendEmerald,
                                                modifier = Modifier.size(13.dp)
                                            )
                                        }
                                        if (partner.vipStarActive) {
                                            Spacer(modifier = Modifier.width(4.dp))
                                            VerifiedBadge(size = 13.dp)
                                        }
                                    }
                                    Text(
                                        text = conv.lastMessage.text.ifEmpty {
                                            if (conv.lastMessage.mediaType == "image") "Photo attachment" else if (conv.lastMessage.mediaType == "video") "Video clip" else "Message"
                                        },
                                        fontSize = 12.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = conv.lastMessage.timestampText,
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (conv.unreadCount > 0) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Box(
                                            modifier = Modifier
                                                .size(18.dp)
                                                .clip(CircleShape)
                                                .background(StreakFlame),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = conv.unreadCount.toString(),
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GroupChatsList(
    groupChats: List<GroupChat>,
    onSelectGroup: (String) -> Unit,
    onCreateGroupClick: () -> Unit
) {
    if (groupChats.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(text = "👥", fontSize = 48.sp)
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "No group chats yet",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Create groups with fellow creators and collaborate on projects, reels, and stories!",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
                Spacer(modifier = Modifier.height(18.dp))
                Button(
                    onClick = onCreateGroupClick,
                    modifier = Modifier.testTag("create_first_group_button")
                ) {
                    Icon(Icons.Filled.GroupAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Create a Group")
                }
            }
        }
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(groupChats, key = { it.id }) { group ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectGroup(group.id) }
                        .testTag("group_item_${group.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            if (!group.avatarUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = group.avatarUrl,
                                    contentDescription = group.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Text(text = group.iconEmoji, fontSize = 24.sp)
                            }
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = group.name,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "(${group.memberIds.size})",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = group.lastMessage?.let {
                                    val prefix = if (!it.senderName.isNullOrBlank()) "${it.senderName}: " else ""
                                    "$prefix${it.text}"
                                } ?: (if (group.description.isNotBlank()) group.description else "Group created. Start chatting!"),
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = group.lastMessage?.timestampText ?: "Just now",
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (group.unreadCount > 0) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Box(
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(StreakFlame),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = group.unreadCount.toString(),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CreateGroupDialog(
    currentUserId: String,
    availableCreators: List<User>,
    onUploadMedia: (suspend (Uri, String) -> Result<Pair<String, String>>)? = null,
    onConfirm: (name: String, description: String, emoji: String, memberIds: List<String>, avatarUrl: String?) -> Unit,
    onDismiss: () -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    var groupName by remember { mutableStateOf("") }
    var groupDescription by remember { mutableStateOf("") }
    var selectedEmoji by remember { mutableStateOf("👥") }
    var groupAvatarUrl by remember { mutableStateOf<String?>(null) }
    var isUploadingAvatar by remember { mutableStateOf(false) }
    var memberSearchQuery by remember { mutableStateOf("") }
    val selectedMembers = remember { mutableStateListOf<String>() }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val avatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            if (onUploadMedia != null) {
                isUploadingAvatar = true
                errorMessage = null
                coroutineScope.launch {
                    val result = onUploadMedia.invoke(uri, "group_avatar")
                    isUploadingAvatar = false
                    result.onSuccess { (url, _) ->
                        groupAvatarUrl = url
                    }.onFailure { err ->
                        errorMessage = err.message ?: "Failed to upload group photo"
                    }
                }
            } else {
                groupAvatarUrl = uri.toString()
            }
        }
    }

    val emojis = listOf("👥", "🚀", "🌟", "🎬", "🎵", "💬", "👑", "🔥", "🤝", "⚡")
    val filteredCreators = remember(availableCreators, memberSearchQuery) {
        val q = memberSearchQuery.trim().removePrefix("@")
        if (q.isBlank()) availableCreators
        else availableCreators.filter {
            it.name.contains(q, ignoreCase = true) || it.username.contains(q, ignoreCase = true)
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp)
                .testTag("create_group_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
            ) {
                Text(
                    text = "Create Group Chat",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(12.dp))

                // Group Photo or Icon Picker
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .border(1.dp, MaterialTheme.colorScheme.primary, CircleShape)
                            .clickable {
                                avatarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }
                            .testTag("create_group_avatar_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        when {
                            isUploadingAvatar -> CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            !groupAvatarUrl.isNullOrBlank() -> AsyncImage(
                                model = groupAvatarUrl,
                                contentDescription = "Group Photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            else -> Text(text = selectedEmoji, fontSize = 24.sp)
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (groupAvatarUrl != null) "Group photo selected" else "Group Photo (Optional)",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(
                                onClick = {
                                    avatarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(if (groupAvatarUrl != null) "Change Photo" else "Pick Photo", fontSize = 11.5.sp)
                            }
                            if (groupAvatarUrl != null) {
                                TextButton(
                                    onClick = { groupAvatarUrl = null },
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text("Use Icon", fontSize = 11.5.sp)
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Fallback Emoji Picker Row
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(emojis) { emoji ->
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(
                                    if (selectedEmoji == emoji && groupAvatarUrl == null) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceVariant
                                )
                                .border(
                                    width = if (selectedEmoji == emoji && groupAvatarUrl == null) 2.dp else 0.dp,
                                    color = if (selectedEmoji == emoji && groupAvatarUrl == null) MaterialTheme.colorScheme.primary else Color.Transparent,
                                    shape = CircleShape
                                )
                                .clickable {
                                    selectedEmoji = emoji
                                    groupAvatarUrl = null
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(text = emoji, fontSize = 18.sp)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = groupName,
                    onValueChange = {
                        groupName = it
                        errorMessage = null
                    },
                    label = { Text("Group Name *") },
                    placeholder = { Text("e.g. Nagod Creators Club") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_group_name_input")
                )

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = groupDescription,
                    onValueChange = { groupDescription = it },
                    label = { Text("Description (Optional)") },
                    placeholder = { Text("What is this group for?") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "Select Members (${selectedMembers.size} selected):",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))

                OutlinedTextField(
                    value = memberSearchQuery,
                    onValueChange = { memberSearchQuery = it },
                    placeholder = { Text("Search users to add...", fontSize = 12.sp) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_group_member_search_input"),
                    shape = RoundedCornerShape(12.dp)
                )

                Spacer(modifier = Modifier.height(6.dp))

                if (filteredCreators.isEmpty()) {
                    Text(
                        text = "No matching creators found.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Box(modifier = Modifier.heightIn(max = 150.dp)) {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            items(filteredCreators, key = { it.id }) { creator ->
                                val isSelected = creator.id in selectedMembers
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            if (isSelected) selectedMembers.remove(creator.id)
                                            else selectedMembers.add(creator.id)
                                        }
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = isSelected,
                                        onCheckedChange = { checked ->
                                            if (checked) selectedMembers.add(creator.id)
                                            else selectedMembers.remove(creator.id)
                                        }
                                    )
                                    UserAvatar(user = creator, size = 32.dp)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(text = creator.name, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                        Text(text = "@${creator.username}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }

                if (errorMessage != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = errorMessage!!,
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 12.sp
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel")
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (groupName.trim().length < 2) {
                                errorMessage = "Group name must be at least 2 characters"
                            } else {
                                onConfirm(
                                    groupName.trim(),
                                    groupDescription.trim(),
                                    selectedEmoji,
                                    selectedMembers.toList(),
                                    groupAvatarUrl
                                )
                            }
                        },
                        enabled = !isUploadingAvatar,
                        modifier = Modifier.testTag("create_group_confirm_button")
                    ) {
                        Text("Create")
                    }
                }
            }
        }
    }
}

@Composable
fun ChatScreen(
    currentUserId: String,
    partner: User,
    messages: List<Message>,
    isPartnerTyping: Boolean = false,
    onTyping: (Boolean) -> Unit = {},
    onSendMessage: (String) -> Unit,
    onSendMediaMessage: ((text: String, mediaUrl: String?, mediaType: String?) -> Unit)? = null,
    onRetryMessage: (String) -> Unit = {},
    onStartCall: (User, CallType) -> Unit,
    onReportMessage: ((messageId: String, text: String) -> Unit)? = null,
    onReportUser: ((userId: String) -> Unit)? = null,
    onBlockUser: ((userId: String) -> Unit)? = null,
    onBack: () -> Unit,
    onUploadMedia: (suspend (Uri, String) -> Result<Pair<String, String>>)? = null,
    resolvePost: ((String) -> Post?)? = null,
    onOpenPostDetail: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    BackHandler {
        onTyping(false)
        onBack()
    }

    var textInput by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    var showAttachmentDialog by remember { mutableStateOf(false) }
    var fullScreenMedia by remember { mutableStateOf<Pair<String, String>?>(null) }
    var showChatMenu by remember { mutableStateOf(false) }

    val showOnline = partner.isOnline && partner.privacySettings.showOnlineStatus

    // Automatically manage typing indicator and stop when text empty or on leave
    LaunchedEffect(textInput) {
        if (textInput.isNotBlank()) {
            onTyping(true)
            kotlinx.coroutines.delay(3500)
            onTyping(false)
        } else {
            onTyping(false)
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            onTyping(false)
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .testTag("chat_screen_${partner.id}")
    ) {
        // Chat Header with Presence & Typing Status
        Surface(
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            onTyping(false)
                            onBack()
                        },
                        modifier = Modifier.testTag("chat_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }

                    Box {
                        UserAvatar(user = partner, size = 38.dp)
                        Box(
                            modifier = Modifier
                                .size(11.dp)
                                .align(Alignment.BottomEnd)
                                .clip(CircleShape)
                                .background(if (showOnline) FriendEmerald else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f))
                                .border(1.5.dp, MaterialTheme.colorScheme.surface, CircleShape)
                                .testTag(if (showOnline) "partner_online_indicator" else "partner_offline_indicator")
                        )
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = partner.name,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (partner.isFriend) {
                                Spacer(modifier = Modifier.width(5.dp))
                                Icon(
                                    imageVector = Icons.Filled.Handshake,
                                    contentDescription = "Mutual Friend",
                                    tint = FriendEmerald,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                        if (isPartnerTyping) {
                            Text(
                                text = "Typing...",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = ReachCyanGlow,
                                modifier = Modifier.testTag("partner_typing_indicator")
                            )
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(if (showOnline) FriendEmerald else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f))
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (showOnline) "Online" else "Offline",
                                    fontSize = 11.sp,
                                    color = if (showOnline) FriendEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                // Voice Call Launcher
                IconButton(
                    onClick = { onStartCall(partner, CallType.VOICE) },
                    modifier = Modifier.testTag("chat_voice_call_button")
                ) {
                    Icon(Icons.Filled.Call, contentDescription = "Voice Call", tint = ReachCyanGlow)
                }

                // Video Call Launcher
                IconButton(
                    onClick = { onStartCall(partner, CallType.VIDEO) },
                    modifier = Modifier.testTag("chat_video_call_button")
                ) {
                    Icon(Icons.Filled.Videocam, contentDescription = "Video Call", tint = StreakFlameLight)
                }

                // Chat More Options Menu (Report, Block)
                Box {
                    IconButton(
                        onClick = { showChatMenu = true },
                        modifier = Modifier.testTag("chat_more_options_button")
                    ) {
                        Icon(Icons.Default.MoreVert, contentDescription = "Chat Options")
                    }
                    DropdownMenu(
                        expanded = showChatMenu,
                        onDismissRequest = { showChatMenu = false }
                    ) {
                        if (onReportUser != null) {
                            DropdownMenuItem(
                                text = { Text("Report Creator") },
                                leadingIcon = { Icon(Icons.Filled.Flag, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                                onClick = {
                                    showChatMenu = false
                                    onReportUser(partner.id)
                                }
                            )
                        }
                        if (onBlockUser != null) {
                            DropdownMenuItem(
                                text = { Text("Block Creator") },
                                leadingIcon = { Icon(Icons.Filled.Block, contentDescription = null) },
                                onClick = {
                                    showChatMenu = false
                                    onBlockUser(partner.id)
                                }
                            )
                        }
                    }
                }
            }
            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            }
        }

        // Messages List or Empty State
        if (messages.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    UserAvatar(user = partner, size = 60.dp)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Say hello to ${partner.name}",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Messages and media are synced in real time.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(messages, key = { it.id }) { msg ->
                    val isMe = msg.senderId == currentUserId
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (isMe) Arrangement.End else Arrangement.Start
                    ) {
                        Surface(
                            shape = RoundedCornerShape(
                                topStart = 18.dp,
                                topEnd = 18.dp,
                                bottomStart = if (isMe) 18.dp else 4.dp,
                                bottomEnd = if (isMe) 4.dp else 18.dp
                            ),
                            color = if (isMe) StarPrimary else MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = if (!isMe) {
                                androidx.compose.foundation.BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
                            } else null,
                            modifier = Modifier
                                .widthIn(max = 280.dp)
                                .testTag("message_bubble_${msg.id}")
                        ) {
                            Column(modifier = Modifier.padding(11.dp)) {
                                if (msg.sharedPostId != null) {
                                    val sharedPost = resolvePost?.invoke(msg.sharedPostId)
                                    SharedPostAttachmentPreview(
                                        postId = msg.sharedPostId,
                                        sharedPost = sharedPost,
                                        isMe = isMe,
                                        onClick = { onOpenPostDetail?.invoke(msg.sharedPostId) }
                                    )
                                }

                                // Photo or Video Media Attachment
                                if (msg.mediaUrl != null) {
                                    val mediaType = msg.mediaType ?: "image"
                                    if (mediaType == "image") {
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(150.dp)
                                                .clickable { fullScreenMedia = Pair(msg.mediaUrl!!, "image") }
                                                .testTag("chat_image_attachment_${msg.id}")
                                        ) {
                                            AsyncImage(
                                                model = msg.mediaUrl,
                                                contentDescription = "Image attachment",
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(6.dp))
                                    } else if (mediaType == "video") {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(130.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(Color.Black)
                                                .clickable { fullScreenMedia = Pair(msg.mediaUrl!!, "video") }
                                                .testTag("chat_video_attachment_${msg.id}"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.PlayCircle,
                                                contentDescription = "Play Video",
                                                tint = Color.White,
                                                modifier = Modifier.size(44.dp)
                                            )
                                            Text(
                                                text = "Video Clip",
                                                fontSize = 11.sp,
                                                color = Color.White.copy(alpha = 0.8f),
                                                modifier = Modifier
                                                    .align(Alignment.BottomStart)
                                                    .padding(8.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(6.dp))
                                    }
                                }

                                if (msg.text.isNotEmpty()) {
                                    Text(
                                        text = msg.text,
                                        fontSize = 13.sp,
                                        color = if (isMe) Color.White else MaterialTheme.colorScheme.onSurface,
                                        lineHeight = 18.sp
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                }

                                Row(
                                    modifier = Modifier.align(Alignment.End),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (!isMe && onReportMessage != null) {
                                        IconButton(
                                            onClick = { onReportMessage(msg.id, msg.text) },
                                            modifier = Modifier.size(16.dp).testTag("report_message_${msg.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Flag,
                                                contentDescription = "Report Message",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                                modifier = Modifier.size(11.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(3.dp))
                                    }
                                    Text(
                                        text = msg.timestampText,
                                        fontSize = 9.sp,
                                        color = if (isMe) Color.White.copy(alpha = 0.7f) else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (isMe) {
                                        Spacer(modifier = Modifier.width(4.dp))
                                        when (msg.status) {
                                            MessageStatus.SENDING -> {
                                                Icon(Icons.Outlined.Schedule, contentDescription = "Sending", tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(11.dp))
                                            }
                                            MessageStatus.SENT -> {
                                                Icon(Icons.Filled.Done, contentDescription = "Sent", tint = Color.White.copy(alpha = 0.75f), modifier = Modifier.size(12.dp))
                                            }
                                            MessageStatus.DELIVERED -> {
                                                Icon(Icons.Filled.DoneAll, contentDescription = "Delivered", tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(12.dp))
                                            }
                                            MessageStatus.READ -> {
                                                Text(
                                                    text = "✓✓ Seen",
                                                    fontSize = 9.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = ReachCyanGlow,
                                                    modifier = Modifier.testTag("message_seen_${msg.id}")
                                                )
                                            }
                                            MessageStatus.FAILED -> {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    modifier = Modifier.clickable { onRetryMessage(msg.id) }
                                                ) {
                                                    Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(11.dp))
                                                    Spacer(modifier = Modifier.width(2.dp))
                                                    Text(text = "Retry", fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.error)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Input Field Bar with Media Attachment Button
        Surface(
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Attach Media Button
                    IconButton(
                        onClick = { showAttachmentDialog = true },
                        modifier = Modifier.testTag("chat_attach_media_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AttachFile,
                            contentDescription = "Attach Media",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }

                    OutlinedTextField(
                        value = textInput,
                        onValueChange = {
                            textInput = it
                        },
                        placeholder = { Text("Write a message...", fontSize = 13.sp) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chat_message_input"),
                        shape = RoundedCornerShape(24.dp),
                        singleLine = true
                    )

                    Spacer(modifier = Modifier.width(6.dp))

                    IconButton(
                        onClick = {
                            if (textInput.isNotBlank()) {
                                val text = textInput
                                textInput = ""
                                onTyping(false)
                                if (onSendMediaMessage != null) {
                                    onSendMediaMessage(text, null, null)
                                } else {
                                    onSendMessage(text)
                                }
                            }
                        },
                        enabled = textInput.isNotBlank(),
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(
                                if (textInput.isNotBlank()) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceVariant
                            )
                            .testTag("chat_send_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send",
                            tint = if (textInput.isNotBlank()) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }

    // Real Device Photo/Video Attachment Chooser Dialog
    if (showAttachmentDialog) {
        RealMediaAttachmentDialog(
            onDismiss = { showAttachmentDialog = false },
            onUploadMedia = onUploadMedia,
            onSendAttachment = { caption, mediaUrl, mediaType ->
                if (onSendMediaMessage != null) {
                    onSendMediaMessage(caption, mediaUrl, mediaType)
                } else {
                    onSendMessage(if (caption.isNotEmpty()) caption else "Sent a $mediaType")
                }
                showAttachmentDialog = false
            }
        )
    }

    // Full Screen Media Preview Modal
    if (fullScreenMedia != null) {
        val (mediaUrl, type) = fullScreenMedia!!
        Dialog(onDismissRequest = { fullScreenMedia = null }) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color.Black,
                modifier = Modifier.fillMaxWidth().wrapContentHeight().testTag("full_screen_media_dialog")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (type == "image") "Photo Viewer" else "Video Player",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        IconButton(
                            onClick = { fullScreenMedia = null },
                            modifier = Modifier.testTag("close_full_screen_media")
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "Close", tint = Color.White)
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    if (type == "image") {
                        AsyncImage(
                            model = mediaUrl,
                            contentDescription = "Full Image",
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 400.dp)
                                .clip(RoundedCornerShape(8.dp))
                        )
                    } else {
                        ExoVideoPreviewPlayer(
                            mediaUri = mediaUrl,
                            autoPlay = true,
                            isMuted = false,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(260.dp)
                                .clip(RoundedCornerShape(8.dp))
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun GroupChatScreen(
    currentUserId: String,
    group: GroupChat,
    messages: List<Message>,
    allCreators: List<User>,
    onSendMessage: (String) -> Unit,
    onAddMember: (String) -> Unit,
    onRemoveMember: (String) -> Unit,
    onLeaveGroup: () -> Unit,
    onBack: () -> Unit,
    onSendMediaMessage: ((text: String, mediaUrl: String?, mediaType: String?) -> Unit)? = null,
    onUploadMedia: (suspend (Uri, String) -> Result<Pair<String, String>>)? = null,
    onUpdateGroupDetails: ((name: String?, avatarUrl: String?) -> Unit)? = null,
    resolvePost: ((String) -> Post?)? = null,
    onOpenPostDetail: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    var textInput by remember { mutableStateOf("") }
    var showInfoDialog by remember { mutableStateOf(false) }
    var showAttachmentDialog by remember { mutableStateOf(false) }
    var fullScreenMedia by remember { mutableStateOf<Pair<String, String>?>(null) }
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .testTag("group_chat_screen_${group.id}")
    ) {
        // Group Header
        Surface(
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("group_chat_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }

                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!group.avatarUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = group.avatarUrl,
                                contentDescription = group.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Text(text = group.iconEmoji, fontSize = 20.sp)
                        }
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { showInfoDialog = true }
                    ) {
                        Text(
                            text = group.name,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${group.memberIds.size} members • Tap for info",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    IconButton(
                        onClick = { showInfoDialog = true },
                        modifier = Modifier.testTag("group_info_button")
                    ) {
                        Icon(Icons.Filled.Info, contentDescription = "Group Info", tint = MaterialTheme.colorScheme.primary)
                    }
                }
                HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            }
        }

        // Messages List or Empty State
        if (messages.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (!group.avatarUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = group.avatarUrl,
                            contentDescription = group.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                        )
                    } else {
                        Text(text = group.iconEmoji, fontSize = 48.sp)
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Welcome to ${group.name}!",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (group.description.isNotBlank()) group.description else "Send the first message to the group.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(messages, key = { it.id }) { msg ->
                    val isMe = msg.senderId == currentUserId
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (isMe) Arrangement.End else Arrangement.Start
                    ) {
                        Surface(
                            shape = RoundedCornerShape(
                                topStart = 18.dp,
                                topEnd = 18.dp,
                                bottomStart = if (isMe) 18.dp else 4.dp,
                                bottomEnd = if (isMe) 4.dp else 18.dp
                            ),
                            color = if (isMe) StarPrimary else MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .widthIn(max = 280.dp)
                                .testTag("group_message_bubble_${msg.id}")
                        ) {
                            Column(modifier = Modifier.padding(11.dp)) {
                                if (!isMe && !msg.senderName.isNullOrBlank()) {
                                    Text(
                                        text = msg.senderName,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(bottom = 2.dp)
                                    )
                                }
                                if (msg.sharedPostId != null) {
                                    val sharedPost = resolvePost?.invoke(msg.sharedPostId)
                                    SharedPostAttachmentPreview(
                                        postId = msg.sharedPostId,
                                        sharedPost = sharedPost,
                                        isMe = isMe,
                                        onClick = { onOpenPostDetail?.invoke(msg.sharedPostId) }
                                    )
                                }
                                if (msg.mediaUrl != null) {
                                    val mediaType = msg.mediaType ?: "image"
                                    if (mediaType == "image") {
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(150.dp)
                                                .clickable { fullScreenMedia = Pair(msg.mediaUrl!!, "image") }
                                                .testTag("group_image_attachment_${msg.id}")
                                        ) {
                                            AsyncImage(
                                                model = msg.mediaUrl,
                                                contentDescription = "Group image attachment",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(6.dp))
                                    } else if (mediaType == "video") {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(130.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(Color.Black)
                                                .clickable { fullScreenMedia = Pair(msg.mediaUrl!!, "video") }
                                                .testTag("group_video_attachment_${msg.id}"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.PlayCircle,
                                                contentDescription = "Play Video",
                                                tint = Color.White,
                                                modifier = Modifier.size(44.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(6.dp))
                                    }
                                }
                                if (msg.text.isNotEmpty()) {
                                    Text(
                                        text = msg.text,
                                        fontSize = 13.sp,
                                        color = if (isMe) Color.White else MaterialTheme.colorScheme.onSurface,
                                        lineHeight = 18.sp
                                    )
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Row(
                                    modifier = Modifier.align(Alignment.End),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = msg.timestampText,
                                        fontSize = 9.sp,
                                        color = if (isMe) Color.White.copy(alpha = 0.7f) else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (isMe) {
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Icon(Icons.Filled.DoneAll, contentDescription = null, tint = ReachCyanGlow, modifier = Modifier.size(12.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Input Field Bar with Attachment button
        Surface(
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { showAttachmentDialog = true },
                        modifier = Modifier.testTag("group_attach_media_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AttachFile,
                            contentDescription = "Attach Media",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }

                    OutlinedTextField(
                        value = textInput,
                        onValueChange = { textInput = it },
                        placeholder = { Text("Message group...", fontSize = 13.sp) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("group_message_input"),
                        shape = RoundedCornerShape(24.dp),
                        singleLine = true
                    )

                    Spacer(modifier = Modifier.width(6.dp))

                    IconButton(
                        onClick = {
                            if (textInput.isNotBlank()) {
                                val text = textInput
                                textInput = ""
                                onSendMessage(text)
                            }
                        },
                        enabled = textInput.isNotBlank(),
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(
                                if (textInput.isNotBlank()) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceVariant
                            )
                            .testTag("group_send_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send",
                            tint = if (textInput.isNotBlank()) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }

    if (showAttachmentDialog) {
        RealMediaAttachmentDialog(
            onDismiss = { showAttachmentDialog = false },
            onUploadMedia = onUploadMedia,
            onSendAttachment = { caption, mediaUrl, mediaType ->
                if (onSendMediaMessage != null) {
                    onSendMediaMessage(caption, mediaUrl, mediaType)
                } else {
                    onSendMessage(if (caption.isNotEmpty()) caption else "Sent a $mediaType")
                }
                showAttachmentDialog = false
            }
        )
    }

    if (fullScreenMedia != null) {
        val (mediaUrl, type) = fullScreenMedia!!
        Dialog(onDismissRequest = { fullScreenMedia = null }) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color.Black,
                modifier = Modifier.fillMaxWidth().wrapContentHeight()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (type == "image") "Photo Viewer" else "Video Player",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        IconButton(onClick = { fullScreenMedia = null }) {
                            Icon(Icons.Filled.Close, contentDescription = "Close", tint = Color.White)
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    if (type == "image") {
                        AsyncImage(
                            model = mediaUrl,
                            contentDescription = "Full Image",
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 400.dp)
                                .clip(RoundedCornerShape(8.dp))
                        )
                    } else {
                        ExoVideoPreviewPlayer(
                            mediaUri = mediaUrl,
                            autoPlay = true,
                            isMuted = false,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(260.dp)
                                .clip(RoundedCornerShape(8.dp))
                        )
                    }
                }
            }
        }
    }

    if (showInfoDialog) {
        GroupInfoDialog(
            currentUserId = currentUserId,
            group = group,
            allCreators = allCreators,
            onAddMember = onAddMember,
            onRemoveMember = onRemoveMember,
            onUploadMedia = onUploadMedia,
            onUpdateGroupDetails = onUpdateGroupDetails,
            onLeaveGroup = {
                showInfoDialog = false
                onLeaveGroup()
            },
            onDismiss = { showInfoDialog = false }
        )
    }
}

@Composable
private fun SharedPostAttachmentPreview(
    postId: String,
    sharedPost: Post?,
    isMe: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isMe) Color.White.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(
            0.5.dp,
            if (isMe) Color.White.copy(alpha = 0.28f) else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 6.dp)
            .clickable { onClick() }
            .testTag("shared_post_preview_$postId")
    ) {
        Row(
            modifier = Modifier.padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (sharedPost?.mediaUri != null && sharedPost.type == PostType.PHOTO) {
                AsyncImage(
                    model = sharedPost.mediaUri,
                    contentDescription = "Shared post thumbnail",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(8.dp))
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(StarPrimary.copy(alpha = 0.25f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = when (sharedPost?.type) {
                            PostType.REEL, PostType.VIDEO, PostType.STAR_CLIP -> Icons.Filled.PlayCircle
                            else -> Icons.Filled.Share
                        },
                        contentDescription = null,
                        tint = if (isMe) Color.White else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = sharedPost?.let { "${it.authorName} • ${it.type.name}" } ?: "Shared Post",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isMe) Color.White else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = sharedPost?.caption?.take(60)?.ifBlank { "Tap to open post" } ?: "Tap to open post",
                    fontSize = 11.sp,
                    color = if (isMe) Color.White.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun RealMediaAttachmentDialog(
    onDismiss: () -> Unit,
    onUploadMedia: (suspend (Uri, String) -> Result<Pair<String, String>>)?,
    onSendAttachment: (caption: String, mediaUrl: String, mediaType: String) -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    var attachmentCaption by remember { mutableStateOf("") }
    var pickedUri by remember { mutableStateOf<Uri?>(null) }
    var pickedMediaType by remember { mutableStateOf("image") }
    var uploadedUrl by remember { mutableStateOf<String?>(null) }
    var isUploading by remember { mutableStateOf(false) }
    var uploadError by remember { mutableStateOf<String?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            pickedUri = uri
            pickedMediaType = "image"
            uploadedUrl = null
            uploadError = null
            if (onUploadMedia != null) {
                isUploading = true
                coroutineScope.launch {
                    val res = onUploadMedia.invoke(uri, "chat")
                    isUploading = false
                    res.onSuccess { (url, _) ->
                        uploadedUrl = url
                    }.onFailure { err ->
                        uploadError = err.message ?: "Failed to upload photo"
                    }
                }
            } else {
                uploadedUrl = uri.toString()
            }
        }
    }

    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            pickedUri = uri
            pickedMediaType = "video"
            uploadedUrl = null
            uploadError = null
            if (onUploadMedia != null) {
                isUploading = true
                coroutineScope.launch {
                    val res = onUploadMedia.invoke(uri, "chat")
                    isUploading = false
                    res.onSuccess { (url, _) ->
                        uploadedUrl = url
                    }.onFailure { err ->
                        uploadError = err.message ?: "Failed to upload video"
                    }
                }
            } else {
                uploadedUrl = uri.toString()
            }
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = androidx.compose.foundation.BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth()
                .testTag("chat_attachment_dialog")
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = "Send Real Photo or Video",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (pickedUri != null && pickedMediaType == "image") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
                            contentColor = if (pickedUri != null && pickedMediaType == "image") MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("select_photo_type_button")
                    ) {
                        Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Pick Photo", fontSize = 12.sp)
                    }

                    Button(
                        onClick = {
                            videoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                            )
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (pickedUri != null && pickedMediaType == "video") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
                            contentColor = if (pickedUri != null && pickedMediaType == "video") MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("select_video_type_button")
                    ) {
                        Icon(Icons.Filled.Videocam, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Pick Video", fontSize = 12.sp)
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                when {
                    isUploading -> {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 8.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Uploading $pickedMediaType to server...", fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                    uploadedUrl != null -> {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = FriendEmerald.copy(alpha = 0.12f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = FriendEmerald, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "${pickedMediaType.replaceFirstChar { it.uppercase() }} ready to send",
                                    fontSize = 12.sp,
                                    color = FriendEmerald,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                    else -> {
                        Text(
                            text = "Select an image or video from your device gallery.",
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (!uploadError.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = uploadError!!,
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = attachmentCaption,
                    onValueChange = { attachmentCaption = it },
                    placeholder = { Text("Add caption (optional)...", fontSize = 12.sp) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("attachment_caption_input"),
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val finalUrl = uploadedUrl ?: return@Button
                            onSendAttachment(attachmentCaption.trim(), finalUrl, pickedMediaType)
                        },
                        enabled = uploadedUrl != null && !isUploading,
                        modifier = Modifier.testTag("send_attachment_button")
                    ) {
                        Text("Send", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun GroupInfoDialog(
    currentUserId: String,
    group: GroupChat,
    allCreators: List<User>,
    onAddMember: (String) -> Unit,
    onRemoveMember: (String) -> Unit,
    onLeaveGroup: () -> Unit,
    onDismiss: () -> Unit,
    onUploadMedia: (suspend (Uri, String) -> Result<Pair<String, String>>)? = null,
    onUpdateGroupDetails: ((name: String?, avatarUrl: String?) -> Unit)? = null
) {
    val coroutineScope = rememberCoroutineScope()
    val isAdmin = group.isAdmin(currentUserId)
    val nonMembers = allCreators.filter { it.id !in group.memberIds }
    var editedName by remember(group.name) { mutableStateOf(group.name) }
    var isUploadingAvatar by remember { mutableStateOf(false) }
    var avatarUploadError by remember { mutableStateOf<String?>(null) }
    var showLeaveConfirm by remember { mutableStateOf(false) }

    val groupAvatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            if (onUploadMedia != null) {
                isUploadingAvatar = true
                avatarUploadError = null
                coroutineScope.launch {
                    val res = onUploadMedia.invoke(uri, "group_avatar")
                    isUploadingAvatar = false
                    res.onSuccess { (url, _) ->
                        onUpdateGroupDetails?.invoke(null, url)
                    }.onFailure { err ->
                        avatarUploadError = err.message ?: "Failed to update photo"
                    }
                }
            } else {
                onUpdateGroupDetails?.invoke(null, uri.toString())
            }
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = androidx.compose.foundation.BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp)
                .testTag("group_info_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .clickable(enabled = isAdmin && onUpdateGroupDetails != null) {
                                groupAvatarPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        when {
                            isUploadingAvatar -> CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            !group.avatarUrl.isNullOrBlank() -> AsyncImage(
                                model = group.avatarUrl,
                                contentDescription = group.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            else -> Text(text = group.iconEmoji, fontSize = 22.sp)
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = group.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (group.description.isNotBlank()) {
                            Text(
                                text = group.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (isAdmin && onUpdateGroupDetails != null) {
                            Text(
                                text = "Tap group icon to change photo",
                                fontSize = 10.5.sp,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                if (!avatarUploadError.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(text = avatarUploadError!!, fontSize = 11.sp, color = MaterialTheme.colorScheme.error)
                }

                if (isAdmin && onUpdateGroupDetails != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = editedName,
                            onValueChange = { editedName = it },
                            label = { Text("Rename Group", fontSize = 11.sp) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        FilledTonalButton(
                            onClick = {
                                if (editedName.trim().length >= 2) {
                                    onUpdateGroupDetails(editedName.trim(), null)
                                }
                            },
                            enabled = editedName.trim().length >= 2 && editedName.trim() != group.name
                        ) {
                            Text("Save", fontSize = 11.5.sp)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "Members (${group.memberIds.size})",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(8.dp))

                Box(modifier = Modifier.heightIn(max = 180.dp)) {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(group.memberIds) { memberId ->
                            val memberUser = allCreators.find { it.id == memberId }
                            val isMemberAdmin = group.isAdmin(memberId)
                            val isCreator = memberId == group.creatorId

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (memberUser != null) {
                                    UserAvatar(user = memberUser, size = 34.dp)
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Person,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = if (memberId == currentUserId) "You" else (memberUser?.name ?: memberId),
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        if (isCreator) {
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = VipGold.copy(alpha = 0.14f)
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Icon(Icons.Filled.Verified, contentDescription = null, tint = VipGold, modifier = Modifier.size(11.dp))
                                                    Spacer(modifier = Modifier.width(3.dp))
                                                    Text(
                                                        text = "Creator",
                                                        fontSize = 10.sp,
                                                        color = VipGold,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                        } else if (isMemberAdmin) {
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = ReachCyanGlow.copy(alpha = 0.14f)
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Icon(Icons.Filled.Shield, contentDescription = null, tint = ReachCyanGlow, modifier = Modifier.size(11.dp))
                                                    Spacer(modifier = Modifier.width(3.dp))
                                                    Text(
                                                        text = "Admin",
                                                        fontSize = 10.sp,
                                                        color = ReachCyanGlow,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                if (isAdmin && memberId != currentUserId && !isCreator) {
                                    IconButton(
                                        onClick = { onRemoveMember(memberId) },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(
                                            Icons.Outlined.PersonRemove,
                                            contentDescription = "Remove Member",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Add Member Section (Admin only)
                if (isAdmin && nonMembers.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Add Member to Group",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(nonMembers) { user ->
                            OutlinedButton(
                                onClick = { onAddMember(user.id) },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.height(34.dp)
                            ) {
                                Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(13.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(user.name, fontSize = 11.sp)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = { showLeaveConfirm = true },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Leave Group")
                    }

                    Button(onClick = onDismiss) {
                        Text("Close")
                    }
                }
            }
        }
    }

    if (showLeaveConfirm) {
        AlertDialog(
            onDismissRequest = { showLeaveConfirm = false },
            title = { Text("Leave ${group.name}?") },
            text = { Text("Are you sure you want to leave this group chat? You will need an admin to invite you back.") },
            confirmButton = {
                Button(
                    onClick = {
                        showLeaveConfirm = false
                        onLeaveGroup()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Leave")
                }
            },
            dismissButton = {
                TextButton(onClick = { showLeaveConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}
