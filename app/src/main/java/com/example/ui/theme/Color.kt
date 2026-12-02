package com.example.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color


// AKASH SOCIAL NAGOD — Refined Brand Identity Tokens (Editorial Indigo & Cyan Accent)
val StarPrimary = Color(0xFF4F46E5)          // Refined Indigo (600)
val StarPrimaryVariant = Color(0xFF4338CA)   // Deep Indigo (700)
val StarPrimaryLight = Color(0xFF6366F1)     // Modern Bright Indigo (500)

// Official VIP Star & Creator Prestige (Refined Warm Amber Gold)
val VipGold = Color(0xFFEAB308)              // Clean Metallic Gold
val VipGoldDark = Color(0xFFCA8A04)          // Deep Gold
val VipGoldLight = Color(0xFFFEF08A)         // Soft Champagne Gold
val GoldReward = VipGold                     // Reward gold alias

// Reach & Verification (Clean Editorial Teal-Cyan)
val ReachCyan = Color(0xFF0891B2)            // Deep Cyan (600)
val ReachCyanGlow = Color(0xFF22D3EE)        // Crisp Cyan (400)

// Activity Streak & Highlights
val StreakFlame = Color(0xFFEA580C)          // Deep Orange (600)
val StreakFlameLight = Color(0xFFFB923C)     // Balanced Orange (400)

// Mutual Friends Synergy
val FriendEmerald = Color(0xFF059669)        // Professional Emerald (600)
val FriendEmeraldGlow = Color(0xFF10B981)    // Emerald Glow (500)

// Refined Production Dark Theme (Editorial Obsidian / True OLED-friendly Slate)
val CosmicDarkBg = Color(0xFF0B0F17)         // Deep Obsidian Canvas
val CosmicDarkSurface = Color(0xFF111722)    // Elevated Surface
val CosmicDarkCard = Color(0xFF182030)       // Layered Card Surface
val CosmicDarkBorder = Color(0xFF263145)     // Crisp 1dp Hairline Border
val CosmicDarkText = Color(0xFFF8FAFC)       // High-Contrast Primary Ink
val CosmicDarkTextMuted = Color(0xFF94A3B8)  // Accessible Secondary Ink

// Refined Production Light Theme (Clean Daylight Studio)
val LightBg = Color(0xFFFAFAFC)              // Crisp Neutral Canvas
val LightSurface = Color(0xFFFFFFFF)         // Pure Elevated White
val LightCard = Color(0xFFF3F6FA)            // Subtle Tinted Card
val LightBorder = Color(0xFFE2E8F0)          // Crisp Hairline Border
val LightText = Color(0xFF0F172A)            // High-Contrast Ink
val LightTextMuted = Color(0xFF64748B)       // Balanced Secondary Ink

// Refined Subtle Gradients
val AkashAiGradient = Brush.linearGradient(
    listOf(StarPrimary, ReachCyan)
)
val AkashVipGradient = Brush.linearGradient(
    listOf(VipGoldDark, VipGold)
)
val AkashFireGradient = Brush.linearGradient(
    listOf(StreakFlame, Color(0xFFE11D48))
)


