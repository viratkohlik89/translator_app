package com.vibeflow.translator.service

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Shared in-process state bridge between ChatTranslateAccessibilityService,
 * FloatingBubbleService, and ProcessTextActivity.
 */
object BubbleStateBridge {

    private val _currentForegroundPackage = MutableStateFlow<String?>(null)
    val currentForegroundPackage: StateFlow<String?> = _currentForegroundPackage.asStateFlow()

    private val _isAccessibilityConnected = MutableStateFlow(false)
    val isAccessibilityConnected: StateFlow<Boolean> = _isAccessibilityConnected.asStateFlow()

    private val _isBubbleServiceRunning = MutableStateFlow(false)
    val isBubbleServiceRunning: StateFlow<Boolean> = _isBubbleServiceRunning.asStateFlow()

    private val _isBubblePaused = MutableStateFlow(false)
    val isBubblePaused: StateFlow<Boolean> = _isBubblePaused.asStateFlow()

    fun updateForegroundPackage(packageName: String?) {
        _currentForegroundPackage.value = packageName
    }

    fun setAccessibilityConnected(connected: Boolean) {
        _isAccessibilityConnected.value = connected
    }

    fun setBubbleServiceRunning(running: Boolean) {
        _isBubbleServiceRunning.value = running
        if (!running) _isBubblePaused.value = false
    }

    fun setBubblePaused(paused: Boolean) {
        _isBubblePaused.value = paused
    }
}
