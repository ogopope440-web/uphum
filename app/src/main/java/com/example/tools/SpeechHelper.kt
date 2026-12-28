package com.example.tools

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import com.example.ai.GeminiTtsClient
import com.example.data.parseApiKeys
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.UUID

class SpeechHelper(private val context: Context) {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val speechScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var recognizer: SpeechRecognizer? = null
    private var neuralSpeakJob: Job? = null
    private var manuallyStopped = false
    private var listenGeneration = 0L

    var onSpeakingChanged: ((Boolean) -> Unit)? = null
    var onSpeechCompleted: (() -> Unit)? = null

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            ttsReady = status == TextToSpeech.SUCCESS
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    mainHandler.post { onSpeakingChanged?.invoke(true) }
                }

                override fun onDone(utteranceId: String?) {
                    mainHandler.post {
                        onSpeakingChanged?.invoke(false)
                        if (!manuallyStopped) onSpeechCompleted?.invoke()
                    }
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    mainHandler.post {
                        onSpeakingChanged?.invoke(false)
                        if (!manuallyStopped) onSpeechCompleted?.invoke()
                    }
                }
            })
        }
    }

    fun speak(
        text: String,
        localeTag: String? = null,
        volume: Float = 1.0f,
        speed: Float = 1.0f,
        voiceLabel: String = "Aoede - Breezy Female",
        brainKeysRaw: String = "",
        liveVoiceModel: String = "Auto - Natural Female (Gemini TTS)",
        forceNeuralPreview: Boolean = false
    ) {
        if (text.isBlank()) {
            mainHandler.post { onSpeechCompleted?.invoke() }
            return
        }
        stopSpeaking(notifyComplete = false)
        manuallyStopped = false

        val keys = parseApiKeys(brainKeysRaw)
        val allowNeural = forceNeuralPreview || (
            keys.isNotEmpty() &&
                !liveVoiceModel.equals("Standard Bilingual TTS", ignoreCase = true) &&
                !liveVoiceModel.equals("Device Natural TTS", ignoreCase = true)
            )

        if (allowNeural && keys.isNotEmpty()) {
            neuralSpeakJob = speechScope.launch {
                onSpeakingChanged?.invoke(true)
                val played = try {
                    GeminiTtsClient.synthesizeAndPlay(
                        text = text,
                        keys = keys,
                        voiceLabel = voiceLabel,
                        volume = volume,
                        forceTry = forceNeuralPreview
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    false
                }

                if (played) {
                    onSpeakingChanged?.invoke(false)
                    if (!manuallyStopped) onSpeechCompleted?.invoke()
                } else if (!manuallyStopped) {
                    speakWithFemaleDeviceTts(text, localeTag, volume, speed)
                }
            }
        } else {
            speakWithFemaleDeviceTts(text, localeTag, volume, speed)
        }
    }

    private fun speakWithFemaleDeviceTts(
        text: String,
        localeTag: String?,
        volume: Float,
        speed: Float
    ) {
        val engine = tts
        if (engine == null || !ttsReady) {
            mainHandler.post {
                onSpeakingChanged?.invoke(false)
                if (!manuallyStopped) onSpeechCompleted?.invoke()
            }
            return
        }

        val hasBangla = text.any { it in '\u0980'..'\u09FF' }
        val targetLocale = when {
            !localeTag.isNullOrBlank() -> Locale.forLanguageTag(localeTag)
            hasBangla -> Locale.forLanguageTag("bn-BD")
            else -> Locale.US
        }

        runCatching {
            val langRes = engine.setLanguage(targetLocale)
            if (langRes == TextToSpeech.LANG_MISSING_DATA || langRes == TextToSpeech.LANG_NOT_SUPPORTED) {
                engine.language = if (hasBangla) Locale.forLanguageTag("bn-IN") else Locale.US
            }
        }

        pickBestFemaleVoice(engine, hasBangla, targetLocale)?.let { femaleVoice ->
            runCatching { engine.voice = femaleVoice }
        }

        // Gentle soft feminine pitch so even fallback device voices sound warm and natural
        engine.setPitch(if (hasBangla) 1.09f else 1.07f)
        engine.setSpeechRate((speed * 1.02f).coerceIn(0.6f, 1.8f))

        val params = Bundle().apply {
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, volume.coerceIn(0f, 1f))
        }
        val res = runCatching {
            engine.speak(text, TextToSpeech.QUEUE_FLUSH, params, UUID.randomUUID().toString())
        }.getOrDefault(TextToSpeech.ERROR)

        if (res != TextToSpeech.SUCCESS) {
            mainHandler.post {
                onSpeakingChanged?.invoke(false)
                if (!manuallyStopped) onSpeechCompleted?.invoke()
            }
        }
    }

    private fun pickBestFemaleVoice(
        engine: TextToSpeech,
        hasBangla: Boolean,
        targetLocale: Locale
    ): Voice? {
        val allVoices = runCatching { engine.voices }.getOrNull().orEmpty()
        if (allVoices.isEmpty()) return null

        val desiredLang = if (hasBangla) "bn" else targetLocale.language.lowercase()
        val candidates = allVoices.filter { v ->
            v.locale?.language?.lowercase() == desiredLang
        }
        if (candidates.isEmpty()) return null

        val femaleHints = listOf(
            "female", "woman", "sfg", "tpf", "iob", "ena", "ene", "bnf", "bnd",
            "ban", "wavenet-a", "wavenet-c", "wavenet-f", "neural2-a", "neural2-c",
            "aoede", "kore", "zephyr", "leda", "autonoe", "callirrhoe", "despina",
            "erinome", "laomedeia", "achernar", "gacrux", "pulcherrima", "sulafat",
            "vindemiatrix", "aria", "jenny", "maya", "tanisha", "nabanita"
        )
        val maleHints = listOf(
            "male", "man", "bnm", "bnc", "tpd", "iol", "iom", "ravi", "david", "mark",
            "george", "guy", "andrew", "brian", "wavenet-b", "wavenet-d", "neural2-b", "neural2-d"
        )

        return candidates.maxByOrNull { voice ->
            val name = voice.name.lowercase()
            var score = 0
            if (femaleHints.any { it in name }) score += 50
            if (maleHints.any { it in name }) score -= 80
            if (voice.locale?.country?.equals(targetLocale.country, ignoreCase = true) == true) {
                score += 12
            }
            if (voice.quality >= Voice.QUALITY_HIGH) score += 20
            else if (voice.quality >= Voice.QUALITY_NORMAL) score += 8
            if (voice.isNetworkConnectionRequired) score += 6
            score
        }
    }

    fun stopSpeaking(notifyComplete: Boolean = false) {
        manuallyStopped = true
        neuralSpeakJob?.cancel()
        neuralSpeakJob = null
        GeminiTtsClient.stopPlayback()
        runCatching { tts?.stop() }
        onSpeakingChanged?.invoke(false)
        if (notifyComplete) onSpeechCompleted?.invoke()
    }

    fun startListening(
        localeTag: String = "bn-BD",
        onPartial: (String) -> Unit = {},
        onResult: (String) -> Unit,
        onError: (message: String, code: Int) -> Unit
    ) {
        mainHandler.post {
            if (!SpeechRecognizer.isRecognitionAvailable(context)) {
                onError("মাইক্রোফোন স্পিচ রিকগনিশন এই ডিভাইসে চালু নেই।", -1)
                return@post
            }
            val generation = ++listenGeneration
            stopListeningInternal()
            val sr = SpeechRecognizer.createSpeechRecognizer(context)
            recognizer = sr
            sr.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) = Unit
                override fun onBeginningOfSpeech() = Unit
                override fun onRmsChanged(rmsdB: Float) = Unit
                override fun onBufferReceived(buffer: ByteArray?) = Unit
                override fun onEndOfSpeech() = Unit
                override fun onEvent(eventType: Int, params: Bundle?) = Unit

                override fun onPartialResults(partialResults: Bundle?) {
                    if (generation != listenGeneration) return
                    val list = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val partial = list?.firstOrNull().orEmpty()
                    if (partial.isNotBlank()) onPartial(partial)
                }

                override fun onResults(results: Bundle?) {
                    if (generation != listenGeneration) return
                    val list = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val text = list?.firstOrNull().orEmpty()
                    if (text.isNotBlank()) {
                        onResult(text)
                    } else {
                        onError("কথা শুনতে পাইনি, আবার বলো।", SpeechRecognizer.ERROR_NO_MATCH)
                    }
                }

                override fun onError(error: Int) {
                    if (generation != listenGeneration) return
                    val msg = when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH -> "কথা স্পষ্ট শোনা যায়নি, আবার বলুন।"
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "কোনো কথা শোনা যায়নি।"
                        SpeechRecognizer.ERROR_AUDIO -> "মাইক্রোফোন চালু করা যায়নি।"
                        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                            "ইন্টারনেট সংযোগ পাওয়া যাচ্ছে না।"
                        else -> "কথা বোঝা যায়নি, আবার চেষ্টা করুন।"
                    }
                    onError(msg, error)
                }
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, localeTag)
                putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, false)
                // Snappy endpointing so Raisa responds the moment the user stops speaking
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 700L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 550L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 400L)
            }
            runCatching {
                sr.startListening(intent)
            }.onFailure {
                onError("মাইক্রোফোন চালু করা যায়নি।", -2)
            }
        }
    }

    fun stopListening() {
        mainHandler.post {
            listenGeneration++
            stopListeningInternal()
        }
    }

    private fun stopListeningInternal() {
        val current = recognizer
        recognizer = null
        if (current != null) {
            runCatching { current.cancel() }
            runCatching { current.destroy() }
        }
    }

    fun release() {
        stopListening()
        stopSpeaking(notifyComplete = false)
        tts?.shutdown()
        tts = null
    }
}
