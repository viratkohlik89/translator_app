package com.vibeflow.translator.ui.overlay

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vibeflow.translator.ui.theme.CrispEmerald
import com.vibeflow.translator.ui.theme.ElectricIndigo
import com.vibeflow.translator.ui.theme.SoftViolet
import com.vibeflow.translator.ui.theme.WarmAmber

@Composable
fun FloatingOrbContent(
    orbSize: Dp,
    isLoading: Boolean,
    isIdle: Boolean,
    isPaused: Boolean,
    isSuccessPulse: Boolean,
    isWarningPulse: Boolean,
    idleOpacity: Float
) {
    val infinite = rememberInfiniteTransition(label = "orb_anim")
    val spin by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isLoading) 900 else 6500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orb_spin"
    )
    val pulse by infinite.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 650),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb_pulse"
    )

    val ringColors = when {
        isWarningPulse -> listOf(WarmAmber, Color(0xFFFBBF24), WarmAmber)
        isSuccessPulse -> listOf(CrispEmerald, Color(0xFF34D399), CrispEmerald)
        isPaused -> listOf(Color(0xFF71717A), Color(0xFF52525B), Color(0xFF71717A))
        else -> listOf(ElectricIndigo, SoftViolet, Color(0xFFA5B4FC), ElectricIndigo)
    }

    val targetAlpha = if (isIdle && !isLoading && !isSuccessPulse && !isWarningPulse) idleOpacity else 1f
    val targetScale = if (isLoading) pulse else 1f

    Box(
        modifier = Modifier
            .size(orbSize)
            .alpha(targetAlpha)
            .scale(targetScale)
            .shadow(
                elevation = if (isIdle) 4.dp else 12.dp,
                shape = CircleShape,
                ambientColor = ElectricIndigo.copy(alpha = 0.45f),
                spotColor = SoftViolet.copy(alpha = 0.55f)
            )
            .clip(CircleShape),
        contentAlignment = Alignment.Center
    ) {
        // Rotating gradient outer ring
        Box(
            modifier = Modifier
                .fillMaxSize()
                .rotate(if (isLoading) spin else spin * 0.25f)
                .background(Brush.sweepGradient(ringColors))
        )

        // Frosted inner obsidian disc
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(2.5.dp)
                .clip(CircleShape)
                .background(Color(0xE60D0D14))
                .border(0.75.dp, Color(0x33FFFFFF), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isPaused) Icons.Rounded.Pause else Icons.Rounded.AutoAwesome,
                contentDescription = "VibeFlow Translate",
                tint = when {
                    isWarningPulse -> WarmAmber
                    isSuccessPulse -> CrispEmerald
                    isPaused -> Color(0xFFA1A1AA)
                    else -> Color(0xFFFAFAFA)
                },
                modifier = Modifier.size(orbSize * 0.44f)
            )
        }
    }
}
