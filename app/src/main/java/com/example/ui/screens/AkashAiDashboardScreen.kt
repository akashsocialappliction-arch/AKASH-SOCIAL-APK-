package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.credits.UserCreditsManager
import com.example.model.AiStudioQuota
import com.example.ui.theme.*
import java.text.NumberFormat
import java.util.Locale

/**
 * AKASH AI — Home Dashboard.
 * Opens whenever a user taps AKASH AI. Prominently displays:
 * - Title: AKASH AI
 * - Subtitle: Your Smart AI Creation & Chat Studio
 * - Four large, visually attractive hero cards:
 *   1. AGENT CHAT ("Ask anything. Learn anything.")
 *   2. AI IMAGE GENERATOR ("Turn your imagination into images.")
 *   3. AI VIDEO GENERATOR ("Create videos with AI.")
 *   4. AI MUSIC GENERATOR ("Create songs, beats and sounds.")
 */
@Composable
fun AkashAiDashboardScreen(
    quota: AiStudioQuota,
    userId: String = "user_akash_dev",
    isPremium: Boolean = false,
    onOpenChat: () -> Unit,
    onOpenImageStudio: () -> Unit,
    onOpenVideoStudio: () -> Unit,
    onOpenMusicStudio: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()
    BackHandler { onClose() }

    val context = LocalContext.current
    val creditsManager = remember { UserCreditsManager.getInstance(context) }
    val creditSummary by creditsManager.creditSummary.collectAsState()
    val earlyClaimStatus by creditsManager.earlyClaimStatus.collectAsState()
    val numberFormatter = remember { NumberFormat.getNumberInstance(Locale.US) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp)
                .verticalScroll(scrollState)
                .testTag("akash_ai_dashboard_screen")
        ) {
        // TOP BAR WITH CLOSE BUTTON & BRAND BADGE
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = ReachCyanGlow.copy(alpha = 0.15f),
                border = androidx.compose.foundation.BorderStroke(1.dp, ReachCyanGlow.copy(alpha = 0.35f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(ReachCyanGlow)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "AKASH AI SUPER STUDIO",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = ReachCyanGlow,
                        letterSpacing = 1.sp
                    )
                }
            }

            IconButton(
                onClick = onClose,
                modifier = Modifier.testTag("close_ai_dashboard_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Close AKASH AI",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // HERO HEADER
        Text(
            text = "AKASH AI",
            fontSize = 32.sp,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onSurface,
            letterSpacing = (-0.5).sp
        )
        Text(
            text = "Your Smart AI Creation & Chat Studio",
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            color = ReachCyanGlow
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "What would you like to create today?",
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(16.dp))

        // REQUIREMENT 1: MONTHLY CREDIT REFRESH & BALANCE CARD
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            border = androidx.compose.foundation.BorderStroke(0.75.dp, ReachCyanGlow.copy(alpha = 0.35f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("akash_ai_credits_card")
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                // Header with Balance & Allocation
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = if (isPremium) "VIP Premium AI Balance" else "Free Account AI Balance",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isPremium) GoldReward else ReachCyanGlow
                        )
                        Text(
                            text = "${numberFormatter.format(creditSummary.currentBalance)} Credits",
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = StarPrimary.copy(alpha = 0.2f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, StarPrimary.copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = if (isPremium) "50,00,000 / mo" else "10,000 / mo",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = StarPrimaryLight,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Credits Used vs Remaining
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Used: ${numberFormatter.format(creditSummary.creditsUsed)}",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Remaining: ${numberFormatter.format(creditSummary.remainingCredits)}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Exact Dynamic Refresh Date & Countdown
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = androidx.compose.foundation.BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Schedule,
                                contentDescription = null,
                                tint = ReachCyanGlow,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = creditSummary.nextRefreshDateFormatted,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = ReachCyanGlow,
                                modifier = Modifier.testTag("next_credit_refresh_text")
                            )
                        }

                        if (creditSummary.countdownText.isNotBlank()) {
                            Spacer(modifier = Modifier.height(3.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.HourglassTop,
                                    contentDescription = "Countdown",
                                    tint = ReachCyanGlow.copy(alpha = 0.85f),
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Countdown: ${creditSummary.countdownText} remaining",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = ReachCyanGlow.copy(alpha = 0.9f),
                                    modifier = Modifier.testTag("next_credit_refresh_countdown")
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Generation Costs Summary
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = androidx.compose.foundation.BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            Icon(Icons.Filled.Image, contentDescription = null, tint = Color(0xFFA78BFA), modifier = Modifier.size(12.dp))
                            Text(text = "Image: 25", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            Icon(Icons.Filled.Videocam, contentDescription = null, tint = Color(0xFFFB923C), modifier = Modifier.size(12.dp))
                            Text(text = "Video: 50", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            Icon(Icons.Filled.MusicNote, contentDescription = null, tint = Color(0xFF34D399), modifier = Modifier.size(12.dp))
                            Text(text = "Music: 100", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            Icon(Icons.Filled.ChatBubbleOutline, contentDescription = null, tint = FriendEmerald, modifier = Modifier.size(12.dp))
                            Text(text = "Chat: 0", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = FriendEmerald)
                        }
                    }
                }

                // Early Claim Status Banner / Action
                if (earlyClaimStatus.isAlreadyClaimed) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Upcoming month (${earlyClaimStatus.nextMonthDisplayName}) claimed early! Following allocation: ${creditSummary.nextRefreshDateFormatted.replace("Next Credit Refresh: ", "")} (${creditSummary.countdownText} remaining).",
                        fontSize = 11.sp,
                        color = Color(0xFFFBBF24),
                        modifier = Modifier.testTag("early_claim_claimed_badge")
                    )
                } else if (earlyClaimStatus.isEligible) {
                    Spacer(modifier = Modifier.height(10.dp))
                    FilledTonalButton(
                        onClick = {
                            creditsManager.claimNextMonthEarly(userId, isPremium)
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("claim_next_month_early_button")
                    ) {
                        Icon(Icons.Filled.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Claim Next Month's Credits Early",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // FOUR LARGE FEATURE HERO CARDS
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // CARD 1: AGENT CHAT
            AiStudioHeroCard(
                title = "AGENT CHAT",
                subtitle = "Ask anything. Learn anything.",
                description = "General AI conversations, homework help, explanations, coding, translations, and real Gemini search grounding.",
                icon = Icons.Filled.AutoAwesome,
                gradient = listOf(Color(0xFF3B82F6), Color(0xFF1D4ED8)),
                badgeText = "Gemini 3.8 • Grounded",
                accentColor = Color(0xFF60A5FA),
                tag = "card_agent_chat",
                onClick = onOpenChat
            )

            // CARD 2: AI IMAGE GENERATOR
            AiStudioHeroCard(
                title = "AI IMAGE GENERATOR",
                subtitle = "Turn your imagination into images.",
                description = "Text-to-image and image-to-image with Realistic, Cinematic, Anime, 3D, and Artistic styles. 4 aspect ratios & instant sharing.",
                icon = Icons.Filled.Image,
                gradient = listOf(Color(0xFF8B5CF6), Color(0xFF6D28D9)),
                badgeText = "Imagen 3 • 6 Styles",
                accentColor = Color(0xFFA78BFA),
                tag = "card_image_generator",
                onClick = onOpenImageStudio
            )

            // CARD 3: AI VIDEO GENERATOR
            AiStudioHeroCard(
                title = "AI VIDEO GENERATOR",
                subtitle = "Create videos with AI.",
                description = "Text-to-video & image-to-video with camera motion controls, cinematic pan, drone sweeps, and direct sharing to Reels.",
                icon = Icons.Filled.Videocam,
                gradient = listOf(Color(0xFFEA580C), Color(0xFFC2410C)),
                badgeText = "Veo 2.0 • Reel Ready",
                accentColor = Color(0xFFFB923C),
                tag = "card_video_generator",
                onClick = onOpenVideoStudio
            )

            // CARD 4: AI MUSIC GENERATOR
            AiStudioHeroCard(
                title = "AI MUSIC GENERATOR",
                subtitle = "Create songs, beats and sounds.",
                description = "Complete original songs, custom lyrics, AI Rap generator, Bollywood & Punjabi beats, Lo-Fi, EDM, and multi-track audio editing.",
                icon = Icons.Filled.LibraryMusic,
                gradient = listOf(Color(0xFF059669), Color(0xFF047857)),
                badgeText = "15+ Genres • Custom Lyrics",
                accentColor = Color(0xFF34D399),
                tag = "card_music_generator",
                onClick = onOpenMusicStudio
            )
        }

        Spacer(modifier = Modifier.height(28.dp))
    }
    }
}

@Composable
private fun AiStudioHeroCard(
    title: String,
    subtitle: String,
    description: String,
    icon: ImageVector,
    gradient: List<Color>,
    badgeText: String,
    accentColor: Color,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = androidx.compose.foundation.BorderStroke(0.75.dp, accentColor.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                role = Role.Button,
                onClickLabel = title,
                onClick = onClick
            )
            .testTag(tag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .shadow(6.dp, CircleShape, spotColor = accentColor)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(gradient)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(14.dp))

                    Column {
                        Text(
                            text = title,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = subtitle,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = accentColor
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = accentColor.copy(alpha = 0.15f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, accentColor.copy(alpha = 0.3f))
                ) {
                    Text(
                        text = badgeText,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = accentColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = description,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 17.sp
            )

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Launch Studio",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = accentColor
                )
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
