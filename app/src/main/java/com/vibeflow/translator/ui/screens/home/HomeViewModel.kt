package com.vibeflow.translator.ui.screens.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.vibeflow.translator.data.local.SecurePrefsManager
import com.vibeflow.translator.domain.TranslationRepository
import com.vibeflow.translator.domain.model.AiOperationResult
import com.vibeflow.translator.domain.model.EngineCooldownState
import com.vibeflow.translator.domain.model.MeaningResult
import com.vibeflow.translator.domain.model.TranslationResult
import com.vibeflow.translator.domain.model.TranslationTone
import com.vibeflow.translator.domain.model.UserPreferences
import com.vibeflow.translator.service.BubbleStateBridge
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class PlaygroundMode(val label: String) {
    TRANSLATE("Chat Translate"),
    MEANING("Meaning & Slang")
}

data class HomeUiState(
    val inputText: String = "",
    val mode: PlaygroundMode = PlaygroundMode.TRANSLATE,
    val selectedTone: TranslationTone = TranslationTone.CASUAL,
    val targetLanguage: String = "English",
    val isLoading: Boolean = false,
    val translateResult: AiOperationResult<TranslationResult>? = null,
    val meaningResult: AiOperationResult<MeaningResult>? = null
)

class HomeViewModel(
    private val repository: TranslationRepository,
    private val prefsManager: SecurePrefsManager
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

    val averageLatencyMs: StateFlow<Double?> = repository.observeAverageLatencyMs().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = null
    )

    val engineCooldown: StateFlow<EngineCooldownState> = repository.engineCooldownState

    val isBubbleRunning: StateFlow<Boolean> = BubbleStateBridge.isBubbleServiceRunning

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val snapshot = prefsManager.getSnapshot()
            _uiState.update {
                it.copy(
                    selectedTone = snapshot.defaultTone,
                    targetLanguage = snapshot.targetLanguage
                )
            }
        }
    }

    fun updateInput(text: String) {
        _uiState.update { it.copy(inputText = text) }
    }

    fun clearPlayground() {
        _uiState.update {
            it.copy(
                inputText = "",
                translateResult = null,
                meaningResult = null
            )
        }
    }

    fun setMode(mode: PlaygroundMode) {
        _uiState.update { it.copy(mode = mode) }
    }

    fun setTargetLanguage(language: String) {
        _uiState.update { it.copy(targetLanguage = language) }
        viewModelScope.launch { prefsManager.setTargetLanguage(language) }
    }

    fun selectTone(tone: TranslationTone) {
        _uiState.update { it.copy(selectedTone = tone) }
    }

    fun runPlaygroundAction() {
        val state = _uiState.value
        if (state.inputText.isBlank()) return

        _uiState.update {
            it.copy(
                isLoading = true,
                translateResult = if (state.mode == PlaygroundMode.TRANSLATE) null else it.translateResult,
                meaningResult = if (state.mode == PlaygroundMode.MEANING) null else it.meaningResult
            )
        }

        viewModelScope.launch {
            when (state.mode) {
                PlaygroundMode.TRANSLATE -> {
                    val outcome = repository.translateOutgoing(
                        rawText = state.inputText,
                        targetLanguageOverride = state.targetLanguage,
                        toneOverride = state.selectedTone
                    )
                    _uiState.update { it.copy(isLoading = false, translateResult = outcome) }
                }

                PlaygroundMode.MEANING -> {
                    val outcome = repository.decodeMeaning(rawText = state.inputText)
                    _uiState.update { it.copy(isLoading = false, meaningResult = outcome) }
                }
            }
        }
    }

    fun setBubbleEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsManager.setBubbleEnabled(enabled) }
    }

    class Factory(
        private val repository: TranslationRepository,
        private val prefsManager: SecurePrefsManager
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return HomeViewModel(repository, prefsManager) as T
        }
    }
}
