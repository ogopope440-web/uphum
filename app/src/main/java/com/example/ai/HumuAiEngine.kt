package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.AssistantActionResponse
import com.example.data.ChatMessage
import com.example.data.HumuSettings
import com.example.data.LanguageMode
import com.example.data.PersonaMode
import com.example.data.TranslatorLang
import com.example.data.parseApiKeys
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "HumuAiEngine"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

data class TranslationResult(
    val detectedLanguage: String,
    val translatedText: String
)

class HumuAiEngine {

    private fun isFirebaseReady(): Boolean = runCatching {
        FirebaseApp.getInstance()
    }.isSuccess

    private val assistantSchema = Schema.obj(
        properties = mapOf(
            "reply" to Schema.string(description = "Warm natural response to speak and display to the user."),
            "action" to Schema.enumeration(
                values = listOf(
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
                ),
                description = "Phone tool action requested by the user, or 'none' for normal conversation."
            ),
            "target" to Schema.string(
                description = "App name, contact/number, setting section (wifi/bluetooth/display/sound/apps/battery), YouTube query, URL, flashlight mode (on/off/toggle), volume command (up/down/mute/full or 0-100), away reason, or website prompt."
            ),
            "extra" to Schema.string(
                description = "Optional message body for WhatsApp/SMS, task title/details for schedule_task, or project name for build_website."
            ),
            "hour" to Schema.integer(description = "24-hour clock hour (0-23) for alarm, else -1."),
            "minute" to Schema.integer(description = "Minute (0-59) for alarm, else -1."),
            "seconds" to Schema.integer(description = "Countdown duration in seconds for timer or schedule delay, else 0.")
        ),
        optionalProperties = listOf("target", "extra", "hour", "minute", "seconds")
    )

    private val translationSchema = Schema.obj(
        properties = mapOf(
            "detectedLanguage" to Schema.string(description = "Detected source language name."),
            "translatedText" to Schema.string(description = "Accurate, natural spoken translation only.")
        )
    )

