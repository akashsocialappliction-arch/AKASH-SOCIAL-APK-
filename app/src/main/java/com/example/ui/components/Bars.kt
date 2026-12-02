package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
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
import com.example.ui.MainTab
import com.example.ui.theme.*

import androidx.compose.ui.text.style.TextOverflow

@Composable
fun StarPulseTopBar(
    streakDays: Int,
    unreadMessages: Int,
    unreadNotifications: Int,
    hasLiveStreams: Boolean,
    onStreakClick: () -> Unit,
    onLogoClick: (() -> Unit)? = null,
    onPremiumClick: (() -> Unit)? = null,
    isVipActive: Boolean = false,
    onLiveClick: (() -> Unit)? = null,
    onNotificationsClick: () -> Unit,
    onMessagesClick: () -> Unit,
    onAdminClick: () -> Unit,
    onSupportClick: () -> Unit,
    onSettingsClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("starpulse_top_bar")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Brand Wordmark (compact, crisp, single-line)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { (onLogoClick ?: onStreakClick)() }
                        .padding(end = 6.dp)
                        .testTag("top_bar_brand_logo")
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(
                                brush = Brush.linearGradient(listOf(StarPrimary, ReachCyan))
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = "AKASH SOCIAL",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "AKASH SOCIAL",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = (-0.2).sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "NAGOD",
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 9.sp,
                            letterSpacing = 1.1.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }

                // Balanced Action Strip
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    StreakChip(
                        streakDays = streakDays,
                        onClick = onStreakClick
                    )

                    Spacer(modifier = Modifier.width(4.dp))

                    val premiumAction = onPremiumClick ?: onStreakClick
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = VipGold.copy(alpha = 0.14f),
                        border = androidx.compose.foundation.BorderStroke(0.75.dp, VipGold.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable { premiumAction() }
                            .testTag("main_premium_entry_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PremiumStarBadgeImage(size = 13.dp)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (isVipActive) "Pro" else "Pro",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = VipGold
                            )
                        }
                    }

                    IconButton(
                        onClick = onNotificationsClick,
                        modifier = Modifier
                            .size(38.dp)
                            .testTag("top_bar_notifications_button")
                    ) {
                        BadgedBox(
                            badge = {
                                if (unreadNotifications > 0) {
                                    Badge(
                                        containerColor = StarPrimary,
                                        contentColor = Color.White
                                    ) {
                                        Text(
                                            text = if (unreadNotifications > 99) "99+" else unreadNotifications.toString(),
                                            fontSize = 9.sp
                                        )
                                    }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Notifications,
                                contentDescription = "Notifications",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = onMessagesClick,
                        modifier = Modifier
                            .size(38.dp)
                            .testTag("top_bar_messages_button")
                    ) {
                        BadgedBox(
                            badge = {
                                if (unreadMessages > 0) {
                                    Badge(
                                        containerColor = StreakFlame,
                                        contentColor = Color.White
                                    ) {
                                        Text(
                                            text = if (unreadMessages > 99) "99+" else unreadMessages.toString(),
                                            fontSize = 9.sp
                                        )
                                    }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ChatBubbleOutline,
                                contentDescription = "Direct Messages",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = onAdminClick,
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("top_bar_admin_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Tune,
                            contentDescription = "Admin & Continuous Improvement Center",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp)
                        )
                    }

                    if (onSettingsClick != null) {
                        IconButton(
                            onClick = onSettingsClick,
                            modifier = Modifier
                                .size(36.dp)
                                .testTag("top_bar_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Settings,
                                contentDescription = "Settings & Updates",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }
            HorizontalDivider(
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant
            )
        }
    }
}

@Composable
fun StarPulseBottomBar(
    currentTab: MainTab,
    onTabSelected: (MainTab) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        HorizontalDivider(
            thickness = 0.5.dp,
            color = MaterialTheme.colorScheme.outlineVariant
        )
        NavigationBar(
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp,
            windowInsets = WindowInsets.navigationBars,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("starpulse_bottom_navigation")
        ) {
            NavigationBarItem(
                selected = currentTab == MainTab.HOME,
                onClick = { onTabSelected(MainTab.HOME) },
                icon = {
                    Icon(
                        imageVector = if (currentTab == MainTab.HOME) Icons.Filled.Home else Icons.Outlined.Home,
                        contentDescription = "Home Feed"
                    )
                },
                label = { Text("Feed", style = MaterialTheme.typography.labelSmall, fontWeight = if (currentTab == MainTab.HOME) FontWeight.Bold else FontWeight.Medium) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                ),
                modifier = Modifier.testTag("nav_home_tab")
            )

            NavigationBarItem(
                selected = currentTab == MainTab.REELS,
                onClick = { onTabSelected(MainTab.REELS) },
                icon = {
                    Icon(
                        imageVector = if (currentTab == MainTab.REELS) Icons.Filled.SmartDisplay else Icons.Outlined.SmartDisplay,
                        contentDescription = "Reels"
                    )
                },
                label = { Text("Reels", style = MaterialTheme.typography.labelSmall, fontWeight = if (currentTab == MainTab.REELS) FontWeight.Bold else FontWeight.Medium) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                ),
                modifier = Modifier.testTag("nav_reels_tab")
            )

            NavigationBarItem(
                selected = currentTab == MainTab.CREATE,
                onClick = { onTabSelected(MainTab.CREATE) },
                icon = {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (currentTab == MainTab.CREATE) {
                                    Brush.linearGradient(listOf(StarPrimary, ReachCyan))
                                } else {
                                    Brush.linearGradient(
                                        listOf(
                                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
                                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
                                        )
                                    )
                                }
                            )
                            .border(
                                width = 1.dp,
                                color = if (currentTab == MainTab.CREATE) Color.Transparent else MaterialTheme.colorScheme.outline,
                                shape = RoundedCornerShape(10.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = "Create Post or StarClip",
                            tint = if (currentTab == MainTab.CREATE) Color.White else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                },
                label = { Text("Create", style = MaterialTheme.typography.labelSmall, fontWeight = if (currentTab == MainTab.CREATE) FontWeight.Bold else FontWeight.Medium) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = Color.White,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurface,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    indicatorColor = Color.Transparent
                ),
                modifier = Modifier.testTag("nav_create_tab")
            )

            NavigationBarItem(
                selected = currentTab == MainTab.DISCOVER,
                onClick = { onTabSelected(MainTab.DISCOVER) },
                icon = {
                    Icon(
                        imageVector = if (currentTab == MainTab.DISCOVER) Icons.Filled.Explore else Icons.Outlined.Explore,
                        contentDescription = "Discover"
                    )
                },
                label = { Text("Explore", style = MaterialTheme.typography.labelSmall, fontWeight = if (currentTab == MainTab.DISCOVER) FontWeight.Bold else FontWeight.Medium) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                ),
                modifier = Modifier.testTag("nav_discover_tab")
            )

            NavigationBarItem(
                selected = currentTab == MainTab.PROFILE,
                onClick = { onTabSelected(MainTab.PROFILE) },
                icon = {
                    Icon(
                        imageVector = if (currentTab == MainTab.PROFILE) Icons.Filled.Person else Icons.Outlined.Person,
                        contentDescription = "Creator Profile"
                    )
                },
                label = { Text("Profile", style = MaterialTheme.typography.labelSmall, fontWeight = if (currentTab == MainTab.PROFILE) FontWeight.Bold else FontWeight.Medium) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                ),
                modifier = Modifier.testTag("nav_profile_tab")
            )
        }
    }
}
