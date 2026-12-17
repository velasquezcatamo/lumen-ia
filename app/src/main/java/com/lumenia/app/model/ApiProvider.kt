package com.lumenia.app.model

enum class ApiProvider(
    val displayName: String,
    val defaultBaseUrl: String,
    val defaultModel: String,
    val defaultModels: List<String>,
    val keyHint: String,
    val keyUrl: String
) {
    GEMINI(
        displayName = "Google Gemini",
        defaultBaseUrl = "https://generativelanguage.googleapis.com",
        defaultModel = "gemini-1.5-flash",
        defaultModels = listOf(
            "gemini-1.5-flash",
            "gemini-1.5-pro",
            "gemini-2.0-flash-exp",
            "gemini-2.5-flash"
        ),
        keyHint = "AIzaSy...",
        keyUrl = "https://aistudio.google.com/app/apikey"
    ),
    OPENAI(
        displayName = "OpenAI",
        defaultBaseUrl = "https://api.openai.com/v1",
        defaultModel = "gpt-4o-mini",
        defaultModels = listOf(
            "gpt-4o-mini",
            "gpt-4o",
            "gpt-3.5-turbo"
        ),
        keyHint = "sk-proj-...",
        keyUrl = "https://platform.openai.com/api-keys"
    ),
    GROQ(
        displayName = "Groq (Ultra Rápido)",
        defaultBaseUrl = "https://api.groq.com/openai/v1",
        defaultModel = "llama-3.3-70b-versatile",
        defaultModels = listOf(
            "llama-3.3-70b-versatile",
            "llama-3.1-8b-instant",
            "mixtral-8x7b-32768"
        ),
        keyHint = "gsk_...",
        keyUrl = "https://console.groq.com/keys"
    ),
    ANTHROPIC(
        displayName = "Anthropic Claude",
        defaultBaseUrl = "https://api.anthropic.com/v1",
        defaultModel = "claude-3-5-haiku-20241022",
        defaultModels = listOf(
            "claude-3-5-haiku-20241022",
            "claude-3-5-sonnet-20241022"
        ),
        keyHint = "sk-ant-...",
        keyUrl = "https://console.anthropic.com/settings/keys"
    ),
    CUSTOM(
        displayName = "OpenAI Compatible / Custom",
        defaultBaseUrl = "https://openrouter.ai/api/v1",
        defaultModel = "meta-llama/llama-3.2-3b-instruct:free",
        defaultModels = listOf(
            "meta-llama/llama-3.2-3b-instruct:free",
            "mistralai/mistral-7b-instruct:free"
        ),
        keyHint = "sk-or-...",
        keyUrl = "https://openrouter.ai/keys"
    );

    companion object {
        fun fromString(value: String): ApiProvider {
            return entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: GEMINI
        }
    }
}
