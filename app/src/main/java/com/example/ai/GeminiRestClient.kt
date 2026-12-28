package com.example.ai

import android.graphics.Bitmap
import android.util.Base64
import android.util.Log
import com.example.data.ChatMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.Collections

private const val TAG = "GeminiRestClient"
private const val GEMINI_API_BASE = "https://generativelanguage.googleapis.com/v1beta/models"

/**
 * High-speed fallback REST client used when FirebaseApp is not initialized (e.g., an APK built
 * on GitHub without google-services.json). Caches the fastest working model, disables thinking
 * overhead for instant voice responses, rotates user-saved Brain keys, and skips 404 aliases.
 */
object GeminiRestClient {

    @Volatile
    private var nextKeyIndex = 0

    @Volatile
    private var cachedWorkingModel: String? = null

    private val unavailableModels: MutableSet<String> = Collections.synchronizedSet(mutableSetOf())

    val assistantSchemaJson: JSONObject
        get() = JSONObject().apply {
            put("type", "OBJECT")
            put("properties", JSONObject().apply {
                put("reply", JSONObject().put("type", "STRING"))
                put("action", JSONObject().apply {
                    put("type", "STRING")
                    put("enum", JSONArray(listOf(
                        "none",
                        "open_app",
                        "alarm",
                        "timer",
                        "flashlight",
                        "call",
                        "whatsapp",
                        "sms",
                        "settings",
                        "youtube",
                        "open_url",
                        "volume",
                        "open_translator",
                        "start_away",
                        "stop_away",
                        "schedule_task",
                        "build_website",
                        "device_info"
                    )))
                })
                put("target", JSONObject().put("type", "STRING"))
                put("extra", JSONObject().put("type", "STRING"))
                put("hour", JSONObject().put("type", "INTEGER"))
                put("minute", JSONObject().put("type", "INTEGER"))
                put("seconds", JSONObject().put("type", "INTEGER"))
            })
            put("required", JSONArray(listOf("reply", "action")))
        }

    val translationSchemaJson: JSONObject
        get() = JSONObject().apply {
            put("type", "OBJECT")
            put("properties", JSONObject().apply {
                put("detectedLanguage", JSONObject().put("type", "STRING"))
                put("translatedText", JSONObject().put("type", "STRING"))
            })
            put("required", JSONArray(listOf("detectedLanguage", "translatedText")))
        }

