package com.example.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.speech.SpeechRecognizer
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.ai.HumuAiEngine
import com.example.data.ChatMessage
import com.example.data.HumuSettings
import com.example.data.HumuStore
import com.example.data.LanguageMode
import com.example.tools.PhoneTools
import com.example.tools.SpeechHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

private const val TAG = "RaisaBgService"
private const val CHANNEL_ID = "raisa_background_listening"
private const val NOTIFICATION_ID = 7071
private const val ACTION_STOP = "com.aistudio.humu.kxrqvn.STOP_BG_SERVICE"
private const val FOLLOW_UP_WINDOW_MS = 25_000L
private const val TURN_WATCHDOG_MS = 22_000L

/**
 * Always-on foreground microphone service that listens for "রাইসা" / "Hey Raisa" in the
 * background (as long as the user keeps it enabled), executes instant local commands (<50ms)
 * or fast AI commands, and replies aloud using Raisa's selected Gemini female voice.
 */
class RaisaBackgroundService : Service() {

    companion object {
        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        @Volatile
        private var instance: RaisaBackgroundService? = null

        @Volatile
        private var pausedForForegroundMic = false

        fun start(context: Context) {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED
            ) {
                Log.w(TAG, "Cannot start background service without RECORD_AUDIO permission")
                return
            }
            val intent = Intent(context, RaisaBackgroundService::class.java)
            runCatching {
                ContextCompat.startForegroundService(context, intent)
            }.onFailure {
                Log.e(TAG, "Failed to start RaisaBackgroundService", it)
            }
        }

        fun stop(context: Context) {
            runCatching {
                context.stopService(Intent(context, RaisaBackgroundService::class.java))
            }
        }

        /** Temporarily pause background mic while in-app Live Voice screen owns the microphone. */
        fun setPausedForForeground(paused: Boolean) {
            pausedForForegroundMic = paused
            instance?.onForegroundPauseChanged(paused)
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val turnWatchdog = Runnable {
        if (isProcessingTurn && !isDestroyed) {
            Log.w(TAG, "Turn watchdog triggered; resetting background listener")
            isProcessingTurn = false
            speechHelper.stopSpeaking(notifyComplete = false)
            updateNotification("Raisa ব্যাকগ্রাউন্ডে শুনছে", "\"রাইসা\" বা যেকোনো কাজ বলো")
            scheduleNextListen(delayMs = 250L)
        }
    }

    private lateinit var store: HumuStore
    private lateinit var aiEngine: HumuAiEngine
    private lateinit var speechHelper: SpeechHelper
    private var wakeLock: PowerManager.WakeLock? = null

    private var currentSettings = HumuSettings()
    private val shortHistory = mutableListOf<ChatMessage>()
    private var isProcessingTurn = false
    private var isDestroyed = false
    private var activeUntilMs = 0L
    private var consecutiveErrors = 0

    private val wakePrefixes = listOf(
        "হেই রাইসা", "হাই রাইসা", "হ্যালো রাইসা", "এই রাইসা", "ওগো রাইসা",
        "রাইসা", "রায়সা", "রাইশা", "রেইসা", "রাইসার",
        "hey raisa", "hi raisa", "hello raisa", "ok raisa", "okay raisa",
        "raisa", "raysha", "raysa", "raisha"
    )

    override fun onCreate() {
        super.onCreate()
        instance = this
        store = HumuStore(applicationContext)
        aiEngine = HumuAiEngine()
        speechHelper = SpeechHelper(applicationContext)

        speechHelper.onSpeechCompleted = {
            mainHandler.removeCallbacks(turnWatchdog)
            isProcessingTurn = false
            updateNotification("Raisa ব্যাকগ্রাউন্ডে শুনছে", "\"রাইসা\" বা যেকোনো কাজ বলো")
            scheduleNextListen(delayMs = 220L)
        }

        serviceScope.launch {
            store.settingsFlow.collect { s ->
                currentSettings = s
                if (!s.heyHumuEnabled) {
                    stopSelf()
                }
            }
        }

        acquireWakeLock()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            serviceScope.launch {
                store.saveSettings(currentSettings.copy(heyHumuEnabled = false))
            }
            stopSelf()
            return START_NOT_STICKY
        }

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            stopSelf()
            return START_NOT_STICKY
        }

