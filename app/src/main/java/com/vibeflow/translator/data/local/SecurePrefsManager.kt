package com.vibeflow.translator.data.local

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.vibeflow.translator.domain.model.BubbleSizePreset
import com.vibeflow.translator.domain.model.EngineRoutingMode
import com.vibeflow.translator.domain.model.ExplanationLanguage
import com.vibeflow.translator.domain.model.ThemePreference
import com.vibeflow.translator.domain.model.TranslationTone
import com.vibeflow.translator.domain.model.UserPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private val Context.vibeFlowDataStore: DataStore<Preferences> by preferencesDataStore(name = "vibeflow_prefs")

/**
 * Stores user settings in Jetpack DataStore Preferences and encrypts sensitive API keys
 * using an Android Keystore AES-256-GCM symmetric key (no deprecated EncryptedSharedPreferences).
 */
class SecurePrefsManager(private val context: Context) {

    private val dataStore = context.vibeFlowDataStore

    private object Keys {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val GEMINI_API_KEY_ENC = stringPreferencesKey("gemini_api_key_enc")
        val GROQ_API_KEY_ENC = stringPreferencesKey("groq_api_key_enc")
        val GEMINI_MODEL = stringPreferencesKey("gemini_model")
        val GROQ_MODEL = stringPreferencesKey("groq_model")
        val ROUTING_MODE = stringPreferencesKey("routing_mode")
        val DEFAULT_TONE = stringPreferencesKey("default_tone")
        val TARGET_LANGUAGE = stringPreferencesKey("target_language")
        val EXPLANATION_LANGUAGE = stringPreferencesKey("explanation_language")
        val PRIVACY_SHIELD = booleanPreferencesKey("privacy_shield")
        val ECO_MODE_ENABLED = booleanPreferencesKey("eco_mode_enabled")
        val BUBBLE_ENABLED = booleanPreferencesKey("bubble_enabled")
        val BUBBLE_SIZE = stringPreferencesKey("bubble_size")
        val BUBBLE_IDLE_OPACITY = floatPreferencesKey("bubble_idle_opacity")
        val BUBBLE_AUTO_HIDE_DELAY = intPreferencesKey("bubble_auto_hide_delay")
        val THEME_PREFERENCE = stringPreferencesKey("theme_preference")
        val WHITELISTED_PACKAGES = stringSetPreferencesKey("whitelisted_packages")
        val PRIVACY_BLOCKS_COUNT = intPreferencesKey("privacy_blocks_count")
    }

    val preferencesFlow: Flow<UserPreferences> = dataStore.data
        .catch { ex ->
            if (ex is IOException) emit(emptyPreferences()) else throw ex
        }
        .map { prefs ->
            UserPreferences(
                onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
                geminiApiKey = decrypt(prefs[Keys.GEMINI_API_KEY_ENC].orEmpty()),
                groqApiKey = decrypt(prefs[Keys.GROQ_API_KEY_ENC].orEmpty()),
                geminiModel = prefs[Keys.GEMINI_MODEL]?.takeIf { it.isNotBlank() }
                    ?: UserPreferences.DEFAULT_GEMINI_MODEL,
                groqModel = prefs[Keys.GROQ_MODEL]?.takeIf { it.isNotBlank() }
                    ?: UserPreferences.DEFAULT_GROQ_MODEL,
                routingMode = enumOrDefault(prefs[Keys.ROUTING_MODE], EngineRoutingMode.SMART_AUTO),
                defaultTone = enumOrDefault(prefs[Keys.DEFAULT_TONE], TranslationTone.CASUAL),
                targetLanguage = prefs[Keys.TARGET_LANGUAGE]?.takeIf { it.isNotBlank() } ?: "English",
                explanationLanguage = enumOrDefault(
                    prefs[Keys.EXPLANATION_LANGUAGE],
                    ExplanationLanguage.HINGLISH
                ),
                privacyShieldEnabled = prefs[Keys.PRIVACY_SHIELD] ?: true,
                ecoModeEnabled = prefs[Keys.ECO_MODE_ENABLED] ?: true,
                bubbleEnabled = prefs[Keys.BUBBLE_ENABLED] ?: false,
                bubbleSize = enumOrDefault(prefs[Keys.BUBBLE_SIZE], BubbleSizePreset.MEDIUM),
                bubbleIdleOpacity = (prefs[Keys.BUBBLE_IDLE_OPACITY] ?: 0.45f).coerceIn(0.25f, 0.90f),
                bubbleAutoHideDelaySec = (prefs[Keys.BUBBLE_AUTO_HIDE_DELAY] ?: 4).coerceIn(2, 10),
                themePreference = enumOrDefault(prefs[Keys.THEME_PREFERENCE], ThemePreference.DARK),
                whitelistedPackages = prefs[Keys.WHITELISTED_PACKAGES]
                    ?: UserPreferences.DEFAULT_CHAT_PACKAGES,
                privacyBlocksCount = prefs[Keys.PRIVACY_BLOCKS_COUNT] ?: 0
            )
        }

    suspend fun getSnapshot(): UserPreferences = preferencesFlow.first()