    suspend fun generate(
        keys: List<String>,
        preferredModel: String,
        systemInstruction: String? = null,
        history: List<ChatMessage> = emptyList(),
        userText: String,
        imageBitmap: Bitmap? = null,
        jsonOutput: Boolean = false,
        responseSchema: JSONObject? = null,
        maxOutputTokens: Int = 4096,
        fastMode: Boolean = false
    ): String = withContext(Dispatchers.IO) {
        if (keys.isEmpty()) {
            throw IllegalStateException(
                "রাইসার সাথে কথা বলতে Settings → CONNECTIONS থেকে তোমার Brain key (Gemini API key) সেভ করো।"
            )
        }

        val modelsToTry = buildList {
            // 1. Always try the fastest model that already succeeded in this session
            cachedWorkingModel?.let { add(it) }
            // 2. For voice / fast turns, prefer ultra-low-latency public REST models first
            if (fastMode) {
                add("gemini-2.5-flash-lite")
                add("gemini-2.5-flash")
                add("gemini-2.0-flash")
                if (preferredModel.isNotBlank()) add(preferredModel)
            } else {
                // Avoid wasting an HTTP 404 round-trip on Firebase-only model aliases
                if (preferredModel.isNotBlank() && isKnownPublicRestModel(preferredModel)) {
                    add(preferredModel)
                }
                add("gemini-2.5-flash-lite")
                add("gemini-2.5-flash")
                add("gemini-2.0-flash")
                if (preferredModel.isNotBlank() && !isKnownPublicRestModel(preferredModel)) {
                    add(preferredModel)
                }
            }
        }.distinct().filterNot { it in unavailableModels }.ifEmpty {
            listOf("gemini-2.5-flash-lite", "gemini-2.5-flash", "gemini-2.0-flash")
        }

        val historyLimit = if (fastMode) 6 else 10
        val contentsArray = JSONArray().apply {
            history.takeLast(historyLimit)
                .filter { it.text.isNotBlank() }
                .forEach { msg ->
                    put(JSONObject().apply {
                        put("role", if (msg.fromUser) "user" else "model")
                        put("parts", JSONArray().put(JSONObject().put("text", msg.text)))
                    })
                }
            val userParts = JSONArray().apply {
                if (imageBitmap != null) {
                    val baos = ByteArrayOutputStream()
                    imageBitmap.compress(Bitmap.CompressFormat.JPEG, 82, baos)
                    val b64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
                    put(JSONObject().apply {
                        put("inline_data", JSONObject().apply {
                            put("mime_type", "image/jpeg")
                            put("data", b64)
                        })
                    })
                }
                put(JSONObject().put("text", userText))
            }
            put(JSONObject().apply {
                put("role", "user")
                put("parts", userParts)
            })
        }

        val startIndex = synchronized(this@GeminiRestClient) { nextKeyIndex % keys.size }
        var lastError: String? = null

        for (model in modelsToTry) {
            var disableThinking = model.startsWith("gemini-2.5")
            for (attempt in keys.indices) {
                val keyIdx = (startIndex + attempt) % keys.size
                val apiKey = keys[keyIdx]
                var retryWithoutThinking = false

                do {
                    retryWithoutThinking = false
                    val payload = buildPayload(
                        contentsArray = contentsArray,
                        systemInstruction = systemInstruction,
                        jsonOutput = jsonOutput,
                        responseSchema = responseSchema,
                        maxOutputTokens = if (fastMode) minOf(maxOutputTokens, 768) else maxOutputTokens,
                        disableThinking = disableThinking
                    )

                    var conn: HttpURLConnection? = null
                    try {
                        val url = URL("$GEMINI_API_BASE/$model:generateContent")
                        conn = (url.openConnection() as HttpURLConnection).apply {
                            requestMethod = "POST"
                            connectTimeout = if (fastMode) 7_000 else 12_000
                            readTimeout = if (fastMode) 16_000 else 30_000
                            doOutput = true
                            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                            setRequestProperty("x-goog-api-key", apiKey)
                            setRequestProperty("User-Agent", "RaisaAssistant/1.0")
                        }
                        conn.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }

                        val code = conn.responseCode
                        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                        val responseText = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()

                        if (code in 200..299) {
                            synchronized(this@GeminiRestClient) { nextKeyIndex = (keyIdx + 1) % keys.size }
                            val text = extractText(responseText)
                            if (text.isNotBlank()) {
                                cachedWorkingModel = model
                                return@withContext text
                            }
                            lastError = "Model $model returned an empty response."
                            break
                        }

                        val errorMsg = extractErrorMessage(responseText, code)
                        Log.w(TAG, "Model=$model key#${keyIdx + 1} HTTP $code: $errorMsg")
                        lastError = errorMsg

                        // If model rejects thinkingConfig, retry immediately without it
                        if (code == 400 && disableThinking && errorMsg.contains("thinking", ignoreCase = true)) {
                            disableThinking = false
                            retryWithoutThinking = true
                            continue
                        }

                        // Rotate key on rate limit / quota / server error
                        if (code == 429 || code == 503 || code == 504 || code == 500) {
                            break
                        }
                        // Cache 404 / unsupported model alias so future requests stay instant
                        if (code == 404 || (code == 400 && errorMsg.contains("model", ignoreCase = true))) {
                            unavailableModels.add(model)
                            return@withContext tryNextModelOrFail(
                                keys = keys,
                                remaining = modelsToTry.drop(modelsToTry.indexOf(model) + 1),
                                contentsArray = contentsArray,
                                systemInstruction = systemInstruction,
                                jsonOutput = jsonOutput,
                                responseSchema = responseSchema,
                                maxOutputTokens = maxOutputTokens,
                                fastMode = fastMode,
                                fallbackError = errorMsg
                            )
                        }
                        if ((code == 401 || code == 403 || code == 400) && attempt < keys.lastIndex) {
                            break
                        }
                        throw IllegalStateException(errorMsg)
                    } catch (e: IllegalStateException) {
                        if (attempt == keys.lastIndex && model == modelsToTry.last()) throw e
                        lastError = e.message
                    } catch (e: Exception) {
                        lastError = "নেটওয়ার্ক সমস্যা: ${e.localizedMessage ?: "ইন্টারনেট চেক করো"}"
                        Log.w(TAG, "REST call failed for model=$model key#${keyIdx + 1}", e)
                    } finally {
                        conn?.disconnect()
                    }
                } while (retryWithoutThinking)
            }
        }

