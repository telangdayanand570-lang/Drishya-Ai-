package com.example.drishya.engine

object GeminiConfig {
    const val API_BASE_URL = "https://generativelanguage.googleapis.com/v1beta"
    const val TEXT_MODEL = "gemini-3.8-flash"
    const val TTS_MODEL = "gemini-3.8-flash-tts"
    const val TTS_FALLBACK_MODEL = "gemini-3.8-flash-lite-tts"

    fun normalizeModelName(model: String): String =
        model.trim().removePrefix("models/").trim()

    fun generateContentUrl(model: String, apiKey: String): String =
        "$API_BASE_URL/models/${normalizeModelName(model)}:generateContent?key=${apiKey.trim()}"

    fun listModelsUrl(apiKey: String): String =
        "$API_BASE_URL/models?key=${apiKey.trim()}"

    fun voicesUrl(apiKey: String): String =
        "$API_BASE_URL/voices?key=${apiKey.trim()}"
}
