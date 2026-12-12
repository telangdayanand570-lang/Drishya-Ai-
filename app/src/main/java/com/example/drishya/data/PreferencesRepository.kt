package com.example.drishya.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import com.example.drishya.engine.GeminiConfig
import com.example.drishya.model.AppLanguage
import com.example.drishya.model.BrandKit
import com.example.drishya.model.FreeSourcesConfig
import com.example.drishya.model.UserPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.drishyaDataStore: DataStore<Preferences> by preferencesDataStore(name = "drishya_prefs")

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val USER_NAME = stringPreferencesKey("user_name")
        val AVATAR_URI = stringPreferencesKey("avatar_uri")
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val UI_LANGUAGE = stringPreferencesKey("ui_language")
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val GEMINI_API_KEY = stringPreferencesKey("gemini_api_key")
        val GEMINI_TEXT_MODEL = stringPreferencesKey("gemini_text_model")
        val GEMINI_TTS_MODEL = stringPreferencesKey("gemini_tts_model")
        val PEXELS_API_KEY = stringPreferencesKey("pexels_api_key")
        val PIXABAY_API_KEY = stringPreferencesKey("pixabay_api_key")
        val DEFAULT_VOICE_ID = stringPreferencesKey("default_voice_id")
        val VOICE_SPEED = floatPreferencesKey("voice_speed")
        val BRAND_LOGO_URI = stringPreferencesKey("brand_logo_uri")
        val BRAND_PRIMARY_HEX = stringPreferencesKey("brand_primary_hex")
        val BRAND_ACCENT_HEX = stringPreferencesKey("brand_accent_hex")
        val BRAND_FONT = stringPreferencesKey("brand_font")
        val BRAND_WATERMARK = booleanPreferencesKey("brand_watermark")
        val ENABLE_OPENVERSE = booleanPreferencesKey("enable_openverse")
        val ENABLE_WIKIMEDIA = booleanPreferencesKey("enable_wikimedia")
        val ENABLE_NASA = booleanPreferencesKey("enable_nasa")
        val ENABLE_ARCHIVE = booleanPreferencesKey("enable_internet_archive")
        val ENABLE_POLLINATIONS = booleanPreferencesKey("enable_pollinations")
    }

    val preferencesFlow: Flow<UserPreferences> = context.drishyaDataStore.data
        .catch { e ->
            if (e is IOException) emit(emptyPreferences()) else throw e
        }
        .map { p ->
            UserPreferences(
                userName = p[Keys.USER_NAME] ?: "",
                avatarUri = p[Keys.AVATAR_URI]?.ifBlank { null },
                hasCompletedOnboarding = p[Keys.ONBOARDING_DONE] ?: false,
                uiLanguage = AppLanguage.fromCode(p[Keys.UI_LANGUAGE]),
                darkTheme = p[Keys.DARK_THEME] ?: false,
                geminiApiKey = p[Keys.GEMINI_API_KEY] ?: "",
                geminiTextModel = p[Keys.GEMINI_TEXT_MODEL]?.takeIf { it.isNotBlank() } ?: GeminiConfig.TEXT_MODEL,
                geminiTtsModel = p[Keys.GEMINI_TTS_MODEL]?.takeIf { it.isNotBlank() } ?: GeminiConfig.TTS_MODEL,
                pexelsApiKey = p[Keys.PEXELS_API_KEY] ?: "",
                pixabayApiKey = p[Keys.PIXABAY_API_KEY] ?: "",
                defaultVoiceId = p[Keys.DEFAULT_VOICE_ID] ?: "Charon",
                voiceSpeed = p[Keys.VOICE_SPEED] ?: 1.0f,
                brandKit = BrandKit(
                    logoUri = p[Keys.BRAND_LOGO_URI]?.ifBlank { null },
                    primaryColorHex = p[Keys.BRAND_PRIMARY_HEX] ?: "#E0284F",
                    accentColorHex = p[Keys.BRAND_ACCENT_HEX] ?: "#FFD60A",
                    fontName = p[Keys.BRAND_FONT] ?: "Poppins",
                    watermarkEnabled = p[Keys.BRAND_WATERMARK] ?: true
                ),
                freeSources = FreeSourcesConfig(
                    enableOpenverse = p[Keys.ENABLE_OPENVERSE] ?: true,
                    enableWikimedia = p[Keys.ENABLE_WIKIMEDIA] ?: true,
                    enableNasa = p[Keys.ENABLE_NASA] ?: true,
                    enableInternetArchive = p[Keys.ENABLE_ARCHIVE] ?: true,
                    enablePollinations = p[Keys.ENABLE_POLLINATIONS] ?: true
                )
            )
        }

    suspend fun saveUserName(name: String) {
        context.drishyaDataStore.edit { it[Keys.USER_NAME] = name.trim() }
    }

    suspend fun saveAvatarUri(uri: String?) {
        context.drishyaDataStore.edit { it[Keys.AVATAR_URI] = uri ?: "" }
    }

    suspend fun completeOnboarding() {
        context.drishyaDataStore.edit { it[Keys.ONBOARDING_DONE] = true }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.drishyaDataStore.edit { it[Keys.UI_LANGUAGE] = language.code }
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.drishyaDataStore.edit { it[Keys.DARK_THEME] = enabled }
    }

    suspend fun saveApiKeys(gemini: String, pexels: String, pixabay: String) {
        context.drishyaDataStore.edit {
            it[Keys.GEMINI_API_KEY] = gemini.trim()
            it[Keys.PEXELS_API_KEY] = pexels.trim()
            it[Keys.PIXABAY_API_KEY] = pixabay.trim()
        }
    }

    suspend fun saveVoicePreferences(voiceId: String, speed: Float) {
        context.drishyaDataStore.edit {
            it[Keys.DEFAULT_VOICE_ID] = voiceId
            it[Keys.VOICE_SPEED] = speed.coerceIn(0.6f, 1.6f)
        }
    }

    suspend fun saveBrandKit(brandKit: BrandKit) {
        context.drishyaDataStore.edit {
            it[Keys.BRAND_LOGO_URI] = brandKit.logoUri ?: ""
            it[Keys.BRAND_PRIMARY_HEX] = brandKit.primaryColorHex
            it[Keys.BRAND_ACCENT_HEX] = brandKit.accentColorHex
            it[Keys.BRAND_FONT] = brandKit.fontName
            it[Keys.BRAND_WATERMARK] = brandKit.watermarkEnabled
        }
    }

    suspend fun saveGeminiModels(textModel: String, ttsModel: String) {
        context.drishyaDataStore.edit {
            it[Keys.GEMINI_TEXT_MODEL] = GeminiConfig.normalizeModelName(textModel).ifBlank { GeminiConfig.TEXT_MODEL }
            it[Keys.GEMINI_TTS_MODEL] = GeminiConfig.normalizeModelName(ttsModel).ifBlank { GeminiConfig.TTS_MODEL }
        }
    }

    suspend fun resetGeminiModels() {
        saveGeminiModels(GeminiConfig.TEXT_MODEL, GeminiConfig.TTS_MODEL)
    }

    suspend fun saveFreeSources(config: FreeSourcesConfig) {
        context.drishyaDataStore.edit {
            it[Keys.ENABLE_OPENVERSE] = config.enableOpenverse
            it[Keys.ENABLE_WIKIMEDIA] = config.enableWikimedia
            it[Keys.ENABLE_NASA] = config.enableNasa
            it[Keys.ENABLE_ARCHIVE] = config.enableInternetArchive
            it[Keys.ENABLE_POLLINATIONS] = config.enablePollinations
        }
    }
}
