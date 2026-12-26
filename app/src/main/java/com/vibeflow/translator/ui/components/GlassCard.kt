package com.vibeflow.translator.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vibeflow.translator.ui.theme.VibeFlowThemeTokens

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 18.dp,
    borderBrush: Brush? = null,
    backgroundColor: Color? = null,
    contentPadding: Dp = 16.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val tokens = VibeFlowThemeTokens.colors
    val shape = RoundedCornerShape(cornerRadius)
    val resolvedBg = backgroundColor ?: tokens.surface
    val resolvedBorder = borderBrush ?: tokens.glassBorderBrush

    val baseModifier = modifier
        .then(
            if (!tokens.isDark) {
                Modifier.shadow(
                    elevation = 10.dp,
                    shape = shape,
                    ambientColor = Color(0x1409090B),
                    spotColor = Color(0x1409090B)
                )
            } else {
                Modifier
            }
        )
        .clip(shape)
        .background(resolvedBg)
        .border(BorderStroke(1.dp, resolvedBorder), shape)
        .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
        .padding(contentPadding)

    Box(modifier = baseModifier, content = content)
}
