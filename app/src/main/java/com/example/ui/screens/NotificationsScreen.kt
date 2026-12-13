package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.CollaborationStatus
import com.example.model.NotifType
import com.example.model.NotificationItem
import com.example.model.PostCollaboration
import com.example.ui.theme.*

/**
 * Single unified Notifications and Activity Feed Screen for AKASH SOCIAL.
 * Displays chronological events, distinct read/unread visual states,
 * mark-as-read / mark-all-as-read, category filtering, and safe destination navigation.
 */
@Composable
fun NotificationsScreen(
    notifications: List<NotificationItem>,
    onBack: () -> Unit,
    onMarkAsRead: (String) -> Unit = {},
    onMarkAllAsRead: () -> Unit = {},
    onClearAll: () -> Unit = {},
    onNotificationClick: (NotificationItem) -> Unit = {},
    onOpenSettings: () -> Unit = {},
    collaborations: List<PostCollaboration> = emptyList(),
    onAcceptCollaboration: (String) -> Unit = {},
    onDeclineCollaboration: (String) -> Unit = {},
    onOpenCollaborationsHub: (() -> Unit)? = null,
    onReshareFromNotif: ((String) -> Unit)? = null,
    onRemoveTagFromNotif: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val categories = listOf(
        "All",
        "Unread",
        "Collaborations",
        "Tags",
        "Fans & Social",
        "Reactions & Comments",
        "Rewards & Tasks",
        "Live & System"
    )
    var selectedCategory by remember { mutableStateOf("All") }
    var showClearConfirmDialog by remember { mutableStateOf(false) }

    val unreadCount = remember(notifications) {
        notifications.count { !it.isRead }
    }

    val sortedNotifications = remember(notifications) {
        notifications.sortedByDescending { it.createdAtEpochMs }
    }

    val filteredNotifications = remember(selectedCategory, sortedNotifications) {
        when (selectedCategory) {
            "All" -> sortedNotifications
            "Unread" -> sortedNotifications.filter { !it.isRead }
            "Collaborations" -> sortedNotifications.filter {
                it.type == NotifType.COLLAB_INVITE ||
                    it.type == NotifType.COLLAB_ACCEPTED ||
                    it.type == NotifType.COLLAB_DECLINED ||
                    it.type == NotifType.COLLAB_LEFT
            }
            "Tags" -> sortedNotifications.filter {
                it.type == NotifType.TAG_POST ||
                    it.type == NotifType.TAG_REEL ||
                    it.type == NotifType.TAG_STORY ||
                    it.type == NotifType.TAG_RESHARE
            }
            "Fans & Social" -> sortedNotifications.filter {
                it.type == NotifType.FAN_GAINED || it.type == NotifType.FRIEND_CONNECTED
            }
            "Reactions & Comments" -> sortedNotifications.filter {
                it.type == NotifType.LIKE || it.type == NotifType.COMMENT ||
                    it.type == NotifType.COMMENT_REPLY || it.type == NotifType.MENTION
            }
            "Rewards & Tasks" -> sortedNotifications.filter {
                it.type == NotifType.TASK_REWARD || it.type == NotifType.VIP_STAR ||
                        it.type == NotifType.REACH_MILESTONE || it.type == NotifType.STORY_MILESTONE ||
                        it.type == NotifType.REEL_MILESTONE || it.type == NotifType.STREAK_MILESTONE
            }
            "Live & System" -> sortedNotifications.filter {
                it.type == NotifType.LIVE_STARTED || it.type == NotifType.SYSTEM_ANNOUNCEMENT ||
                        it.type == NotifType.SECURITY_ALERT
            }
            else -> sortedNotifications
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("notifications_screen")
    ) {
        // Top App Bar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("notifications_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "Notifications",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (unreadCount > 0) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = CircleShape,
                            color = StarPrimary,
                            modifier = Modifier.testTag("notifications_unread_badge")
                        ) {
                            Text(
                                text = "$unreadCount new",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                if (onOpenCollaborationsHub != null) {
                    TextButton(
                        onClick = onOpenCollaborationsHub,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("notifications_manage_collabs_button")
                    ) {
                        Text("Collabs", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }

                if (notifications.isNotEmpty()) {
                    if (unreadCount > 0) {
                        IconButton(
                            onClick = onMarkAllAsRead,
                            modifier = Modifier.testTag("notifications_mark_all_read")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DoneAll,
                                contentDescription = "Mark all as read",
                                tint = StarPrimary
                            )
                        }
                    }

                    IconButton(
                        onClick = { showClearConfirmDialog = true },
                        modifier = Modifier.testTag("notifications_clear_all")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteSweep,
                            contentDescription = "Clear all notifications",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            HorizontalDivider(
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
            )
            }
        }

        // Category Filter Chips
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(categories) { cat ->
                val isSelected = selectedCategory == cat
                val badgeNumber = when (cat) {
                    "Unread" -> unreadCount
                    else -> null
                }
                FilterChip(
                    selected = isSelected,
                    onClick = { selectedCategory = cat },
                    label = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = cat,
                                fontSize = 12.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                            )
                            if (badgeNumber != null && badgeNumber > 0) {
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "($badgeNumber)",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) Color.White else StarPrimary
                                )
                            }
                        }
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = StarPrimary,
                        selectedLabelColor = Color.White
                    ),
                    modifier = Modifier.testTag("notif_filter_${cat.lowercase().replace(" ", "_").replace("&", "and")}")
                )
            }
        }

        // Notification List / Empty States
        if (notifications.isEmpty()) {
            EmptyNotificationsView(
                title = "No Notifications Yet",
                description = "When someone becomes a Fan, likes your content, comments, or starts a live broadcast, authentic alerts will appear here.",
                onOpenSettings = onOpenSettings,
                modifier = Modifier.weight(1f)
            )
        } else if (filteredNotifications.isEmpty()) {
            EmptyNotificationsView(
                title = "All Caught Up!",
                description = "There are no notifications in the \"$selectedCategory\" filter right now.",
                onOpenSettings = onOpenSettings,
                modifier = Modifier.weight(1f)
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("notifications_list"),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filteredNotifications, key = { it.id }) { notif ->
                    val matchingCollab = remember(notif.collaborationId, collaborations) {
                        notif.collaborationId?.let { cid -> collaborations.find { it.id == cid } }
                    }
                    NotificationCard(
                        item = notif,
                        matchingCollab = matchingCollab,
                        onAcceptCollab = matchingCollab?.let { c -> {
                            onMarkAsRead(notif.id)
                            onAcceptCollaboration(c.id)
                        } },
                        onDeclineCollab = matchingCollab?.let { c -> {
                            onMarkAsRead(notif.id)
                            onDeclineCollaboration(c.id)
                        } },
                        onReshareTagged = notif.postId?.let { pid ->
                            onReshareFromNotif?.let { cb ->
                                {
                                    onMarkAsRead(notif.id)
                                    cb(pid)
                                }
                            }
                        },
                        onRemoveMyTag = notif.postId?.let { pid ->
                            onRemoveTagFromNotif?.let { cb ->
                                {
                                    onMarkAsRead(notif.id)
                                    cb(pid)
                                }
                            }
                        },
                        onClick = {
                            onMarkAsRead(notif.id)
                            onNotificationClick(notif)
                        },
                        onMarkReadClick = { onMarkAsRead(notif.id) }
                    )
                }
            }
        }
    }

    if (showClearConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showClearConfirmDialog = false },
            title = { Text("Clear All Notifications?", fontWeight = FontWeight.Bold) },
            text = { Text("This will remove all notification records from your feed. Real account stats and tasks will remain unchanged.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearConfirmDialog = false
                        onClearAll()
                    }
                ) {
                    Text("Clear All", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirmDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun NotificationCard(
    item: NotificationItem,
    matchingCollab: PostCollaboration? = null,
    onAcceptCollab: (() -> Unit)? = null,
    onDeclineCollab: (() -> Unit)? = null,
    onReshareTagged: (() -> Unit)? = null,
    onRemoveMyTag: (() -> Unit)? = null,
    onClick: () -> Unit,
    onMarkReadClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val unreadColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.06f)
    val readColor = MaterialTheme.colorScheme.surface

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = if (item.isRead) readColor else unreadColor),
        border = BorderStroke(
            width = if (item.isRead) 0.75.dp else 1.dp,
            color = if (item.isRead) MaterialTheme.colorScheme.outlineVariant else MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
        ),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("notification_item_${item.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            // Icon Badge
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(getIconBackgroundColor(item.type)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = getIconVector(item.type),
                    contentDescription = null,
                    tint = getIconTintColor(item.type),
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            // Body
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = item.title,
                        fontWeight = if (item.isRead) FontWeight.SemiBold else FontWeight.Bold,
                        fontSize = 13.5.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    if (!item.isRead) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(StarPrimary)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))

                Text(
                    text = item.description,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 17.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                if (item.type == NotifType.COLLAB_INVITE &&
                    matchingCollab != null &&
                    matchingCollab.status == CollaborationStatus.PENDING &&
                    onAcceptCollab != null &&
                    onDeclineCollab != null
                ) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onAcceptCollab,
                            colors = ButtonDefaults.buttonColors(containerColor = StarPrimary),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("collab_notif_accept_${matchingCollab.id}")
                        ) {
                            Text("Accept", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = onDeclineCollab,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("collab_notif_decline_${matchingCollab.id}")
                        ) {
                            Text("Decline", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                if ((item.type == NotifType.TAG_POST || item.type == NotifType.TAG_REEL || item.type == NotifType.TAG_STORY) &&
                    item.postId != null &&
                    (onReshareTagged != null || onRemoveMyTag != null)
                ) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (onReshareTagged != null) {
                            Button(
                                onClick = onReshareTagged,
                                colors = ButtonDefaults.buttonColors(containerColor = StarPrimary),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("tag_notif_reshare_${item.postId}")
                            ) {
                                Text("Reshare", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        if (onRemoveMyTag != null) {
                            OutlinedButton(
                                onClick = onRemoveMyTag,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("tag_notif_remove_${item.postId}")
                            ) {
                                Text("Remove Tag", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = item.timestampText,
                        fontSize = 10.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                    )

                    val collabStateTag = if (item.type == NotifType.COLLAB_INVITE && matchingCollab != null && matchingCollab.status != CollaborationStatus.PENDING) {
                        matchingCollab.status.name.lowercase().replaceFirstChar { it.uppercase() }
                    } else null

                    val destinationLabel = collabStateTag ?: getDestinationLabel(item)
                    if (destinationLabel != null) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.clickable(onClick = onClick)
                        ) {
                            Text(
                                text = destinationLabel,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = StarPrimary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyNotificationsView(
    title: String,
    description: String,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.size(72.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.NotificationsActive,
                        contentDescription = null,
                        tint = StarPrimary,
                        modifier = Modifier.size(36.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = title,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = description,
                fontSize = 12.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 18.sp,
                modifier = Modifier.fillMaxWidth(0.85f),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )

            Spacer(modifier = Modifier.height(18.dp))

            OutlinedButton(
                onClick = onOpenSettings,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, StarPrimary.copy(alpha = 0.5f)),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Icon(Icons.Filled.Settings, contentDescription = null, modifier = Modifier.size(16.dp), tint = StarPrimary)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Notification Settings", fontSize = 12.sp, color = StarPrimary, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

private fun getIconBackgroundColor(type: NotifType): Color {
    return when (type) {
        NotifType.FRIEND_CONNECTED -> FriendEmerald.copy(alpha = 0.14f)
        NotifType.FAN_GAINED -> StarPrimary.copy(alpha = 0.14f)
        NotifType.VIP_STAR, NotifType.TASK_REWARD -> VipGold.copy(alpha = 0.16f)
        NotifType.REACH_MILESTONE, NotifType.STORY_MILESTONE, NotifType.REEL_MILESTONE -> ReachCyan.copy(alpha = 0.14f)
        NotifType.STREAK_MILESTONE -> StreakFlame.copy(alpha = 0.14f)
        NotifType.LIKE -> Color(0xFFEF4444).copy(alpha = 0.14f)
        NotifType.COMMENT, NotifType.COMMENT_REPLY -> ReachCyan.copy(alpha = 0.14f)
        NotifType.MENTION -> VipGold.copy(alpha = 0.16f)
        NotifType.LIVE_STARTED -> Color(0xFFEF4444).copy(alpha = 0.16f)
        NotifType.SYSTEM_ANNOUNCEMENT, NotifType.SECURITY_ALERT -> StarPrimary.copy(alpha = 0.14f)
        NotifType.COLLAB_INVITE -> StarPrimary.copy(alpha = 0.16f)
        NotifType.COLLAB_ACCEPTED -> FriendEmerald.copy(alpha = 0.16f)
        NotifType.COLLAB_DECLINED, NotifType.COLLAB_LEFT -> Color(0xFFEF4444).copy(alpha = 0.14f)
        NotifType.TAG_POST, NotifType.TAG_REEL, NotifType.TAG_STORY -> ReachCyan.copy(alpha = 0.16f)
        NotifType.TAG_RESHARE -> FriendEmerald.copy(alpha = 0.16f)
        else -> StarPrimary.copy(alpha = 0.14f)
    }
}

private fun getIconTintColor(type: NotifType): Color {
    return when (type) {
        NotifType.FRIEND_CONNECTED -> FriendEmerald
        NotifType.FAN_GAINED -> StarPrimaryLight
        NotifType.VIP_STAR, NotifType.TASK_REWARD -> VipGold
        NotifType.REACH_MILESTONE, NotifType.STORY_MILESTONE, NotifType.REEL_MILESTONE -> ReachCyanGlow
        NotifType.STREAK_MILESTONE -> StreakFlame
        NotifType.LIKE -> Color(0xFFEF4444)
        NotifType.COMMENT, NotifType.COMMENT_REPLY -> ReachCyanGlow
        NotifType.MENTION -> VipGold
        NotifType.LIVE_STARTED -> Color(0xFFEF4444)
        NotifType.SYSTEM_ANNOUNCEMENT, NotifType.SECURITY_ALERT -> StarPrimaryLight
        NotifType.COLLAB_INVITE -> StarPrimaryLight
        NotifType.COLLAB_ACCEPTED -> FriendEmeraldGlow
        NotifType.COLLAB_DECLINED, NotifType.COLLAB_LEFT -> Color(0xFFEF4444)
        NotifType.TAG_POST, NotifType.TAG_REEL, NotifType.TAG_STORY -> ReachCyanGlow
        NotifType.TAG_RESHARE -> FriendEmeraldGlow
        else -> StarPrimaryLight
    }
}

private fun getIconVector(type: NotifType): androidx.compose.ui.graphics.vector.ImageVector {
    return when (type) {
        NotifType.FRIEND_CONNECTED -> Icons.Filled.Handshake
        NotifType.FAN_GAINED -> Icons.Filled.PersonAddAlt1
        NotifType.VIP_STAR -> Icons.Filled.WorkspacePremium
        NotifType.TASK_REWARD -> Icons.Filled.EmojiEvents
        NotifType.REACH_MILESTONE -> Icons.Filled.TrendingUp
        NotifType.STORY_MILESTONE -> Icons.Filled.Visibility
        NotifType.REEL_MILESTONE -> Icons.Filled.SmartDisplay
        NotifType.STREAK_MILESTONE -> Icons.Filled.LocalFireDepartment
        NotifType.LIKE -> Icons.Filled.Favorite
        NotifType.COMMENT -> Icons.Filled.ChatBubble
        NotifType.COMMENT_REPLY -> Icons.Filled.Reply
        NotifType.MENTION -> Icons.Filled.AlternateEmail
        NotifType.LIVE_STARTED -> Icons.Filled.Sensors
        NotifType.SYSTEM_ANNOUNCEMENT -> Icons.Filled.Campaign
        NotifType.SECURITY_ALERT -> Icons.Filled.Shield
        NotifType.COLLAB_INVITE -> Icons.Filled.GroupAdd
        NotifType.COLLAB_ACCEPTED -> Icons.Filled.Handshake
        NotifType.COLLAB_DECLINED, NotifType.COLLAB_LEFT -> Icons.Filled.GroupRemove
        NotifType.TAG_POST, NotifType.TAG_REEL, NotifType.TAG_STORY -> Icons.Filled.LocalOffer
        NotifType.TAG_RESHARE -> Icons.Filled.Repeat
        else -> Icons.Filled.Notifications
    }
}

private fun getDestinationLabel(item: NotificationItem): String? {
    return when {
        item.liveId != null -> "Watch Live"
        item.type == NotifType.COLLAB_INVITE -> "Review Collab"
        item.type == NotifType.COLLAB_ACCEPTED -> if (item.postId != null) "View Collab" else "Collaborations"
        item.type == NotifType.COLLAB_DECLINED || item.type == NotifType.COLLAB_LEFT -> "Collaborations"
        item.type == NotifType.TAG_STORY -> "View Story"
        item.type == NotifType.TAG_REEL -> "Watch Reel"
        item.type == NotifType.TAG_POST || item.type == NotifType.TAG_RESHARE -> "View Post"
        item.actorUser != null && (item.type == NotifType.FAN_GAINED || item.type == NotifType.FRIEND_CONNECTED) -> "View Profile"
        item.type == NotifType.MENTION && item.postId != null -> "View Mention"
        item.type == NotifType.MENTION && item.actorUser != null -> "View Profile"
        item.type == NotifType.VIP_STAR || item.type == NotifType.TASK_REWARD -> "View Tasks"
        item.type == NotifType.SYSTEM_ANNOUNCEMENT -> "View Release"
        item.postId != null -> "View Post"
        else -> null
    }
}
