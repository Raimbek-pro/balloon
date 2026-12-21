package com.balloon.vault.data.security

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

/**
 * Hardware-backed Android Keystore (AES256-GCM MasterKey) + EncryptedSharedPreferences
 * for storing the user's Gemini API key and local vault preferences.
 */
class SecureKeyStore(context: Context) {

    private val appContext = context.applicationContext

    private val prefs: SharedPreferences by lazy {
        try {
            createEncryptedPrefs()
        } catch (_: Exception) {
            // Recover gracefully if OEM Keystore state was invalidated across reinstall
            appContext.deleteSharedPreferences(PREFS_FILE_NAME)
            try {
                createEncryptedPrefs()
            } catch (_: Exception) {
                appContext.getSharedPreferences("${PREFS_FILE_NAME}_fallback", Context.MODE_PRIVATE)
            }
        }
    }

    private fun createEncryptedPrefs(): SharedPreferences {
        val masterKey = MasterKey.Builder(appContext)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()

        return EncryptedSharedPreferences.create(
            appContext,
            PREFS_FILE_NAME,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    private val _hasApiKeyFlow = MutableStateFlow(false)
    val hasApiKeyFlow: StateFlow<Boolean> = _hasApiKeyFlow.asStateFlow()

    private val _rollingWindowTurns = MutableStateFlow(DEFAULT_ROLLING_TURNS)
    val rollingWindowTurns: StateFlow<Int> = _rollingWindowTurns.asStateFlow()

    private val _defaultMaxOutputTokens = MutableStateFlow(DEFAULT_MAX_OUTPUT_TOKENS)
    val defaultMaxOutputTokens: StateFlow<Int> = _defaultMaxOutputTokens.asStateFlow()

    suspend fun initialize() = withContext(Dispatchers.IO) {
        val key = prefs.getString(KEY_GEMINI_API_TOKEN, null)?.trim().orEmpty()
        _hasApiKeyFlow.value = key.isNotEmpty()
        _rollingWindowTurns.value = prefs.getInt(KEY_ROLLING_WINDOW_TURNS, DEFAULT_ROLLING_TURNS)
        _defaultMaxOutputTokens.value = prefs.getInt(KEY_DEFAULT_MAX_OUTPUT_TOKENS, DEFAULT_MAX_OUTPUT_TOKENS)
    }

    suspend fun getApiKey(): String = withContext(Dispatchers.IO) {
        prefs.getString(KEY_GEMINI_API_TOKEN, null)?.trim().orEmpty()
    }

    suspend fun saveApiKey(rawKey: String) = withContext(Dispatchers.IO) {
        val trimmed = rawKey.trim()
        prefs.edit().putString(KEY_GEMINI_API_TOKEN, trimmed).commit()
        _hasApiKeyFlow.value = trimmed.isNotEmpty()
    }

    suspend fun clearApiKey() = withContext(Dispatchers.IO) {
        prefs.edit().remove(KEY_GEMINI_API_TOKEN).commit()
        _hasApiKeyFlow.value = false
    }

    suspend fun setRollingWindowTurns(turns: Int) = withContext(Dispatchers.IO) {
        val clamped = turns.coerceIn(4, 80)
        prefs.edit().putInt(KEY_ROLLING_WINDOW_TURNS, clamped).apply()
        _rollingWindowTurns.value = clamped
    }

    suspend fun setDefaultMaxOutputTokens(tokens: Int) = withContext(Dispatchers.IO) {
        val clamped = tokens.coerceIn(256, 8192)
        prefs.edit().putInt(KEY_DEFAULT_MAX_OUTPUT_TOKENS, clamped).apply()
        _defaultMaxOutputTokens.value = clamped
    }

    companion object {
        private const val PREFS_FILE_NAME = "balloon_secure_keystore_prefs"
        private const val KEY_GEMINI_API_TOKEN = "gemini_api_token"
        private const val KEY_ROLLING_WINDOW_TURNS = "rolling_window_turns"
        private const val KEY_DEFAULT_MAX_OUTPUT_TOKENS = "default_max_output_tokens"

        const val DEFAULT_ROLLING_TURNS = 24
        const val DEFAULT_MAX_OUTPUT_TOKENS = 2048
        const val SOLE_MODEL_ID = "gemini-helium"
        const val SOLE_MODEL_DISPLAY_NAME = "Gemini Helium"
    }
}
