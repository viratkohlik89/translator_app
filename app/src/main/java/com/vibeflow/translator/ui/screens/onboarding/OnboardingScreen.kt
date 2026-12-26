package com.vibeflow.translator.ui.screens.onboarding

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.vibeflow.translator.data.repository.InstalledAppsRepository
import com.vibeflow.translator.domain.model.InstalledAppInfo
import com.vibeflow.translator.domain.model.KeyVerifyResult
import com.vibeflow.translator.ui.components.GlassCard
import com.vibeflow.translator.ui.components.GradientButton
import com.vibeflow.translator.ui.theme.AccentGradientBrush
import com.vibeflow.translator.ui.theme.VibeFlowThemeTokens
import com.vibeflow.translator.ui.util.PermissionUtils

@Composable
fun OnboardingScreen(
    viewModel: OnboardingViewModel,
    appsRepository: InstalledAppsRepository,
    onFinished: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val tokens = VibeFlowThemeTokens.colors
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    var hasOverlay by remember { mutableStateOf(PermissionUtils.hasOverlayPermission(context)) }
    var hasAccessibility by remember { mutableStateOf(PermissionUtils.isAccessibilityServiceEnabled(context)) }
    var hasNotification by remember { mutableStateOf(PermissionUtils.hasNotificationPermission(context)) }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotification = granted
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        hasOverlay = PermissionUtils.hasOverlayPermission(context)
        hasAccessibility = PermissionUtils.isAccessibilityServiceEnabled(context)
        hasNotification = PermissionUtils.hasNotificationPermission(context)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.canvas)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
    ) {
        Spacer(Modifier.height(12.dp))

        // Header + step pills
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            if (state.step > 0) {
                IconButton(onClick = { viewModel.previousStep() }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = tokens.textPrimary
                    )
                }
            } else {
                Spacer(Modifier.size(48.dp))
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(3) { index ->
                    val active = index <= state.step
                    Box(
                        modifier = Modifier
                            .height(4.dp)
                            .width(if (index == state.step) 28.dp else 14.dp)
                            .clip(RoundedCornerShape(100.dp))
                            .background(if (active) tokens.primary else tokens.surfaceSecondary)
                    )
                }
            }

            TextButton(onClick = { viewModel.completeOnboarding(onFinished) }) {
                Text(
                    text = "Skip",
                    style = MaterialTheme.typography.labelLarge,
                    color = tokens.textSecondary
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        // Step content
        Box(modifier = Modifier.weight(1f)) {
            AnimatedContent(
                targetState = state.step,
                transitionSpec = {
                    val forward = targetState > initialState
                    (slideInHorizontally(spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow)) {
                        if (forward) it / 2 else -it / 2
                    } + fadeIn()) togetherWith (slideOutHorizontally {
                        if (forward) -it / 2 else it / 2
                    } + fadeOut())
                },
                label = "onboarding_step"
            ) { step ->
                when (step) {
                    0 -> StepApiKeys(
                        geminiKey = state.geminiKey,
                        groqKey = state.groqKey,
                        isTesting = state.isTestingKeys,
                        geminiVerify = state.geminiVerify,
                        groqVerify = state.groqVerify,
                        onGeminiChange = viewModel::updateGeminiKey,
                        onGroqChange = viewModel::updateGroqKey,
                        onTestKeys = viewModel::testKeys,
                        onOpenGeminiConsole = { PermissionUtils.openUrl(context, "https://aistudio.google.com/apikey") },
                        onOpenGroqConsole = { PermissionUtils.openUrl(context, "https://console.groq.com/keys") }
                    )

                    1 -> StepPermissions(
                        hasOverlay = hasOverlay,
                        hasAccessibility = hasAccessibility,
                        hasNotification = hasNotification,
                        onRequestOverlay = { PermissionUtils.openOverlaySettings(context) },
                        onRequestAccessibility = { PermissionUtils.openAccessibilitySettings(context) },
                        onRequestNotification = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                PermissionUtils.openNotificationSettings(context)
                            }
                        }
                    )

                    else -> StepSelectApps(
                        apps = state.detectedApps,
                        selectedPackages = state.selectedPackages,
                        isLoading = state.isLoadingApps,
                        appsRepository = appsRepository,
                        onToggle = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.toggleAppSelection(it)
                        }
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        GradientButton(
            text = when (state.step) {
                0 -> "Continue to Permissions"
                1 -> "Select Chat Apps"
                else -> "Start Using VibeFlow"
            },
            onClick = {
                if (state.step < 2) viewModel.nextStep()
                else viewModel.completeOnboarding(onFinished)
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 18.dp)
        )
    }
}

