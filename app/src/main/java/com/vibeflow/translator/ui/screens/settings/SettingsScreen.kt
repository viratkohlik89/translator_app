package com.vibeflow.translator.ui.screens.settings

import android.widget.Toast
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.vibeflow.translator.domain.model.BubbleSizePreset
import com.vibeflow.translator.domain.model.EngineRoutingMode
import com.vibeflow.translator.domain.model.KeyVerifyResult
import com.vibeflow.translator.domain.model.ThemePreference
import com.vibeflow.translator.domain.model.UserPreferences
import com.vibeflow.translator.ui.components.GlassCard
import com.vibeflow.translator.ui.theme.TabularBadgeStyle
import com.vibeflow.translator.ui.theme.VibeFlowThemeTokens
import com.vibeflow.translator.ui.util.PermissionUtils
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onReplayOnboarding: () -> Unit
) {
    val tokens = VibeFlowThemeTokens.colors
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    val prefs by viewModel.preferences.collectAsState()
    val cacheCount by viewModel.cacheCount.collectAsState()
    val verifyState by viewModel.verifyState.collectAsState()

    var geminiKeyDraft by remember { mutableStateOf(prefs.geminiApiKey) }
    var groqKeyDraft by remember { mutableStateOf(prefs.groqApiKey) }
    var geminiModelDraft by remember { mutableStateOf(prefs.geminiModel) }
    var groqModelDraft by remember { mutableStateOf(prefs.groqModel) }
    var showGemini by remember { mutableStateOf(false) }
    var showGroq by remember { mutableStateOf(false) }

    var hydrated by remember { mutableStateOf(false) }

    LaunchedEffect(prefs.geminiApiKey, prefs.groqApiKey, prefs.geminiModel, prefs.groqModel) {
        if (!hydrated && (
                prefs.geminiApiKey.isNotEmpty() ||
                    prefs.groqApiKey.isNotEmpty() ||
                    prefs.geminiModel != UserPreferences.DEFAULT_GEMINI_MODEL ||
                    prefs.groqModel != UserPreferences.DEFAULT_GROQ_MODEL
                )
        ) {
            geminiKeyDraft = prefs.geminiApiKey
            groqKeyDraft = prefs.groqApiKey
            geminiModelDraft = prefs.geminiModel
            groqModelDraft = prefs.groqModel
            hydrated = true
        }
    }

    LaunchedEffect(verifyState.geminiResult?.resolvedModel) {
        verifyState.geminiResult?.resolvedModel?.let { geminiModelDraft = it }
    }

    LaunchedEffect(verifyState.groqResult?.resolvedModel) {
        verifyState.groqResult?.resolvedModel?.let { groqModelDraft = it }
    }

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
                    text = "Settings & API",
                    style = MaterialTheme.typography.headlineMedium,
                    color = tokens.textPrimary
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Keys are encrypted locally using Android Keystore AES-256-GCM",
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textSecondary
                )
            }
        }

        // API Keys & Models
        item {
            GlassCard(cornerRadius = 22.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    ProviderSettingsBlock(
                        title = "Gemini API",
                        consoleUrl = "https://aistudio.google.com/apikey",
                        apiKey = geminiKeyDraft,
                        model = geminiModelDraft,
                        showKey = showGemini,
                        isVerifying = verifyState.isVerifyingGemini,
                        verifyResult = verifyState.geminiResult,
                        presetLabel = "Reset: gemini-flash-lite-latest",
                        onToggleShow = { showGemini = !showGemini },
                        onKeyChange = {
                            geminiKeyDraft = it
                            viewModel.saveGeminiKey(it)
                        },
                        onModelChange = {
                            geminiModelDraft = it
                            viewModel.saveGeminiModel(it)
                        },
                        onPresetClick = {
                            geminiModelDraft = UserPreferences.DEFAULT_GEMINI_MODEL
                            viewModel.saveGeminiModel(UserPreferences.DEFAULT_GEMINI_MODEL)
                        },
                        onVerify = { viewModel.verifyGemini(geminiKeyDraft, geminiModelDraft) },
                        onOpenConsole = { PermissionUtils.openUrl(context, "https://aistudio.google.com/apikey") }
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(tokens.cardBorderSolid)
                    )

                    ProviderSettingsBlock(
                        title = "Groq Cloud API",
                        consoleUrl = "https://console.groq.com/keys",
                        apiKey = groqKeyDraft,
                        model = groqModelDraft,
                        showKey = showGroq,
                        isVerifying = verifyState.isVerifyingGroq,
                        verifyResult = verifyState.groqResult,
                        presetLabel = "Alt Free: openai/gpt-oss-120b",
                        onToggleShow = { showGroq = !showGroq },
                        onKeyChange = {
                            groqKeyDraft = it
                            viewModel.saveGroqKey(it)
                        },
                        onModelChange = {
                            groqModelDraft = it
                            viewModel.saveGroqModel(it)
                        },
                        onPresetClick = {
                            groqModelDraft = UserPreferences.GROQ_FAST_MODEL
                            viewModel.saveGroqModel(UserPreferences.GROQ_FAST_MODEL)
                        },
                        onVerify = { viewModel.verifyGroq(groqKeyDraft, groqModelDraft) },
                        onOpenConsole = { PermissionUtils.openUrl(context, "https://console.groq.com/keys") }
                    )
                }
            }
        }

        // Engine Routing Mode
        item {
            GlassCard(cornerRadius = 22.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Engine Routing Mode",
                        style = MaterialTheme.typography.titleMedium,
                        color = tokens.textPrimary
                    )
                    EngineRoutingMode.entries.forEach { mode ->
                        val selected = prefs.routingMode == mode
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (selected) tokens.primary.copy(alpha = 0.14f)
                                    else tokens.surfaceSecondary
                                )
                                .border(
                                    BorderStroke(
                                        1.dp,
                                        if (selected) tokens.primary else tokens.cardBorderSolid
                                    ),
                                    RoundedCornerShape(14.dp)
                                )
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.setRoutingMode(mode)
                                }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = tokens.textPrimary
                                )
                                Text(
                                    text = mode.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.textMuted
                                )
                            }
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = tokens.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Floating Bubble Customization
        item {
            GlassCard(cornerRadius = 22.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Floating Bubble",
                        style = MaterialTheme.typography.titleMedium,
                        color = tokens.textPrimary
                    )

                    // Size presets
                    Column {
                        Text(
                            text = "Orb Size",
                            style = MaterialTheme.typography.labelMedium,
                            color = tokens.textSecondary
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(100.dp))
                                .background(tokens.surfaceSecondary)
                                .padding(4.dp)
                        ) {
                            BubbleSizePreset.entries.forEach { preset ->
                                val selected = prefs.bubbleSize == preset
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(100.dp))
                                        .background(if (selected) tokens.primary else Color.Transparent)
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            viewModel.setBubbleSize(preset)
                                        }
                                        .padding(vertical = 7.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "${preset.label} (${preset.sizeDp}dp)",
                                        style = TabularBadgeStyle,
                                        color = if (selected) Color.White else tokens.textSecondary
                                    )
                                }
                            }
                        }
                    }

                    // Idle Opacity Slider
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Idle Opacity",
                                style = MaterialTheme.typography.labelMedium,
                                color = tokens.textSecondary
                            )
                            Text(
                                text = "${(prefs.bubbleIdleOpacity * 100).roundToInt()}%",
                                style = TabularBadgeStyle,
                                color = tokens.textPrimary
                            )
                        }
                        Slider(
                            value = prefs.bubbleIdleOpacity,
                            onValueChange = { viewModel.setBubbleIdleOpacity(it) },
                            valueRange = 0.25f..0.90f,
                            colors = SliderDefaults.colors(
                                thumbColor = tokens.primary,
                                activeTrackColor = tokens.primary,
                                inactiveTrackColor = tokens.surfaceSecondary
                            )
                        )
                    }

                    // Auto-Hide Fade Delay Slider
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Idle Fade Delay",
                                style = MaterialTheme.typography.labelMedium,
                                color = tokens.textSecondary
                            )
                            Text(
                                text = "${prefs.bubbleAutoHideDelaySec}s",
                                style = TabularBadgeStyle,
                                color = tokens.textPrimary
                            )
                        }
                        Slider(
                            value = prefs.bubbleAutoHideDelaySec.toFloat(),
                            onValueChange = { viewModel.setBubbleAutoHideDelay(it.roundToInt()) },
                            valueRange = 2f..10f,
                            steps = 7,
                            colors = SliderDefaults.colors(
                                thumbColor = tokens.primary,
                                activeTrackColor = tokens.primary,
                                inactiveTrackColor = tokens.surfaceSecondary
                            )
                        )
                    }
                }
            }
        }

        // Appearance
        item {
            GlassCard(cornerRadius = 22.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Appearance",
                        style = MaterialTheme.typography.titleMedium,
                        color = tokens.textPrimary
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(100.dp))
                            .background(tokens.surfaceSecondary)
                            .padding(4.dp)
                    ) {
                        ThemePreference.entries.forEach { theme ->
                            val selected = prefs.themePreference == theme
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(100.dp))
                                    .background(if (selected) tokens.primary else Color.Transparent)
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        viewModel.setThemePreference(theme)
                                    }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = when (theme) {
                                        ThemePreference.DARK -> "Obsidian"
                                        ThemePreference.LIGHT -> "Light"
                                        ThemePreference.SYSTEM -> "System"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) Color.White else tokens.textSecondary
                                )
                            }
                        }
                    }
                }
            }
        }

        // Cache & Setup Wizard
        item {
            GlassCard(cornerRadius = 22.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "Local Phrase Cache",
                                style = MaterialTheme.typography.titleSmall,
                                color = tokens.textPrimary
                            )
                            Text(
                                text = "$cacheCount phrases stored offline (0ms lookup)",
                                style = TabularBadgeStyle,
                                color = tokens.textMuted
                            )
                        }
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(100.dp))
                                .background(tokens.error.copy(alpha = 0.14f))
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    viewModel.clearCache()
                                    Toast.makeText(context, "Cache cleared", Toast.LENGTH_SHORT).show()
                                }
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = null,
                                tint = tokens.error,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Clear",
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.error
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(tokens.cardBorderSolid)
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onReplayOnboarding() }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Re-run Setup Wizard",
                            style = MaterialTheme.typography.titleSmall,
                            color = tokens.textPrimary
                        )
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = tokens.textSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProviderSettingsBlock(
    title: String,
    consoleUrl: String,
    apiKey: String,
    model: String,
    showKey: Boolean,
    isVerifying: Boolean,
    verifyResult: KeyVerifyResult?,
    presetLabel: String,
    onToggleShow: () -> Unit,
    onKeyChange: (String) -> Unit,
    onModelChange: (String) -> Unit,
    onPresetClick: () -> Unit,
    onVerify: () -> Unit,
    onOpenConsole: () -> Unit
) {
    val tokens = VibeFlowThemeTokens.colors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = tokens.textPrimary
            )
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(100.dp))
                    .clickable { onOpenConsole() }
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Console",
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.primary
                )
                Spacer(Modifier.width(3.dp))
                Icon(
                    imageVector = Icons.Rounded.OpenInNew,
                    contentDescription = consoleUrl,
                    tint = tokens.primary,
                    modifier = Modifier.size(12.dp)
                )
            }
        }

        OutlinedTextField(
            value = apiKey,
            onValueChange = onKeyChange,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text("API Key") },
            visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                IconButton(onClick = onToggleShow) {
                    Icon(
                        imageVector = if (showKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                        contentDescription = "Reveal API key",
                        tint = tokens.textSecondary
                    )
                }
            },
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = tokens.surfaceSecondary,
                unfocusedContainerColor = tokens.surfaceSecondary,
                focusedBorderColor = tokens.primary,
                unfocusedBorderColor = tokens.cardBorderSolid,
                focusedTextColor = tokens.textPrimary,
                unfocusedTextColor = tokens.textPrimary
            )
        )

        OutlinedTextField(
            value = model,
            onValueChange = onModelChange,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text("Model Name") },
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = tokens.surfaceSecondary,
                unfocusedContainerColor = tokens.surfaceSecondary,
                focusedBorderColor = tokens.primary,
                unfocusedBorderColor = tokens.cardBorderSolid,
                focusedTextColor = tokens.textPrimary,
                unfocusedTextColor = tokens.textPrimary
            )
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = presetLabel,
                style = MaterialTheme.typography.labelSmall,
                color = tokens.textSecondary,
                modifier = Modifier
                    .clip(RoundedCornerShape(100.dp))
                    .background(tokens.surfaceSecondary)
                    .clickable { onPresetClick() }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            )

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(100.dp))
                    .background(tokens.primary.copy(alpha = 0.16f))
                    .clickable(enabled = !isVerifying && apiKey.isNotBlank()) { onVerify() }
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                if (isVerifying) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 2.dp,
                        color = tokens.primary
                    )
                } else {
                    Text(
                        text = "Verify",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (apiKey.isNotBlank()) tokens.primary else tokens.textMuted
                    )
                }
            }
        }

        if (verifyResult != null) {
            Text(
                text = verifyResult.message,
                style = MaterialTheme.typography.labelSmall,
                color = if (verifyResult.success) tokens.success else tokens.error
            )
        }
    }
}
