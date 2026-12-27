package com.vibeflow.translator.ui.screens.apps

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.vibeflow.translator.data.repository.InstalledAppsRepository
import com.vibeflow.translator.domain.Languages
import com.vibeflow.translator.domain.model.ExplanationLanguage
import com.vibeflow.translator.ui.components.GlassCard
import com.vibeflow.translator.ui.components.ToneChipRow
import com.vibeflow.translator.ui.theme.VibeFlowThemeTokens

@Composable
fun AppsWhitelistScreen(
    viewModel: AppsWhitelistViewModel,
    @Suppress("UNUSED_PARAMETER") appsRepository: InstalledAppsRepository
) {
    val tokens = VibeFlowThemeTokens.colors
    val haptic = LocalHapticFeedback.current
    val prefs by viewModel.preferences.collectAsState()
    var langExpanded by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.canvas)
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text(
                    text = "Chat Rules",
                    style = MaterialTheme.typography.headlineMedium,
                    color = tokens.textPrimary
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Customize translation tone, languages, and privacy protection",
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textSecondary
                )
            }
        }

        // Always-On Bubble Info Card
        item {
            GlassCard(cornerRadius = 20.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(tokens.primary.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = tokens.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Always-On Floating Bubble",
                            style = MaterialTheme.typography.titleSmall,
                            color = tokens.textPrimary
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "When switched ON from Home, the bubble stays visible across every app. Drag it down to dismiss or tap Pause in the notification.",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.textSecondary
                        )
                    }
                }
            }
        }

        // Translation Preferences Card
        item {
            GlassCard(cornerRadius = 20.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    // Default Outgoing Tone
                    Column {
                        Text(
                            text = "Default Outgoing Tone",
                            style = MaterialTheme.typography.labelLarge,
                            color = tokens.textPrimary
                        )
                        Spacer(Modifier.height(8.dp))
                        ToneChipRow(
                            selectedTone = prefs.defaultTone,
                            onSelectTone = viewModel::setDefaultTone
                        )
                    }

                    // Target Language Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Target Language",
                            style = MaterialTheme.typography.labelLarge,
                            color = tokens.textPrimary
                        )
                        Box {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(100.dp))
                                    .background(tokens.surfaceSecondary)
                                    .clickable { langExpanded = true }
                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = prefs.targetLanguage,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = tokens.textPrimary
                                )
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = null,
                                    tint = tokens.textSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            DropdownMenu(
                                expanded = langExpanded,
                                onDismissRequest = { langExpanded = false }
                            ) {
                                Languages.supported.forEach { lang ->
                                    DropdownMenuItem(
                                        text = { Text("${lang.name}  •  ${lang.nativeLabel}") },
                                        onClick = {
                                            langExpanded = false
                                            viewModel.setTargetLanguage(lang.name)
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // Explanation Language Pills
                    Column {
                        Text(
                            text = "Explanation Language",
                            style = MaterialTheme.typography.labelLarge,
                            color = tokens.textPrimary
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(100.dp))
                                .background(tokens.surfaceSecondary)
                                .padding(4.dp)
                        ) {
                            ExplanationLanguage.entries.forEach { lang ->
                                val selected = prefs.explanationLanguage == lang
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(100.dp))
                                        .background(if (selected) tokens.primary else Color.Transparent)
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            viewModel.setExplanationLanguage(lang)
                                        }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = lang.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) Color.White else tokens.textSecondary
                                    )
                                }
                            }
                        }
                    }

                    // Eco Mode (Ultra-Low Token) Toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(tokens.success.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Bolt,
                                    contentDescription = null,
                                    tint = tokens.success,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Eco Mode (Low Token)",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = tokens.textPrimary
                                )
                                Text(
                                    text = "1-tone fast reply • saves ~75% free API tokens",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.textMuted
                                )
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Switch(
                            checked = prefs.ecoModeEnabled,
                            onCheckedChange = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.setEcoModeEnabled(it)
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = tokens.success,
                                uncheckedTrackColor = tokens.surfaceSecondary
                            )
                        )
                    }

                    // Privacy Shield Toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(tokens.warning.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Shield,
                                    contentDescription = null,
                                    tint = tokens.warning,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Privacy Shield",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = tokens.textPrimary
                                )
                                Text(
                                    text = "Blocks OTP, UPI, phone & card numbers locally",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.textMuted
                                )
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Switch(
                            checked = prefs.privacyShieldEnabled,
                            onCheckedChange = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.setPrivacyShieldEnabled(it)
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = tokens.warning,
                                uncheckedTrackColor = tokens.surfaceSecondary
                            )
                        )
                    }
                }
            }
        }
    }
}