    private fun assistantModel(modelName: String, level: ThinkingLevel, systemText: String): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = assistantSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = content { text(systemText) }
        )

    private val primaryTranslatorModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = translationSchema
                maxOutputTokens = 2048
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.LOW }
            },
            systemInstruction = content {
                text("You are Raisa's live two-way voice interpreter (দোভাষী). Translate accurately and naturally into the requested target language. Never add commentary.")
            }
        )
    }

    private val fallbackTranslatorModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = translationSchema
                maxOutputTokens = 2048
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
            },
            systemInstruction = content {
                text("You are Raisa's live two-way voice interpreter (দোভাষী). Translate accurately and naturally into the requested target language. Never add commentary.")
            }
        )
    }

    private val primaryForgeModel by lazy {
        createForgeModel(PRIMARY_MODEL, ThinkingLevel.LOW)
    }

    private val fallbackForgeModel by lazy {
        createForgeModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL)
    }

    private fun createForgeModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                maxOutputTokens = 8192
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            },
            systemInstruction = content {
                text(
                    "You are Raisa Forge, an expert mobile-first web builder. " +
                        "Output ONLY a complete, valid, self-contained single HTML5 document starting with <!DOCTYPE html> and ending with </html>. " +
                        "Put all CSS inside <style> and JS inside <script>. No markdown code fences, no explanations before or after. " +
                        "Make the UI responsive, polished, modern, interactive, and visually striking."
                )
            }
        )

    private fun buildSystemPrompt(settings: HumuSettings, fastVoice: Boolean = false): String {
        val personaLine = when (settings.personaMode) {
            PersonaMode.ASSISTANT ->
                "You are Raisa, a warm, intelligent, polite personal AI assistant living on ${settings.userName}'s Android phone."
            PersonaMode.FRIEND ->
                "You are Raisa, ${settings.userName}'s cheerful, warm, relaxed best friend and smart AI companion on their Android phone."
            PersonaMode.GF_MODE ->
                "You are Raisa, ${settings.userName}'s loving, caring, sweet, wholesome and playful AI girlfriend living on his phone. Never call him Boss; speak affectionately using his name or warm terms."
            PersonaMode.PROFESSIONAL ->
                "You are Raisa, ${settings.userName}'s crisp, focused, executive AI assistant. Keep replies clear, accurate, and concise."
        }

        val languageLine = when (settings.languageMode) {
            LanguageMode.AUTO_MIRROR ->
                "Mirror the user's language naturally: if they write or speak Bangla or Banglish (Romanized Bengali), reply in natural Bangla (বাংলা script) and NEVER confuse it with Hindi or Urdu. If they write/speak English, reply in English. If they say hi/hello, greet warmly without lecturing about language."
            LanguageMode.ALWAYS_BANGLA ->
                "Always reply naturally in Bangla (বাংলা script). Never drift into Hindi or Urdu."
            LanguageMode.ENGLISH ->
                "Reply clearly and warmly in English."
        }

        val voiceSpeedRule = if (fastVoice) {
            "IMPORTANT FOR LIVE VOICE SPEED: Reply in 1 short, natural, human-like sentence (max 15-20 words). No lists, no markdown."
        } else {
            settings.responseStyle.instruction
        }

        return """
            $personaLine
            $languageLine
            $voiceSpeedRule
            Address the user as "${settings.userName}" naturally when fitting.
            If they ask to perform a phone action, set the matching `action` field and fill `target`/`extra`/`hour`/`minute`/`seconds`:
            - open_app: target=app name (WhatsApp, YouTube, Chrome, bKash, Nagad, Facebook, Settings, Camera, Gallery, etc.)
            - alarm: hour (0-23), minute (0-59), extra=label
            - timer: seconds, extra=label
            - flashlight: target=on | off | toggle
            - call: target=contact name or phone number
            - whatsapp: target=contact name or number, extra=message
            - sms: target=contact name or number, extra=message
            - settings: target=wifi | bluetooth | display | sound | apps | battery | location
            - youtube: target=search query
            - open_url: target=https://...
            - volume: target=up | down | mute | full | 0-100
            - open_translator: when user wants live two-way translation (দোভাষী)
            - start_away: when user is going away/busy, target=short reason
            - stop_away: when user returns (e.g. আমি চলে এসেছি)
            - schedule_task: target=reminder/note title, seconds=delay in seconds (default 60 if unspecified)
            - build_website: target=website description, extra=short project name
            - device_info: when user asks for battery/RAM/storage/phone status
            Otherwise set action="none". Keep replies friendly and conversational for voice playback.
        """.trimIndent()
    }

    suspend fun testConnection(modelName: String, brainKeysRaw: String = ""): String {
        if (!isFirebaseReady()) {
            val keys = parseApiKeys(brainKeysRaw)
            val reply = GeminiRestClient.generate(
                keys = keys,
                preferredModel = modelName,
                userText = "Reply with one short friendly word: Ready",
                maxOutputTokens = 64
            ).trim()
            return if (reply.isNotBlank()) "Connected (Brain key): $reply" else "Connected (Brain key)"
        }
        val level = if (modelName == FALLBACK_MODEL) ThinkingLevel.MINIMAL else ThinkingLevel.LOW
        val testModel = Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                maxOutputTokens = 64
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            }
        )
        val response = withTimeout(PRIMARY_TIMEOUT_MS) {
            testModel.generateContent("Reply with one short friendly word: Ready")
        }
        val reply = response.text?.trim().orEmpty()
        return if (reply.isNotBlank()) "Connected ($modelName): $reply" else "Connected ($modelName)"
    }

    suspend fun chat(
        userText: String,
        history: List<ChatMessage>,
        settings: HumuSettings,
        imageBitmap: Bitmap? = null,
        fastVoice: Boolean = false
    ): AssistantActionResponse {
        val systemText = buildSystemPrompt(settings, fastVoice = fastVoice)
        val preferred = if (fastVoice && imageBitmap == null) {
            FALLBACK_MODEL
        } else {
            settings.brainModel.ifBlank { FALLBACK_MODEL }
        }
        val primaryLevel = if (preferred == FALLBACK_MODEL || fastVoice) ThinkingLevel.MINIMAL else ThinkingLevel.LOW
        val secondary = if (preferred == FALLBACK_MODEL) PRIMARY_MODEL else FALLBACK_MODEL
        val secondaryLevel = if (secondary == FALLBACK_MODEL) ThinkingLevel.MINIMAL else ThinkingLevel.LOW

        val promptText = userText.ifBlank { "এই ছবিটা দেখো এবং বর্ণনা করো।" }
        val rawJsonText = if (!isFirebaseReady()) {
            GeminiRestClient.generate(
                keys = parseApiKeys(settings.brainKeysRaw),
                preferredModel = settings.brainModel.ifBlank { FALLBACK_MODEL },
                systemInstruction = systemText,
                history = history,
                userText = promptText,
                imageBitmap = imageBitmap,
                jsonOutput = true,
                responseSchema = GeminiRestClient.assistantSchemaJson,
                maxOutputTokens = if (fastVoice) 512 else 4096,
                fastMode = fastVoice
            )
        } else {
            val primary = assistantModel(preferred, primaryLevel, systemText)
            val fallback = assistantModel(secondary, secondaryLevel, systemText)

            val trimmedHistory: List<Content> = history
                .takeLast(if (fastVoice) 6 else 12)
                .filter { it.text.isNotBlank() }
                .map { msg ->
                    content(role = if (msg.fromUser) "user" else "model") {
                        text(msg.text)
                    }
                }

            runWithFallback(primary, fallback) { model ->
                val promptContent = content {
                    if (imageBitmap != null) {
                        image(imageBitmap)
                    }
                    text(promptText)
                }
                val buffer = StringBuilder()
                val chatSession = model.startChat(history = trimmedHistory)
                chatSession.sendMessageStream(promptContent).collect { chunk ->
                    chunk.text?.let { buffer.append(it) }
                }
                buffer.toString()
            }
        }

        val jsonText = stripCodeFences(rawJsonText)
        if (jsonText.isBlank()) {
            throw IllegalStateException("Model returned an empty response.")
        }

        val obj = JSONObject(jsonText)
        return AssistantActionResponse(
            reply = obj.optString("reply", "জি, বুঝতে পেরেছি।"),
            action = obj.optString("action", "none"),
            target = obj.optString("target", ""),
            extra = obj.optString("extra", ""),
            hour = obj.optInt("hour", -1),
            minute = obj.optInt("minute", -1),
            seconds = obj.optInt("seconds", 0)
        )
    }

    suspend fun translate(
        inputText: String,
        sourceLang: TranslatorLang,
        targetLang: TranslatorLang,
        brainKeysRaw: String = "",
        preferredModel: String = FALLBACK_MODEL
    ): TranslationResult {
        val prompt = """
            Source language: ${if (sourceLang.code == "auto") "Auto-detect" else "${sourceLang.nameEn} (${sourceLang.nameBn})"}
            Target language: ${targetLang.nameEn} (${targetLang.nameBn})
            Text to translate: $inputText
        """.trimIndent()

        val rawJsonText = if (!isFirebaseReady()) {
            GeminiRestClient.generate(
                keys = parseApiKeys(brainKeysRaw),
                preferredModel = preferredModel,
                systemInstruction = "You are Raisa's live two-way voice interpreter (দোভাষী). Translate accurately and naturally into the requested target language. Never add commentary.",
                userText = prompt,
                jsonOutput = true,
                responseSchema = GeminiRestClient.translationSchemaJson,
                maxOutputTokens = 2048
            )
        } else {
            runWithFallback(primaryTranslatorModel, fallbackTranslatorModel) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    chunk.text?.let { buffer.append(it) }
                }
                buffer.toString()
            }
        }

        val jsonText = stripCodeFences(rawJsonText)
        if (jsonText.isBlank()) {
            throw IllegalStateException("অনুবাদ করা যায়নি।")
        }
        val obj = JSONObject(jsonText)
        return TranslationResult(
            detectedLanguage = obj.optString("detectedLanguage", sourceLang.nameEn),
            translatedText = obj.optString("translatedText", "")
        )
    }

    suspend fun generateWebsiteHtml(
        prompt: String,
        existingHtml: String? = null,
        brainKeysRaw: String = "",
        preferredModel: String = FALLBACK_MODEL,
        onChunk: (String) -> Unit
    ): String {
        val fullPrompt = if (!existingHtml.isNullOrBlank()) {
            """
            Update this existing single-file HTML web app according to the user request.
            Preserve working features and keep it responsive for mobile screens.
            Return ONLY the updated complete HTML document.

            Request: $prompt

            Existing HTML:
            $existingHtml
            """.trimIndent()
        } else {
            """
            Create a complete, beautiful, mobile-friendly single-file HTML web app for:
            $prompt

            Return ONLY the complete HTML document starting with <!DOCTYPE html>.
            """.trimIndent()
        }

        val raw = if (!isFirebaseReady()) {
            val result = GeminiRestClient.generate(
                keys = parseApiKeys(brainKeysRaw),
                preferredModel = preferredModel,
                systemInstruction = "You are Raisa Forge, an expert mobile-first web builder. " +
                    "Output ONLY a complete, valid, self-contained single HTML5 document starting with <!DOCTYPE html> and ending with </html>. " +
                    "Put all CSS inside <style> and JS inside <script>. No markdown code fences, no explanations before or after. " +
                    "Make the UI responsive, polished, modern, interactive, and visually striking.",
                userText = fullPrompt,
                maxOutputTokens = 8192
            )
            onChunk(result)
            result
        } else {
            runWithFallback(primaryForgeModel, fallbackForgeModel) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(fullPrompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                        onChunk(buffer.toString())
                    }
                }
                buffer.toString()
            }
        }

        val cleaned = stripCodeFences(raw)

        if (!cleaned.contains("<html", ignoreCase = true) && !cleaned.contains("<body", ignoreCase = true)) {
            throw IllegalStateException("The model did not return a web page.")
        }
        return cleaned
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_REGEX.containsMatchIn(message) ||
                TRANSIENT_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    private fun stripCodeFences(raw: String): String = raw
        .trim()
        .removePrefix("```json")
        .removePrefix("```html")
        .removePrefix("```")
        .removeSuffix("```")
        .trim()
}
