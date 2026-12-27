package com.vibeflow.translator

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.vibeflow.translator.service.BubbleStateBridge
import com.vibeflow.translator.service.FloatingBubbleService
import com.vibeflow.translator.ui.navigation.VibeFlowNavHost
import com.vibeflow.translator.ui.theme.ObsidianCanvas
import com.vibeflow.translator.ui.theme.VibeFlowTheme
import com.vibeflow.translator.ui.util.PermissionUtils

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val container = (application as VibeFlowApp).container

        setContent {
            val prefs by container.securePrefsManager.preferencesFlow.collectAsState(initial = null)

            if (prefs == null) {
                // Avoid cold-start flash while DataStore loads the first snapshot.
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(ObsidianCanvas)
                )
            } else {
                val current = prefs!!
                // Ensure the always-on bubble resumes cleanly if the user left it enabled.
                LaunchedEffect(current.bubbleEnabled) {
                    if (current.bubbleEnabled &&
                        PermissionUtils.hasOverlayPermission(this@MainActivity) &&
                        !BubbleStateBridge.isBubbleServiceRunning.value
                    ) {
                        FloatingBubbleService.start(this@MainActivity)
                    }
                }
                VibeFlowTheme(
                    themePreference = current.themePreference
                ) {
                    VibeFlowNavHost(
                        container = container,
                        onboardingCompleted = current.onboardingCompleted
                    )
                }
            }
        }
    }
}
