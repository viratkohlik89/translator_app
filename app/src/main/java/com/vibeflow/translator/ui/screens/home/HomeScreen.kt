package com.vibeflow.translator.ui.screens.home

import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.vibeflow.translator.domain.Languages
import com.vibeflow.translator.domain.model.AiOperationResult
import com.vibeflow.translator.domain.model.EngineProvider
import com.vibeflow.translator.domain.model.EngineRoutingMode
import com.vibeflow.translator.service.FloatingBubbleService
import com.vibeflow.translator.ui.components.GlassCard
import com.vibeflow.translator.ui.components.GradientButton
import com.vibeflow.translator.ui.components.ShimmerBox
import com.vibeflow.translator.ui.components.ToneChipRow
import com.vibeflow.translator.ui.theme.HeroAccentBorderBrush
import com.vibeflow.translator.ui.theme.TabularBadgeStyle
import com.vibeflow.translator.ui.theme.TabularNumberStyle
import com.vibeflow.translator.ui.theme.VibeFlowThemeTokens
import com.vibeflow.translator.ui.util.FormatUtils
import com.vibeflow.translator.ui.util.PermissionUtils

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onNavigateToSettings: () -> Unit
) {
    val tokens = VibeFlowThemeTokens.colors
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    val prefs by viewModel.preferences.collectAsState()
    val state by viewModel.uiState.collectAsState()
    val cacheCount by viewModel.cacheCount.collectAsState()
    val avgLatency by viewModel.averageLatencyMs.collectAsState()
    val cooldown by viewModel.engineCooldown.collectAsState()
    val isBubbleRunning by viewModel.isBubbleRunning.collectAsState()

    var hasOverlay by remember { mutableStateOf(PermissionUtils.hasOverlayPermission(context)) }
    var hasAccessibility by remember { mutableStateOf(PermissionUtils.isAccessibilityServiceEnabled(context)) }
    var langMenuExpanded by remember { mutableStateOf(false) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        hasOverlay = PermissionUtils.hasOverlayPermission(context)
        hasAccessibility = PermissionUtils.isAccessibilityServiceEnabled(context)
    }

    val now = System.currentTimeMillis()
    val statusDotColor: Color
    val statusLabel: String
    when {
        !prefs.hasAnyApiKey -> {
            statusDotColor = tokens.warning
            statusLabel = "Add API Key"
        }
        cooldown.geminiCooldownRemainingSec(now) > 0 && prefs.groqApiKey.isNotBlank() -> {
            statusDotColor = tokens.success
            statusLabel = "Groq Fallback"
        }
        cooldown.groqCooldownRemainingSec(now) > 0 && prefs.geminiApiKey.isNotBlank() -> {
            statusDotColor = tokens.warning
            statusLabel = "Gemini Fallback"
        }
        prefs.routingMode == EngineRoutingMode.SPEED_FIRST && prefs.groqApiKey.isNotBlank() -> {
            statusDotColor = tokens.success
            statusLabel = "Groq • Fast"
        }
        else -> {
            val shortModel = prefs.geminiModel.removePrefix("gemini-").substringBefore("-preview").take(10)
            statusDotColor = tokens.success
            statusLabel = if (prefs.geminiApiKey.isNotBlank()) "Gemini $shortModel • Ready" else "Groq • Ready"
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.canvas)
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Top Bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "VibeFlow",
                        style = MaterialTheme.typography.headlineMedium,
                        color = tokens.textPrimary
                    )
                }

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(100.dp))
                        .background(tokens.surface)
                        .border(BorderStroke(1.dp, tokens.cardBorderSolid), RoundedCornerShape(100.dp))
                        .clickable { onNavigateToSettings() }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(statusDotColor)
                    )
                    Spacer(Modifier.width(7.dp))
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = tokens.textPrimary
                    )
                }
            }
        }

        // Hero Master Card (Floating Bubble Toggle)
        item {
            GlassCard(
                cornerRadius = 24.dp,
                borderBrush = if (isBubbleRunning) HeroAccentBorderBrush else tokens.glassBorderBrush,
                contentPadding = 18.dp
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "Floating Chat Bubble",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = tokens.textPrimary
                                )
                                if (isBubbleRunning) {
                                    Spacer(Modifier.width(8.dp))
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(100.dp))
                                            .background(tokens.success.copy(alpha = 0.16f))
                                            .padding(horizontal = 8.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = "LIVE",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = tokens.success
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = when {
                                    !hasOverlay -> "Grant overlay permission to show floating bubble"
                                    isBubbleRunning -> "Always visible across all apps • Tap to translate"
                                    else -> "Toggle on to keep floating bubble visible everywhere"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.textSecondary
                            )
                        }

                        Spacer(Modifier.width(12.dp))

                        Switch(
                            checked = isBubbleRunning,
                            onCheckedChange = { enable ->
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                if (enable) {
                                    if (!hasOverlay) {
                                        PermissionUtils.openOverlaySettings(context)
                                    } else {
                                        viewModel.setBubbleEnabled(true)
                                        FloatingBubbleService.start(context)
                                    }
                                } else {
                                    viewModel.setBubbleEnabled(false)
                                    FloatingBubbleService.stop(context)
                                }
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = tokens.primary,
                                uncheckedThumbColor = tokens.textSecondary,
                                uncheckedTrackColor = tokens.surfaceSecondary,
                                uncheckedBorderColor = tokens.cardBorderSolid
                            )
                        )
                    }

                    if (!hasAccessibility && hasOverlay) {
                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(tokens.warning.copy(alpha = 0.12f))
                                .clickable { PermissionUtils.openAccessibilitySettings(context) }
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = tokens.warning,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Enable Accessibility Service for 1-tap in-place replace",
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.warning
                            )
                        }
                    }
                }
            }
        }

        // Quick Stats Row (Tabular Numerals Bento)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatBentoCard(
                    title = "Cached",
                    value = cacheCount.toString(),
                    accent = tokens.primary,
                    modifier = Modifier.weight(1f)
                )
                StatBentoCard(
                    title = "Avg Speed",
                    value = avgLatency?.let { "${it.toInt()}ms" } ?: "—",
                    accent = tokens.success,
                    modifier = Modifier.weight(1f)
                )
                StatBentoCard(
                    title = "Blocked",
                    value = prefs.privacyBlocksCount.toString(),
                    accent = tokens.warning,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Live Chat Translator Playground
        item {
            GlassCard(cornerRadius = 22.dp, contentPadding = 16.dp) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Segmented mode toggle + target language selector
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(100.dp))
                                .background(tokens.surfaceSecondary)
                                .padding(3.dp)
                        ) {
                            PlaygroundMode.entries.forEach { mode ->
                                val selected = state.mode == mode
                                val bg by animateColorAsState(
                                    targetValue = if (selected) tokens.primary else Color.Transparent,
                                    animationSpec = spring(),
                                    label = "playground_mode_bg"
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(100.dp))
                                        .background(bg)
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            viewModel.setMode(mode)
                                        }
                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = if (mode == PlaygroundMode.TRANSLATE) "Translate" else "Meaning",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) Color.White else tokens.textSecondary
                                    )
                                }
                            }
                        }

                        if (state.mode == PlaygroundMode.TRANSLATE) {
                            Box {
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(100.dp))
                                        .background(tokens.surfaceSecondary)
                                        .clickable { langMenuExpanded = true }
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = state.targetLanguage,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = tokens.textPrimary
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowDown,
                                        contentDescription = "Choose target language",
                                        tint = tokens.textSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }

                                DropdownMenu(
                                    expanded = langMenuExpanded,
                                    onDismissRequest = { langMenuExpanded = false }
                                ) {
                                    Languages.supported.forEach { lang ->
                                        DropdownMenuItem(
                                            text = { Text("${lang.name}  •  ${lang.nativeLabel}") },
                                            onClick = {
                                                langMenuExpanded = false
                                                viewModel.setTargetLanguage(lang.name)
                                            }
                                        )
                                    }
                                }
                            }
                        } else {
                            Text(
                                text = "→ ${prefs.explanationLanguage.label}",
                                style = MaterialTheme.typography.labelMedium,
                                color = tokens.textSecondary
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    OutlinedTextField(
                        value = state.inputText,
                        onValueChange = viewModel::updateInput,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(104.dp),
                        placeholder = {
                            Text(
                                text = if (state.mode == PlaygroundMode.TRANSLATE) {
                                    "Try: \"or bhai kya haal h kya kr rha h\""
                                } else {
                                    "Try: \"no cap that project was lowkey fire fr\""
                                },
                                color = tokens.textMuted,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        },
                        trailingIcon = {
                            if (state.inputText.isNotEmpty()) {
                                IconButton(onClick = { viewModel.clearPlayground() }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Clear,
                                        contentDescription = "Clear",
                                        tint = tokens.textMuted,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        },
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = tokens.surfaceSecondary,
                            unfocusedContainerColor = tokens.surfaceSecondary,
                            focusedBorderColor = tokens.primary,
                            unfocusedBorderColor = tokens.cardBorderSolid,
                            focusedTextColor = tokens.textPrimary,
                            unfocusedTextColor = tokens.textPrimary
                        )
                    )

                    if (state.mode == PlaygroundMode.TRANSLATE) {
                        Spacer(Modifier.height(10.dp))
                        ToneChipRow(
                            selectedTone = state.selectedTone,
                            onSelectTone = viewModel::selectTone
                        )
                        if (prefs.ecoModeEnabled) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Eco Mode ON • Ultra-low token 1-tone mode (change in Rules)",
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.success
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    GradientButton(
                        text = if (state.mode == PlaygroundMode.TRANSLATE) "Translate Now" else "Decode Meaning",
                        leadingIcon = if (state.mode == PlaygroundMode.TRANSLATE) Icons.Rounded.Bolt else Icons.Rounded.AutoAwesome,
                        loading = state.isLoading,
                        enabled = state.inputText.isNotBlank(),
                        onClick = { viewModel.runPlaygroundAction() },
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Output Area
                    if (state.isLoading) {
                        Spacer(Modifier.height(14.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            ShimmerBox(Modifier.fillMaxWidth(0.88f).height(18.dp))
                            ShimmerBox(Modifier.fillMaxWidth(0.65f).height(18.dp))
                        }
                    } else if (state.mode == PlaygroundMode.TRANSLATE) {
                        when (val out = state.translateResult) {
                            is AiOperationResult.Success -> {
                                val res = out.data
                                val displayText = res.tones.get(state.selectedTone)
                                Spacer(Modifier.height(14.dp))
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(tokens.surfaceSecondary)
                                        .border(
                                            BorderStroke(1.dp, tokens.cardBorderSolid),
                                            RoundedCornerShape(16.dp)
                                        )
                                        .padding(14.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            MiniBadge(
                                                text = res.detectedLanguage,
                                                bg = tokens.surface,
                                                fg = tokens.textSecondary
                                            )
                                            val badgeColor = when (res.engineUsed) {
                                                EngineProvider.CACHE -> tokens.success
                                                EngineProvider.GROQ -> tokens.success
                                                EngineProvider.GEMINI -> tokens.primary
                                            }
                                            MiniBadge(
                                                text = if (res.fromCache) "Cache • 0ms" else "${res.engineUsed.displayName} • ${res.latencyMs}ms",
                                                bg = badgeColor.copy(alpha = 0.14f),
                                                fg = badgeColor,
                                                tabular = true
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                FormatUtils.copyToClipboard(context, displayText)
                                                Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
                                            },
                                            modifier = Modifier.size(30.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.ContentCopy,
                                                contentDescription = "Copy translation",
                                                tint = tokens.textSecondary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = displayText,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = tokens.textPrimary
                                    )
                                }
                            }

                            is AiOperationResult.PrivacyBlocked -> {
                                Spacer(Modifier.height(14.dp))
                                PrivacyWarningBanner(out.reasons)
                            }

                            is AiOperationResult.Error -> {
                                Spacer(Modifier.height(14.dp))
                                ErrorBanner(out.message, out.missingKeys, onNavigateToSettings)
                            }

                            null -> Unit
                        }
                    } else {
                        when (val out = state.meaningResult) {
                            is AiOperationResult.Success -> {
                                val res = out.data
                                Spacer(Modifier.height(14.dp))
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(tokens.surfaceSecondary)
                                        .border(
                                            BorderStroke(1.dp, tokens.cardBorderSolid),
                                            RoundedCornerShape(16.dp)
                                        )
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        MiniBadge(res.detectedLanguage, tokens.surface, tokens.textSecondary)
                                        if (!res.detectedVibe.isNullOrBlank()) {
                                            MiniBadge(
                                                res.detectedVibe,
                                                tokens.violet.copy(alpha = 0.16f),
                                                tokens.violet
                                            )
                                        }
                                        MiniBadge(
                                            "${res.engineUsed.displayName} • ${res.latencyMs}ms",
                                            tokens.success.copy(alpha = 0.14f),
                                            tokens.success,
                                            tabular = true
                                        )
                                    }
                                    Text(
                                        text = res.naturalMeaning,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = tokens.textPrimary
                                    )
                                    if (!res.slangNote.isNullOrBlank()) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(tokens.primary.copy(alpha = 0.12f))
                                                .padding(10.dp)
                                        ) {
                                            Text(
                                                text = "Slang Note: ${res.slangNote}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = tokens.textPrimary
                                            )
                                        }
                                    }
                                    res.smartReplies.forEach { reply ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(tokens.surface)
                                                .clickable {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    FormatUtils.copyToClipboard(context, reply.text)
                                                    Toast.makeText(context, "Reply copied", Toast.LENGTH_SHORT).show()
                                                }
                                                .padding(horizontal = 12.dp, vertical = 9.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = reply.label,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = tokens.primary
                                                )
                                                Text(
                                                    text = reply.text,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = tokens.textPrimary
                                                )
                                            }
                                            Icon(
                                                imageVector = Icons.Rounded.ContentCopy,
                                                contentDescription = "Copy reply",
                                                tint = tokens.textMuted,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            is AiOperationResult.PrivacyBlocked -> {
                                Spacer(Modifier.height(14.dp))
                                PrivacyWarningBanner(out.reasons)
                            }

                            is AiOperationResult.Error -> {
                                Spacer(Modifier.height(14.dp))
                                ErrorBanner(out.message, out.missingKeys, onNavigateToSettings)
                            }

                            null -> Unit
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatBentoCard(
    title: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val tokens = VibeFlowThemeTokens.colors
    GlassCard(
        cornerRadius = 18.dp,
        contentPadding = 14.dp,
        modifier = modifier
    ) {
        Column {
            Text(
                text = value,
                style = TabularNumberStyle,
                color = accent
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = tokens.textSecondary
            )
        }
    }
}

@Composable
private fun MiniBadge(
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

@Composable
private fun PrivacyWarningBanner(reasons: List<String>) {
    val tokens = VibeFlowThemeTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(tokens.warning.copy(alpha = 0.14f))
            .border(BorderStroke(1.dp, tokens.warning.copy(alpha = 0.4f)), RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Rounded.Shield,
            contentDescription = null,
            tint = tokens.warning,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = "Privacy Shield: Sensitive info (${reasons.joinToString("/")}) blocked from AI",
            style = MaterialTheme.typography.bodySmall,
            color = tokens.textPrimary,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun ErrorBanner(
    message: String,
    missingKeys: Boolean,
    onOpenSettings: () -> Unit
) {
    val tokens = VibeFlowThemeTokens.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(tokens.error.copy(alpha = 0.12f))
            .border(BorderStroke(1.dp, tokens.error.copy(alpha = 0.35f)), RoundedCornerShape(14.dp))
            .padding(12.dp)
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = tokens.textPrimary
        )
        if (missingKeys) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Open Settings →",
                style = MaterialTheme.typography.labelMedium,
                color = tokens.primary,
                modifier = Modifier.clickable { onOpenSettings() }
            )
        }
    }
}
