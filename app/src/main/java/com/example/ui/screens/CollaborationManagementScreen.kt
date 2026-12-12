package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.*
import com.example.ui.components.CollabAttributionBadge
import com.example.ui.components.MiniCreatorAvatar
import com.example.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CollaborationManagementScreen(
    currentUser: User,
    collaborations: List<PostCollaboration>,
    actionError: String?,
    onClearError: () -> Unit,
    onAccept: (String) -> Unit,
    onDecline: (String) -> Unit,
    onCancelInvite: (String) -> Unit,
    onLeaveCollaboration: (String) -> Unit,
    onOpenCreatorProfile: (String) -> Unit,
    onOpenPost: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    var selectedTab by remember { mutableStateOf(CollaborationFilterTab.ALL) }
    var leaveConfirmTarget by remember { mutableStateOf<PostCollaboration?>(null) }

    val mine = remember(collaborations, currentUser.id) {
        collaborations.filter {
            it.originalCreatorId == currentUser.id || it.invitedCreatorId == currentUser.id
        }
    }

    val filtered = remember(mine, selectedTab, currentUser.id) {
        when (selectedTab) {
            CollaborationFilterTab.ALL -> mine
            CollaborationFilterTab.RECEIVED -> mine.filter { it.invitedCreatorId == currentUser.id }
            CollaborationFilterTab.SENT -> mine.filter { it.originalCreatorId == currentUser.id }
            CollaborationFilterTab.PENDING -> mine.filter { it.status == CollaborationStatus.PENDING }
            CollaborationFilterTab.ACCEPTED -> mine.filter { it.status == CollaborationStatus.ACCEPTED }
            CollaborationFilterTab.DECLINED -> mine.filter { it.status == CollaborationStatus.DECLINED }
            CollaborationFilterTab.CANCELLED -> mine.filter {
                it.status == CollaborationStatus.CANCELLED || it.status == CollaborationStatus.LEFT
            }
        }
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .testTag("collaborations_management_screen"),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Collaborations",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "50/50 Co-Authored Posts, Reels & Stories",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("collab_hub_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back from collaborations"
                        )
                    }
                },
                actions = {
                    CollabAttributionBadge(
                        compact = true,
                        modifier = Modifier.padding(end = 12.dp)
                    )
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            if (!actionError.isNullOrBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                        .testTag("collab_hub_error_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ErrorOutline,
                            contentDescription = "Collaboration error",
                            tint = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = actionError,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = onClearError,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = "Dismiss error",
                                tint = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CollaborationFilterTab.entries.forEach { tab ->
                    val isSelected = selectedTab == tab
                    val label = when (tab) {
                        CollaborationFilterTab.ALL -> "All"
                        CollaborationFilterTab.RECEIVED -> "Received"
                        CollaborationFilterTab.SENT -> "Sent"
                        CollaborationFilterTab.PENDING -> "Pending"
                        CollaborationFilterTab.ACCEPTED -> "Accepted"
                        CollaborationFilterTab.DECLINED -> "Declined"
                        CollaborationFilterTab.CANCELLED -> "Cancelled"
                    }
                    FilterChip(
                        selected = isSelected,
                        onClick = { selectedTab = tab },
                        label = { Text(label) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("collab_filter_tab_${tab.name.lowercase()}")
                    )
                }
            }

            if (filtered.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Outlined.Handshake,
                            contentDescription = "No collaborations",
                            tint = StarPrimaryLight,
                            modifier = Modifier.size(52.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "No collaborations in this view",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Invite another registered creator when publishing a post, reel, or story to share 50/50 credit and unified engagement.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    items(filtered, key = { it.id }) { collab ->
                        val isOriginal = collab.originalCreatorId == currentUser.id
                        val isInvited = collab.invitedCreatorId == currentUser.id
                        val partnerName = if (isOriginal) collab.invitedCreatorName else collab.originalCreatorName
                        val partnerUsername = if (isOriginal) collab.invitedCreatorUsername else collab.originalCreatorUsername
                        val partnerAvatar = if (isOriginal) collab.invitedCreatorAvatarUri else collab.originalCreatorAvatarUri
                        val partnerId = if (isOriginal) collab.invitedCreatorId else collab.originalCreatorId

                        val statusColor = when (collab.status) {
                            CollaborationStatus.PENDING -> VipGold
                            CollaborationStatus.ACCEPTED -> FriendEmeraldGlow
                            CollaborationStatus.DECLINED -> Color(0xFFEF4444)
                            CollaborationStatus.CANCELLED, CollaborationStatus.LEFT -> MaterialTheme.colorScheme.onSurfaceVariant
                        }

                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                            ),
                            border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (collab.contentType != PostType.STORY) {
                                        onOpenPost(collab.contentId)
                                    }
                                }
                                .testTag("collab_card_${collab.id}")
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    MiniCreatorAvatar(
                                        name = partnerName,
                                        avatarUri = partnerAvatar,
                                        size = 42.dp,
                                        modifier = Modifier.clickable { onOpenCreatorProfile(partnerId) }
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (isOriginal) "Invited $partnerName" else "From $partnerName",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "@${partnerUsername.removePrefix("@")} • ${collab.contentType.name.lowercase().replaceFirstChar { it.uppercase() }}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = statusColor.copy(alpha = 0.14f)
                                    ) {
                                        Text(
                                            text = collab.status.name.lowercase().replaceFirstChar { it.uppercase() },
                                            color = statusColor,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }

                                if (collab.contentPreview.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = collab.contentPreview,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    when {
                                        isInvited && collab.status == CollaborationStatus.PENDING -> {
                                            Button(
                                                onClick = { onAccept(collab.id) },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 48.dp)
                                                    .testTag("collab_hub_accept_${collab.id}")
                                            ) {
                                                Text("Accept")
                                            }
                                            OutlinedButton(
                                                onClick = { onDecline(collab.id) },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 48.dp)
                                                    .testTag("collab_hub_decline_${collab.id}")
                                            ) {
                                                Text("Decline")
                                            }
                                        }
                                        isOriginal && collab.status == CollaborationStatus.PENDING -> {
                                            OutlinedButton(
                                                onClick = { onCancelInvite(collab.id) },
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("collab_hub_cancel_${collab.id}")
                                            ) {
                                                Text("Cancel Invite")
                                            }
                                        }
                                        isInvited && collab.status == CollaborationStatus.ACCEPTED -> {
                                            OutlinedButton(
                                                onClick = { leaveConfirmTarget = collab },
                                                colors = ButtonDefaults.outlinedButtonColors(
                                                    contentColor = MaterialTheme.colorScheme.error
                                                ),
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("collab_hub_leave_${collab.id}")
                                            ) {
                                                Icon(
                                                    Icons.Filled.ExitToApp,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Leave Collaboration")
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.weight(1f))

                                    TextButton(
                                        onClick = { onOpenCreatorProfile(partnerId) },
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Text("View Creator")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    leaveConfirmTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { leaveConfirmTarget = null },
            icon = {
                Icon(
                    imageVector = Icons.Filled.ExitToApp,
                    contentDescription = "Leave collaboration confirmation"
                )
            },
            title = { Text("Leave Collaboration?") },
            text = {
                Text(
                    "Your co-creator attribution will be removed and this content will be removed from your profile, while the original post remains completely intact on @${target.originalCreatorUsername}'s profile."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onLeaveCollaboration(target.id)
                        leaveConfirmTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("confirm_leave_collab_button")
                ) {
                    Text("Leave Collaboration")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { leaveConfirmTarget = null },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Keep Collaborating")
                }
            }
        )
    }
}