@Composable
private fun StepApiKeys(
    geminiKey: String,
    groqKey: String,
    isTesting: Boolean,
    geminiVerify: KeyVerifyResult?,
    groqVerify: KeyVerifyResult?,
    onGeminiChange: (String) -> Unit,
    onGroqChange: (String) -> Unit,
    onTestKeys: () -> Unit,
    onOpenGeminiConsole: () -> Unit,
    onOpenGroqConsole: () -> Unit
) {
    val tokens = VibeFlowThemeTokens.colors
    var showGemini by remember { mutableStateOf(false) }
    var showGroq by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(AccentGradientBrush),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(28.dp)
            )
        }
        Spacer(Modifier.height(18.dp))
        Text(
            text = "Welcome to VibeFlow",
            style = MaterialTheme.typography.displaySmall,
            color = tokens.textPrimary
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Translate chats in-place and decode slang instantly. Keys are stored encrypted on-device with Android Keystore AES-256.",
            style = MaterialTheme.typography.bodyLarge,
            color = tokens.textSecondary
        )

        Spacer(Modifier.height(22.dp))

        // Gemini Key Card
        ApiKeyEntryCard(
            title = "Gemini API Key",
            badge = "Primary",
            subtitle = "Auto-picks best free model (default: gemini-flash-lite-latest)",
            value = geminiKey,
            visible = showGemini,
            verifyResult = geminiVerify,
            onToggleVisible = { showGemini = !showGemini },
            onValueChange = onGeminiChange,
            linkLabel = "Get Free Key",
            onOpenLink = onOpenGeminiConsole
        )

        Spacer(Modifier.height(14.dp))

        // Groq Key Card
        ApiKeyEntryCard(
            title = "Groq API Key",
            badge = "Fast Fallback",
            subtitle = "Auto-picks best free model (default: openai/gpt-oss-20b)",
            value = groqKey,
            visible = showGroq,
            verifyResult = groqVerify,
            onToggleVisible = { showGroq = !showGroq },
            onValueChange = onGroqChange,
            linkLabel = "Groq Console",
            onOpenLink = onOpenGroqConsole
        )

        Spacer(Modifier.height(16.dp))

        // Test Keys button
        GlassCard(
            cornerRadius = 100.dp,
            contentPadding = 12.dp,
            onClick = if (!isTesting && (geminiKey.isNotBlank() || groqKey.isNotBlank())) onTestKeys else null,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isTesting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = tokens.primary
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Verifying keys…",
                        style = MaterialTheme.typography.labelLarge,
                        color = tokens.textPrimary
                    )
                } else {
                    Text(
                        text = "Test Keys",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (geminiKey.isNotBlank() || groqKey.isNotBlank()) tokens.primary else tokens.textMuted
                    )
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun ApiKeyEntryCard(
    title: String,
    badge: String,
    subtitle: String,
    value: String,
    visible: Boolean,
    verifyResult: KeyVerifyResult?,
    onToggleVisible: () -> Unit,
    onValueChange: (String) -> Unit,
    linkLabel: String,
    onOpenLink: () -> Unit
) {
    val tokens = VibeFlowThemeTokens.colors
    GlassCard(cornerRadius = 20.dp) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = tokens.textPrimary
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(100.dp))
                            .background(tokens.primary.copy(alpha = 0.14f))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = badge,
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.primary
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(100.dp))
                        .clickable { onOpenLink() }
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = linkLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.primary
                    )
                    Spacer(Modifier.width(3.dp))
                    Icon(
                        imageVector = Icons.Rounded.OpenInNew,
                        contentDescription = null,
                        tint = tokens.primary,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }

            Spacer(Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = tokens.textMuted
            )

            Spacer(Modifier.height(10.dp))

            OutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = {
                    Text(
                        text = "Paste API key here",
                        color = tokens.textMuted,
                        style = MaterialTheme.typography.bodyMedium
                    )
                },
                visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = onToggleVisible) {
                        Icon(
                            imageVector = if (visible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = "Toggle key visibility",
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

            if (verifyResult != null) {
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (verifyResult.success) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = tokens.success,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(
                        text = verifyResult.message,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (verifyResult.success) tokens.success else tokens.error
                    )
                }
            }
        }
    }
}

