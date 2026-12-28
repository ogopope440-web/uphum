package com.example.ai

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Base64
import android.util.Log
import com.example.data.GeminiFemaleVoices
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private const val TAG = "GeminiTtsClient"
private const val TTS_ENDPOINT =
    "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash-preview-tts:generateContent"
private const val DEFAULT_SAMPLE_RATE = 24000
private val RATE_REGEX = Regex("rate=(\\d+)")

/**
 * Natural human-like female voice synthesis powered by Gemini 2.5 Flash Preview TTS.
 * Supports all 14 official Gemini female voices: Aoede, Kore, Leda, Zephyr, Callirrhoe,
 * Autonoe, Despina, Erinome, Laomedeia, Achernar, Gacrux, Pulcherrima, Sulafat, Vindemiatrix.
 * Uses only the user's locally saved Gemini Brain key(s) from Settings -> CONNECTIONS.
 * Returns true if audio played cleanly, false to let caller fall back immediately to device female TTS.
 */
object GeminiTtsClient {

    private val playbackLock = Any()

    @Volatile
    private var activeTrack: AudioTrack? = null

    @Volatile
    private var nextKeyIndex = 0

    @Volatile
    private var ttsCooldownUntilMs = 0L

    fun resolveFemaleVoiceName(selectedVoice: String): String {
        val lower = selectedVoice.lowercase()
        val matched = GeminiFemaleVoices.all.firstOrNull { voice ->
            lower.contains(voice.name.lowercase())
        }
        return matched?.name ?: "Aoede"
    }

    fun stopPlayback() {
        val track = synchronized(playbackLock) {
            val current = activeTrack
            activeTrack = null
            current
        }
        if (track != null) {
            runCatching {
                if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    track.pause()
                    track.flush()
                }
                track.stop()
            }
            runCatching { track.release() }
        }
    }

    suspend fun synthesizeAndPlay(
        text: String,
        keys: List<String>,
        voiceLabel: String,
        volume: Float = 1.0f,
        forceTry: Boolean = false
    ): Boolean = withContext(Dispatchers.IO) {
        if (text.isBlank() || keys.isEmpty()) return@withContext false

        // Skip briefly after consecutive timeouts/errors so voice stays snappy instead of stalling
        if (!forceTry && System.currentTimeMillis() < ttsCooldownUntilMs) {
            return@withContext false
        }

        val cleanText = text
            .replace(Regex("[*_`#~•]+"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
        if (cleanText.isEmpty()) return@withContext false

        val voiceName = resolveFemaleVoiceName(voiceLabel)
        val body = JSONObject().apply {
            put("contents", JSONArray().put(
                JSONObject().put("parts", JSONArray().put(
                    JSONObject().put("text", cleanText)
                ))
            ))
            put("generationConfig", JSONObject().apply {
                put("responseModalities", JSONArray().put("AUDIO"))
                put("speechConfig", JSONObject().apply {
                    put("voiceConfig", JSONObject().apply {
                        put("prebuiltVoiceConfig", JSONObject().put("voiceName", voiceName))
                    })
                })
            })
        }.toString()

        val startIdx = synchronized(this@GeminiTtsClient) { nextKeyIndex % keys.size }
        var hadTransientFailure = false

        for (attempt in keys.indices) {
            currentCoroutineContext().ensureActive()
            val keyIdx = (startIdx + attempt) % keys.size
            val apiKey = keys[keyIdx]
            var conn: HttpURLConnection? = null
            try {
                conn = (URL(TTS_ENDPOINT).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    // Tight timeouts so slow network falls back fast to instant female device TTS
                    connectTimeout = 5_000
                    readTimeout = if (forceTry) 14_000 else 10_000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                    setRequestProperty("x-goog-api-key", apiKey)
                    setRequestProperty("User-Agent", "RaisaAssistant/1.0")
                }
                conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }

                val code = conn.responseCode
                if (code !in 200..299) {
                    val errText = conn.errorStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                    Log.w(TAG, "Gemini TTS ($voiceName) key#${keyIdx + 1} HTTP $code: $errText")
                    if (code == 429 || code == 503 || code == 504 || code == 500) {
                        hadTransientFailure = true
                        continue
                    }
                    return@withContext false
                }

                val responseStr = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val audioPair = extractInlineAudio(responseStr) ?: return@withContext false
                synchronized(this@GeminiTtsClient) { nextKeyIndex = (keyIdx + 1) % keys.size }
                ttsCooldownUntilMs = 0L
                playPcm(audioPair.first, audioPair.second, volume)
                return@withContext true
            } catch (e: CancellationException) {
                stopPlayback()
                throw e
            } catch (e: Exception) {
                hadTransientFailure = true
                Log.w(TAG, "Gemini TTS request failed on key#${keyIdx + 1}", e)
            } finally {
                conn?.disconnect()
            }
        }

        if (hadTransientFailure && !forceTry) {
            ttsCooldownUntilMs = System.currentTimeMillis() + 18_000L
        }
        false
    }

    private fun extractInlineAudio(rawJson: String): Pair<ByteArray, Int>? {
        val root = JSONObject(rawJson)
        val candidates = root.optJSONArray("candidates") ?: return null
        if (candidates.length() == 0) return null
        val parts = candidates.getJSONObject(0)
            .optJSONObject("content")
            ?.optJSONArray("parts") ?: return null

        for (i in 0 until parts.length()) {
            val part = parts.optJSONObject(i) ?: continue
            val inlineData = part.optJSONObject("inlineData") ?: part.optJSONObject("inline_data") ?: continue
            val b64 = inlineData.optString("data", "")
            if (b64.isBlank()) continue
            val mime = inlineData.optString("mimeType", inlineData.optString("mime_type", ""))
            val rate = RATE_REGEX.find(mime)?.groupValues?.getOrNull(1)?.toIntOrNull()
                ?: DEFAULT_SAMPLE_RATE
            return Base64.decode(b64, Base64.DEFAULT) to rate
        }
        return null
    }

    private suspend fun playPcm(pcmBytes: ByteArray, sampleRate: Int, volume: Float) {
        if (pcmBytes.isEmpty()) return
        stopPlayback()

        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4096)

        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANT)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(minBuf)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()

        synchronized(playbackLock) {
            activeTrack = track
        }
        try {
            track.setVolume(volume.coerceIn(0f, 1f))
            track.play()

            val chunkSize = 4096
            var offset = 0
            while (offset < pcmBytes.size) {
                currentCoroutineContext().ensureActive()
                if (activeTrack !== track) break
                val len = minOf(chunkSize, pcmBytes.size - offset)
                val written = track.write(pcmBytes, offset, len)
                if (written <= 0) break
                offset += written
            }
            val tailMs = ((minBuf.toLong() * 1000L) / (sampleRate * 2L)).coerceIn(60L, 280L)
            kotlinx.coroutines.delay(tailMs)
        } finally {
            val shouldRelease = synchronized(playbackLock) {
                if (activeTrack === track) {
                    activeTrack = null
                    true
                } else {
                    false
                }
            }
            if (shouldRelease) {
                runCatching {
                    if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                        track.stop()
                    }
                }
                runCatching { track.release() }
            }
        }
    }
}
