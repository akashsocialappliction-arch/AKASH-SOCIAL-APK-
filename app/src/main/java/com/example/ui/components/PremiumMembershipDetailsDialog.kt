package com.example.ui.components

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.model.User
import com.example.ui.theme.*

/**
 * Clickable Premium Membership Status Details Dialog.
 * Fulfills Requirements 1, 2, 3, 4, 5:
 * - Membership: Premium Member
 * - Member Since: Actual Premium start date (e.g., 04 November 2026)
 * - Membership Status: Active / Expired
 * - Valid Until: Actual membership expiry date (e.g., 04 December 2026)
 * - Remaining Validity: Dynamically calculated days remaining (e.g., 30 Days)
 * - Privacy: Sensitive payment/account info is restricted exclusively to the account owner.
 */
@Composable
fun PremiumMembershipDetailsDialog(
    user: User,
    isCurrentUser: Boolean,
    onManageOrRenew: (() -> Unit)? = null,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isActive = user.isPremiumActive()
    val memberSince = user.getFormattedPremiumMemberSince()
    val validUntil = user.getFormattedPremiumExpiryDate()
    val remainingDays = user.getPremiumRemainingDays()
    val membershipType = user.getPremiumMembershipTypeDisplay()

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = CosmicDarkSurface,
            border = androidx.compose.foundation.BorderStroke(
                1.5.dp,
                Brush.linearGradient(listOf(GoldReward, StarPrimaryLight, ReachCyanGlow))
            ),
            modifier = modifier
                .fillMaxWidth()
                .wrapContentHeight()
                .testTag("premium_membership_details_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Top Header Row with Close
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(if (isActive) FriendEmerald else Color.Gray)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isActive) "VERIFIED ACTIVE" else "EXPIRED",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isActive) FriendEmerald else Color.Gray,
                            letterSpacing = 1.sp
                        )
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_premium_details_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close",
                            tint = Color.White
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Verified Blue Tick Emblem
                Box(
                    modifier = Modifier
                        .size(68.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                listOf(ReachCyanGlow.copy(alpha = 0.28f), CosmicDarkBg)
                            )
                        )
                        .border(1.5.dp, ReachCyanGlow, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Verified,
                        contentDescription = "Verified Blue Tick",
                        tint = ReachCyanGlow,
                        modifier = Modifier.size(38.dp)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "PREMIUM MEMBER OF AKASH SOCIAL",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Black,
                    color = Color.White,
                    letterSpacing = 0.8.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Member of AKASH SOCIAL since $memberSince",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = ReachCyanGlow
                )

                Spacer(modifier = Modifier.height(18.dp))

                // Membership Attributes Card
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        // 1. Membership
                        PremiumInfoRow(
                            label = "Membership",
                            value = membershipType,
                            valueColor = ReachCyanGlow,
                            isBold = true,
                            testTag = "detail_membership"
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f), modifier = Modifier.padding(vertical = 8.dp))

                        // 2. Member Since
                        PremiumInfoRow(
                            label = "Member Since",
                            value = memberSince,
                            valueColor = Color.White,
                            testTag = "detail_member_since"
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f), modifier = Modifier.padding(vertical = 8.dp))

                        // 3. Status
                        PremiumInfoRow(
                            label = "Status",
                            value = if (isActive) "Active" else "Expired",
                            valueColor = if (isActive) FriendEmerald else Color.Gray,
                            isBold = true,
                            testTag = "detail_status"
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f), modifier = Modifier.padding(vertical = 8.dp))

                        // 4. Valid Until
                        PremiumInfoRow(
                            label = "Valid Until",
                            value = if (user.isOwner) "Lifetime" else validUntil,
                            valueColor = Color.White,
                            testTag = "detail_valid_until"
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f), modifier = Modifier.padding(vertical = 8.dp))

                        // 5. Remaining Validity
                        PremiumInfoRow(
                            label = "Remaining",
                            value = when {
                                user.isOwner -> "Lifetime"
                                isActive -> "$remainingDays Days"
                                else -> "0 Days"
                            },
                            valueColor = if (isActive) ReachCyanGlow else Color.Gray,
                            isBold = true,
                            testTag = "detail_remaining"
                        )
                    }
                }

                // Requirement 4: Privacy Isolation for Account Owner vs Public Visitors
                if (isCurrentUser) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = CosmicDarkBg,
                        border = androidx.compose.foundation.BorderStroke(1.dp, ReachCyanGlow.copy(alpha = 0.3f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Lock, contentDescription = null, tint = ReachCyanGlow, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Private Account Details (Only you see this)",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = ReachCyanGlow
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "• User ID: ${user.id}\n• Monthly Allocation: 50,00,000 AI Credits\n• Backend Verification: Cryptographically Verified\n• Cross-Device Cloud Sync: Active",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                lineHeight = 16.sp
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Action Controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (isCurrentUser && onManageOrRenew != null) {
                        Button(
                            onClick = {
                                onDismiss()
                                onManageOrRenew()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = GoldReward),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .testTag("manage_premium_from_dialog_button")
                        ) {
                            Icon(Icons.Filled.Star, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Manage / Renew", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }

                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .testTag("dismiss_premium_dialog_button")
                    ) {
                        Text("Close", fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun PremiumInfoRow(
    label: String,
    value: String,
    valueColor: Color,
    isBold: Boolean = false,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            fontSize = 12.sp,
            fontWeight = if (isBold) FontWeight.Bold else FontWeight.SemiBold,
            color = valueColor
        )
    }
}
