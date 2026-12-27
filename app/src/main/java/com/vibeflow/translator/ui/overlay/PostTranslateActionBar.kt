package com.vibeflow.translator.ui.overlay

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vibeflow.translator.domain.model.TranslationTone
import com.vibeflow.translator.ui.theme.CoralRed
import com.vibeflow.translator.ui.theme.ElectricIndigo
import com.vibeflow.translator.ui.theme.WarmAmber

sealed class ActionBarState {
    data class ToneBar(
        val activeTone: TranslationTone,
        val engineBadge: String,
        val isEcoMode: Boolean = false
    ) : ActionBarState()

    data class StatusPill(
        val message: String,
        val isPrivacyShield: Boolean = false,
        val isError: Boolean = false
    ) : ActionBarState()
}

@Composable
fun PostTranslateActionBar(
    state: ActionBarState,
    onSelectTone: (TranslationTone) -> Unit,
    onUndo: () -> Unit,
    onDismiss: () -> Unit
) {
    val pillShape = RoundedCornerShape(100.dp)

    when (state) {
        is ActionBarState.ToneBar -> {
            Row(
                modifier = Modifier
                    .shadow(14.dp, pillShape, ambientColor = Color(0x88000000))
                    .clip(pillShape)
                    .background(Color(0xF212121A))
                    .border(BorderStroke(1.dp, Color(0x2EFFFFFF)), pillShape)
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (state.isEcoMode) {
                    Text(
                        text = state.engineBadge,
                        color = Color(0xFF10B981),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(start = 8.dp, end = 4.dp)
                    )
                } else {
                    listOf(
                        TranslationTone.CASUAL,
                        TranslationTone.POLITE,
                        TranslationTone.SHORT_SLANG
                    ).forEach { tone ->
                        val selected = tone == state.activeTone
                        Box(
                            modifier = Modifier
                                .clip(pillShape)
                                .background(if (selected) ElectricIndigo else Color(0xFF1F1F29))
                                .clickable { onSelectTone(tone) }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = tone.label,
                                color = if (selected) Color.White else Color(0xFFD4D4D8),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .clip(pillShape)
                        .background(Color(0xFF272733))
                        .clickable { onUndo() }
                        .padding(horizontal = 9.dp, vertical = 6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Undo,
                            contentDescription = "Undo",
                            tint = Color(0xFFE4E4E7),
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = "Undo",
                            color = Color(0xFFE4E4E7),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }

        is ActionBarState.StatusPill -> {
            val accent = when {
                state.isPrivacyShield -> WarmAmber
                state.isError -> CoralRed
                else -> ElectricIndigo
            }
            Row(
                modifier = Modifier
                    .shadow(14.dp, pillShape, ambientColor = Color(0x88000000))
                    .clip(pillShape)
                    .background(Color(0xF214141C))
                    .border(BorderStroke(1.dp, accent.copy(alpha = 0.55f)), pillShape)
                    .clickable { onDismiss() }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (state.isPrivacyShield) Icons.Rounded.Shield else Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = state.message,
                    color = Color(0xFFFAFAFA),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}
