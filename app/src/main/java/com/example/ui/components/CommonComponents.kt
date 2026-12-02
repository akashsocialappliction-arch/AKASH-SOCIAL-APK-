package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.Image
import androidx.compose.ui.layout.ContentScale
import com.example.R
import com.example.model.User
import com.example.ui.theme.*
import coil.compose.AsyncImage

@Composable
fun PremiumStarBadgeImage(
    modifier: Modifier = Modifier,
    size: Dp = 22.dp
) {
    Image(
        painter = painterResource(id = R.drawable.ic_premium_star_badge),
        contentDescription = "Official Premium Star Badge",
        modifier = modifier
            .size(size)
            .testTag("official_premium_star_badge_image"),
        contentScale = ContentScale.Fit
    )
}

@Composable
fun VipStarBadge(
    modifier: Modifier = Modifier,
    size: Dp = 16.dp,
    showLabel: Boolean = false,
    labelModifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = VipGold.copy(alpha = 0.14f),
        border = androidx.compose.foundation.BorderStroke(0.75.dp, VipGold.copy(alpha = 0.45f)),
        modifier = modifier.testTag("vip_star_badge")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = if (showLabel) 8.dp else 4.dp, vertical = 2.5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            PremiumStarBadgeImage(size = size)
            if (showLabel) {
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Premium",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = VipGold,
                    modifier = labelModifier
                )
            }
        }
    }
}

@Composable
fun DeveloperBadge(
    modifier: Modifier = Modifier,
    size: Dp = 13.dp,
    showLabel: Boolean = true
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = ReachCyan.copy(alpha = 0.14f),
        border = androidx.compose.foundation.BorderStroke(0.75.dp, ReachCyanGlow.copy(alpha = 0.4f)),
        modifier = modifier.testTag("developer_badge")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = if (showLabel) 8.dp else 5.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Filled.Code,
                contentDescription = "Developer of AKASH SOCIAL",
                tint = ReachCyanGlow,
                modifier = Modifier.size(size)
            )
            if (showLabel) {
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Developer",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = ReachCyanGlow
                )
            }
        }
    }
}

@Composable
fun OwnerBadge(
    modifier: Modifier = Modifier,
    size: Dp = 13.dp,
    showLabel: Boolean = true
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = VipGoldDark.copy(alpha = 0.18f),
        border = androidx.compose.foundation.BorderStroke(0.75.dp, VipGold.copy(alpha = 0.55f)),
        modifier = modifier.testTag("owner_badge")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = if (showLabel) 8.dp else 5.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Filled.VerifiedUser,
                contentDescription = "Founder & Owner",
                tint = VipGold,
                modifier = Modifier.size(size)
            )
            if (showLabel) {
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Founder",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = VipGold
                )
            }
        }
    }
}

@Composable
fun SpecialPremiumBadge(
    modifier: Modifier = Modifier,
    size: Dp = 13.dp,
    showLabel: Boolean = true
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = StarPrimary.copy(alpha = 0.16f),
        border = androidx.compose.foundation.BorderStroke(0.75.dp, StarPrimaryLight.copy(alpha = 0.45f)),
        modifier = modifier.testTag("special_premium_badge")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = if (showLabel) 8.dp else 5.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Filled.AutoAwesome,
                contentDescription = "Special Premium",
                tint = StarPrimaryLight,
                modifier = Modifier.size(size)
            )
            if (showLabel) {
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Pro+",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = StarPrimaryLight
                )
            }
        }
    }
}

@Composable
fun VerifiedBadge(
    modifier: Modifier = Modifier,
    size: Dp = 15.dp
) {
    Icon(
        imageVector = Icons.Filled.Verified,
        contentDescription = "Verified",
        tint = ReachCyanGlow,
        modifier = modifier
            .size(size)
            .testTag("verified_badge")
    )
}

@Composable
fun OwnerPremiumBadge(
    modifier: Modifier = Modifier,
    size: Dp = 13.dp,
    showLabel: Boolean = true
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = VipGoldDark.copy(alpha = 0.18f),
        border = androidx.compose.foundation.BorderStroke(0.75.dp, VipGold.copy(alpha = 0.55f)),
        modifier = modifier.testTag("owner_premium_badge")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = if (showLabel) 8.dp else 5.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Filled.VerifiedUser,
                contentDescription = "Founder • Creator",
                tint = VipGold,
                modifier = Modifier.size(size)
            )
            if (showLabel) {
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Founder • Creator",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = VipGold
                )
            }
        }
    }
}

@Composable
fun CreatorBadge(
    modifier: Modifier = Modifier,
    size: Dp = 13.dp,
    showLabel: Boolean = true,
    isOwner: Boolean = false
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = StarPrimary.copy(alpha = 0.15f),
        border = androidx.compose.foundation.BorderStroke(0.75.dp, StarPrimaryLight.copy(alpha = 0.45f)),
        modifier = modifier.testTag("creator_badge")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = if (showLabel) 8.dp else 5.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Filled.WorkspacePremium,
                contentDescription = "Creator",
                tint = StarPrimaryLight,
                modifier = Modifier.size(size)
            )
            if (showLabel) {
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = if (isOwner) "Founder • Creator" else "Creator",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = StarPrimaryLight
                )
            }
        }
    }
}

