package com.vibeflow.translator.ui.screens.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.vibeflow.translator.data.local.SecurePrefsManager
import com.vibeflow.translator.data.remote.DualAiEngine
import com.vibeflow.translator.domain.TranslationRepository
import com.vibeflow.translator.domain.model.BubbleSizePreset
import com.vibeflow.translator.domain.model.EngineProvider
import com.vibeflow.translator.domain.model.EngineRoutingMode
import com.vibeflow.translator.domain.model.KeyVerifyResult
import com.vibeflow.translator.domain.model.ThemePreference
import com.vibeflow.translator.domain.model.UserPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SettingsVerifyUiState(
    val isVerifyingGemini: Boolean = false,
    val isVerifyingGroq: Boolean = false,
    val geminiResult: KeyVerifyResult? = null,
    val groqResult: KeyVerifyResult? = null
)

class SettingsViewModel(
    private val prefsManager: SecurePrefsManager,
    private val dualAiEngine: DualAiEngine,
    private val repository: TranslationRepository
) : ViewModel() {

    val preferences: StateFlow<UserPreferences> = prefsManager.preferencesFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = UserPreferences()
    )

    val cacheCount: StateFlow<Int> = repository.observeCacheCount().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = 0
    )

    private val _verifyState = MutableStateFlow(SettingsVerifyUiState())
    val verifyState: StateFlow<SettingsVerifyUiState> = _verifyState.asStateFlow()

    fun saveGeminiKey(key: String) {
        viewModelScope.launch {
            prefsManager.setGeminiApiKey(key)
            _verifyState.update { it.copy(geminiResult = null) }
        }
    }

    fun saveGroqKey(key: String) {
        viewModelScope.launch {
            prefsManager.setGroqApiKey(key)
            _verifyState.update { it.copy(groqResult = null) }
        }
    }

    fun saveGeminiModel(model: String) {
        viewModelScope.launch { prefsManager.setGeminiModel(model) }
    }

    fun saveGroqModel(model: String) {
        viewModelScope.launch { prefsManager.setGroqModel(model) }
    }

    fun verifyGemini(key: String, model: String) {
        viewModelScope.launch {
            prefsManager.setGeminiApiKey(key)
            prefsManager.setGeminiModel(model)
            _verifyState.update { it.copy(isVerifyingGemini = true, geminiResult = null) }
            val result = dualAiEngine.verifyApiKey(EngineProvider.GEMINI, key, model)
            if (result.success && !result.resolvedModel.isNullOrBlank()) {
                prefsManager.setGeminiModel(result.resolvedModel)
            }
            _verifyState.update { it.copy(isVerifyingGemini = false, geminiResult = result) }
        }
    }

    fun verifyGroq(key: String, model: String) {
        viewModelScope.launch {
            prefsManager.setGroqApiKey(key)
            prefsManager.setGroqModel(model)
            _verifyState.update { it.copy(isVerifyingGroq = true, groqResult = null) }
            val result = dualAiEngine.verifyApiKey(EngineProvider.GROQ, key, model)
            if (result.success && !result.resolvedModel.isNullOrBlank()) {
                prefsManager.setGroqModel(result.resolvedModel)
            }
            _verifyState.update { it.copy(isVerifyingGroq = false, groqResult = result) }
        }
    }

    fun setRoutingMode(mode: EngineRoutingMode) {
        viewModelScope.launch { prefsManager.setRoutingMode(mode) }
    }

    fun setBubbleSize(size: BubbleSizePreset) {
        viewModelScope.launch { prefsManager.setBubbleSize(size) }
    }

    fun setBubbleIdleOpacity(opacity: Float) {
        viewModelScope.launch { prefsManager.setBubbleIdleOpacity(opacity) }
    }

    fun setBubbleAutoHideDelay(seconds: Int) {
        viewModelScope.launch { prefsManager.setBubbleAutoHideDelaySec(seconds) }
    }

    fun setThemePreference(theme: ThemePreference) {
        viewModelScope.launch { prefsManager.setThemePreference(theme) }
    }

    fun clearCache() {
        viewModelScope.launch { repository.clearCache() }
    }

    class Factory(
        private val prefsManager: SecurePrefsManager,
        private val dualAiEngine: DualAiEngine,
        private val repository: TranslationRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SettingsViewModel(prefsManager, dualAiEngine, repository) as T
        }
    }
}
