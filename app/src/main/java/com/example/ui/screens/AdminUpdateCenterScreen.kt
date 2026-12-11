package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.*
import com.example.ui.components.*
import com.example.ui.theme.*

@Composable
fun AdminUpdateCenterScreen(
    updates: List<AdminUpdateItem>,
    users: List<User>,
    currentUser: User,
    posts: List<Post>,
    liveStreams: List<LiveStream>,
    reports: List<ReportItem>,
    isAuthenticated: Boolean,
    onAuthenticate: (String) -> Boolean,
    onLockSession: () -> Unit,
    isOwnerPasswordConfigured: Boolean = false,
    onSetupOwnerPassword: ((String, String, (Result<Unit>) -> Unit) -> Unit)? = null,
    onUnlockOwnerPanel: ((String, (Result<Unit>) -> Unit) -> Unit)? = null,
    onResetOwnerPassword: ((String, (Result<Unit>) -> Unit) -> Unit)? = null,
    onChangeOwnerPassword: ((String, String, String, (Result<Unit>) -> Unit) -> Unit)? = null,
    onRefreshOwnerSecurityStatus: () -> Unit = {},
    onUpdateUserStats: (String, Int?, Int?, Long?, Int?, Int?, Int?, Int?, Int?) -> Unit,
    onToggleUserVipStar: (String) -> Unit,
    onToggleUserCreator: ((String) -> Unit)? = null,
    onToggleUserModerator: ((String) -> Unit)? = null,
    onToggleUserVerification: ((String) -> Unit)? = null,
    onToggleUserBlock: (String) -> Unit,
    onResetUserData: (String) -> Unit,
    onDeletePost: (String) -> Unit,
    onTogglePinPost: (String) -> Unit,
    onUpdatePostStats: (String, Int, Int, Int, Int) -> Unit,
    onModerateLiveChat: (String, String, String?) -> Unit,
    onEndLiveStream: (String) -> Unit,
    onDismissReport: (String) -> Unit,
    onResolveReport: (String, String) -> Unit,
    onToggleApprove: (String) -> Unit,
    manifest: UpdateManifest = UpdateManifest(),
    onSaveReleaseManifest: ((UpdateManifest) -> Result<Unit>)? = null,
    sponsoredAdsRepository: com.example.ads.SponsoredAdsRepository? = null,
    ownerAdsAuthState: OwnerBackendAuthState = OwnerBackendAuthState(),
    adminAdCampaigns: List<SponsoredAdCampaign> = emptyList(),
    isLoadingAdCampaigns: Boolean = false,
    adAnalyticsReport: AdAnalyticsReport? = null,
    isLoadingAdAnalytics: Boolean = false,
    adAssetUploadState: AdAssetUploadState = AdAssetUploadState.Idle,
    onSetupOrLoginOwnerAds: (String, Boolean) -> Unit = { _, _ -> },
    onRefreshOwnerCampaigns: () -> Unit = {},
    onSaveSponsoredAdCampaign: (CampaignDraftInput, (Result<SponsoredAdCampaign>) -> Unit) -> Unit = { _, _ -> },
    onChangeSponsoredAdStatus: (String, String, (Result<SponsoredAdCampaign>) -> Unit) -> Unit = { _, _, _ -> },
    onLoadSponsoredAdAnalytics: (String, AdAnalyticsRange, String, String) -> Unit = { _, _, _, _ -> },
    feedbackItems: List<FeedbackItem> = emptyList(),
    onRefreshFeedback: () -> Unit = {},
    onUpdateFeedbackStatus: (String, FeedbackStatus, String, (Result<FeedbackItem>) -> Unit) -> Unit = { _, _, _, cb ->
        cb(Result.failure(Exception("Unavailable")))
    },
    aiActivityEntries: List<AiActivityEntry> = emptyList(),
    aiReviewAuditLogs: List<AiReviewAuditEntry> = emptyList(),
    aiReviewPrivacyBoundary: String = "Privacy Boundary: Only AKASH AI Assistant & Feedback Triage logs are visible. Private DMs and Group Chats are strictly excluded.",
    onRefreshAiReview: (String) -> Unit = {},
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    LaunchedEffect(Unit) {
        onRefreshOwnerSecurityStatus()
    }

    var passcodeInput by remember { mutableStateOf("") }
    var passcodeVisible by remember { mutableStateOf(false) }
    var authErrorMessage by remember { mutableStateOf<String?>(null) }
    var isAuthSubmitting by remember { mutableStateOf(false) }

    // Manual Setup & Authorized Recovery states
    var isRecoveryMode by remember { mutableStateOf(false) }
    var newPasswordInput by remember { mutableStateOf("") }
    var confirmPasswordInput by remember { mutableStateOf("") }
    var setupPasswordVisible by remember { mutableStateOf(false) }
    var setupErrorMessage by remember { mutableStateOf<String?>(null) }
    var isSetupSubmitting by remember { mutableStateOf(false) }

    var recoverySecretInput by remember { mutableStateOf("") }
    var recoverySecretVisible by remember { mutableStateOf(false) }
    var recoveryErrorMessage by remember { mutableStateOf<String?>(null) }
    var isRecoverySubmitting by remember { mutableStateOf(false) }

    // Authenticated Change Password modal state
    var isChangePasswordDialogOpen by remember { mutableStateOf(false) }

    var selectedTab by remember { mutableStateOf("Users") }
    var editingUser by remember { mutableStateOf<User?>(null) }
    var editingPost by remember { mutableStateOf<Post?>(null) }

    val isVerifiedOwnerIdentity = currentUser.isOwner && currentUser.id == "user_akash_dev"
    val serverConfigured = ownerAdsAuthState.backendReachable && ownerAdsAuthState.isConfigured
    val needsManualSetup = !isOwnerPasswordConfigured && !serverConfigured

    val tabs = listOf(
        Triple("Users", "Users", Icons.Filled.Group),
        Triple("Growth", "Growth", Icons.Filled.Insights),
        Triple("Posts", "Posts", Icons.Filled.VideoLibrary),
        Triple("Live", "Live", Icons.Filled.Podcasts),
        Triple("Reports", "Reports", Icons.Filled.Shield),
        Triple("Feedback", "Feedback", Icons.Filled.Feedback),
        Triple("AI Review", "AI Review", Icons.Filled.Psychology),
        Triple("Ads", "Ads", Icons.Filled.Campaign),
        Triple("Updates", "Updates", Icons.Filled.Tune)
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .testTag("admin_update_center_screen")
    ) {
        // Top Bar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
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
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("admin_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Owner Control Panel",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            VerifiedBadge(size = 14.dp)
                        }
                        Text(
                            text = "AKASH SOCIAL • Official Owner: Akash Singh Parihar",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (isAuthenticated && isVerifiedOwnerIdentity) {
                        IconButton(
                            onClick = { isChangePasswordDialogOpen = true },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("admin_change_password_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.VpnKey,
                                contentDescription = "Change Owner Password",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = {
                                passcodeInput = ""
                                authErrorMessage = null
                                onLockSession()
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("admin_lock_session_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = "Lock Session",
                                tint = StarPrimaryLight
                            )
                        }
                    }
                }
                HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
            }
        }

        // Non-Owner Guard
        if (!isVerifiedOwnerIdentity) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f)),
                    border = androidx.compose.foundation.BorderStroke(0.75.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth().widthIn(max = 460.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.GppBad,
                            contentDescription = "Access Denied",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(40.dp)
                        )
                        Text(
                            text = "Owner Access Required",
                            fontWeight = FontWeight.Black,
                            fontSize = 18.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Only the verified Owner account (@akash_dev) can configure, unlock, or access the Owner Control Panel.",
                            fontSize = 12.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 18.sp
                        )
                    }
                }
            }
            return
        }

        // Security Authentication Gate (Manual Setup / Authorized Recovery / Password Unlock)
        if (!isAuthenticated) {
            val gateScroll = rememberScrollState()
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(gateScroll)
                    .padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    border = androidx.compose.foundation.BorderStroke(0.75.dp, StarPrimary.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 480.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(
                                    brush = Brush.linearGradient(
                                        when {
                                            isRecoveryMode -> listOf(VipGold, Color(0xFFD97706))
                                            needsManualSetup -> listOf(FriendEmerald, ReachCyan)
                                            else -> listOf(StarPrimary, ReachCyan)
                                        }
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = when {
                                    isRecoveryMode -> Icons.Filled.AdminPanelSettings
                                    needsManualSetup -> Icons.Filled.Password
                                    else -> Icons.Filled.Security
                                },
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(28.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        when {
                            // Mode A: Authorized Owner Recovery Screen (no public bypass)
                            isRecoveryMode -> {
                                Text(
                                    text = "Authorized Owner Password Reset",
                                    fontWeight = FontWeight.Black,
                                    fontSize = 18.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "To prevent unauthorized takeover, clearing an existing Owner password requires server-side deployment authorization.",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    lineHeight = 17.sp
                                )
                                Spacer(modifier = Modifier.height(14.dp))

                                if (ownerAdsAuthState.backendReachable && ownerAdsAuthState.hasRecoverySecret) {
                                    OutlinedTextField(
                                        value = recoverySecretInput,
                                        onValueChange = {
                                            recoverySecretInput = it
                                            recoveryErrorMessage = null
                                        },
                                        label = { Text("Server Recovery Key") },
                                        placeholder = { Text("Enter OWNER_RECOVERY_SECRET", fontSize = 13.sp) },
                                        visualTransformation = if (recoverySecretVisible) {
                                            androidx.compose.ui.text.input.VisualTransformation.None
                                        } else {
                                            PasswordVisualTransformation()
                                        },
                                        trailingIcon = {
                                            IconButton(
                                                onClick = { recoverySecretVisible = !recoverySecretVisible },
                                                modifier = Modifier.minimumInteractiveComponentSize()
                                            ) {
                                                Icon(
                                                    imageVector = if (recoverySecretVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                                    contentDescription = if (recoverySecretVisible) "Hide recovery key" else "Show recovery key"
                                                )
                                            }
                                        },
                                        isError = recoveryErrorMessage != null,
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("owner_recovery_secret_input")
                                    )
                                    if (recoveryErrorMessage != null) {
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = recoveryErrorMessage!!,
                                            color = MaterialTheme.colorScheme.error,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(14.dp))
                                    Button(
                                        onClick = {
                                            if (onResetOwnerPassword == null) {
                                                recoveryErrorMessage = "Recovery handler unavailable."
                                                return@Button
                                            }
                                            isRecoverySubmitting = true
                                            recoveryErrorMessage = null
                                            onResetOwnerPassword(recoverySecretInput) { res ->
                                                isRecoverySubmitting = false
                                                res.fold(
                                                    onSuccess = {
                                                        recoverySecretInput = ""
                                                        isRecoveryMode = false
                                                        passcodeInput = ""
                                                        newPasswordInput = ""
                                                        confirmPasswordInput = ""
                                                    },
                                                    onFailure = { err ->
                                                        recoveryErrorMessage = err.message ?: "Recovery authorization failed."
                                                    }
                                                )
                                            }
                                        },
                                        enabled = recoverySecretInput.isNotBlank() && !isRecoverySubmitting,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("owner_recovery_submit_button"),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        if (isRecoverySubmitting) {
                                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                                        } else {
                                            Text("Verify & Clear Old Password", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                } else {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        border = androidx.compose.foundation.BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(14.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = "Administrative Recovery Requirement",
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = if (!ownerAdsAuthState.backendReachable) {
                                                    "Connect to your AKASH SOCIAL backend server first, then verify OWNER_RECOVERY_SECRET from your server environment variables (or run the host CLI reset command on your server)."
                                                } else {
                                                    "Set OWNER_RECOVERY_SECRET in your server environment variables and tap Re-check, OR run:\npython3 app/sponsored_ads_engine.py --reset-owner-password --db-dir app\non your deployment host to clear the inaccessible hash without affecting app data."
                                                },
                                                fontSize = 11.5.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                lineHeight = 16.sp
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(12.dp))
                                    FilledTonalButton(
                                        onClick = { onRefreshOwnerSecurityStatus() },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("owner_recovery_recheck_button"),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Re-check Server Security Status", fontWeight = FontWeight.Bold)
                                    }
                                }

                                Spacer(modifier = Modifier.height(8.dp))
                                TextButton(
                                    onClick = {
                                        isRecoveryMode = false
                                        recoveryErrorMessage = null
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                        .testTag("owner_back_to_unlock_button")
                                ) {
                                    Text("Back to Owner Password Unlock")
                                }
                            }

                            // Mode B: Dedicated Manual Owner Password Setup Screen (when unconfigured or after verified reset)
                            needsManualSetup -> {
                                val minLenOk = newPasswordInput.trim().length >= 6
                                val matchesOk = newPasswordInput.isNotEmpty() && newPasswordInput.trim() == confirmPasswordInput.trim()

                                Text(
                                    text = "Owner Password Setup",
                                    fontWeight = FontWeight.Black,
                                    fontSize = 18.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Create your personal Owner Control Panel password. Only you know this password — it is salted and hashed securely and required for future unlocks.",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    lineHeight = 17.sp
                                )
                                Spacer(modifier = Modifier.height(16.dp))

                                OutlinedTextField(
                                    value = newPasswordInput,
                                    onValueChange = {
                                        newPasswordInput = it
                                        setupErrorMessage = null
                                    },
                                    label = { Text("New Owner Password") },
                                    placeholder = { Text("Minimum 6 characters", fontSize = 13.sp) },
                                    visualTransformation = if (setupPasswordVisible) {
                                        androidx.compose.ui.text.input.VisualTransformation.None
                                    } else {
                                        PasswordVisualTransformation()
                                    },
                                    trailingIcon = {
                                        IconButton(
                                            onClick = { setupPasswordVisible = !setupPasswordVisible },
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        ) {
                                            Icon(
                                                imageVector = if (setupPasswordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                                contentDescription = if (setupPasswordVisible) "Hide password" else "Show password"
                                            )
                                        }
                                    },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("owner_setup_new_password_input")
                                )

                                Spacer(modifier = Modifier.height(10.dp))

                                OutlinedTextField(
                                    value = confirmPasswordInput,
                                    onValueChange = {
                                        confirmPasswordInput = it
                                        setupErrorMessage = null
                                    },
                                    label = { Text("Confirm New Password") },
                                    placeholder = { Text("Re-enter your password", fontSize = 13.sp) },
                                    visualTransformation = if (setupPasswordVisible) {
                                        androidx.compose.ui.text.input.VisualTransformation.None
                                    } else {
                                        PasswordVisualTransformation()
                                    },
                                    trailingIcon = {
                                        IconButton(
                                            onClick = { setupPasswordVisible = !setupPasswordVisible },
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        ) {
                                            Icon(
                                                imageVector = if (setupPasswordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                                contentDescription = if (setupPasswordVisible) "Hide password" else "Show password"
                                            )
                                        }
                                    },
                                    isError = confirmPasswordInput.isNotEmpty() && !matchesOk,
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("owner_setup_confirm_password_input")
                                )

                                Spacer(modifier = Modifier.height(10.dp))

                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = if (minLenOk) "✓ At least 6 characters" else "• At least 6 characters required",
                                        fontSize = 11.5.sp,
                                        color = if (minLenOk) FriendEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = if (matchesOk) "✓ Passwords match" else "• Both password fields must match",
                                        fontSize = 11.5.sp,
                                        color = if (matchesOk) FriendEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                if (setupErrorMessage != null) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = setupErrorMessage!!,
                                        color = MaterialTheme.colorScheme.error,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }

                                Spacer(modifier = Modifier.height(16.dp))

                                Button(
                                    onClick = {
                                        if (onSetupOwnerPassword != null) {
                                            isSetupSubmitting = true
                                            setupErrorMessage = null
                                            onSetupOwnerPassword(newPasswordInput, confirmPasswordInput) { res ->
                                                isSetupSubmitting = false
                                                res.fold(
                                                    onSuccess = {
                                                        newPasswordInput = ""
                                                        confirmPasswordInput = ""
                                                        setupErrorMessage = null
                                                    },
                                                    onFailure = { err ->
                                                        setupErrorMessage = err.message ?: "Failed to save Owner password."
                                                    }
                                                )
                                            }
                                        } else {
                                            val ok = onAuthenticate(newPasswordInput)
                                            if (!ok) setupErrorMessage = "Failed to save Owner password."
                                        }
                                    },
                                    enabled = minLenOk && matchesOk && !isSetupSubmitting,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("owner_setup_submit_button"),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    if (isSetupSubmitting) {
                                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                                    } else {
                                        Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Save Password & Unlock", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }

                            // Mode C: Standard Owner Password Unlock Screen
                            else -> {
                                Text(
                                    text = "Official Owner Authentication",
                                    fontWeight = FontWeight.Black,
                                    fontSize = 18.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )

                                Spacer(modifier = Modifier.height(6.dp))

                                Text(
                                    text = "Exclusive access for Akash Singh Parihar (Owner). Enter the Owner Control Panel password you configured to unlock.",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    lineHeight = 16.sp
                                )

                                Spacer(modifier = Modifier.height(16.dp))

                                OutlinedTextField(
                                    value = passcodeInput,
                                    onValueChange = {
                                        passcodeInput = it
                                        authErrorMessage = null
                                    },
                                    label = { Text("Owner Password") },
                                    placeholder = { Text("Enter Owner Password", fontSize = 13.sp) },
                                    visualTransformation = if (passcodeVisible) {
                                        androidx.compose.ui.text.input.VisualTransformation.None
                                    } else {
                                        PasswordVisualTransformation()
                                    },
                                    trailingIcon = {
                                        IconButton(
                                            onClick = { passcodeVisible = !passcodeVisible },
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        ) {
                                            Icon(
                                                imageVector = if (passcodeVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                                contentDescription = if (passcodeVisible) "Hide password" else "Show password"
                                            )
                                        }
                                    },
                                    isError = authErrorMessage != null,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("admin_pin_input"),
                                    shape = RoundedCornerShape(12.dp),
                                    singleLine = true
                                )

                                if (authErrorMessage != null) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = authErrorMessage!!,
                                        color = MaterialTheme.colorScheme.error,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }

                                Spacer(modifier = Modifier.height(16.dp))

                                Button(
                                    onClick = {
                                        if (onUnlockOwnerPanel != null) {
                                            isAuthSubmitting = true
                                            authErrorMessage = null
                                            onUnlockOwnerPanel(passcodeInput) { res ->
                                                isAuthSubmitting = false
                                                res.fold(
                                                    onSuccess = {
                                                        authErrorMessage = null
                                                        passcodeInput = ""
                                                    },
                                                    onFailure = { err ->
                                                        authErrorMessage = err.message ?: "Access Denied: Invalid Owner password."
                                                    }
                                                )
                                            }
                                        } else {
                                            val success = onAuthenticate(passcodeInput)
                                            if (success) {
                                                authErrorMessage = null
                                            } else {
                                                authErrorMessage = "Access Denied: Sign in as the Owner account and enter a valid Owner password."
                                            }
                                        }
                                    },
                                    enabled = passcodeInput.isNotBlank() && !isAuthSubmitting,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("admin_unlock_button"),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    if (isAuthSubmitting) {
                                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                                    } else {
                                        Icon(Icons.Filled.LockOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Unlock Owner Control Panel", fontWeight = FontWeight.Bold)
                                    }
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                TextButton(
                                    onClick = {
                                        onRefreshOwnerSecurityStatus()
                                        isRecoveryMode = true
                                        recoveryErrorMessage = null
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                        .testTag("owner_open_recovery_button")
                                ) {
                                    Text("Forgot or Reset Owner Password?", fontSize = 12.5.sp)
                                }
                            }
                        }
                    }
                }
            }
            return
        }

        if (isChangePasswordDialogOpen && onChangeOwnerPassword != null) {
            ChangeOwnerPasswordDialog(
                onDismiss = { isChangePasswordDialogOpen = false },
                onSubmit = onChangeOwnerPassword
            )
        }

        // Authenticated Dashboard Content
        // Tab Navigation Bar
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(tabs) { (key, label, icon) ->
                val isSelected = selectedTab == key
                FilterChip(
                    selected = isSelected,
                    onClick = { selectedTab = key },
                    leadingIcon = {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                    },
                    label = { Text(label, fontSize = 12.sp, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = StarPrimary,
                        selectedLabelColor = Color.White,
                        selectedLeadingIconColor = Color.White
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = isSelected,
                        borderColor = MaterialTheme.colorScheme.outlineVariant,
                        borderWidth = 0.75.dp
                    ),
                    modifier = Modifier.testTag("admin_tab_$key")
                )
            }
        }

        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("admin_dashboard_content"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            when (selectedTab) {
                "Users" -> {
                    item {
                        Text(
                            text = "Community Profiles & Moderation (${users.size + 1} Accounts)",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    // Owner Profile Item
                    item {
                        UserModeratorCard(
                            user = currentUser,
                            isOwner = true,
                            onEditStats = { editingUser = currentUser },
                            onToggleVipStar = { onToggleUserVipStar(currentUser.id) },
                            onToggleBlock = {},
                            onReset = { onResetUserData(currentUser.id) }
                        )
                    }

                    // Community Users
                    items(users) { communityUser ->
                        UserModeratorCard(
                            user = communityUser,
                            isOwner = false,
                            onEditStats = { editingUser = communityUser },
                            onToggleVipStar = { onToggleUserVipStar(communityUser.id) },
                            onToggleBlock = { onToggleUserBlock(communityUser.id) },
                            onReset = { onResetUserData(communityUser.id) }
                        )
                    }
                }

                "Growth" -> {
                    item {
                        GrowthTelemetryOverviewCard(
                            currentUser = currentUser,
                            users = users,
                            posts = posts
                        )
                    }
                }

                "Posts" -> {
                    item {
                        Text(
                            text = "Platform Posts, Reels & Videos (${posts.size} Published)",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    items(posts) { post ->
                        PostModeratorCard(
                            post = post,
                            onTogglePin = { onTogglePinPost(post.id) },
                            onDelete = { onDeletePost(post.id) },
                            onEditStats = { editingPost = post }
                        )
                    }
                }

                "Live" -> {
                    item {
                        LiveModeratorSection(
                            liveStreams = liveStreams,
                            onEndStream = onEndLiveStream,
                            onModerateChat = onModerateLiveChat
                        )
                    }
                }

                "Reports" -> {
                    item {
                        ReportsModeratorSection(
                            reports = reports,
                            onDismiss = onDismissReport,
                            onResolve = onResolveReport
                        )
                    }
                }

                "Feedback" -> {
                    item {
                        FeedbackModeratorSection(
                            feedbackItems = feedbackItems,
                            onRefresh = onRefreshFeedback,
                            onUpdateStatus = onUpdateFeedbackStatus
                        )
                    }
                }

                "AI Review" -> {
                    item {
                        AiActivityReviewSection(
                            privacyBoundary = aiReviewPrivacyBoundary,
                            entries = aiActivityEntries,
                            auditLogs = aiReviewAuditLogs,
                            onRefresh = onRefreshAiReview
                        )
                    }
                }

                "Ads" -> {
                    if (sponsoredAdsRepository != null) {
                        item {
                            OwnerSponsoredAdsPanel(
                                currentUser = currentUser,
                                authState = ownerAdsAuthState,
                                campaigns = adminAdCampaigns,
                                isLoadingCampaigns = isLoadingAdCampaigns,
                                analyticsReport = adAnalyticsReport,
                                isLoadingAnalytics = isLoadingAdAnalytics,
                                uploadState = adAssetUploadState,
                                sponsoredAdsRepository = sponsoredAdsRepository,
                                onSetupOrLoginOwner = onSetupOrLoginOwnerAds,
                                onRefreshCampaigns = onRefreshOwnerCampaigns,
                                onSaveCampaign = onSaveSponsoredAdCampaign,
                                onChangeCampaignStatus = onChangeSponsoredAdStatus,
                                onLoadAnalytics = onLoadSponsoredAdAnalytics
                            )
                        }
                    }
                }

                "Updates" -> {
                    if (currentUser.isOwner || currentUser.id == "user_akash_dev") {
                        item {
                            OwnerReleaseControlsCard(
                                manifest = manifest,
                                onSave = onSaveReleaseManifest
                            )
                        }
                    }

                    item {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Continuous Improvement & Modular Updates Dashboard",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    items(updates) { update ->
                        AdminUpdateCard(
                            item = update,
                            onToggleApprove = { onToggleApprove(update.id) }
                        )
                    }
                }
            }
        }
    }

    // Edit User Stats Dialog
    if (editingUser != null) {
        EditUserStatsDialog(
            user = editingUser!!,
            onSave = { fans, friends, reach, streak, missions, likes, shares, comments ->
                onUpdateUserStats(editingUser!!.id, fans, friends, reach, streak, missions, likes, shares, comments)
                editingUser = null
            },
            onToggleVip = {
                onToggleUserVipStar(editingUser!!.id)
                editingUser = null
            },
            onToggleVerified = {
                onToggleUserVerification?.invoke(editingUser!!.id)
                editingUser = null
            },
            onToggleCreator = {
                onToggleUserCreator?.invoke(editingUser!!.id)
                editingUser = null
            },
            onToggleModerator = {
                onToggleUserModerator?.invoke(editingUser!!.id)
                editingUser = null
            },
            onDismiss = { editingUser = null }
        )
    }

    // Edit Post Stats Dialog
    if (editingPost != null) {
        EditPostStatsDialog(
            post = editingPost!!,
            onSave = { likes, comments, shares, reposts ->
                onUpdatePostStats(editingPost!!.id, likes, comments, shares, reposts)
                editingPost = null
            },
            onDismiss = { editingPost = null }
        )
    }
}

@Composable
fun UserModeratorCard(
    user: User,
    isOwner: Boolean,
    onEditStats: () -> Unit,
    onToggleVipStar: () -> Unit,
    onToggleBlock: () -> Unit,
    onReset: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = androidx.compose.foundation.BorderStroke(
            0.75.dp,
            if (isOwner) StarPrimary.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("moderator_user_${user.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                UserAvatar(user = user, size = 44.dp)
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = user.name,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (isOwner) {
                            Spacer(modifier = Modifier.width(6.dp))
                            VerifiedBadge(size = 13.dp)
                            Spacer(modifier = Modifier.width(5.dp))
                            Surface(
                                shape = RoundedCornerShape(5.dp),
                                color = StarPrimary.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = "Owner",
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = StarPrimaryLight,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                )
                            }
                        } else {
                            if (user.isVerified || user.vipStarActive) {
                                Spacer(modifier = Modifier.width(5.dp))
                                VerifiedBadge(size = 13.dp)
                            }
                            if (user.isModerator) {
                                Spacer(modifier = Modifier.width(4.dp))
                                Surface(shape = RoundedCornerShape(4.dp), color = ReachCyan.copy(alpha = 0.2f)) {
                                    Text("MOD", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = ReachCyanGlow, modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp))
                                }
                            }
                        }
                    }
                    Text(
                        text = "${user.username} • Fans: ${user.fansCount} • Friends: ${user.friendsCount} • Reach: ${user.totalReach}",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (user.isBlocked) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color.Red.copy(alpha = 0.15f)
                    ) {
                        Text("BLOCKED", fontSize = 9.sp, color = Color.Red, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedButton(
                    onClick = onEditStats,
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Tuning", fontSize = 11.sp)
                }

                OutlinedButton(
                    onClick = onToggleVipStar,
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (user.vipStarActive) "Revoke Star" else "Grant Star", fontSize = 11.sp)
                }

                if (!isOwner) {
                    OutlinedButton(
                        onClick = onToggleBlock,
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = if (user.isBlocked) FriendEmerald else Color.Red),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (user.isBlocked) "Unblock" else "Block", fontSize = 11.sp)
                    }
                }

                OutlinedButton(
                    onClick = onReset,
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Zero", fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
fun GrowthTelemetryOverviewCard(
    currentUser: User,
    users: List<User>,
    posts: List<Post>
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = androidx.compose.foundation.BorderStroke(0.75.dp, StarPrimaryLight.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.BarChart,
                    contentDescription = null,
                    tint = ReachCyanGlow,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Natural Organic Growth Telemetry",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "All accounts start genuinely at zero. Values grow gradually through authentic community usage and creation.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 16.sp
            )

            Spacer(modifier = Modifier.height(14.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TelemetryMetricBox(label = "Platform Reach", value = "${currentUser.totalReach + users.sumOf { it.totalReach }}", color = ReachCyanGlow, modifier = Modifier.weight(1f))
                Spacer(modifier = Modifier.width(8.dp))
                TelemetryMetricBox(label = "Published Posts", value = "${posts.size}", color = StarPrimaryLight, modifier = Modifier.weight(1f))
                Spacer(modifier = Modifier.width(8.dp))
                TelemetryMetricBox(label = "Active Streak", value = "${currentUser.streakDays}d", color = StreakFlame, modifier = Modifier.weight(1f))
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TelemetryMetricBox(label = "Your Fans", value = "${currentUser.fansCount}", color = StarPrimaryLight, modifier = Modifier.weight(1f))
                Spacer(modifier = Modifier.width(8.dp))
                TelemetryMetricBox(label = "Your Friends", value = "${currentUser.friendsCount}", color = FriendEmerald, modifier = Modifier.weight(1f))
                Spacer(modifier = Modifier.width(8.dp))
                TelemetryMetricBox(label = "Missions Done", value = "${currentUser.completedTasksCount}", color = VipGold, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun TelemetryMetricBox(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = value, fontSize = 16.sp, fontWeight = FontWeight.Black, color = color)
            Text(text = label, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun PostModeratorCard(
    post: Post,
    onTogglePin: () -> Unit,
    onDelete: () -> Unit,
    onEditStats: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = androidx.compose.foundation.BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${post.authorName} (${post.authorUsername})",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (post.isPinned) {
                    Surface(shape = RoundedCornerShape(6.dp), color = VipGold.copy(alpha = 0.2f)) {
                        Text("PINNED", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = VipGold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = post.caption,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    Icon(Icons.Filled.Favorite, contentDescription = null, tint = Color(0xFFEF4444), modifier = Modifier.size(13.dp))
                    Text("${post.likesCount}", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    Icon(Icons.Filled.ChatBubbleOutline, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(13.dp))
                    Text("${post.commentsCount}", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    Icon(Icons.Filled.Repeat, contentDescription = null, tint = FriendEmeraldGlow, modifier = Modifier.size(13.dp))
                    Text("${post.sharesCount}", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    Icon(Icons.Filled.BarChart, contentDescription = null, tint = ReachCyanGlow, modifier = Modifier.size(13.dp))
                    Text("${post.reachCount} Reach", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = ReachCyanGlow)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onTogglePin,
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (post.isPinned) "Unpin" else "Pin to Top", fontSize = 11.sp)
                }

                OutlinedButton(
                    onClick = onEditStats,
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Tuning Stats", fontSize = 11.sp)
                }

                OutlinedButton(
                    onClick = onDelete,
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.Red),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Delete", fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
fun LiveModeratorSection(
    liveStreams: List<LiveStream>,
    onEndStream: (String) -> Unit,
    onModerateChat: (String, String, String?) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "Live Broadcast Telemetry & Chat Moderation",
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurface
        )

        if (liveStreams.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "No active live broadcasts at this moment. Tap 'GO LIVE' to start a session.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(14.dp)
                )
            }
        } else {
            liveStreams.forEach { stream ->
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    border = androidx.compose.foundation.BorderStroke(0.75.dp, Color.Red.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(Color.Red))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stream.title, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Filled.Visibility, contentDescription = null, tint = ReachCyanGlow, modifier = Modifier.size(14.dp))
                                Text("${stream.viewerCount} Viewers", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = ReachCyanGlow)
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Host: ${stream.creator.name} (${stream.creator.username}) • Messages: ${stream.chatMessages.size}",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { onModerateChat(stream.id, "CLEAR_ALL", null) },
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Clear Chat", fontSize = 11.sp)
                            }

                            OutlinedButton(
                                onClick = { onModerateChat(stream.id, "TOGGLE_MUTE", null) },
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(if (stream.isChatMuted) "Unmute Chat" else "Mute Chat", fontSize = 11.sp)
                            }

                            Button(
                                onClick = { onEndStream(stream.id) },
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color.Red),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("End Stream", fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ReportsModeratorSection(
    reports: List<ReportItem>,
    onDismiss: (String) -> Unit,
    onResolve: (String, String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "Community Safety & Reports Queue (${reports.size} Reports)",
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurface
        )

        if (reports.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "No pending reports! Community environment is healthy and respectful.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(14.dp)
                )
            }
        } else {
            reports.forEach { report ->
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    border = androidx.compose.foundation.BorderStroke(0.75.dp, Color.Red.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth().testTag("admin_report_card_${report.id}")
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(shape = RoundedCornerShape(6.dp), color = Color.Red.copy(alpha = 0.15f)) {
                                Text(
                                    text = report.targetType,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.Red,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            Text(report.timestampText, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        Text(text = "Target: ${report.targetTitle}", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Text(text = "Target ID: ${report.targetId} • Author ID: ${report.targetAuthorId}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(text = "Category / Reason: ${report.reason}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = StarPrimaryLight)
                        if (report.details.isNotBlank()) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Reporter Notes: \"${report.details}\"",
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(text = "Status: ${report.statusText}", fontSize = 11.sp, color = ReachCyanGlow)

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onDismiss(report.id) },
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                                modifier = Modifier.weight(1f).testTag("dismiss_report_${report.id}")
                            ) {
                                Text("Dismiss", fontSize = 10.sp)
                            }

                            Button(
                                onClick = { onResolve(report.id, "CONTENT_REMOVED") },
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                                modifier = Modifier.weight(1.2f).testTag("remove_content_report_${report.id}")
                            ) {
                                Text("Remove", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }

                            Button(
                                onClick = { onResolve(report.id, "USER_WARNED") },
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD97706)),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                                modifier = Modifier.weight(1f).testTag("warn_creator_report_${report.id}")
                            ) {
                                Text("Warn", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }

                            Button(
                                onClick = { onResolve(report.id, "USER_SUSPENDED") },
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color.DarkGray),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                                modifier = Modifier.weight(1.1f).testTag("suspend_user_report_${report.id}")
                            ) {
                                Text("Suspend", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun EditUserStatsDialog(
    user: User,
    onSave: (Int?, Int?, Long?, Int?, Int?, Int?, Int?, Int?) -> Unit,
    onToggleVip: () -> Unit,
    onToggleVerified: () -> Unit,
    onToggleCreator: () -> Unit,
    onToggleModerator: () -> Unit,
    onDismiss: () -> Unit
) {
    var fans by remember { mutableStateOf(user.fansCount.toString()) }
    var friends by remember { mutableStateOf(user.friendsCount.toString()) }
    var reach by remember { mutableStateOf(user.totalReach.toString()) }
    var streak by remember { mutableStateOf(user.streakDays.toString()) }
    var missions by remember { mutableStateOf(user.completedTasksCount.toString()) }
    var likes by remember { mutableStateOf(user.likesCount.toString()) }
    var shares by remember { mutableStateOf(user.sharesCount.toString()) }
    var comments by remember { mutableStateOf(user.commentsCount.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tune Metrics & Badges for ${user.name}", fontSize = 16.sp, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Numerical Metrics", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = StarPrimaryLight)
                OutlinedTextField(value = fans, onValueChange = { fans = it }, label = { Text("Fans") }, singleLine = true)
                OutlinedTextField(value = friends, onValueChange = { friends = it }, label = { Text("Friends") }, singleLine = true)
                OutlinedTextField(value = reach, onValueChange = { reach = it }, label = { Text("Total Reach") }, singleLine = true)
                OutlinedTextField(value = streak, onValueChange = { streak = it }, label = { Text("Streak Days") }, singleLine = true)
                OutlinedTextField(value = missions, onValueChange = { missions = it }, label = { Text("Completed Missions") }, singleLine = true)
                OutlinedTextField(value = likes, onValueChange = { likes = it }, label = { Text("Likes Count") }, singleLine = true)
                OutlinedTextField(value = shares, onValueChange = { shares = it }, label = { Text("Shares Count") }, singleLine = true)
                OutlinedTextField(value = comments, onValueChange = { comments = it }, label = { Text("Comments Count") }, singleLine = true)

                Spacer(modifier = Modifier.height(4.dp))
                Text("Badges & Permissions", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = VipGold)

                OutlinedButton(
                    onClick = onToggleVip,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.Star, contentDescription = null, tint = VipGold, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (user.vipStarActive) "Revoke VIP Star Badge" else "Grant VIP Star Badge", fontSize = 12.sp)
                }

                OutlinedButton(
                    onClick = onToggleVerified,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.Verified, contentDescription = null, tint = ReachCyanGlow, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (user.isVerified) "Remove Verification Badge" else "Grant Verification Badge", fontSize = 12.sp)
                }

                OutlinedButton(
                    onClick = onToggleCreator,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = StarPrimaryLight, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (user.isCreator) "Toggle Creator: Active" else "Toggle Creator: Standard", fontSize = 12.sp)
                }

                if (!user.isOwner) {
                    OutlinedButton(
                        onClick = onToggleModerator,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Shield, contentDescription = null, tint = FriendEmeraldGlow, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (user.isModerator) "Revoke Moderator Permissions" else "Grant Moderator Permissions", fontSize = 12.sp)
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(
                    fans.toIntOrNull(),
                    friends.toIntOrNull(),
                    reach.toLongOrNull(),
                    streak.toIntOrNull(),
                    missions.toIntOrNull(),
                    likes.toIntOrNull(),
                    shares.toIntOrNull(),
                    comments.toIntOrNull()
                )
            }) {
                Text("Save Tuning")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun EditPostStatsDialog(
    post: Post,
    onSave: (Int, Int, Int, Int) -> Unit,
    onDismiss: () -> Unit
) {
    var likes by remember { mutableStateOf(post.likesCount.toString()) }
    var comments by remember { mutableStateOf(post.commentsCount.toString()) }
    var shares by remember { mutableStateOf(post.sharesCount.toString()) }
    var reposts by remember { mutableStateOf(post.repostsCount.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tune Post Engagement", fontSize = 16.sp, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = likes, onValueChange = { likes = it }, label = { Text("Likes") }, singleLine = true)
                OutlinedTextField(value = comments, onValueChange = { comments = it }, label = { Text("Comments") }, singleLine = true)
                OutlinedTextField(value = shares, onValueChange = { shares = it }, label = { Text("Shares") }, singleLine = true)
                OutlinedTextField(value = reposts, onValueChange = { reposts = it }, label = { Text("Reposts") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(
                    likes.toIntOrNull() ?: post.likesCount,
                    comments.toIntOrNull() ?: post.commentsCount,
                    shares.toIntOrNull() ?: post.sharesCount,
                    reposts.toIntOrNull() ?: post.repostsCount
                )
            }) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun AdminUpdateCard(
    item: AdminUpdateItem,
    onToggleApprove: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = androidx.compose.foundation.BorderStroke(
            0.75.dp,
            if (item.isApproved) FriendEmerald.copy(alpha = 0.6f) else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_update_card_${item.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = when (item.category) {
                        "Suggested Improvement" -> StarPrimary.copy(alpha = 0.15f)
                        "Feature Idea" -> ReachCyan.copy(alpha = 0.15f)
                        "Bug Report" -> Color.Red.copy(alpha = 0.15f)
                        else -> VipGold.copy(alpha = 0.15f)
                    }
                ) {
                    Text(
                        text = item.category,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = when (item.category) {
                            "Suggested Improvement" -> StarPrimaryLight
                            "Feature Idea" -> ReachCyanGlow
                            "Bug Report" -> Color.Red
                            else -> VipGold
                        },
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                    )
                }

                if (item.isMajorChange) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = VipGold.copy(alpha = 0.2f)
                    ) {
                        Text(
                            text = "MAJOR CHANGE",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Black,
                            color = VipGold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = item.title,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = item.description,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 16.sp
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Impact Summary
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(8.dp)) {
                    Text(
                        text = "Impact Summary: ",
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = item.impactSummary,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = item.statusText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (item.isApproved) FriendEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                )

                Button(
                    onClick = onToggleApprove,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (item.isApproved) FriendEmerald else StarPrimary
                    ),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("toggle_update_button_${item.id}")
                ) {
                    Text(
                        text = if (item.isApproved) "Approved ✓" else "Review & Approve",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
fun OwnerReleaseControlsCard(
    manifest: UpdateManifest,
    onSave: ((UpdateManifest) -> Result<Unit>)?
) {
    var versionName by remember(manifest) { mutableStateOf(manifest.latestVersionName) }
    var versionCodeText by remember(manifest) { mutableStateOf(manifest.latestVersionCode.toString()) }
    var minVersionCodeText by remember(manifest) { mutableStateOf(manifest.minSupportedVersionCode.toString()) }
    var apkUrl by remember(manifest) { mutableStateOf(manifest.apkDownloadUrl) }
    var releaseNotes by remember(manifest) { mutableStateOf(manifest.releaseNotes) }
    var isMandatory by remember(manifest) { mutableStateOf(manifest.isMandatory) }
    var updateEnabled by remember(manifest) { mutableStateOf(manifest.updateEnabled) }
    var saveFeedback by remember { mutableStateOf<String?>(null) }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = androidx.compose.foundation.BorderStroke(0.75.dp, StarPrimary.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("owner_release_controls_card")
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.Verified,
                    contentDescription = null,
                    tint = VipGold,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = "Official Release & APK Manifest Controls",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Owner-only remote update configurations for direct APK distribution",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = versionName,
                    onValueChange = { versionName = it },
                    label = { Text("Version Name", fontSize = 11.sp) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = versionCodeText,
                    onValueChange = { versionCodeText = it.filter { char -> char.isDigit() } },
                    label = { Text("Version Code", fontSize = 11.sp) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = minVersionCodeText,
                    onValueChange = { minVersionCodeText = it.filter { char -> char.isDigit() } },
                    label = { Text("Min Code", fontSize = 11.sp) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            OutlinedTextField(
                value = apkUrl,
                onValueChange = { apkUrl = it },
                label = { Text("APK Download URL (HTTPS)", fontSize = 11.sp) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = releaseNotes,
                onValueChange = { releaseNotes = it },
                label = { Text("Release Notes", fontSize = 11.sp) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Mandatory Update (Force)", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Text("Disables Later option; requires update", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = isMandatory, onCheckedChange = { isMandatory = it })
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Update Checks Enabled", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Text("When off, app reports up-to-date", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = updateEnabled, onCheckedChange = { updateEnabled = it })
            }

            if (saveFeedback != null) {
                Text(
                    text = saveFeedback!!,
                    fontSize = 11.sp,
                    color = if (saveFeedback!!.startsWith("✓")) FriendEmerald else MaterialTheme.colorScheme.error
                )
            }

            Button(
                onClick = {
                    val vCode = versionCodeText.toIntOrNull() ?: manifest.latestVersionCode
                    val mCode = minVersionCodeText.toIntOrNull() ?: manifest.minSupportedVersionCode
                    val newManifest = manifest.copy(
                        latestVersionName = versionName.trim(),
                        latestVersionCode = vCode,
                        minSupportedVersionCode = mCode,
                        apkDownloadUrl = apkUrl.trim(),
                        releaseNotes = releaseNotes.trim(),
                        isMandatory = isMandatory,
                        updateEnabled = updateEnabled
                    )
                    val result = onSave?.invoke(newManifest)
                    if (result?.isSuccess == true) {
                        saveFeedback = "✓ Release manifest updated successfully for AKASH SOCIAL!"
                    } else {
                        saveFeedback = "Error: ${result?.exceptionOrNull()?.message ?: "Failed to update release manifest"}"
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = StarPrimary),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("save_release_manifest_button")
            ) {
                Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (updateEnabled && manifest.hasPublishedUpdate) "Save & Publish Release Manifest" else "Save Manifest (Popup Disabled)",
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
            }
        }
    }
}

@Composable
fun FeedbackModeratorSection(
    feedbackItems: List<FeedbackItem>,
    onRefresh: () -> Unit,
    onUpdateStatus: (String, FeedbackStatus, String, (Result<FeedbackItem>) -> Unit) -> Unit
) {
    LaunchedEffect(Unit) { onRefresh() }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "User Feedback & Triage (${feedbackItems.size})",
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurface
            )
            TextButton(onClick = onRefresh) {
                Text("Refresh", fontSize = 12.sp)
            }
        }

        if (feedbackItems.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "No user feedback submissions yet. Submissions from Help & Support appear here with Gemini AI triage notes.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(14.dp)
                )
            }
        } else {
            feedbackItems.forEach { item ->
                var selectedStatus by remember(item.id, item.status) { mutableStateOf(item.status) }
                var replyText by remember(item.id, item.ownerReply) { mutableStateOf(item.ownerReply) }
                var updateMsg by remember(item.id) { mutableStateOf<String?>(null) }

                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    border = androidx.compose.foundation.BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("owner_feedback_card_${item.id}")
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.title, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                                Text(
                                    text = "${item.displayName} (@${item.username}) • ${item.category} • ${item.createdAtText}",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = item.status.displayLabel,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }

                        Text(item.message, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface)

                        item.aiReply?.let { ai ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = StarPrimary.copy(alpha = 0.1f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "${ai.aiAssistantBadge} • ${ai.category}",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    if (ai.summary.isNotBlank()) {
                                        Text(ai.summary, fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurface)
                                    }
                                }
                            }
                        }

                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(FeedbackStatus.values().toList()) { statusOpt ->
                                FilterChip(
                                    selected = selectedStatus == statusOpt,
                                    onClick = { selectedStatus = statusOpt },
                                    label = { Text(statusOpt.displayLabel, fontSize = 10.sp) }
                                )
                            }
                        }

                        OutlinedTextField(
                            value = replyText,
                            onValueChange = { replyText = it },
                            label = { Text("Owner Reply", fontSize = 11.sp) },
                            placeholder = { Text("Write a response visible to the creator...", fontSize = 11.5.sp) },
                            singleLine = false,
                            maxLines = 3,
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (updateMsg != null) {
                            Text(
                                text = updateMsg!!,
                                fontSize = 11.sp,
                                color = if (updateMsg!!.startsWith("✓")) FriendEmerald else MaterialTheme.colorScheme.error
                            )
                        }

                        Button(
                            onClick = {
                                onUpdateStatus(item.id, selectedStatus, replyText.trim()) { res ->
                                    updateMsg = res.fold(
                                        onSuccess = { "✓ Updated status to ${it.status.displayLabel}" },
                                        onFailure = { "Error: ${it.message}" }
                                    )
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Save Status & Reply", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AiActivityReviewSection(
    privacyBoundary: String,
    entries: List<AiActivityEntry>,
    auditLogs: List<AiReviewAuditEntry>,
    onRefresh: (String) -> Unit
) {
    var filterUserId by remember { mutableStateOf("") }

    LaunchedEffect(Unit) { onRefresh("") }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Explicit Privacy Boundary Notice
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f),
            border = androidx.compose.foundation.BorderStroke(0.75.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("ai_review_privacy_boundary_banner")
        ) {
            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
                Icon(Icons.Filled.PrivacyTip, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = privacyBoundary.ifBlank {
                        "Privacy Boundary: Only AKASH AI Assistant & Feedback Triage logs are visible. Private DMs and Group Chats are strictly excluded."
                    },
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    lineHeight = 16.sp
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = filterUserId,
                onValueChange = { filterUserId = it },
                placeholder = { Text("Filter by userId (optional)", fontSize = 12.sp) },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = { onRefresh(filterUserId.trim()) },
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("Refresh", fontSize = 12.sp)
            }
        }

        Text(
            text = "AKASH AI Assistant Interactions (${entries.size})",
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurface
        )

        if (entries.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "No AI assistant logs recorded for this filter yet.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(14.dp)
                )
            }
        } else {
            entries.forEach { entry ->
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    border = androidx.compose.foundation.BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "@${entry.username.ifBlank { entry.userId }} • ${entry.source}",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(entry.timestampText, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text("Prompt: ${entry.promptPreview}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface)
                        Text("Reply: ${entry.responsePreview}", fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        if (auditLogs.isNotEmpty()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Owner AI Review Audit Trail (${auditLogs.size})",
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurface
            )
            auditLogs.take(10).forEach { log ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${log.action} • Filter: ${log.filterUserId}",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(log.timestampText, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun ChangeOwnerPasswordDialog(
    onDismiss: () -> Unit,
    onSubmit: (String, String, String, (Result<Unit>) -> Unit) -> Unit
) {
    var currentPw by remember { mutableStateOf("") }
    var newPw by remember { mutableStateOf("") }
    var confirmPw by remember { mutableStateOf("") }
    var showPasswords by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    val minLenOk = newPw.trim().length >= 6
    val matchesOk = newPw.isNotEmpty() && newPw.trim() == confirmPw.trim()
    val visualTrans = if (showPasswords) {
        androidx.compose.ui.text.input.VisualTransformation.None
    } else {
        PasswordVisualTransformation()
    }

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        title = {
            Text(
                text = "Change Owner Password",
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Update your personal Owner Control Panel password. Your new password will be salted and hashed securely.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = currentPw,
                    onValueChange = { currentPw = it; errorMsg = null },
                    label = { Text("Current Password") },
                    visualTransformation = visualTrans,
                    trailingIcon = {
                        IconButton(
                            onClick = { showPasswords = !showPasswords },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = if (showPasswords) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = if (showPasswords) "Hide passwords" else "Show passwords"
                            )
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("change_owner_current_pw_input")
                )
                OutlinedTextField(
                    value = newPw,
                    onValueChange = { newPw = it; errorMsg = null },
                    label = { Text("New Password") },
                    placeholder = { Text("Minimum 6 characters", fontSize = 13.sp) },
                    visualTransformation = visualTrans,
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("change_owner_new_pw_input")
                )
                OutlinedTextField(
                    value = confirmPw,
                    onValueChange = { confirmPw = it; errorMsg = null },
                    label = { Text("Confirm New Password") },
                    visualTransformation = visualTrans,
                    isError = confirmPw.isNotEmpty() && !matchesOk,
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("change_owner_confirm_pw_input")
                )
                if (newPw.isNotEmpty() && !minLenOk) {
                    Text(
                        text = "Password must be at least 6 characters.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.error
                    )
                } else if (confirmPw.isNotEmpty() && !matchesOk) {
                    Text(
                        text = "New passwords do not match.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                if (errorMsg != null) {
                    Text(
                        text = errorMsg!!,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    isSaving = true
                    errorMsg = null
                    onSubmit(currentPw, newPw, confirmPw) { res ->
                        isSaving = false
                        res.fold(
                            onSuccess = { onDismiss() },
                            onFailure = { err ->
                                errorMsg = err.message ?: "Failed to update Owner password."
                            }
                        )
                    }
                },
                enabled = currentPw.isNotBlank() && minLenOk && matchesOk && !isSaving,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("change_owner_save_button")
            ) {
                if (isSaving) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                } else {
                    Text("Save Password", fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isSaving,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text("Cancel")
            }
        }
    )
}