@Composable
fun StreakChip(
    streakDays: Int,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val clickableModifier = if (onClick != null) {
        modifier
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
    } else modifier

    Surface(
        shape = RoundedCornerShape(999.dp),
        color = StreakFlame.copy(alpha = 0.12f),
        border = androidx.compose.foundation.BorderStroke(0.75.dp, StreakFlame.copy(alpha = 0.4f)),
        modifier = clickableModifier.testTag("streak_chip")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.LocalFireDepartment,
                contentDescription = "Activity Streak",
                tint = StreakFlameLight,
                modifier = Modifier.size(13.dp)
            )
            Spacer(modifier = Modifier.width(3.dp))
            Text(
                text = "${streakDays}d",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = StreakFlameLight
            )
        }
    }
}

@Composable
fun FanFriendButton(
    user: User,
    onToggleFan: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val isFriend = user.isFriend
    val isFan = user.isCurrentUserFan

    val backgroundColor by animateColorAsState(
        targetValue = when {
            isFriend -> FriendEmerald
            isFan -> MaterialTheme.colorScheme.surfaceVariant
            else -> StarPrimary
        },
        label = "FanBtnColor"
    )

    val contentColor by animateColorAsState(
        targetValue = when {
            isFriend -> Color.White
            isFan -> MaterialTheme.colorScheme.onSurface
            else -> Color.White
        },
        label = "FanBtnTextColor"
    )

    val buttonText = when {
        isFriend -> "Friends"
        isFan -> "Fan"
        else -> "Be a Fan"
    }

    Button(
        onClick = onToggleFan,
        colors = ButtonDefaults.buttonColors(
            containerColor = backgroundColor,
            contentColor = contentColor
        ),
        border = if (isFan && !isFriend) androidx.compose.foundation.BorderStroke(0.8.dp, MaterialTheme.colorScheme.outline) else null,
        shape = RoundedCornerShape(12.dp),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp, pressedElevation = 0.dp),
        contentPadding = PaddingValues(
            horizontal = if (compact) 12.dp else 16.dp,
            vertical = if (compact) 6.dp else 9.dp
        ),
        modifier = modifier
            .heightIn(min = if (compact) 36.dp else 42.dp)
            .testTag("fan_friend_button_${user.id}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = when {
                    isFriend -> Icons.Filled.Handshake
                    isFan -> Icons.Filled.Check
                    else -> Icons.Filled.PersonAddAlt1
                },
                contentDescription = null,
                modifier = Modifier.size(14.dp),
                tint = contentColor
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = buttonText,
                fontSize = if (compact) 12.sp else 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}

@Composable
fun UserAvatar(
    user: User,
    size: Dp = 44.dp,
    showOnline: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val clickableModifier = if (onClick != null) {
        modifier
            .clip(CircleShape)
            .clickable(onClick = onClick)
    } else modifier

    val ringBg = MaterialTheme.colorScheme.surface

    Box(
        modifier = clickableModifier
            .size(size)
            .testTag("user_avatar_${user.id}")
    ) {
        if (!user.avatarUri.isNullOrEmpty()) {
            AsyncImage(
                model = user.avatarUri,
                contentDescription = user.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(
                        brush = Brush.linearGradient(
                            listOf(StarPrimary, ReachCyan)
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = user.name.take(1).uppercase(),
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = (size.value * 0.40f).sp
                )
            }
        }

        if (showOnline && user.isOnline) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size((size.value * 0.28f).coerceAtLeast(10f).dp)
                    .clip(CircleShape)
                    .background(FriendEmeraldGlow)
                    .border(1.5.dp, ringBg, CircleShape)
            )
        } else if (user.isOwner) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 1.dp, y = 1.dp)
                    .size((size.value * 0.36f).dp)
                    .clip(CircleShape)
                    .background(ringBg)
                    .border(1.dp, VipGold, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.VerifiedUser,
                    contentDescription = "Founder • Creator",
                    tint = VipGold,
                    modifier = Modifier.size((size.value * 0.22f).dp)
                )
            }
        } else if (user.isDeveloper) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 1.dp, y = 1.dp)
                    .size((size.value * 0.36f).dp)
                    .clip(CircleShape)
                    .background(ringBg)
                    .border(1.dp, ReachCyanGlow, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Code,
                    contentDescription = "Developer of AKASH SOCIAL",
                    tint = ReachCyanGlow,
                    modifier = Modifier.size((size.value * 0.22f).dp)
                )
            }
        } else if (user.vipStarActive) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 1.dp, y = 1.dp)
                    .size((size.value * 0.38f).dp)
                    .clip(CircleShape)
                    .background(ringBg)
                    .border(1.dp, VipGold, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                PremiumStarBadgeImage(size = (size.value * 0.30f).dp)
            }
        }
    }
}

@Composable
fun ReachBadge(
    reach: Long,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = ReachCyan.copy(alpha = 0.12f),
        border = androidx.compose.foundation.BorderStroke(0.75.dp, ReachCyan.copy(alpha = 0.35f)),
        modifier = modifier.testTag("reach_badge")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.TrendingUp,
                contentDescription = "Reach",
                tint = ReachCyanGlow,
                modifier = Modifier.size(13.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = "$reach Reach",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = ReachCyanGlow
            )
        }
    }
}
