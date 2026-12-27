package com.vibeflow.translator.ui.screens.apps

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.vibeflow.translator.data.local.SecurePrefsManager
import com.vibeflow.translator.data.repository.InstalledAppsRepository
import com.vibeflow.translator.domain.model.ExplanationLanguage
import com.vibeflow.translator.domain.model.InstalledAppInfo
import com.vibeflow.translator.domain.model.TranslationTone
import com.vibeflow.translator.domain.model.UserPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AppsWhitelistViewModel(
    private val prefsManager: SecurePrefsManager,
    private val appsRepository: InstalledAppsRepository
) : ViewModel() {

    val preferences: StateFlow<UserPreferences> = prefsManager.preferencesFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = UserPreferences()
    )

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _allApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    val filteredApps: StateFlow<List<InstalledAppInfo>> = combine(
        _allApps,
        preferences,
        _searchQuery
    ) { apps, prefs, query ->
        val trimmed = query.trim().lowercase()
        apps
            .map { it.copy(isWhitelisted = it.packageName in prefs.whitelistedPackages) }
            .filter {
                trimmed.isEmpty() ||
                    it.appName.lowercase().contains(trimmed) ||
                    it.packageName.lowercase().contains(trimmed)
            }
            .sortedWith(
                compareByDescending<InstalledAppInfo> { it.isChatAppPreset }
                    .thenByDescending { it.isWhitelisted }
                    .thenBy { it.appName.lowercase() }
            )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    init {
        viewModelScope.launch {
            val snapshot = prefsManager.getSnapshot()
            _allApps.value = appsRepository.getInstalledApps(snapshot.whitelistedPackages)
            _isLoading.value = false
        }
    }

    fun updateSearch(query: String) {
        _searchQuery.value = query
    }

    fun toggleApp(packageName: String) {
        viewModelScope.launch { prefsManager.toggleWhitelistedPackage(packageName) }
    }

    fun setDefaultTone(tone: TranslationTone) {
        viewModelScope.launch { prefsManager.setDefaultTone(tone) }
    }

    fun setTargetLanguage(language: String) {
        viewModelScope.launch { prefsManager.setTargetLanguage(language) }
    }

    fun setExplanationLanguage(language: ExplanationLanguage) {
        viewModelScope.launch { prefsManager.setExplanationLanguage(language) }
    }

    fun setPrivacyShieldEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsManager.setPrivacyShieldEnabled(enabled) }
    }

    fun setEcoModeEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsManager.setEcoModeEnabled(enabled) }
    }

    class Factory(
        private val prefsManager: SecurePrefsManager,
        private val appsRepository: InstalledAppsRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return AppsWhitelistViewModel(prefsManager, appsRepository) as T
        }
    }
}
