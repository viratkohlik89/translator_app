package com.vibeflow.translator.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.vibeflow.translator.domain.model.TranslationTone
import com.vibeflow.translator.ui.theme.VibeFlowThemeTokens

@Composable
fun ToneChipRow(
    selectedTone: TranslationTone,
    onSelectTone: (TranslationTone) -> Unit,
    modifier: Modifier = Modifier,
    tones: List<TranslationTone> = TranslationTone.entries
) {
    val tokens = VibeFlowThemeTokens.colors
    val haptic = LocalHapticFeedback.current
    val scrollState = rememberScrollState()

    Row(
        modifier = modifier.horizontalScroll(scrollState),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        tones.forEach { tone ->
            val selected = tone == selectedTone
            val bgColor by animateColorAsState(
                targetValue = if (selected) tokens.primary else tokens.surfaceSecondary,
                animationSpec = spring(),
                label = "tone_chip_bg"
            )
            val textColor by animateColorAsState(
                targetValue = if (selected) Color.White else tokens.textSecondary,
                animationSpec = spring(),
                label = "tone_chip_fg"
            )
            val borderColor = if (selected) tokens.primary else tokens.cardBorderSolid

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(100.dp))
                    .background(bgColor)
                    .border(BorderStroke(1.dp, borderColor), RoundedCornerShape(100.dp))
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectTone(tone)
                    }
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Text(
                    text = tone.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = textColor
                )
            }
        }
    }
}
