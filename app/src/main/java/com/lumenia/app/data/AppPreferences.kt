package com.lumenia.app.data

import android.content.Context
import android.content.SharedPreferences
import com.lumenia.app.model.ApiProvider

class AppPreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var currentProvider: ApiProvider
        get() {
            val raw = prefs.getString(KEY_CURRENT_PROVIDER, ApiProvider.GEMINI.name) ?: ApiProvider.GEMINI.name
            return ApiProvider.fromString(raw)
        }
        set(value) = prefs.edit().putString(KEY_CURRENT_PROVIDER, value.name).apply()

    fun getApiKey(provider: ApiProvider): String {
        return prefs.getString(KEY_API_KEY_PREFIX + provider.name, "") ?: ""
    }

    fun setApiKey(provider: ApiProvider, key: String) {
        prefs.edit().putString(KEY_API_KEY_PREFIX + provider.name, key.trim()).apply()
    }

    fun getSelectedModel(provider: ApiProvider): String {
        val saved = prefs.getString(KEY_MODEL_PREFIX + provider.name, null)
        return if (!saved.isNullOrBlank()) saved else provider.defaultModel
    }

    fun setSelectedModel(provider: ApiProvider, model: String) {
        prefs.edit().putString(KEY_MODEL_PREFIX + provider.name, model.trim()).apply()
    }

    fun getBaseUrl(provider: ApiProvider): String {
        val custom = prefs.getString(KEY_BASE_URL_PREFIX + provider.name, null)
        return if (!custom.isNullOrBlank()) custom else provider.defaultBaseUrl
    }

    fun setBaseUrl(provider: ApiProvider, url: String) {
        prefs.edit().putString(KEY_BASE_URL_PREFIX + provider.name, url.trim()).apply()
    }

    var defaultSystemPrompt: String
        get() = prefs.getString(
            KEY_SYSTEM_PROMPT,
            "Eres un asistente de inteligencia artificial útil, directo, conciso y amable. Responde en español de manera clara utilizando formato Markdown cuando sea adecuado."
        ) ?: ""
        set(value) = prefs.edit().putString(KEY_SYSTEM_PROMPT, value).apply()

    var temperature: Float
        get() = prefs.getFloat(KEY_TEMPERATURE, 0.7f)
        set(value) = prefs.edit().putFloat(KEY_TEMPERATURE, value).apply()

    var darkMode: Int // 0: System, 1: Light, 2: Dark
        get() = prefs.getInt(KEY_DARK_MODE, 0)
        set(value) = prefs.edit().putInt(KEY_DARK_MODE, value).apply()

    companion object {
        private const val PREFS_NAME = "lumen_ia_preferences"
        private const val KEY_CURRENT_PROVIDER = "current_provider"
        private const val KEY_API_KEY_PREFIX = "api_key_"
        private const val KEY_MODEL_PREFIX = "model_"
        private const val KEY_BASE_URL_PREFIX = "base_url_"
        private const val KEY_SYSTEM_PROMPT = "system_prompt"
        private const val KEY_TEMPERATURE = "temperature"
        private const val KEY_DARK_MODE = "dark_mode"
    }
}
