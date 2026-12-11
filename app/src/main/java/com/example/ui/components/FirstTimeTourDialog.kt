package com.example.ui.components

import androidx.compose.animation.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.ui.theme.*

data class TourStepData(
    val title: String,
    val subtitle: String,
    val description: String,
    val icon: ImageVector?,
    val isAppLogo: Boolean = false,
    val accentColor: Color,
    val bulletPoints: List<String>
)

/**
 * Requirement 1: First-Time User Experience
 * Short, clean, skippable, and informative onboarding walkthrough for AKASH SOCIAL.
 * Explains profiles, Fans/Friends, Reels, Explore, Messages, Groups, and Premium.
 */
@Composable
fun FirstTimeTourDialog(
    initialStep: Int = 0,
    onStepChanged: ((Int) -> Unit)? = null,
    onDismiss: (dontShowAgain: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var currentStepIndex by remember { mutableIntStateOf(initialStep.coerceIn(0, 4)) }
    var dontShowAgain by remember { mutableStateOf(false) }

    val tourSteps = remember {
        listOf(
            TourStepData(
                title = "Welcome to AKASH SOCIAL",
                subtitle = "Your World. Your People. Your Moments.",
                description = "A creator-focused social platform built to showcase your talent, connect with genuine friends, and grow your audience organically.",
                icon = null,
                isAppLogo = true,
                accentColor = StarPrimaryLight,
                bulletPoints = listOf(
                    "Authentic community without algorithmic bias",
                    "Lightweight, battery-efficient, and fast",
                    "Full privacy isolation for your conversations"
                )
            ),
            TourStepData(
                title = "Fans & Friends Synergy",
                subtitle = "Reciprocal Connection",
                description = "Follow creators by tapping 'Be a Fan'. When two creators are mutual Fans of each other, you automatically become Friends!",
                icon = Icons.Filled.People,
                accentColor = FriendEmerald,
                bulletPoints = listOf(
                    "Tap 'Be a Fan' to follow your favorite creators",
                    "Mutual Fans unlock direct messaging & calls",
                    "View online status and celebrate shared milestones"
                )
            ),
            TourStepData(
                title = "Reels & Camera Studio",
                subtitle = "Record & Create Vertical Videos",
                description = "Express your creativity with CameraX studio. Create immersive vertical Reels and 24-hour daily Stories with audio effects.",
                icon = Icons.Filled.Movie,
                accentColor = ReachCyanGlow,
                bulletPoints = listOf(
                    "CameraX high-definition capture & torch controls",
                    "Import and trim custom background music tracks",
                    "Adjust audio pitch, playback speed, and volume"
                )
            ),
            TourStepData(
                title = "Explore & Discovery",
                subtitle = "Curated Recommendations",
                description = "Discover emerging creators and trending content tailored to your creative interests.",
                icon = Icons.Filled.Explore,
                accentColor = Color(0xFFFBBF24),
                bulletPoints = listOf(
                    "Filter by Technology, Art, Comedy, Music, & Fitness",
                    "Browse Trending, For You, and Latest chronological feeds",
                    "Real-time search across creators, hashtags, and posts"
                )
            ),
            TourStepData(
                title = "DMs, Calls & VIP Star",
                subtitle = "Direct Messaging & Premium Rewards",
                description = "Connect 1-on-1 with private direct messages, group chats, and voice/video calls. Earn the Premium Star badge through organic creator achievements!",
                icon = Icons.Filled.Star,
                accentColor = VipGold,
                bulletPoints = listOf(
                    "Private 1-on-1 chats, groups, and post attachment sharing",
                    "Voice and video call launchers with friends",
                    "Unlock 20-day VIP Star trial via 100 Fans & 500 Reach"
                )
            )
        )
    }

    val currentStep = tourSteps[currentStepIndex]
    val isLastStep = currentStepIndex == tourSteps.size - 1

    Dialog(
        onDismissRequest = { onDismiss(dontShowAgain) },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = androidx.compose.foundation.BorderStroke(
                0.75.dp,
                Brush.linearGradient(
                    listOf(currentStep.accentColor.copy(alpha = 0.7f), StarPrimary.copy(alpha = 0.4f))
                )
            ),
            modifier = modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 460.dp)
                .wrapContentHeight()
                .padding(vertical = 24.dp)
                .testTag("first_time_tour_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Top Header Row with Skip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "FEATURE GUIDE (${currentStepIndex + 1}/${tourSteps.size})",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = currentStep.accentColor,
                        letterSpacing = 1.sp
                    )

                    TextButton(
                        onClick = { onDismiss(dontShowAgain) },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.testTag("tour_skip_button")
                    ) {
                        Text(
                            text = "Skip Tour",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Emblem / Graphic
                Box(
                    modifier = Modifier
                        .size(80.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                listOf(
                                    currentStep.accentColor.copy(alpha = 0.35f),
                                    MaterialTheme.colorScheme.surfaceContainerLowest
                                )
                            )
                        )
                        .border(1.5.dp, currentStep.accentColor, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (currentStep.isAppLogo) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_akash_social_logo),
                            contentDescription = "AKASH SOCIAL Logo",
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                        )
                    } else if (currentStep.icon != null) {
                        Icon(
                            imageVector = currentStep.icon,
                            contentDescription = null,
                            tint = currentStep.accentColor,
                            modifier = Modifier.size(38.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Title & Subtitle
                Text(
                    text = currentStep.title,
                    fontWeight = FontWeight.Black,
                    fontSize = 20.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = currentStep.subtitle,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = currentStep.accentColor,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Description
                Text(
                    text = currentStep.description,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Key bullet points
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = androidx.compose.foundation.BorderStroke(
                        0.75.dp,
                        MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        currentStep.bulletPoints.forEach { point ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("•", color = currentStep.accentColor, fontWeight = FontWeight.Black, fontSize = 14.sp)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = point,
                                    fontSize = 11.5.sp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.9f),
                                    lineHeight = 16.sp
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Dot Step Indicators
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    tourSteps.indices.forEach { index ->
                        val isSelected = index == currentStepIndex
                        Box(
                            modifier = Modifier
                                .size(if (isSelected) 18.dp else 8.dp, 8.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(
                                    if (isSelected) currentStep.accentColor else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                                )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Don't show again checkbox
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tour_dont_show_again_row"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Checkbox(
                        checked = dontShowAgain,
                        onCheckedChange = { dontShowAgain = it },
                        modifier = Modifier.testTag("tour_dont_show_again_checkbox")
                    )
                    Text(
                        text = "Don't show this welcome guide again",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Navigation Controls (Back & Next / Finish)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (currentStepIndex > 0) {
                        OutlinedButton(
                            onClick = {
                                currentStepIndex--
                                onStepChanged?.invoke(currentStepIndex)
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .testTag("tour_previous_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Back", fontSize = 12.sp)
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                    }

                    Button(
                        onClick = {
                            if (isLastStep) {
                                onDismiss(dontShowAgain)
                            } else {
                                currentStepIndex++
                                onStepChanged?.invoke(currentStepIndex)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = currentStep.accentColor),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(if (currentStepIndex > 0) 1.5f else 1f)
                            .height(48.dp)
                            .testTag(if (isLastStep) "tour_finish_button" else "tour_next_button")
                    ) {
                        Text(
                            text = if (isLastStep) "Explore AKASH SOCIAL" else "Next",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = Color.Black
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            tint = Color.Black,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}