        val notification = buildNotification(
            "Raisa ব্যাকগ্রাউন্ডে শুনছে",
            "\"রাইসা\" বা \"Hey Raisa\" বলো • বন্ধ করতে Stop চাপো"
        )
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        }.onFailure {
            Log.e(TAG, "startForeground failed", it)
            stopSelf()
            return START_NOT_STICKY
        }

        _isRunning.value = true
        scheduleNextListen(delayMs = 200L)
        return START_STICKY
    }

    private fun onForegroundPauseChanged(paused: Boolean) {
        mainHandler.post {
            if (paused) {
                mainHandler.removeCallbacksAndMessages(null)
                isProcessingTurn = false
                speechHelper.stopListening()
                speechHelper.stopSpeaking(notifyComplete = false)
            } else if (!isDestroyed && _isRunning.value) {
                scheduleNextListen(delayMs = 250L)
            }
        }
    }

    private fun scheduleNextListen(delayMs: Long) {
        mainHandler.removeCallbacks(listenRunnable)
        if (isDestroyed || pausedForForegroundMic || isProcessingTurn) return
        mainHandler.postDelayed(listenRunnable, delayMs)
    }

    private val listenRunnable = Runnable { listenOnce() }

    private fun listenOnce() {
        if (isDestroyed || pausedForForegroundMic || isProcessingTurn) return
        val locale = if (currentSettings.languageMode == LanguageMode.ENGLISH) "en-US" else "bn-BD"
        speechHelper.startListening(
            localeTag = locale,
            onResult = { heard ->
                consecutiveErrors = 0
                handleHeardText(heard)
            },
            onError = { _, code ->
                if (isDestroyed || pausedForForegroundMic || isProcessingTurn) return@startListening
                val delay = when (code) {
                    SpeechRecognizer.ERROR_NO_MATCH,
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                        consecutiveErrors = 0
                        220L
                    }
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY,
                    SpeechRecognizer.ERROR_CLIENT -> {
                        consecutiveErrors = (consecutiveErrors + 1).coerceAtMost(5)
                        550L * consecutiveErrors
                    }
                    else -> {
                        consecutiveErrors = (consecutiveErrors + 1).coerceAtMost(6)
                        900L * consecutiveErrors
                    }
                }
                scheduleNextListen(delay)
            }
        )
    }

    private fun armWatchdog() {
        mainHandler.removeCallbacks(turnWatchdog)
        mainHandler.postDelayed(turnWatchdog, TURN_WATCHDOG_MS)
    }

    private fun handleHeardText(raw: String) {
        val text = raw.trim()
        if (text.isEmpty()) {
            scheduleNextListen(200L)
            return
        }

        val lower = text.lowercase()
        val matchedWake = wakePrefixes.firstOrNull { lower.contains(it) }
        val inFollowUpWindow = System.currentTimeMillis() < activeUntilMs

        if (matchedWake == null && !inFollowUpWindow) {
            scheduleNextListen(180L)
            return
        }

        val commandText = if (matchedWake != null) {
            text.replace(Regex(Regex.escape(matchedWake), RegexOption.IGNORE_CASE), "")
                .trim(' ', ',', '।', '!', '?')
        } else {
            text
        }

        activeUntilMs = System.currentTimeMillis() + FOLLOW_UP_WINDOW_MS
        isProcessingTurn = true
        armWatchdog()

        if (commandText.isBlank()) {
            val greet = if (currentSettings.languageMode == LanguageMode.ENGLISH) {
                "Yes, I'm listening!"
            } else {
                "জি বলো, আমি শুনছি!"
            }
            updateNotification("Raisa শুনছে…", greet)
            speakBackgroundReply(greet)
            return
        }

        // Instant <50ms local command fast-path (flashlight, open app, volume, battery)
        val fastLocal = PhoneTools.tryFastLocalCommand(
            context = applicationContext,
            rawText = commandText,
            englishOnly = currentSettings.languageMode == LanguageMode.ENGLISH
        )
        if (fastLocal != null) {
            val (resp, _) = fastLocal
            updateNotification("Raisa বলছে…", resp.reply)
            speakBackgroundReply(resp.reply)
            return
        }

        updateNotification("Raisa কাজ করছে…", commandText)
        serviceScope.launch {
            try {
                val response = aiEngine.chat(
                    userText = commandText,
                    history = shortHistory.toList(),
                    settings = currentSettings,
                    imageBitmap = null,
                    fastVoice = true
                )
                shortHistory.add(ChatMessage(id = "u-${System.currentTimeMillis()}", fromUser = true, text = commandText))
                shortHistory.add(ChatMessage(id = "b-${System.currentTimeMillis()}", fromUser = false, text = response.reply))
                while (shortHistory.size > 8) shortHistory.removeAt(0)

                if (response.action == "open_translator" || response.action == "build_website") {
                    runCatching {
                        startActivity(
                            Intent(applicationContext, MainActivity::class.java)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                        )
                    }
                } else if (response.action != "none") {
                    PhoneTools.executeAction(applicationContext, response)
                }

                activeUntilMs = System.currentTimeMillis() + FOLLOW_UP_WINDOW_MS
                updateNotification("Raisa বলছে…", response.reply.take(80))
                speakBackgroundReply(response.reply)
            } catch (e: Exception) {
                Log.e(TAG, "Background AI turn failed", e)
                mainHandler.removeCallbacks(turnWatchdog)
                isProcessingTurn = false
                updateNotification("Raisa ব্যাকগ্রাউন্ডে শুনছে", "\"রাইসা\" বলে আবার চেষ্টা করো")
                scheduleNextListen(900L)
            }
        }
    }

    private fun speakBackgroundReply(reply: String) {
        if (currentSettings.voiceVolume <= 0.01f) {
            mainHandler.removeCallbacks(turnWatchdog)
            isProcessingTurn = false
            scheduleNextListen(220L)
            return
        }
        speechHelper.speak(
            text = reply,
            volume = currentSettings.voiceVolume,
            speed = currentSettings.speechSpeed,
            voiceLabel = currentSettings.preferredVoice,
            brainKeysRaw = currentSettings.brainKeysRaw,
            liveVoiceModel = currentSettings.liveVoiceModel
        )
    }

    private fun acquireWakeLock() {
        val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Raisa:BackgroundListening").apply {
            setReferenceCounted(false)
            runCatching { acquire() }
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Raisa Always-On Voice",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Keeps Raisa listening in the background while enabled."
                setShowBadge(false)
            }
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(title: String, content: String): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, RaisaBackgroundService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(content)
            .setContentIntent(openPending)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Stop", stopPending)
            .build()
    }

    private fun updateNotification(title: String, content: String) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        nm.notify(NOTIFICATION_ID, buildNotification(title, content))
    }

    override fun onDestroy() {
        isDestroyed = true
        _isRunning.value = false
        if (instance === this) instance = null
        mainHandler.removeCallbacksAndMessages(null)
        speechHelper.release()
        runCatching {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        }
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
