package com.vibeflow.translator.di

import android.content.Context
import android.util.Log
import com.vibeflow.translator.BuildConfig
import com.vibeflow.translator.data.local.AppDatabase
import com.vibeflow.translator.data.local.SecurePrefsManager
import com.vibeflow.translator.data.remote.DualAiEngine
import com.vibeflow.translator.data.remote.GeminiApiService
import com.vibeflow.translator.data.remote.GroqApiService
import com.vibeflow.translator.data.repository.InstalledAppsRepository
import com.vibeflow.translator.domain.TranslationRepository
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit

class AppContainer(context: Context) {

    private val appContext = context.applicationContext

    @OptIn(ExperimentalSerializationApi::class)
    val json: Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
        explicitNulls = false
        encodeDefaults = true
    }

    private val okHttpClient: OkHttpClient by lazy {
        val builder = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(10, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)

        if (BuildConfig.DEBUG) {
            val logging = HttpLoggingInterceptor { message ->
                // Redact Gemini query API key so keys never appear in Logcat.
                val sanitized = message.replace(Regex("key=[^&\\s]+"), "key=REDACTED")
                Log.d("VibeFlowHttp", sanitized)
            }.apply {
                level = HttpLoggingInterceptor.Level.BASIC
                redactHeader("Authorization")
            }
            builder.addInterceptor(logging)
        }
        builder.build()
    }

    private val contentType = "application/json".toMediaType()

    val geminiApiService: GeminiApiService by lazy {
        Retrofit.Builder()
            .baseUrl(GEMINI_BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(json.asConverterFactory(contentType))
            .build()
            .create(GeminiApiService::class.java)
    }

    val groqApiService: GroqApiService by lazy {
        Retrofit.Builder()
            .baseUrl(GROQ_BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(json.asConverterFactory(contentType))
            .build()
            .create(GroqApiService::class.java)
    }

    val database: AppDatabase by lazy { AppDatabase.create(appContext) }

    val securePrefsManager: SecurePrefsManager by lazy { SecurePrefsManager(appContext) }

    val dualAiEngine: DualAiEngine by lazy {
        DualAiEngine(
            geminiApi = geminiApiService,
            groqApi = groqApiService,
            json = json
        )
    }

    val translationRepository: TranslationRepository by lazy {
        TranslationRepository(
            dao = database.translationDao(),
            prefsManager = securePrefsManager,
            dualAiEngine = dualAiEngine
        )
    }

    val installedAppsRepository: InstalledAppsRepository by lazy {
        InstalledAppsRepository(appContext)
    }

    companion object {
        private const val GEMINI_BASE_URL = "https://generativelanguage.googleapis.com/"
        private const val GROQ_BASE_URL = "https://api.groq.com/"
    }
}
