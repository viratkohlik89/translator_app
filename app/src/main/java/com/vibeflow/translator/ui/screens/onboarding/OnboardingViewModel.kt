package com.vibeflow.translator.ui.screens.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.vibeflow.translator.data.local.SecurePrefsManager
import com.vibeflow.translator.data.remote.DualAiEngine
import com.vibeflow.translator.data.repository.InstalledAppsRepository
import com.vibeflow.translator.domain.model.EngineProvider
import com.vibeflow.translator.domain.model.InstalledAppInfo
import com.vibeflow.translator.domain.model.KeyVerifyResult
import com.vibeflow.translator.domain.model.UserPreferences
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class OnboardingUiState(
    val step: Int = 0,
    val geminiKey: String = "",
    val groqKey: String = "",
    val isTestingKeys: Boolean = false,
    val geminiVerify: KeyVerifyResult? = null,
    val groqVerify: KeyVerifyResult? = null,
    val detectedApps: List<InstalledAppInfo> = emptyList(),
    val selectedPackages: Set<String> = UserPreferences.DEFAULT_CHAT_PACKAGES,
    val isLoadingApps: Boolean = true
)

class OnboardingViewModel(
    private val prefsManager: SecurePrefsManager,
    private val dualAiEngine: DualAiEngine,
    private val appsRepository: InstalledAppsRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(OnboardingUiState())
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val snapshot = prefsManager.getSnapshot()
            val apps = appsRepository.getInstalledApps(snapshot.whitelistedPackages)
            val presetPkgs = apps.filter { it.isChatAppPreset }.map { it.packageName }.toSet()
            _uiState.update {
                it.copy(
                    geminiKey = snapshot.geminiApiKey,
                    groqKey = snapshot.groqApiKey,
                    detectedApps = apps,
                    selectedPackages = presetPkgs.ifEmpty { snapshot.whitelistedPackages },
                    isLoadingApps = false
                )
            }
        }
    }

    fun updateGeminiKey(value: String) {
        _uiState.update { it.copy(geminiKey = value, geminiVerify = null) }
    }

    fun updateGroqKey(value: String) {
        _uiState.update { it.copy(groqKey = value, groqVerify = null) }
    }

    fun goToStep(step: Int) {
        _uiState.update { it.copy(step = step.coerceIn(0, 2)) }
    }

    fun nextStep() {
        val current = _uiState.value.step
        if (current == 0) {
            saveKeysSilently()
        }
        _uiState.update { it.copy(step = (it.step + 1).coerceAtMost(2)) }
    }

    fun previousStep() {
        _uiState.update { it.copy(step = (it.step - 1).coerceAtLeast(0)) }
    }

    fun testKeys() {
        val state = _uiState.value
        if (state.geminiKey.isBlank() && state.groqKey.isBlank()) return

        _uiState.update { it.copy(isTestingKeys = true, geminiVerify = null, groqVerify = null) }
        viewModelScope.launch {
            val snapshot = prefsManager.getSnapshot()
            val geminiDeferred = if (state.geminiKey.isNotBlank()) {
                async {
                    dualAiEngine.verifyApiKey(
                        EngineProvider.GEMINI,
                        state.geminiKey,
                        snapshot.geminiModel
                    )
                }
            } else null

            val groqDeferred = if (state.groqKey.isNotBlank()) {
                async {
                    dualAiEngine.verifyApiKey(
                        EngineProvider.GROQ,
                        state.groqKey,
                        snapshot.groqModel
                    )
                }
            } else null

            val geminiRes = geminiDeferred?.await()
            val groqRes = groqDeferred?.await()

            if (state.geminiKey.isNotBlank()) prefsManager.setGeminiApiKey(state.geminiKey)
            if (state.groqKey.isNotBlank()) prefsManager.setGroqApiKey(state.groqKey)
            geminiRes?.resolvedModel?.let { prefsManager.setGeminiModel(it) }
            groqRes?.resolvedModel?.let { prefsManager.setGroqModel(it) }

            _uiState.update {
                it.copy(
                    isTestingKeys = false,
                    geminiVerify = geminiRes,
                    groqVerify = groqRes
                )
            }
        }
    }

    fun toggleAppSelection(packageName: String) {
        _uiState.update { state ->
            val updated = state.selectedPackages.toMutableSet()
            if (!updated.add(packageName)) updated.remove(packageName)
            state.copy(selectedPackages = updated)
        }
    }

    fun completeOnboarding(onDone: () -> Unit) {
        viewModelScope.launch {
            val state = _uiState.value
            prefsManager.setGeminiApiKey(state.geminiKey)
            prefsManager.setGroqApiKey(state.groqKey)
            prefsManager.setWhitelistedPackages(state.selectedPackages)
            prefsManager.setOnboardingCompleted(true)
            onDone()
        }
    }

    private fun saveKeysSilently() {
        val state = _uiState.value
        viewModelScope.launch {
            prefsManager.setGeminiApiKey(state.geminiKey)
            prefsManager.setGroqApiKey(state.groqKey)
        }
    }

    class Factory(
        private val prefsManager: SecurePrefsManager,
        private val dualAiEngine: DualAiEngine,
        private val appsRepository: InstalledAppsRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return OnboardingViewModel(prefsManager, dualAiEngine, appsRepository) as T
        }
    }
}
