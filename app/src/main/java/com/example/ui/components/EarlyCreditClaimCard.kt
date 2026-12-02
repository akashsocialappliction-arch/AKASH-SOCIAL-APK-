package com.example.ui.components

import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.credits.UserCreditsManager
import com.example.model.EarlyClaimResult
import com.example.model.EarlyClaimStatus
import com.example.model.User
import com.example.ui.theme.*
import java.text.NumberFormat
import java.util.Locale

/**
 * Attractive card inside the Tasks section enabling users to claim their next month's AI credits early.
 *
 * Requirements:
 * - Free accounts: 10,000 credits / month
 * - Paid Premium: 50,00,000 credits / month (5,000,000)
 * - Dynamic Next Credit Refresh: "Next Credit Refresh: 01 [Month] [Year], 12:00 AM IST" (No "N" display bug!)
 * - Displays: Current credit balance, Monthly allocation, Credits used, Remaining credits, Next refresh date/time, Early Claim status.
 * - Clear confirmation explaining that the next month's first-day allocation will be skipped.
 * - Shows exact required success messages upon confirmation.
 * - Disables claim option if already claimed for upcoming month.
 */
@Composable
fun EarlyCreditClaimCard(
    currentUser: User,
    earlyClaimStatus: EarlyClaimStatus,
    onClaimEarly: () -> Result<EarlyClaimResult>,
    modifier: Modifier = Modifier
) {
    var showConfirmDialog by remember { mutableStateOf(false) }
    var claimSuccessResult by remember { mutableStateOf<EarlyClaimResult?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isProcessing by remember { mutableStateOf(false) }

    val numberFormatter = remember { NumberFormat.getNumberInstance(Locale.US) }
    val formattedCurrentBalance = numberFormatter.format(earlyClaimStatus.currentBalance)
    val formattedAllocation = numberFormatter.format(earlyClaimStatus.nextMonthAllocation)
    val nextRefreshText = earlyClaimStatus.nextRefreshDateFormatted.ifBlank {
        UserCreditsManager.getNextCreditRefreshFormatted()
    }

    var countdownRemainingText by remember(earlyClaimStatus.nextRefreshTimestampMs, earlyClaimStatus.isAlreadyClaimed) {
        mutableStateOf(earlyClaimStatus.countdownText.ifBlank { "calculating..." })
    }

    LaunchedEffect(earlyClaimStatus.nextRefreshTimestampMs, earlyClaimStatus.isAlreadyClaimed) {
        val targetMs = earlyClaimStatus.nextRefreshTimestampMs
        if (targetMs > 0) {
            while (true) {
                val diffMs = (targetMs - System.currentTimeMillis()).coerceAtLeast(0L)
                val days = java.util.concurrent.TimeUnit.MILLISECONDS.toDays(diffMs)
                val hours = (java.util.concurrent.TimeUnit.MILLISECONDS.toHours(diffMs) % 24)
                val minutes = (java.util.concurrent.TimeUnit.MILLISECONDS.toMinutes(diffMs) % 60)
                val seconds = (java.util.concurrent.TimeUnit.MILLISECONDS.toSeconds(diffMs) % 60)
                countdownRemainingText = if (days > 0) {
                    "${days}d ${hours}h ${minutes}m"
                } else {
                    "${hours}h ${minutes}m ${seconds}s"
                }
                kotlinx.coroutines.delay(1000)
            }
        }
    }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            1.5.dp,
            if (earlyClaimStatus.isAlreadyClaimed) VipGold.copy(alpha = 0.4f) else StarPrimary.copy(alpha = 0.5f)
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("early_credit_claim_card")
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            // Header Row: Badge & Title
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    if (currentUser.vipStarActive) listOf(VipGoldDark, VipGold) else listOf(StarPrimary, ReachCyanGlow)
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (currentUser.vipStarActive) "👑" else "⚡",
                            fontSize = 18.sp
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Claim Next Month's Credits Early",
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Get your next month's AI credits right now!",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // REFRESH TIMING BANNER & COUNTDOWN
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (earlyClaimStatus.isAlreadyClaimed) VipGold.copy(alpha = 0.12f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
                border = BorderStroke(1.dp, if (earlyClaimStatus.isAlreadyClaimed) VipGold.copy(alpha = 0.35f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 9.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Schedule,
                            contentDescription = null,
                            tint = if (earlyClaimStatus.isAlreadyClaimed) VipGoldDark else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = nextRefreshText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.testTag("next_credit_refresh_text")
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.HourglassTop,
                            contentDescription = "Countdown",
                            tint = if (earlyClaimStatus.isAlreadyClaimed) VipGoldDark else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Countdown: $countdownRemainingText remaining",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (earlyClaimStatus.isAlreadyClaimed) VipGoldDark else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.testTag("next_credit_refresh_countdown")
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Information Grid: Next Month, Allocation, Available Balance
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(horizontalAlignment = Alignment.Start) {
                            Text(
                                text = "NEXT MONTH (${earlyClaimStatus.nextMonthDisplayName.uppercase()})",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "+$formattedAllocation",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Black,
                                    color = if (currentUser.vipStarActive) VipGold else FriendEmerald,
                                    modifier = Modifier.testTag("monthly_allocation_text")
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Credits",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(32.dp)
                                .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        )

                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "AVAILABLE BALANCE",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = "$formattedCurrentBalance Credits",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Black,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.testTag("current_balance_text")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))
                    Spacer(modifier = Modifier.height(8.dp))

                    // Generation Costs Breakdown
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Costs: Image 25 • Video 50 • Music 100 • Chat 0",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (currentUser.vipStarActive) "Tier: Paid VIP" else "Tier: Free Creator",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (currentUser.vipStarActive) VipGold else MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Explanation / Eligibility Notice
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (earlyClaimStatus.isAlreadyClaimed) {
                    VipGold.copy(alpha = 0.12f)
                } else {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
                },
                border = BorderStroke(
                    1.dp,
                    if (earlyClaimStatus.isAlreadyClaimed) VipGold.copy(alpha = 0.35f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = if (earlyClaimStatus.isAlreadyClaimed) Icons.Default.CheckCircle else Icons.Default.Info,
                        contentDescription = null,
                        tint = if (earlyClaimStatus.isAlreadyClaimed) VipGoldDark else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp).padding(top = 1.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (earlyClaimStatus.isAlreadyClaimed) {
                            "Your next scheduled monthly credit allocation (${earlyClaimStatus.nextMonthDisplayName}) is already claimed. Your following monthly allocation will arrive on ${nextRefreshText.replace("Next Credit Refresh: ", "")} ($countdownRemainingText remaining)."
                        } else {
                            "Claiming early gives you ${earlyClaimStatus.nextMonthDisplayName}'s credits right now. Your scheduled first-day allocation next month will be skipped, and normal allocations will resume the following month on ${nextRefreshText.replace("Next Credit Refresh: ", "")}."
                        },
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                        color = if (earlyClaimStatus.isAlreadyClaimed) VipGoldDark else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("early_claim_status_description")
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Action Button
            if (earlyClaimStatus.isAlreadyClaimed) {
                Button(
                    onClick = { /* Already claimed */ },
                    enabled = false,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .testTag("early_claim_button_claimed")
                ) {
                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "${earlyClaimStatus.nextMonthDisplayName} Already Claimed Early",
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.5.sp
                    )
                }
            } else {
                Button(
                    onClick = { showConfirmDialog = true },
                    enabled = earlyClaimStatus.isEligible && !isProcessing,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (currentUser.vipStarActive) VipGoldDark else StarPrimary
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .testTag("early_claim_action_button")
                ) {
                    if (isProcessing) {
                        CircularProgressIndicator(
                            color = Color.White,
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text(
                            text = "Claim $formattedAllocation Credits Early ⚡",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = Color.White
                        )
                    }
                }
            }
        }
    }

    // 1. Clear Confirmation Dialog
    if (showConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showConfirmDialog = false },
            title = {
                Text(
                    text = "Claim Credits Early?",
                    fontWeight = FontWeight.Black,
                    fontSize = 18.sp
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "You are requesting your full credit allocation for ${earlyClaimStatus.nextMonthDisplayName} right now.",
                        fontSize = 13.5.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "Allocation to receive:",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "+$formattedAllocation Credits",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Black,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Text(
                        text = "⚠️ Important Notice: Claiming early means your scheduled first-day allocation on the 1st of ${earlyClaimStatus.nextMonthDisplayName} at 12:00 AM IST will be skipped. Your following monthly allocation will resume normally.",
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmDialog = false
                        isProcessing = true
                        val res = onClaimEarly()
                        isProcessing = false
                        if (res.isSuccess) {
                            claimSuccessResult = res.getOrNull()
                        } else {
                            errorMessage = res.exceptionOrNull()?.message ?: "Unable to complete early claim."
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StarPrimary),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("confirm_early_claim_button")
                ) {
                    Text("Confirm & Claim Now", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showConfirmDialog = false },
                    modifier = Modifier.testTag("cancel_early_claim_button")
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    // 2. Success Dialog with Required Messages
    claimSuccessResult?.let { success ->
        AlertDialog(
            onDismissRequest = { claimSuccessResult = null },
            icon = {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(FriendEmerald.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = FriendEmerald,
                        modifier = Modifier.size(32.dp)
                    )
                }
            },
            title = {
                Text(
                    text = "Claim Successful! 🎉",
                    fontWeight = FontWeight.Black,
                    fontSize = 18.sp
                )
            },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = success.message,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = FriendEmerald,
                        modifier = Modifier.testTag("claim_success_primary_message")
                    )

                    Text(
                        text = success.subMessage,
                        fontSize = 12.5.sp,
                        lineHeight = 17.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("claim_success_sub_message")
                    )

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "New Available Balance",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${numberFormatter.format(success.newBalance)} Credits",
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Black,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { claimSuccessResult = null },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = StarPrimary),
                    modifier = Modifier.fillMaxWidth().testTag("close_claim_success_dialog")
                ) {
                    Text("Done", fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    // 3. Error Dialog if claim failed or already claimed
    errorMessage?.let { err ->
        AlertDialog(
            onDismissRequest = { errorMessage = null },
            title = { Text("Claim Notice", fontWeight = FontWeight.Bold) },
            text = { Text(err, fontSize = 13.sp) },
            confirmButton = {
                TextButton(onClick = { errorMessage = null }) {
                    Text("OK", fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}
