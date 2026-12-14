package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.CommunityPopupsFrequency
import com.example.model.NotificationPreferences
import com.example.model.User
import com.example.model.UserPrivacySettings
import com.example.ui.theme.*
import kotlinx.coroutines.launch

/**
 * App Settings dialog supporting Manual Update Check, Community Activity Pop-up controls,
 * Notification Preferences, Account Security, and Multi-Profile management.
 */
@Composable
fun AppSettingsDialog(
    currentUser: User,
    isCommunityPopupsEnabled: Boolean,
    communityFrequency: CommunityPopupsFrequency,
    onSetCommunityPopupsConsent: (Boolean, CommunityPopupsFrequency) -> Unit,
    onCheckForUpdates: () -> Unit,
    onSwitchAccount: () -> Unit,
    onLogout: () -> Unit,
    onDismiss: () -> Unit,
    onOpenFirstTimeTour: (() -> Unit)? = null,
    onDeleteAccount: ((String) -> Unit)? = null,
    notificationPreferences: NotificationPreferences = NotificationPreferences(),
    onUpdateNotificationPreferences: (NotificationPreferences) -> Unit = {},
    hasNotificationPermission: Boolean = true,
    onRequestNotificationPermission: () -> Unit = {},
    privacySettings: UserPrivacySettings = UserPrivacySettings(),
    onUpdatePrivacySettings: (UserPrivacySettings) -> Unit = {},
    onOpenBlockedAccounts: () -> Unit = {},
    onOpenCollaborationsHub: (() -> Unit)? = null
) {
    var popupsEnabled by remember { mutableStateOf(isCommunityPopupsEnabled) }
    var selectedFreq by remember { mutableStateOf(if (communityFrequency == CommunityPopupsFrequency.OFF) CommunityPopupsFrequency.NORMAL else communityFrequency) }
    var showOptionalSecurityInfo by remember { mutableStateOf(false) }
    var nPrefs by remember(notificationPreferences) { mutableStateOf(notificationPreferences) }
    var pSettings by remember(privacySettings) { mutableStateOf(privacySettings) }
    var isLogoutConfirmOpen by remember { mutableStateOf(false) }
    var isDeleteAccountConfirmOpen by remember { mutableStateOf(false) }

    var showCallingSetup by remember { mutableStateOf(false) }
    val repo = com.example.data.StarPulseRepository.getInstance()
    var signalingUrlInput by remember {
        mutableStateOf(
            (repo.signalingService as? com.example.calling.WebSocketSignalingService)?.getServerUrl() ?: "ws://10.0.2.2:8080/ws"
        )
    }
    var meteredAppName by remember { mutableStateOf("") }
    var meteredApiKey by remember { mutableStateOf("") }
    var signalingTestMsg by remember { mutableStateOf<String?>(null) }
    var turnFetchMsg by remember { mutableStateOf<String?>(null) }
    var isSyncingBackend by remember { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Settings, contentDescription = null, tint = StarPrimaryLight)
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "AKASH SOCIAL Settings",
                    fontWeight = FontWeight.Black,
                    fontSize = 18.sp
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Section 1: Update Checker
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    border = androidx.compose.foundation.BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Version & Updates",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                                Text(
                                    text = "Current: v2.0 (Build 2)",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Button(
                                onClick = {
                                    onDismiss()
                                    onCheckForUpdates()
                                },
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = StarPrimary),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("settings_check_update_button")
                            ) {
                                Icon(Icons.Filled.SystemUpdate, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Check for Updates", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // Section 2: Community Activity Pop-ups
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    border = androidx.compose.foundation.BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Community Activity Pop-ups",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                                Text(
                                    text = "Show non-blocking notifications about new community creators and creative milestones",
                                    fontSize = 11.5.sp,
                                    lineHeight = 16.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = popupsEnabled,
                                onCheckedChange = { checked ->
                                    popupsEnabled = checked
                                    onSetCommunityPopupsConsent(checked, selectedFreq)
                                },
                                modifier = Modifier.testTag("community_popups_switch")
                            )
                        }

                        if (popupsEnabled) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Frequency Control:",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(
                                    CommunityPopupsFrequency.LOW to "Low (1-2/hr)",
                                    CommunityPopupsFrequency.NORMAL to "Normal (2-3/15m)"
                                ).forEach { (freq, label) ->
                                    val isSelected = selectedFreq == freq
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = {
                                            selectedFreq = freq
                                            onSetCommunityPopupsConsent(true, freq)
                                        },
                                        label = { Text(label, fontSize = 11.sp) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }

                // Section 2.5: Notification Categories & Preferences (Prompt 6)
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    border = androidx.compose.foundation.BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth().testTag("settings_notification_preferences_card")
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.Notifications, contentDescription = null, tint = StarPrimaryLight, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Notification Preferences",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp
                                    )
                                }
                                Text(
                                    text = "Control alerts for social engagement and creator updates",
                                    fontSize = 11.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Permission status banner
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (hasNotificationPermission) FriendEmerald.copy(alpha = 0.12f) else MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (hasNotificationPermission) "✓ Android System Tray: Enabled" else "⚠️ System Tray Disabled (In-App Only)",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (hasNotificationPermission) FriendEmerald else MaterialTheme.colorScheme.error
                                )
                                if (!hasNotificationPermission) {
                                    TextButton(
                                        onClick = onRequestNotificationPermission,
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                    ) {
                                        Text("Enable", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = StarPrimary)
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // 1. Fans & Social Activity
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Fans & Social Connections", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                                Text("New fans and mutual friends alerts", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(
                                checked = nPrefs.fansAndSocial,
                                onCheckedChange = { checked ->
                                    val updated = nPrefs.copy(fansAndSocial = checked)
                                    nPrefs = updated
                                    onUpdateNotificationPreferences(updated)
                                },
                                modifier = Modifier.testTag("notif_pref_fans_switch")
                            )
                        }

                        // 2. Likes & Reactions
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Likes & Comments", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                                Text("Reactions, comments, and replies on your posts", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(
                                checked = nPrefs.likesAndComments,
                                onCheckedChange = { checked ->
                                    val updated = nPrefs.copy(likesAndComments = checked)
                                    nPrefs = updated
                                    onUpdateNotificationPreferences(updated)
                                },
                                modifier = Modifier.testTag("notif_pref_likes_switch")
                            )
                        }

                        // 3. Tasks & Premium Rewards
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Tasks & Premium Rewards", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                                Text("Milestones, streaks, and 20-day trial rewards", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(
                                checked = nPrefs.tasksAndRewards,
                                onCheckedChange = { checked ->
                                    val updated = nPrefs.copy(tasksAndRewards = checked)
                                    nPrefs = updated
                                    onUpdateNotificationPreferences(updated)
                                },
                                modifier = Modifier.testTag("notif_pref_tasks_switch")
                            )
                        }

                        // 4. Live Broadcasts
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Live Streams", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                                Text("Broadcast starts from creators you follow", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(
                                checked = nPrefs.liveNotifications,
                                onCheckedChange = { checked ->
                                    val updated = nPrefs.copy(liveNotifications = checked)
                                    nPrefs = updated
                                    onUpdateNotificationPreferences(updated)
                                },
                                modifier = Modifier.testTag("notif_pref_live_switch")
                            )
                        }

                        // 5. System Announcements
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("System Announcements", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                                Text("Official release manifests and security notices", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(
                                checked = nPrefs.systemAnnouncements,
                                onCheckedChange = { checked ->
                                    val updated = nPrefs.copy(systemAnnouncements = checked)
                                    nPrefs = updated
                                    onUpdateNotificationPreferences(updated)
                                },
                                modifier = Modifier.testTag("notif_pref_system_switch")
                            )
                        }
                    }
                }

                // Section: Privacy & Safety Controls
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    border = androidx.compose.foundation.BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth().testTag("settings_privacy_safety_card")
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Shield, contentDescription = null, tint = ReachCyanGlow, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Privacy & Safety Controls",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = "Manage account visibility, interaction permissions, and blocked creators",
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        // 1. Private Account Toggle
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Private Account", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                                Text("Only approved friends can view your profile posts and reels", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(
                                checked = pSettings.isPrivateAccount,
                                onCheckedChange = { checked ->
                                    val updated = pSettings.copy(isPrivateAccount = checked)
                                    pSettings = updated
                                    onUpdatePrivacySettings(updated)
                                },
                                modifier = Modifier.testTag("privacy_private_account_switch")
                            )
                        }

                        // 2. Who Can Message Me
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Who Can Direct Message Me:", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                "EVERYONE" to "Everyone",
                                "FRIENDS_FANS" to "Friends & Fans",
                                "NOBODY" to "Nobody"
                            ).forEach { (mode, label) ->
                                val selected = pSettings.whoCanMessageMe == mode
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        val updated = pSettings.copy(whoCanMessageMe = mode)
                                        pSettings = updated
                                        onUpdatePrivacySettings(updated)
                                    },
                                    label = { Text(label, fontSize = 10.5.sp) },
                                    modifier = Modifier.weight(1f).testTag("privacy_message_$mode")
                                )
                            }
                        }

                        // 3. Who Can Comment on My Posts
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Who Can Comment on My Posts:", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                "EVERYONE" to "Everyone",
                                "FRIENDS_FANS" to "Friends & Fans",
                                "NOBODY" to "Nobody"
                            ).forEach { (mode, label) ->
                                val selected = pSettings.whoCanComment == mode
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        val updated = pSettings.copy(whoCanComment = mode)
                                        pSettings = updated
                                        onUpdatePrivacySettings(updated)
                                    },
                                    label = { Text(label, fontSize = 10.5.sp) },
                                    modifier = Modifier.weight(1f).testTag("privacy_comment_$mode")
                                )
                            }
                        }

                        // 4. Online Status & Read Receipts
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Show Online Status", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                                Text("Display green dot and last seen to community members", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(
                                checked = pSettings.showOnlineStatus,
                                onCheckedChange = { checked ->
                                    val updated = pSettings.copy(showOnlineStatus = checked)
                                    pSettings = updated
                                    onUpdatePrivacySettings(updated)
                                },
                                modifier = Modifier.testTag("privacy_online_status_switch")
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Send Read Receipts", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                                Text("Show 'Seen' indicator when you open messages", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(
                                checked = pSettings.sendReadReceipts,
                                onCheckedChange = { checked ->
                                    val updated = pSettings.copy(sendReadReceipts = checked)
                                    pSettings = updated
                                    onUpdatePrivacySettings(updated)
                                },
                                modifier = Modifier.testTag("privacy_read_receipts_switch")
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = onOpenBlockedAccounts,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth().testTag("manage_blocked_accounts_button")
                        ) {
                            Icon(Icons.Filled.Block, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Manage Blocked & Restricted Accounts", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                // Section 3: Account & Security
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    border = androidx.compose.foundation.BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "Active Account",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        Text(
                            text = "${currentUser.name} (${currentUser.username.removePrefix("@")})",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = StarPrimaryLight
                        )
                        Text(
                            text = "Auth Type: ${currentUser.authProvider.replaceFirstChar { it.uppercase() }}",
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(modifier = Modifier.height(8.dp))
                        TextButton(
                            onClick = { showOptionalSecurityInfo = !showOptionalSecurityInfo },
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Text(
                                text = if (showOptionalSecurityInfo) "Hide Security Options ▲" else "Optional Extra Security & Recovery ▼",
                                fontSize = 12.sp,
                                color = ReachCyanGlow
                            )
                        }

                        if (showOptionalSecurityInfo) {
                            Text(
                                text = "Basic accounts use only Username & Password. For extra security, you can link an email or phone number in your Profile for instant self-service recovery.",
                                fontSize = 11.5.sp,
                                lineHeight = 16.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Section 3.5: Feature Guide & Walkthrough
                if (onOpenFirstTimeTour != null) {
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        border = androidx.compose.foundation.BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.Lightbulb, contentDescription = null, tint = VipGold, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Feature Guide & Tour",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp
                                    )
                                }
                                Text(
                                    text = "Replay the interactive walkthrough of Fans, Reels, Explore, and VIP Star",
                                    fontSize = 11.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    onDismiss()
                                    onOpenFirstTimeTour()
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.testTag("settings_open_tour_button")
                            ) {
                                Text("View Tour", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // Section 3.6: Creator Collaborations (50/50)
                if (onOpenCollaborationsHub != null) {
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        border = androidx.compose.foundation.BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.Handshake, contentDescription = null, tint = StarPrimaryLight, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Creator Collaborations",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp
                                    )
                                }
                                Text(
                                    text = "Manage 50/50 invites, co-authored posts, and shared reels",
                                    fontSize = 11.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    onDismiss()
                                    onOpenCollaborationsHub()
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("settings_open_collaborations_button")
                            ) {
                                Text("Manage", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // Section 3.8: WebRTC Calling & Network Relay (Prompt 10)
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    border = androidx.compose.foundation.BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth().testTag("settings_calling_config_card")
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showCallingSetup = !showCallingSetup },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.Call, contentDescription = null, tint = FriendEmeraldGlow, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "WebRTC Calling & Relay Setup",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp
                                    )
                                }
                                val diag = com.example.calling.IceServerConfig.getDiagnostics()
                                Text(
                                    text = if (diag.hasTurn) "Relay Ready • STUN Active" else "STUN Active • Free Relay Setup Available",
                                    fontSize = 11.5.sp,
                                    color = if (diag.hasTurn) FriendEmeraldGlow else VipGold
                                )
                            }
                            Text(
                                text = if (showCallingSetup) "Hide ▲" else "Configure ▼",
                                fontSize = 12.sp,
                                color = ReachCyanGlow
                            )
                        }

                        if (showCallingSetup) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "1. WebSocket Signaling Endpoint:",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            OutlinedTextField(
                                value = signalingUrlInput,
                                onValueChange = { signalingUrlInput = it },
                                placeholder = { Text("ws://10.0.2.2:8080/ws") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(8.dp)
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        val sService = (repo.signalingService as? com.example.calling.WebSocketSignalingService)
                                        sService?.setServerUrl(signalingUrlInput, persist = true)
                                        val updatedUrl = sService?.getServerUrl() ?: signalingUrlInput
                                        signalingUrlInput = updatedUrl
                                        repo.connectSignalingIfSignedIn(forceReconnect = true)
                                        isSyncingBackend = true
                                        signalingTestMsg = "Saved URL ($updatedUrl). Syncing account & feed..."
                                        coroutineScope.launch {
                                            val syncRes = repo.syncFromBackendAsync()
                                            isSyncingBackend = false
                                            signalingTestMsg = if (syncRes.isSuccess) {
                                                "✓ Connected & synced: $updatedUrl"
                                            } else {
                                                "Saved $updatedUrl (sync note: ${syncRes.exceptionOrNull()?.message ?: "offline"})"
                                            }
                                        }
                                    },
                                    enabled = !isSyncingBackend,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("settings_save_server_url_button"),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text("Save URL", fontSize = 11.sp)
                                }
                                OutlinedButton(
                                    onClick = {
                                        signalingTestMsg = "Testing live WebSocket connection..."
                                        (repo.signalingService as? com.example.calling.WebSocketSignalingService)?.testConnection(signalingUrlInput) { success, msg ->
                                            signalingTestMsg = if (success) "✓ $msg" else "✗ $msg"
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("settings_test_ping_button"),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text("Test Ping", fontSize = 11.sp)
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            OutlinedButton(
                                onClick = {
                                    if (isSyncingBackend) return@OutlinedButton
                                    isSyncingBackend = true
                                    repo.connectSignalingIfSignedIn(forceReconnect = true)
                                    signalingTestMsg = "Syncing posts, stories, chats & notifications..."
                                    coroutineScope.launch {
                                        val res = repo.syncFromBackendAsync()
                                        isSyncingBackend = false
                                        signalingTestMsg = if (res.isSuccess) {
                                            "✓ Live feed, profiles & chats synced!"
                                        } else {
                                            "✗ Sync failed: ${res.exceptionOrNull()?.message ?: "Server unreachable"}"
                                        }
                                    }
                                },
                                enabled = !isSyncingBackend,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("settings_sync_backend_button"),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = if (isSyncingBackend) "Syncing..." else "Sync Feed & Chats Now",
                                    fontSize = 11.sp
                                )
                            }

                            if (signalingTestMsg != null) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = signalingTestMsg!!,
                                    fontSize = 10.5.sp,
                                    color = if (signalingTestMsg!!.startsWith("✓")) FriendEmeraldGlow else if (signalingTestMsg!!.startsWith("✗")) MaterialTheme.colorScheme.error else ReachCyanGlow
                                )
                            }

                            Spacer(modifier = Modifier.height(12.dp))
                            HorizontalDivider()
                            Spacer(modifier = Modifier.height(10.dp))

                            Text(
                                text = "2. Free TURN Relay (Metered.ca ₹0 Plan):",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Sign up for free at metered.ca (20GB/mo free limit). Enter your app name & API key to fetch real short-lived temporary TURN credentials:",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            OutlinedTextField(
                                value = meteredAppName,
                                onValueChange = { meteredAppName = it },
                                label = { Text("Metered App Name", fontSize = 11.sp) },
                                placeholder = { Text("e.g. akash-social") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(8.dp)
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            OutlinedTextField(
                                value = meteredApiKey,
                                onValueChange = { meteredApiKey = it },
                                label = { Text("Metered API Key", fontSize = 11.sp) },
                                placeholder = { Text("e.g. abcd1234efgh5678...") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(8.dp)
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Button(
                                onClick = {
                                    if (meteredAppName.isNotBlank() && meteredApiKey.isNotBlank()) {
                                        turnFetchMsg = "Fetching temporary TURN credentials..."
                                        val url = "https://${meteredAppName.trim()}.metered.ca/api/v1/turn/credentials"
                                        com.example.calling.IceServerConfig.fetchTemporaryTurnCredentials(url, meteredApiKey.trim()) { success, msg ->
                                            turnFetchMsg = msg
                                        }
                                    } else {
                                        turnFetchMsg = "Please enter both App Name and API Key"
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text("Fetch & Activate Free TURN Relay", fontSize = 11.sp)
                            }

                            if (turnFetchMsg != null) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = turnFetchMsg!!,
                                    fontSize = 10.5.sp,
                                    color = if (turnFetchMsg!!.startsWith("Success")) FriendEmeraldGlow else Color.Yellow
                                )
                            }
                        }
                    }
                }

                // Section 4: Account Actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onSwitchAccount()
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Switch Profile", fontSize = 12.sp)
                    }

                    Button(
                        onClick = { isLogoutConfirmOpen = true },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).testTag("settings_logout_trigger_button")
                    ) {
                        Text("Log Out", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }

                // Delete Account Option (Destructive, with strict confirmation)
                if (onDeleteAccount != null && !currentUser.isOwner) {
                    TextButton(
                        onClick = { isDeleteAccountConfirmOpen = true },
                        modifier = Modifier.fillMaxWidth().testTag("settings_delete_account_trigger_button")
                    ) {
                        Text(
                            text = "Delete Account @${currentUser.username.removePrefix("@")}",
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.error.copy(alpha = 0.8f)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("Close")
            }
        }
    )

    // Logout Confirmation Dialog
    if (isLogoutConfirmOpen) {
        com.example.ui.screens.DestructiveActionConfirmationDialog(
            title = "Log Out of @${currentUser.username.removePrefix("@")}?",
            message = "Are you sure you want to log out? Your creator profile, posts, and saved streak progress will remain securely saved on this device. You can log back in anytime with your password.",
            confirmButtonLabel = "Yes, Log Out",
            onConfirm = {
                isLogoutConfirmOpen = false
                onDismiss()
                onLogout()
            },
            onDismiss = { isLogoutConfirmOpen = false }
        )
    }

    // Delete Account Confirmation Dialog
    if (isDeleteAccountConfirmOpen && onDeleteAccount != null) {
        com.example.ui.screens.DestructiveActionConfirmationDialog(
            title = "Permanently Delete Account?",
            message = "⚠️ WARNING: This will permanently delete the creator profile @${currentUser.username.removePrefix("@")}, including all your posts, Reels, and private messages on this device. This action cannot be reversed.",
            confirmButtonLabel = "Delete Account Permanently",
            onConfirm = {
                isDeleteAccountConfirmOpen = false
                onDismiss()
                onDeleteAccount(currentUser.id)
            },
            onDismiss = { isDeleteAccountConfirmOpen = false }
        )
    }
}
