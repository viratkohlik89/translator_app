package com.vibeflow.translator

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.vibeflow.translator.domain.model.AiOperationResult
import com.vibeflow.translator.domain.model.MeaningResult
import com.vibeflow.translator.domain.model.SmartReply
import com.vibeflow.translator.service.ChatTranslateAccessibilityService
import com.vibeflow.translator.ui.overlay.MeaningModalCard
import com.vibeflow.translator.ui.theme.VibeFlowTheme
import com.vibeflow.translator.ui.util.FormatUtils
import kotlinx.coroutines.launch

/**
 * Translucent modal activity that handles:
 * 1. System text selection trigger ("Vibe Meaning" via ACTION_PROCESS_TEXT)
 * 2. Floating bubble empty-box / long-press clipboard trigger (reading clipboard once focused)
 */
class ProcessTextActivity : ComponentActivity() {

    private val repository by lazy { (application as VibeFlowApp).container.translationRepository }

    private var sourceText by mutableStateOf("")
    private var isLoading by mutableStateOf(false)
    private var result by mutableStateOf<AiOperationResult<MeaningResult>?>(null)
    private var awaitingClipboardFocus by mutableStateOf(false)
    private var isModalVisible by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingIntent(intent)

        setContent {
            val haptic = LocalHapticFeedback.current
            LaunchedEffect(Unit) { isModalVisible = true }

            VibeFlowTheme(updateSystemBars = false) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0x99000000))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { finishWithFade() }
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(horizontal = 18.dp, vertical = 24.dp),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    AnimatedVisibility(
                        visible = isModalVisible,
                        enter = fadeIn() + scaleIn(initialScale = 0.94f),
                        exit = fadeOut() + scaleOut(targetScale = 0.94f)
                    ) {
                        Box(
                            modifier = Modifier.clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { /* consume click so card doesn't dismiss */ }
                        ) {
                            MeaningModalCard(
                                originalText = sourceText,
                                isLoading = isLoading,
                                result = result,
                                onSelectReply = { reply ->
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onSmartReplySelected(reply)
                                },
                                onRetry = {
                                    if (sourceText.isNotBlank()) runDecode(sourceText)
                                },
                                onClose = { finishWithFade() }
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        // Android 10+ grants clipboard read access when our translucent window gains focus.
        if (hasFocus && awaitingClipboardFocus) {
            awaitingClipboardFocus = false
            val clipText = FormatUtils.readClipboardText(this)
            if (clipText.isNullOrBlank()) {
                sourceText = ""
                isLoading = false
                result = AiOperationResult.Error(
                    "Clipboard is empty. Copy a message or highlight text and tap \"Vibe Meaning\"."
                )
            } else {
                sourceText = clipText
                runDecode(clipText)
            }
        }
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        val processText = intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString()?.trim()
        val extraText = intent.getStringExtra(EXTRA_INPUT_TEXT)?.trim()
        val readClipboard = intent.getBooleanExtra(EXTRA_READ_CLIPBOARD, false)

        when {
            !processText.isNullOrBlank() -> {
                awaitingClipboardFocus = false
                sourceText = processText
                runDecode(processText)
            }

            !extraText.isNullOrBlank() -> {
                awaitingClipboardFocus = false
                sourceText = extraText
                runDecode(extraText)
            }

            readClipboard -> {
                sourceText = ""
                result = null
                isLoading = true
                awaitingClipboardFocus = true
            }

            else -> {
                finish()
            }
        }
    }

    private fun runDecode(text: String) {
        isLoading = true
        result = null
        lifecycleScope.launch {
            val outcome = repository.decodeMeaning(text)
            isLoading = false
            result = outcome
        }
    }

    private fun onSmartReplySelected(reply: SmartReply) {
        FormatUtils.copyToClipboard(this, reply.text, label = "VibeFlow Reply")
        val inserted = ChatTranslateAccessibilityService.getInstance()
            ?.replaceActiveInputText(reply.text, saveAsUndo = true) ?: false

        Toast.makeText(
            this,
            if (inserted) "Inserted" else "Copied",
            Toast.LENGTH_SHORT
        ).show()
        finishWithFade()
    }

    private fun finishWithFade() {
        isModalVisible = false
        finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(0, android.R.anim.fade_out)
    }

    companion object {
        const val ACTION_READ_CLIPBOARD = "com.vibeflow.translator.ACTION_READ_CLIPBOARD"
        const val EXTRA_READ_CLIPBOARD = "extra_read_clipboard"
        const val EXTRA_INPUT_TEXT = "extra_input_text"
    }
}