@Composable
private fun StepPermissions(
    hasOverlay: Boolean,
    hasAccessibility: Boolean,
    hasNotification: Boolean,
    onRequestOverlay: () -> Unit,
    onRequestAccessibility: () -> Unit,
    onRequestNotification: () -> Unit
) {
    val tokens = VibeFlowThemeTokens.colors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        Text(
            text = "System Permissions",
            style = MaterialTheme.typography.displaySmall,
            color = tokens.textPrimary
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "VibeFlow only activates inside your chosen chat apps. You can revoke any permission anytime.",
            style = MaterialTheme.typography.bodyLarge,
            color = tokens.textSecondary
        )
        Spacer(Modifier.height(24.dp))

        PermissionCard(
            icon = Icons.Rounded.Layers,
            title = "Display Over Other Apps",
            description = "Lets the floating VibeFlow orb hover cleanly above your chat screen.",
            granted = hasOverlay,
            onClick = onRequestOverlay
        )
        Spacer(Modifier.height(14.dp))
        PermissionCard(
            icon = Icons.Rounded.AccessibilityNew,
            title = "Accessibility Service",
            description = "Only reads text when you tap the bubble — swaps your message in-place with zero spying.",
            granted = hasAccessibility,
            onClick = onRequestAccessibility
        )
        Spacer(Modifier.height(14.dp))
        PermissionCard(
            icon = Icons.Rounded.Notifications,
            title = "Notifications",
            description = "Shows a silent Pause/Resume controller while the floating bubble is active.",
            granted = hasNotification,
            onClick = onRequestNotification
        )
    }
}

@Composable
private fun PermissionCard(
    icon: ImageVector,
    title: String,
    description: String,
    granted: Boolean,
    onClick: () -> Unit
) {
    val tokens = VibeFlowThemeTokens.colors
    val badgeColor = if (granted) tokens.success else tokens.warning

    GlassCard(
        cornerRadius = 20.dp,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (granted) tokens.success.copy(alpha = 0.14f) else tokens.primary.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (granted) tokens.success else tokens.primary,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = tokens.textPrimary,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(100.dp))
                            .background(badgeColor.copy(alpha = 0.15f))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = if (granted) "Granted" else "Required",
                            style = MaterialTheme.typography.labelSmall,
                            color = badgeColor
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textSecondary
                )
            }
        }
    }
}

@Composable
private fun StepSelectApps(
    apps: List<InstalledAppInfo>,
    selectedPackages: Set<String>,
    isLoading: Boolean,
    appsRepository: InstalledAppsRepository,
    onToggle: (String) -> Unit
) {
    val tokens = VibeFlowThemeTokens.colors
    Column(modifier = Modifier.fillMaxSize()) {
        Text(
            text = "Choose Chat Apps",
            style = MaterialTheme.typography.displaySmall,
            color = tokens.textPrimary
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "The floating bubble automatically appears in selected apps and hides everywhere else.",
            style = MaterialTheme.typography.bodyLarge,
            color = tokens.textSecondary
        )
        Spacer(Modifier.height(18.dp))

        if (isLoading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = tokens.primary)
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(apps.take(24), key = { it.packageName }) { app ->
                    val selected = app.packageName in selectedPackages
                    val iconBitmap by produceState<ImageBitmap?>(initialValue = null, app.packageName) {
                        value = appsRepository.loadAppIcon(app.packageName)
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (selected) tokens.primary.copy(alpha = 0.14f) else tokens.surface)
                            .border(
                                BorderStroke(
                                    1.dp,
                                    if (selected) tokens.primary else tokens.cardBorderSolid
                                ),
                                RoundedCornerShape(16.dp)
                            )
                            .clickable { onToggle(app.packageName) }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (iconBitmap != null) {
                            Image(
                                bitmap = iconBitmap!!,
                                contentDescription = app.appName,
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(RoundedCornerShape(8.dp))
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(tokens.surfaceSecondary)
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = app.appName,
                            style = MaterialTheme.typography.labelLarge,
                            color = tokens.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}
