package com.example.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

data class KeyTestResult(
    val success: Boolean,
    val message: String
)

object KeyTester {

    suspend fun testGeminiBrainKey(apiKey: String): KeyTestResult = withContext(Dispatchers.IO) {
        val clean = apiKey.trim()
        if (clean.isEmpty()) {
            return@withContext KeyTestResult(false, "Please enter a Gemini Brain key first.")
        }
        var conn: HttpURLConnection? = null
        try {
            val url = URL("https://generativelanguage.googleapis.com/v1beta/models?pageSize=5")
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 10_000
                setRequestProperty("x-goog-api-key", clean)
                setRequestProperty("User-Agent", "RaisaAssistant/1.0")
            }
            val code = conn.responseCode
            when (code) {
                in 200..299 -> KeyTestResult(true, "Brain key verified and ready.")
                400, 401, 403 -> KeyTestResult(false, "Brain key rejected (HTTP $code). Check your key.")
                429 -> KeyTestResult(false, "Brain key is rate-limited (HTTP 429).")
                else -> KeyTestResult(false, "Brain check returned HTTP $code.")
            }
        } catch (e: Exception) {
            KeyTestResult(false, "Network error: ${e.localizedMessage ?: "check internet"}")
        } finally {
            conn?.disconnect()
        }
    }

    suspend fun testGroqVoiceKey(apiKey: String): KeyTestResult = withContext(Dispatchers.IO) {
        val clean = apiKey.trim()
        if (clean.isEmpty()) {
            return@withContext KeyTestResult(false, "Please enter a Voice key first.")
        }
        var conn: HttpURLConnection? = null
        try {
            val url = URL("https://api.groq.com/openai/v1/models")
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 10_000
                setRequestProperty("Authorization", "Bearer $clean")
                setRequestProperty("User-Agent", "RaisaAssistant/1.0")
            }
            val code = conn.responseCode
            when (code) {
                in 200..299 -> KeyTestResult(true, "Voice key verified and ready.")
                401, 403 -> KeyTestResult(false, "Voice key rejected (HTTP $code). Check your key.")
                429 -> KeyTestResult(false, "Voice service is busy (rate limit).")
                else -> KeyTestResult(false, "Voice check returned HTTP $code.")
            }
        } catch (e: Exception) {
            KeyTestResult(false, "Network error: ${e.localizedMessage ?: "check internet"}")
        } finally {
            conn?.disconnect()
        }
    }
}
