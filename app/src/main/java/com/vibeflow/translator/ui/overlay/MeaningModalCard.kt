package com.vibeflow.translator.ui.overlay

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vibeflow.translator.domain.model.AiOperationResult
import com.vibeflow.translator.domain.model.EngineProvider
import com.vibeflow.translator.domain.model.MeaningResult
import com.vibeflow.translator.domain.model.SmartReply
import com.vibeflow.translator.ui.components.ShimmerBox
import com.vibeflow.translator.ui.theme.CoralRed
import com.vibeflow.translator.ui.theme.CrispEmerald
import com.vibeflow.translator.ui.theme.ElectricIndigo
import com.vibeflow.translator.ui.theme.ObsidianGlassBorderBottom
import com.vibeflow.translator.ui.theme.ObsidianGlassBorderTop
import com.vibeflow.translator.ui.theme.SoftViolet
import com.vibeflow.translator.ui.theme.TabularBadgeStyle
import com.vibeflow.translator.ui.theme.WarmAmber

@Composable
fun MeaningModalCard(
    originalText: String,
    isLoading: Boolean,
    result: AiOperationResult<MeaningResult>?,
    onSelectReply: (SmartReply) -> Unit,
    onRetry: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cardShape = RoundedCornerShape(24.dp)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(Color(0xF5111117))
            .border(
                BorderStroke(
                    1.dp,
                    Brush.verticalGradient(listOf(ObsidianGlassBorderTop, ObsidianGlassBorderBottom))
                ),
                cardShape
            )
            .padding(18.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(ElectricIndigo, SoftViolet))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(15.dp)
                    )
                }

                when (result) {
                    is AiOperationResult.Success -> {
                        ModalBadge(
                            text = result.data.detectedLanguage,
                            bg = Color(0xFF1F1F2B),
                            fg = Color(0xFFE4E4E7)
                        )
                        val engineColor = when (result.data.engineUsed) {
                            EngineProvider.GROQ, EngineProvider.CACHE -> CrispEmerald
                            EngineProvider.GEMINI -> ElectricIndigo
                        }
                        val badgeLabel = if (result.data.engineUsed == EngineProvider.CACHE) {
                            "Cache • 0ms"
                        } else {
                            "${result.data.engineUsed.displayName} • ${result.data.latencyMs}ms"
                        }
                        ModalBadge(
                            text = badgeLabel,
                            bg = engineColor.copy(alpha = 0.16f),
                            fg = engineColor,
                            tabular = true
                        )
                    }

                    else -> {
                        Text(
                            text = "Vibe Meaning",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color(0xFFFAFAFA)
                        )
                    }
                }
            }

            IconButton(
                onClick = onClose,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Close",
                    tint = Color(0xFFA1A1AA),
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // Source snippet
        if (originalText.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = "\"$originalText\"",
                color = Color(0xFFA1A1AA),
                fontSize = 13.sp,
                lineHeight = 18.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF191922))
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            )
        }

        Spacer(Modifier.height(14.dp))

        when {
            isLoading -> {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ShimmerBox(Modifier.fillMaxWidth(0.92f).height(18.dp), cornerRadius = 8.dp)
                    ShimmerBox(Modifier.fillMaxWidth(0.75f).height(18.dp), cornerRadius = 8.dp)
                    Spacer(Modifier.height(4.dp))
                    ShimmerBox(Modifier.fillMaxWidth().height(54.dp), cornerRadius = 14.dp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ShimmerBox(Modifier.weight(1f).height(44.dp), cornerRadius = 14.dp)
                        ShimmerBox(Modifier.weight(1f).height(44.dp), cornerRadius = 14.dp)
                    }
                }
            }

            result is AiOperationResult.PrivacyBlocked -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(WarmAmber.copy(alpha = 0.14f))
                        .border(BorderStroke(1.dp, WarmAmber.copy(alpha = 0.4f)), RoundedCornerShape(16.dp))
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = WarmAmber,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "Privacy Shield: Sensitive info (${result.reasons.joinToString("/")}) blocked from AI",
                        color = Color(0xFFFEF3C7),
                        fontSize = 13.sp,
                        lineHeight = 19.sp
                    )
                }
            }

            result is AiOperationResult.Error -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(CoralRed.copy(alpha = 0.12f))
                        .border(BorderStroke(1.dp, CoralRed.copy(alpha = 0.35f)), RoundedCornerShape(16.dp))
                        .padding(14.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = CoralRed,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = result.message,
                            color = Color(0xFFFFE4E6),
                            fontSize = 13.sp,
                            lineHeight = 18.sp
                        )
                    }
                    if (!result.missingKeys) {
                        Spacer(Modifier.height(10.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(100.dp))
                                .background(CoralRed.copy(alpha = 0.25f))
                                .clickable { onRetry() }
                                .padding(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "Try Again",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            result is AiOperationResult.Success -> {
                val meaning = result.data

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "NATURAL MEANING",
                        color = Color(0xFF71717A),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    )
                    if (!meaning.detectedVibe.isNullOrBlank()) {
                        ModalBadge(
                            text = meaning.detectedVibe,
                            bg = SoftViolet.copy(alpha = 0.18f),
                            fg = Color(0xFFC4B5FD)
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))
                Text(
                    text = meaning.naturalMeaning,
                    color = Color(0xFFFAFAFA),
                    fontSize = 15.sp,
                    lineHeight = 22.sp,
                    fontWeight = FontWeight.Normal
                )

                // Conditional Slang & Vibe Decoder Box
                if (!meaning.slangNote.isNullOrBlank()) {
                    Spacer(Modifier.height(12.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(ElectricIndigo.copy(alpha = 0.12f))
                            .border(
                                BorderStroke(1.dp, ElectricIndigo.copy(alpha = 0.3f)),
                                RoundedCornerShape(14.dp)
                            )
                            .padding(12.dp)
                    ) {
                        Text(
                            text = "SLANG & VIBE DECODER",
                            color = Color(0xFFA5B4FC),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.7.sp
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = meaning.slangNote,
                            color = Color(0xFFE4E4E7),
                            fontSize = 13.sp,
                            lineHeight = 19.sp
                        )
                    }
                }

                // 1-Tap Smart Replies
                if (meaning.smartReplies.isNotEmpty()) {
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = "1-TAP SMART REPLIES",
                        color = Color(0xFF71717A),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        meaning.smartReplies.forEach { reply ->
                            Column(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color(0xFF1B1B24))
                                    .border(
                                        BorderStroke(1.dp, Color(0x22FFFFFF)),
                                        RoundedCornerShape(14.dp)
                                    )
                                    .clickable { onSelectReply(reply) }
                                    .padding(horizontal = 12.dp, vertical = 9.dp)
                            ) {
                                Text(
                                    text = reply.label,
                                    color = Color(0xFFA5B4FC),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = reply.text,
                                    color = Color(0xFFFAFAFA),
                                    fontSize = 12.5.sp,
                                    lineHeight = 17.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModalBadge(
    text: String,
    bg: Color,
    fg: Color,
    tabular: Boolean = false
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(100.dp))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = text,
            style = if (tabular) TabularBadgeStyle else MaterialTheme.typography.labelSmall,
            color = fg,
            maxLines = 1
        )
    }
}
