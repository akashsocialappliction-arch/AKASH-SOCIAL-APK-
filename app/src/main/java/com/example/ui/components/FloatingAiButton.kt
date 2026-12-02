package com.example.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.ui.theme.ReachCyan
import com.example.ui.theme.StarPrimary

/**
 * Floating AI Assistant launcher button.
 * Designed with a subtle pulsing glow, elegant gradient, and accessible touch target (52dp).
 */
@Composable
fun FloatingAiButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isThinking: Boolean = false
) {
    val scale by animateFloatAsState(
        targetValue = if (isThinking) 1.06f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "ai_button_scale"
    )

    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = StarPrimary,
        contentColor = Color.White,
        shadowElevation = 6.dp,
        tonalElevation = 4.dp,
        border = androidx.compose.foundation.BorderStroke(
            width = 1.dp,
            color = Color.White.copy(alpha = 0.18f)
        ),
        modifier = modifier
            .size(52.dp)
            .scale(scale)
            .testTag("floating_ai_assistant_button")
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    brush = Brush.linearGradient(
                        colors = listOf(StarPrimary, ReachCyan)
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            if (isThinking) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    strokeWidth = 2.dp,
                    color = Color.White
                )
            } else {
                Icon(
                    imageVector = Icons.Filled.AutoAwesome,
                    contentDescription = "AKASH AI Assistant",
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}
