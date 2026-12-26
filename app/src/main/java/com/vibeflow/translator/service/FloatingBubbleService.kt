package com.vibeflow.translator.service

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
import com.vibeflow.translator.ProcessTextActivity
import com.vibeflow.translator.VibeFlowApp
import com.vibeflow.translator.domain.model.AiOperationResult
import com.vibeflow.translator.domain.model.TranslationResult
import com.vibeflow.translator.domain.model.TranslationTone
import com.vibeflow.translator.domain.model.UserPreferences
import com.vibeflow.translator.ui.overlay.ActionBarState
import com.vibeflow.translator.ui.overlay.DismissTargetOverlay
import com.vibeflow.translator.ui.overlay.FloatingOrbContent
import com.vibeflow.translator.ui.overlay.PostTranslateActionBar
import com.vibeflow.translator.ui.theme.VibeFlowTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlin.math.abs

class FloatingBubbleService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mainHandler = Handler(Looper.getMainLooper())

    private lateinit var windowManager: WindowManager
    private val app by lazy { application as VibeFlowApp }
    private val repository by lazy { app.container.translationRepository }
    private val prefsManager by lazy { app.container.securePrefsManager }

    private var currentPrefs = UserPreferences()

    // Overlay views & lifecycle owners
    private var orbContainer: FrameLayout? = null
    private var orbParams: WindowManager.LayoutParams? = null
    private var orbOwner: OverlayLifecycleOwner? = null

    private var dismissView: ComposeView? = null
    private var dismissOwner: OverlayLifecycleOwner? = null

    private var actionBarView: ComposeView? = null
    private var actionBarParams: WindowManager.LayoutParams? = null
    private var actionBarOwner: OverlayLifecycleOwner? = null

    // Reactive UI state
    private var isLoading by mutableStateOf(false)
    private var isIdle by mutableStateOf(false)
    private var isPaused by mutableStateOf(false)
    private var isSuccessPulse by mutableStateOf(false)
    private var isWarningPulse by mutableStateOf(false)
    private var isHoveringDismiss by mutableStateOf(false)
    private var actionBarState by mutableStateOf<ActionBarState?>(null)
    private var lastTranslationResult: TranslationResult? = null

    private var idleJob: Job? = null
    private var actionBarDismissJob: Job? = null
    private var pulseResetJob: Job? = null
    private var snapAnimator: ValueAnimator? = null
    private var isDockedRight = true

    private val touchSlop by lazy { ViewConfiguration.get(this).scaledTouchSlop }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager

        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }

        startForegroundCompat(isPaused = false)
        BubbleStateBridge.setBubbleServiceRunning(true)

        observeStateChanges()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            BubbleNotificationHelper.ACTION_TOGGLE_PAUSE -> {
                isPaused = !isPaused
                BubbleStateBridge.setBubblePaused(isPaused)
                updateNotification()
                updateOrbVisibility()
                if (!isPaused) scheduleIdleFade()
            }

            BubbleNotificationHelper.ACTION_STOP_SERVICE -> {
                stopAndDisableBubble()
                return START_NOT_STICKY
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        idleJob?.cancel()
        actionBarDismissJob?.cancel()
        pulseResetJob?.cancel()
        snapAnimator?.cancel()
        mainHandler.removeCallbacksAndMessages(null)
        removeActionBar()
        removeDismissTarget()
        removeOrb()
        serviceScope.cancel()
        BubbleStateBridge.setBubbleServiceRunning(false)
    }

    private fun startForegroundCompat(isPaused: Boolean) {
        val notification = BubbleNotificationHelper.buildNotification(this, isPaused)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                BubbleNotificationHelper.NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(BubbleNotificationHelper.NOTIFICATION_ID, notification)
        }
    }

    private fun updateNotification() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        manager.notify(
            BubbleNotificationHelper.NOTIFICATION_ID,
            BubbleNotificationHelper.buildNotification(this, isPaused)
        )
    }

    private fun observeStateChanges() {
        serviceScope.launch {
            combine(
                prefsManager.preferencesFlow,
                BubbleStateBridge.currentForegroundPackage,
                BubbleStateBridge.isAccessibilityConnected
            ) { prefs, fgPackage, a11yConnected ->
                Triple(prefs, fgPackage, a11yConnected)
            }.collect { (prefs, fgPackage, a11yConnected) ->
                val sizeChanged = currentPrefs.bubbleSize != prefs.bubbleSize
                currentPrefs = prefs

                val shouldShow = when {
                    isPaused -> false
                    !a11yConnected || fgPackage == null -> true // Allow testing even before a11y setup
                    fgPackage == packageName -> false
                    prefs.whitelistedPackages.isEmpty() -> true
                    else -> fgPackage in prefs.whitelistedPackages
                }

                if (shouldShow) {
                    if (orbContainer == null) {
                        addOrb()
                    } else if (sizeChanged) {
                        val sizePx = dpToPx(prefs.bubbleSize.sizeDp)
                        orbParams?.let { params ->
                            params.width = sizePx
                            params.height = sizePx
                            safeUpdateView(orbContainer, params)
                        }
                    }
                    orbContainer?.visibility = View.VISIBLE
                } else {
                    orbContainer?.visibility = View.GONE
                    removeActionBar()
                }
            }
        }
    }

    private fun updateOrbVisibility() {
        orbContainer?.visibility = if (isPaused) View.GONE else View.VISIBLE
        if (isPaused) removeActionBar()
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun addOrb() {
        if (orbContainer != null) return

        val sizePx = dpToPx(currentPrefs.bubbleSize.sizeDp)
        val screenWidth = resources.displayMetrics.widthPixels
        val screenHeight = resources.displayMetrics.heightPixels

        val params = WindowManager.LayoutParams(
            sizePx,
            sizePx,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = screenWidth - sizePx - dpToPx(6)
            y = (screenHeight * 0.42f).toInt()
        }

        val owner = OverlayLifecycleOwner()
        val container = FrameLayout(this)
        val composeView = ComposeView(this).apply {
            owner.attachTo(this)
            setContent {
                VibeFlowTheme {
                    FloatingOrbContent(
                        orbSize = currentPrefs.bubbleSize.sizeDp.dp,
                        isLoading = isLoading,
                        isIdle = isIdle,
                        isPaused = isPaused,
                        isSuccessPulse = isSuccessPulse,
                        isWarningPulse = isWarningPulse,
                        idleOpacity = currentPrefs.bubbleIdleOpacity
                    )
                }
            }
        }
        owner.attachTo(container)
        owner.onCreate()
        owner.onStart()
        owner.onResume()
        container.addView(composeView)

        var downRawX = 0f
        var downRawY = 0f
        var startX = 0
        var startY = 0
        var isDragging = false
        var longPressTriggered = false

        val longPressRunnable = Runnable {
            if (!isDragging && !isLoading) {
                longPressTriggered = true
                performHaptic(strong = true)
                wakeUpOrb()
                launchMeaningModalFromClipboard()
            }
        }

        container.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    snapAnimator?.cancel()
                    downRawX = event.rawX
                    downRawY = event.rawY
                    startX = params.x
                    startY = params.y
                    isDragging = false
                    longPressTriggered = false
                    wakeUpOrb()
                    mainHandler.postDelayed(longPressRunnable, 480L)
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - downRawX
                    val dy = event.rawY - downRawY
                    if (!isDragging && (abs(dx) > touchSlop || abs(dy) > touchSlop)) {
                        isDragging = true
                        mainHandler.removeCallbacks(longPressRunnable)
                        removeActionBar()
                        showDismissTarget()
                    }
                    if (isDragging) {
                        val maxX = resources.displayMetrics.widthPixels - params.width
                        val maxY = resources.displayMetrics.heightPixels - params.height - dpToPx(24)
                        params.x = (startX + dx.toInt()).coerceIn(-dpToPx(6), maxX + dpToPx(6))
                        params.y = (startY + dy.toInt()).coerceIn(dpToPx(36), maxY)
                        safeUpdateView(container, params)

                        isHoveringDismiss = isInsideDismissZone(event.rawX, event.rawY)
                    }
                    true
                }

                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    mainHandler.removeCallbacks(longPressRunnable)
                    if (isDragging) {
                        val dropDismiss = isInsideDismissZone(event.rawX, event.rawY)
                        removeDismissTarget()
                        isHoveringDismiss = false
                        if (dropDismiss) {
                            performHaptic(strong = true)
                            stopAndDisableBubble()
                        } else {
                            snapToNearestEdge(container, params)
                            scheduleIdleFade()
                        }
                    } else if (!longPressTriggered) {
                        performHaptic(strong = false)
                        onOrbTapped()
                    } else {
                        scheduleIdleFade()
                    }
                    true
                }

                else -> false
            }
        }

        try {
            windowManager.addView(container, params)
            orbContainer = container
            orbParams = params
            orbOwner = owner
            scheduleIdleFade()
        } catch (_: Exception) {
            owner.onDestroy()
        }
    }

    private fun removeOrb() {
        orbContainer?.let { view ->
            safeRemoveView(view)
        }
        orbOwner?.let {
            it.onPause()
            it.onStop()
            it.onDestroy()
        }
        orbContainer = null
        orbParams = null
        orbOwner = null
    }

    private fun showDismissTarget() {
        if (dismissView != null) return
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            dpToPx(220),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
        }

        val owner = OverlayLifecycleOwner()
        val view = ComposeView(this).apply {
            owner.attachTo(this)
            setContent {
                VibeFlowTheme {
                    DismissTargetOverlay(isHovering = isHoveringDismiss)
                }
            }
        }
        owner.onCreate()
        owner.onStart()
        owner.onResume()
        try {
            windowManager.addView(view, params)
            dismissView = view
            dismissOwner = owner
        } catch (_: Exception) {
            owner.onDestroy()
        }
    }

    private fun removeDismissTarget() {
        dismissView?.let { safeRemoveView(it) }
        dismissOwner?.let {
            it.onPause()
            it.onStop()
            it.onDestroy()
        }
        dismissView = null
        dismissOwner = null
    }

    private fun isInsideDismissZone(rawX: Float, rawY: Float): Boolean {
        val screenW = resources.displayMetrics.widthPixels
        val screenH = resources.displayMetrics.heightPixels
        val centerX = screenW / 2f
        val targetY = screenH - dpToPx(96)
        return abs(rawX - centerX) < dpToPx(72) && rawY > targetY - dpToPx(72)
    }

    private fun snapToNearestEdge(view: View, params: WindowManager.LayoutParams) {
        val screenW = resources.displayMetrics.widthPixels
        val margin = dpToPx(6)
        val center = params.x + params.width / 2
        isDockedRight = center >= screenW / 2
        val targetX = if (isDockedRight) screenW - params.width - margin else margin

        snapAnimator?.cancel()
        snapAnimator = ValueAnimator.ofInt(params.x, targetX).apply {
            duration = 280L
            interpolator = OvershootInterpolator(1.05f)
            addUpdateListener { anim ->
                params.x = anim.animatedValue as Int
                safeUpdateView(view, params)
            }
            start()
        }
        performHaptic(strong = false)
    }

    private fun wakeUpOrb() {
        idleJob?.cancel()
        isIdle = false
        val params = orbParams ?: return
        val container = orbContainer ?: return
        val screenW = resources.displayMetrics.widthPixels
        val targetX = if (isDockedRight) screenW - params.width - dpToPx(6) else dpToPx(6)
        if (abs(params.x - targetX) > 2) {
            params.x = targetX
            safeUpdateView(container, params)
        }
    }

    private fun scheduleIdleFade() {
        idleJob?.cancel()
        val delayMs = (currentPrefs.bubbleAutoHideDelaySec.coerceIn(2, 10) * 1000L)
        idleJob = serviceScope.launch {
            delay(delayMs)
            if (!isLoading && actionBarState == null) {
                isIdle = true
                // Tuck gently toward the docked edge so it never blocks chat reading.
                val params = orbParams ?: return@launch
                val container = orbContainer ?: return@launch
                val screenW = resources.displayMetrics.widthPixels
                val tuck = dpToPx(12)
                params.x = if (isDockedRight) screenW - params.width + tuck else -tuck
                safeUpdateView(container, params)
            }
        }
    }

    private fun onOrbTapped() {
        if (isLoading || isPaused) return
        wakeUpOrb()

        val a11y = ChatTranslateAccessibilityService.getInstance()
        val activeText = a11y?.readActiveInputText()

        if (activeText.isNullOrBlank()) {
            // Empty chat box -> fallback to Clipboard Meaning Card via translucent activity.
            launchMeaningModalFromClipboard()
            scheduleIdleFade()
            return
        }

        // 1-Tap Outgoing Translation + In-Place Text Replacement
        isLoading = true
        a11y.rememberOriginalText(activeText)

        serviceScope.launch {
            val outcome = repository.translateOutgoing(activeText)
            isLoading = false

            when (outcome) {
                is AiOperationResult.Success -> {
                    val result = outcome.data
                    lastTranslationResult = result
                    val replaced = a11y.replaceActiveInputText(result.primaryTranslation, saveAsUndo = false)
                    if (replaced) {
                        triggerPulse(success = true)
                        showActionBar(
                            ActionBarState.ToneBar(
                                activeTone = currentPrefs.defaultTone,
                                engineBadge = result.engineUsed.displayName
                            ),
                            autoHideMs = 4_500L
                        )
                    } else {
                        triggerPulse(success = false)
                        showActionBar(
                            ActionBarState.StatusPill(
                                message = "Copied — paste into chat box",
                                isError = false
                            ),
                            autoHideMs = 3_500L
                        )
                        com.vibeflow.translator.ui.util.FormatUtils.copyToClipboard(
                            this@FloatingBubbleService,
                            result.primaryTranslation
                        )
                    }
                }

                is AiOperationResult.PrivacyBlocked -> {
                    triggerPulse(success = false)
                    showActionBar(
                        ActionBarState.StatusPill(
                            message = "Privacy Shield: Sensitive info (${outcome.reasons.joinToString("/")}) blocked from AI",
                            isPrivacyShield = true
                        ),
                        autoHideMs = 4_500L
                    )
                }

                is AiOperationResult.Error -> {
                    triggerPulse(success = false)
                    showActionBar(
                        ActionBarState.StatusPill(
                            message = outcome.message,
                            isError = true
                        ),
                        autoHideMs = 4_000L
                    )
                }
            }
            scheduleIdleFade()
        }
    }

    private fun showActionBar(state: ActionBarState, autoHideMs: Long) {
        actionBarState = state
        val orbP = orbParams ?: return
        val screenW = resources.displayMetrics.widthPixels

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = if (isDockedRight) Gravity.TOP or Gravity.END else Gravity.TOP or Gravity.START
            x = dpToPx(12)
            y = (orbP.y - dpToPx(56)).coerceAtLeast(dpToPx(44))
            if (isDockedRight && x > screenW / 2) x = dpToPx(12)
        }

        if (actionBarView == null) {
            val owner = OverlayLifecycleOwner()
            val view = ComposeView(this).apply {
                owner.attachTo(this)
                setContent {
                    VibeFlowTheme {
                        val current = actionBarState
                        if (current != null) {
                            PostTranslateActionBar(
                                state = current,
                                onSelectTone = { tone -> onToneChipClicked(tone) },
                                onUndo = { onUndoClicked() },
                                onDismiss = { removeActionBar() }
                            )
                        }
                    }
                }
            }
            owner.onCreate()
            owner.onStart()
            owner.onResume()
            try {
                windowManager.addView(view, params)
                actionBarView = view
                actionBarParams = params
                actionBarOwner = owner
            } catch (_: Exception) {
                owner.onDestroy()
            }
        } else {
            actionBarParams = params
            safeUpdateView(actionBarView, params)
        }

        actionBarDismissJob?.cancel()
        actionBarDismissJob = serviceScope.launch {
            delay(autoHideMs)
            removeActionBar()
            scheduleIdleFade()
        }
    }

    private fun onToneChipClicked(tone: TranslationTone) {
        val result = lastTranslationResult ?: return
        val newText = result.tones.get(tone)
        val replaced = ChatTranslateAccessibilityService.getInstance()
            ?.replaceActiveInputText(newText, saveAsUndo = false) ?: false
        performHaptic(strong = false)
        if (replaced) {
            actionBarState = ActionBarState.ToneBar(
                activeTone = tone,
                engineBadge = result.engineUsed.displayName
            )
            actionBarDismissJob?.cancel()
            actionBarDismissJob = serviceScope.launch {
                delay(4_500L)
                removeActionBar()
                scheduleIdleFade()
            }
        }
    }

    private fun onUndoClicked() {
        ChatTranslateAccessibilityService.getInstance()?.undoLastReplacement()
        performHaptic(strong = true)
        removeActionBar()
        scheduleIdleFade()
    }

    private fun removeActionBar() {
        actionBarDismissJob?.cancel()
        actionBarState = null
        actionBarView?.let { safeRemoveView(it) }
        actionBarOwner?.let {
            it.onPause()
            it.onStop()
            it.onDestroy()
        }
        actionBarView = null
        actionBarParams = null
        actionBarOwner = null
    }

    private fun triggerPulse(success: Boolean) {
        pulseResetJob?.cancel()
        isSuccessPulse = success
        isWarningPulse = !success
        pulseResetJob = serviceScope.launch {
            delay(1_100L)
            isSuccessPulse = false
            isWarningPulse = false
        }
    }

    private fun launchMeaningModalFromClipboard() {
        val intent = Intent(this, ProcessTextActivity::class.java).apply {
            action = ProcessTextActivity.ACTION_READ_CLIPBOARD
            putExtra(ProcessTextActivity.EXTRA_READ_CLIPBOARD, true)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        try {
            startActivity(intent)
        } catch (_: Exception) {
            // Activity could not start
        }
    }

    private fun stopAndDisableBubble() {
        serviceScope.launch {
            prefsManager.setBubbleEnabled(false)
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun performHaptic(strong: Boolean) {
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            } ?: return
            val effect = if (strong) {
                VibrationEffect.createOneShot(28L, VibrationEffect.DEFAULT_AMPLITUDE)
            } else {
                VibrationEffect.createOneShot(12L, 90)
            }
            vibrator.vibrate(effect)
        } catch (_: Exception) {
            // Device may lack vibrator
        }
    }

    private fun safeUpdateView(view: View?, params: WindowManager.LayoutParams) {
        if (view == null || !view.isAttachedToWindow) return
        try {
            windowManager.updateViewLayout(view, params)
        } catch (_: Exception) {
            // Ignore race if window was detached
        }
    }

    private fun safeRemoveView(view: View) {
        try {
            if (view.isAttachedToWindow) {
                windowManager.removeView(view)
            }
        } catch (_: Exception) {
            // Ignore already-removed views
        }
    }

    private fun dpToPx(dp: Int): Int =
        (dp * resources.displayMetrics.density).toInt()

    companion object {
        fun start(context: Context) {
            val intent = Intent(context, FloatingBubbleService::class.java)
            context.startForegroundService(intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, FloatingBubbleService::class.java)
            context.stopService(intent)
        }
    }
}
