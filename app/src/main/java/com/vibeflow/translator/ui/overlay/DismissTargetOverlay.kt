package com.vibeflow.translator.ui.overlay

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vibeflow.translator.ui.theme.CoralRed

@Composable
fun DismissTargetOverlay(isHovering: Boolean) {
    val scale by animateFloatAsState(
        targetValue = if (isHovering) 1.2f else 1f,
        animationSpec = spring(),
        label = "dismiss_scale"
    )
    val bgColor by animateColorAsState(
        targetValue = if (isHovering) CoralRed.copy(alpha = 0.88f) else Color(0xCC18181F),
        animationSpec = spring(),
        label = "dismiss_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isHovering) Color(0xFFFF8CA0) else CoralRed.copy(alpha = 0.65f),
        animationSpec = spring(),
        label = "dismiss_border"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color.Transparent, Color(0x6609090B))
                )
            )
            .padding(bottom = 64.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .scale(scale)
                    .size(62.dp)
                    .clip(CircleShape)
                    .background(bgColor)
                    .border(BorderStroke(1.5.dp, borderColor), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Dismiss bubble",
                    tint = Color.White,
                    modifier = Modifier.size(28.dp)
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = if (isHovering) "Release to close" else "Drag here to hide",
                color = Color(0xFFE4E4E7),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}