        throw IllegalStateException(lastError ?: "AI থেকে উত্তর পাওয়া যায়নি।")
    }

    private fun tryNextModelOrFail(
        keys: List<String>,
        remaining: List<String>,
        contentsArray: JSONArray,
        systemInstruction: String?,
        jsonOutput: Boolean,
        responseSchema: JSONObject?,
        maxOutputTokens: Int,
        fastMode: Boolean,
        fallbackError: String
    ): String {
        val startIndex = synchronized(this) { nextKeyIndex % keys.size }
        var lastError = fallbackError
        for (model in remaining) {
            if (model in unavailableModels) continue
            var disableThinking = model.startsWith("gemini-2.5")
            for (attempt in keys.indices) {
                val keyIdx = (startIndex + attempt) % keys.size
                val apiKey = keys[keyIdx]
                var retryWithoutThinking: Boolean
                do {
                    retryWithoutThinking = false
                    val payload = buildPayload(
                        contentsArray = contentsArray,
                        systemInstruction = systemInstruction,
                        jsonOutput = jsonOutput,
                        responseSchema = responseSchema,
                        maxOutputTokens = if (fastMode) minOf(maxOutputTokens, 768) else maxOutputTokens,
                        disableThinking = disableThinking
                    )
                    var conn: HttpURLConnection? = null
                    try {
                        conn = (URL("$GEMINI_API_BASE/$model:generateContent").openConnection() as HttpURLConnection).apply {
                            requestMethod = "POST"
                            connectTimeout = if (fastMode) 7_000 else 12_000
                            readTimeout = if (fastMode) 16_000 else 30_000
                            doOutput = true
                            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                            setRequestProperty("x-goog-api-key", apiKey)
                            setRequestProperty("User-Agent", "RaisaAssistant/1.0")
                        }
                        conn.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
                        val code = conn.responseCode
                        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                        val responseText = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                        if (code in 200..299) {
                            synchronized(this) { nextKeyIndex = (keyIdx + 1) % keys.size }
                            val text = extractText(responseText)
                            if (text.isNotBlank()) {
                                cachedWorkingModel = model
                                return text
                            }
                            break
                        }
                        val errorMsg = extractErrorMessage(responseText, code)
                        lastError = errorMsg
                        if (code == 400 && disableThinking && errorMsg.contains("thinking", ignoreCase = true)) {
                            disableThinking = false
                            retryWithoutThinking = true
                            continue
                        }
                        if (code == 404) {
                            unavailableModels.add(model)
                            break
                        }
                    } catch (e: Exception) {
                        lastError = "নেটওয়ার্ক সমস্যা: ${e.localizedMessage ?: "ইন্টারনেট চেক করো"}"
                    } finally {
                        conn?.disconnect()
                    }
                } while (retryWithoutThinking)
                if (model in unavailableModels) break
            }
        }
        throw IllegalStateException(lastError)
    }

    private fun isKnownPublicRestModel(name: String): Boolean {
        val lower = name.lowercase()
        return lower.startsWith("gemini-2.5-") || lower.startsWith("gemini-2.0-") || lower.startsWith("gemini-1.5-")
    }

    private fun buildPayload(
        contentsArray: JSONArray,
        systemInstruction: String?,
        jsonOutput: Boolean,
        responseSchema: JSONObject?,
        maxOutputTokens: Int,
        disableThinking: Boolean
    ): String {
        val bodyJson = JSONObject().apply {
            put("contents", contentsArray)
            if (!systemInstruction.isNullOrBlank()) {
                put("system_instruction", JSONObject().apply {
                    put("parts", JSONArray().put(JSONObject().put("text", systemInstruction)))
                })
            }
            put("generationConfig", JSONObject().apply {
                put("maxOutputTokens", maxOutputTokens)
                if (disableThinking) {
                    put("thinkingConfig", JSONObject().put("thinkingBudget", 0))
                }
                if (jsonOutput) {
                    put("responseMimeType", "application/json")
                    if (responseSchema != null) {
                        put("responseSchema", responseSchema)
                    }
                }
            })
        }
        return bodyJson.toString()
    }

    private fun extractText(rawJson: String): String {
        val root = JSONObject(rawJson)
        val candidates = root.optJSONArray("candidates") ?: return ""
        if (candidates.length() == 0) return ""
        val parts = candidates.getJSONObject(0)
            .optJSONObject("content")
            ?.optJSONArray("parts") ?: return ""
        val sb = StringBuilder()
        for (i in 0 until parts.length()) {
            val part = parts.optJSONObject(i) ?: continue
            val text = part.optString("text", "")
            if (text.isNotEmpty()) sb.append(text)
        }
        return sb.toString().trim()
    }

    private fun extractErrorMessage(rawJson: String, httpCode: Int): String {
        val apiMsg = runCatching {
            JSONObject(rawJson).optJSONObject("error")?.optString("message", "").orEmpty()
        }.getOrDefault("")
        return when {
            httpCode == 401 || httpCode == 403 ->
                "Brain key কাজ করছে না (HTTP $httpCode)। Settings থেকে সঠিক Gemini API key চেক করো।"
            httpCode == 429 ->
                "API লিমিট শেষ হয়েছে (HTTP 429)। কিছুক্ষণ পরে আবার চেষ্টা করো বা আরেকটি key যোগ করো।"
            apiMsg.isNotBlank() -> apiMsg
            else -> "AI সার্ভার এরর (HTTP $httpCode)"
        }
    }
}