    suspend fun setOnboardingCompleted(completed: Boolean) {
        dataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    suspend fun setGeminiApiKey(rawKey: String) {
        val trimmed = rawKey.trim()
        dataStore.edit {
            it[Keys.GEMINI_API_KEY_ENC] = if (trimmed.isEmpty()) "" else encrypt(trimmed)
        }
    }

    suspend fun setGroqApiKey(rawKey: String) {
        val trimmed = rawKey.trim()
        dataStore.edit {
            it[Keys.GROQ_API_KEY_ENC] = if (trimmed.isEmpty()) "" else encrypt(trimmed)
        }
    }

    suspend fun setGeminiModel(model: String) {
        val value = model.trim().ifEmpty { UserPreferences.DEFAULT_GEMINI_MODEL }
        dataStore.edit { it[Keys.GEMINI_MODEL] = value }
    }

    suspend fun setGroqModel(model: String) {
        val value = model.trim().ifEmpty { UserPreferences.DEFAULT_GROQ_MODEL }
        dataStore.edit { it[Keys.GROQ_MODEL] = value }
    }

    suspend fun setRoutingMode(mode: EngineRoutingMode) {
        dataStore.edit { it[Keys.ROUTING_MODE] = mode.name }
    }

    suspend fun setDefaultTone(tone: TranslationTone) {
        dataStore.edit { it[Keys.DEFAULT_TONE] = tone.name }
    }

    suspend fun setTargetLanguage(language: String) {
        dataStore.edit { it[Keys.TARGET_LANGUAGE] = language.trim().ifEmpty { "English" } }
    }

    suspend fun setExplanationLanguage(language: ExplanationLanguage) {
        dataStore.edit { it[Keys.EXPLANATION_LANGUAGE] = language.name }
    }

    suspend fun setPrivacyShieldEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.PRIVACY_SHIELD] = enabled }
    }

    suspend fun setEcoModeEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.ECO_MODE_ENABLED] = enabled }
    }

    suspend fun setBubbleEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.BUBBLE_ENABLED] = enabled }
    }

    suspend fun setBubbleSize(size: BubbleSizePreset) {
        dataStore.edit { it[Keys.BUBBLE_SIZE] = size.name }
    }

    suspend fun setBubbleIdleOpacity(opacity: Float) {
        dataStore.edit { it[Keys.BUBBLE_IDLE_OPACITY] = opacity.coerceIn(0.25f, 0.90f) }
    }

    suspend fun setBubbleAutoHideDelaySec(seconds: Int) {
        dataStore.edit { it[Keys.BUBBLE_AUTO_HIDE_DELAY] = seconds.coerceIn(2, 10) }
    }

    suspend fun setThemePreference(theme: ThemePreference) {
        dataStore.edit { it[Keys.THEME_PREFERENCE] = theme.name }
    }

    suspend fun setWhitelistedPackages(packages: Set<String>) {
        dataStore.edit { it[Keys.WHITELISTED_PACKAGES] = packages }
    }

    suspend fun toggleWhitelistedPackage(packageName: String) {
        dataStore.edit { prefs ->
            val current = (prefs[Keys.WHITELISTED_PACKAGES] ?: UserPreferences.DEFAULT_CHAT_PACKAGES).toMutableSet()
            if (!current.add(packageName)) {
                current.remove(packageName)
            }
            prefs[Keys.WHITELISTED_PACKAGES] = current
        }
    }

    suspend fun incrementPrivacyBlocks() {
        dataStore.edit { prefs ->
            prefs[Keys.PRIVACY_BLOCKS_COUNT] = (prefs[Keys.PRIVACY_BLOCKS_COUNT] ?: 0) + 1
        }
    }

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    private fun encrypt(plainText: String): String {
        return try {
            val cipher = Cipher.getInstance(AES_TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
            val iv = cipher.iv
            val cipherBytes = cipher.doFinal(plainText.toByteArray(StandardCharsets.UTF_8))
            val combined = ByteArray(iv.size + cipherBytes.size)
            System.arraycopy(iv, 0, combined, 0, iv.size)
            System.arraycopy(cipherBytes, 0, combined, iv.size, cipherBytes.size)
            Base64.encodeToString(combined, Base64.NO_WRAP)
        } catch (_: Exception) {
            ""
        }
    }

    private fun decrypt(encoded: String): String {
        if (encoded.isBlank()) return ""
        return try {
            val combined = Base64.decode(encoded, Base64.NO_WRAP)
            if (combined.size <= GCM_IV_LENGTH) return ""
            val iv = combined.copyOfRange(0, GCM_IV_LENGTH)
            val cipherBytes = combined.copyOfRange(GCM_IV_LENGTH, combined.size)
            val cipher = Cipher.getInstance(AES_TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(cipherBytes), StandardCharsets.UTF_8)
        } catch (_: Exception) {
            ""
        }
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(raw: String?, fallback: T): T {
        if (raw.isNullOrBlank()) return fallback
        return try {
            enumValueOf<T>(raw)
        } catch (_: IllegalArgumentException) {
            fallback
        }
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "vibeflow_api_keys_aes_gcm"
        private const val AES_TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_IV_LENGTH = 12
        private const val GCM_TAG_BITS = 128
    }
}
