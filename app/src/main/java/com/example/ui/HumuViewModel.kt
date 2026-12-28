package com.example.ui

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.HumuAiEngine
import com.example.ai.KeyTester
import com.example.data.AwayLogEntry
import com.example.data.ChatMessage
import com.example.data.ConversationSession
import com.example.data.ForgeProject
import com.example.data.HumuSettings
import com.example.data.LanguageMode
import com.example.data.NotifItem
import com.example.data.PersonaMode
import com.example.data.ResponseStyle
import com.example.data.ScheduledTask
import com.example.data.SupportedLanguages
import com.example.data.TranslationTurn
import com.example.data.TranslatorLang
import com.example.data.VoiceOrbState
import com.example.data.parseApiKeys
import android.speech.SpeechRecognizer
import com.example.service.NotificationBridge
import com.example.service.RaisaBackgroundService
import com.example.service.TaskScheduler
import com.example.tools.PhoneTools
import com.example.tools.SpeechHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

private const val TAG = "HumuViewModel"

data class HumuUiState(
    val settings: HumuSettings = HumuSettings(),
    val currentSessionId: String = UUID.randomUUID().toString(),
    val messages: List<ChatMessage> = emptyList(),
    val history: List<ConversationSession> = emptyList(),
    val pendingPhotoUri: String? = null,
    val isChatLoading: Boolean = false,
    val chatError: String? = null,
    val voiceState: VoiceOrbState = VoiceOrbState.IDLE,
    val voiceMuted: Boolean = false,
    val liveTranscript: String = "",
    val lastVoiceReply: String = "",
    val voiceError: String? = null,
    val forgeProjects: List<ForgeProject> = emptyList(),
    val selectedForgeProjectId: String? = null,
    val isForgeBuilding: Boolean = false,
    val forgeStreamingHtml: String = "",
    val forgeError: String? = null,
    val myLang: TranslatorLang = SupportedLanguages.bangla,
    val partnerLang: TranslatorLang = SupportedLanguages.auto,
    val translationTurns: List<TranslationTurn> = emptyList(),
    val isTranslating: Boolean = false,
    val translatorListeningMe: Boolean? = null,
    val translatorError: String? = null,
    val scheduledTasks: List<ScheduledTask> = emptyList(),
    val awayLogs: List<AwayLogEntry> = emptyList(),
    val recentNotifications: List<NotifItem> = emptyList(),
    val isCheckingConnection: Boolean = false,
    val connectionCheckMessage: String? = null,
    val isTestingBrainKey: Boolean = false,
    val brainKeyStatus: String? = null,
    val brainKeyOk: Boolean? = null,
    val isTestingVoiceKey: Boolean = false,
    val voiceKeyStatus: String? = null,
    val voiceKeyOk: Boolean? = null,
    val isBackgroundListening: Boolean = false,
    val navigateEvent: String? = null
)

class HumuViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val store = com.example.data.HumuStore(appContext)
    private val aiEngine = HumuAiEngine()
    private val speechHelper = SpeechHelper(appContext)

    private val _uiState = MutableStateFlow(HumuUiState())
    val uiState: StateFlow<HumuUiState> = _uiState.asStateFlow()

    private var continuousLiveMode = false
    private var liveListenRetryJob: kotlinx.coroutines.Job? = null
    private var bgAutoStarted = false

    init {
        speechHelper.onSpeakingChanged = { speaking ->
            _uiState.update { state ->
                if (speaking) {
                    state.copy(voiceState = VoiceOrbState.SPEAKING)
                } else if (state.voiceState == VoiceOrbState.SPEAKING) {
                    state.copy(voiceState = VoiceOrbState.IDLE)
                } else {
                    state
                }
            }
        }

        // Automatically resume listening immediately after Raisa finishes speaking in Live Voice mode
        speechHelper.onSpeechCompleted = {
            if (continuousLiveMode && !_uiState.value.voiceMuted) {
                liveListenRetryJob?.cancel()
                liveListenRetryJob = viewModelScope.launch {
                    delay(200L)
                    if (continuousLiveMode && _uiState.value.voiceState != VoiceOrbState.THINKING) {
                        startVoiceListening(forLiveScreen = true)
                    }
                }
            }
        }

        NotificationBridge.onIncoming = { notif ->
            if (_uiState.value.settings.awayModeEnabled) {
                logAwayEvent(notif)
            }
        }

        viewModelScope.launch {
            RaisaBackgroundService.isRunning.collect { running ->
                _uiState.update { it.copy(isBackgroundListening = running) }
            }
        }

        viewModelScope.launch {
            store.settingsFlow.collect { s ->
                _uiState.update { it.copy(settings = s) }
                if (!bgAutoStarted) {
                    bgAutoStarted = true
                    if (s.heyHumuEnabled &&
                        ContextCompat.checkSelfPermission(appContext, Manifest.permission.RECORD_AUDIO) ==
                        PackageManager.PERMISSION_GRANTED
                    ) {
                        RaisaBackgroundService.start(appContext)
                    }
                }
            }
        }
        viewModelScope.launch {
            store.historyFlow.collect { h -> _uiState.update { it.copy(history = h) } }
        }
        viewModelScope.launch {
            store.forgeProjectsFlow.collect { projects ->
                _uiState.update { state ->
                    val activeId = state.selectedForgeProjectId
                        ?.takeIf { id -> projects.any { it.id == id } }
                        ?: projects.firstOrNull()?.id
                    state.copy(forgeProjects = projects, selectedForgeProjectId = activeId)
                }
            }
        }
        viewModelScope.launch {
            store.translationTurnsFlow.collect { t -> _uiState.update { it.copy(translationTurns = t) } }
        }
        viewModelScope.launch {
            store.scheduledTasksFlow.collect { tasks -> _uiState.update { it.copy(scheduledTasks = tasks) } }
        }
        viewModelScope.launch {
            store.awayLogsFlow.collect { logs -> _uiState.update { it.copy(awayLogs = logs) } }
        }
        viewModelScope.launch {
            NotificationBridge.recent.collect { notifs ->
                _uiState.update { it.copy(recentNotifications = notifs) }
            }
        }
    }

    fun consumeNavigateEvent() {
        _uiState.update { it.copy(navigateEvent = null) }
    }

    fun clearChatError() = _uiState.update { it.copy(chatError = null) }
    fun clearForgeError() = _uiState.update { it.copy(forgeError = null) }
    fun clearTranslatorError() = _uiState.update { it.copy(translatorError = null) }
    fun clearVoiceError() = _uiState.update { it.copy(voiceError = null) }

    fun attachPhoto(uri: Uri?) {
        _uiState.update { it.copy(pendingPhotoUri = uri?.toString()) }
    }

    fun startNewChat() {
        speechHelper.stopSpeaking()
        _uiState.update {
            it.copy(
                currentSessionId = UUID.randomUUID().toString(),
                messages = emptyList(),
                pendingPhotoUri = null,
                chatError = null
            )
        }
    }

    fun openHistorySession(session: ConversationSession) {
        _uiState.update {
            it.copy(
                currentSessionId = session.id,
                messages = session.messages,
                pendingPhotoUri = null,
                chatError = null
            )
        }
    }

    fun deleteHistorySession(sessionId: String) {
        viewModelScope.launch {
            val updated = _uiState.value.history.filterNot { it.id == sessionId }
            store.saveHistory(updated)
            if (_uiState.value.currentSessionId == sessionId) {
                startNewChat()
            }
        }
    }

    fun sendChatMessage(rawText: String, fromVoice: Boolean = false) {
        val state = _uiState.value
        val text = rawText.trim()
        val photoUriStr = state.pendingPhotoUri
        if (text.isBlank() && photoUriStr == null) return

        val userMsg = ChatMessage(
            id = UUID.randomUUID().toString(),
            fromUser = true,
            text = text.ifBlank { "এই ছবিটা দেখো এবং কী করতে হবে বলো।" },
            imageUri = photoUriStr
        )

        val priorHistory = state.messages
        val updatedWithUser = priorHistory + userMsg

        _uiState.update {
            it.copy(
                messages = updatedWithUser,
                pendingPhotoUri = null,
                isChatLoading = true,
                chatError = null,
                voiceError = null,
                voiceState = if (fromVoice) VoiceOrbState.THINKING else it.voiceState
            )
        }

        viewModelScope.launch {
            try {
                // Instant <50ms local command fast-path (flashlight, volume, open app, battery)
                val fastLocal = if (photoUriStr == null) {
                    PhoneTools.tryFastLocalCommand(
                        context = appContext,
                        rawText = userMsg.text,
                        englishOnly = state.settings.languageMode == LanguageMode.ENGLISH
                    )
                } else {
                    null
                }
                if (fastLocal != null) {
                    val (fastResp, toolNote) = fastLocal
                    val botMsg = ChatMessage(
                        id = UUID.randomUUID().toString(),
                        fromUser = false,
                        text = fastResp.reply,
                        toolNote = toolNote
                    )
                    val finalMsgs = _uiState.value.messages + botMsg
                    _uiState.update {
                        it.copy(
                            messages = finalMsgs,
                            isChatLoading = false,
                            lastVoiceReply = fastResp.reply
                        )
                    }
                    persistCurrentSession(finalMsgs)
                    if ((state.settings.voiceRepliesEnabled || fromVoice) && !state.voiceMuted) {
                        speechHelper.speak(
                            text = fastResp.reply,
                            volume = state.settings.voiceVolume,
                            speed = state.settings.speechSpeed,
                            voiceLabel = state.settings.preferredVoice,
                            brainKeysRaw = state.settings.brainKeysRaw,
                            liveVoiceModel = state.settings.liveVoiceModel
                        )
                    } else if (fromVoice) {
                        _uiState.update { it.copy(voiceState = VoiceOrbState.IDLE) }
                        if (continuousLiveMode && !state.voiceMuted) {
                            liveListenRetryJob?.cancel()
                            liveListenRetryJob = viewModelScope.launch {
                                delay(220L)
                                if (continuousLiveMode) startVoiceListening(forLiveScreen = true)
                            }
                        }
                    }
                    return@launch
                }

                val bitmap = photoUriStr?.let { loadScaledBitmap(Uri.parse(it)) }
                val response = aiEngine.chat(
                    userText = userMsg.text,
                    history = priorHistory,
                    settings = state.settings,
                    imageBitmap = bitmap,
                    fastVoice = fromVoice
                )

                var toolNote: String? = null
                when (response.action) {
                    "open_translator" -> {
                        toolNote = "Opening Voice Translator (দোভাষী)"
                        _uiState.update { it.copy(navigateEvent = "translator") }
                    }
                    "build_website" -> {
                        val websitePrompt = response.target.ifBlank { userMsg.text }
                        val projName = response.extra.ifBlank { "Raisa Web App" }
                        toolNote = "Building \"$projName\" in Forge"
                        _uiState.update { it.copy(navigateEvent = "forge") }
                        buildForgeProject(prompt = websitePrompt, newProjectName = projName)
                    }
                    "start_away" -> {
                        val reason = response.target.ifBlank { "একটু বাইরে গেছেন" }
                        setAwayMode(true, reason)
                        toolNote = "Away Mode ON ($reason)"
                    }
                    "stop_away" -> {
                        val summary = returnFromAwayMode()
                        toolNote = summary
                    }
                    "schedule_task" -> {
                        val delaySec = if (response.seconds > 0) response.seconds else 60
                        val taskTitle = response.target.ifBlank { response.extra.ifBlank { "Reminder" } }
                        addScheduledTask(
                            type = "reminder",
                            title = taskTitle,
                            detail = response.extra.ifBlank { userMsg.text },
                            delayMinutes = (delaySec / 60).coerceAtLeast(1)
                        )
                        toolNote = "Scheduled: $taskTitle"
                    }
                    "none" -> Unit
                    else -> {
                        toolNote = PhoneTools.executeAction(appContext, response)
                    }
                }

                val botMsg = ChatMessage(
                    id = UUID.randomUUID().toString(),
                    fromUser = false,
                    text = response.reply,
                    toolNote = toolNote
                )
                val finalMsgs = _uiState.value.messages + botMsg
                _uiState.update {
                    it.copy(
                        messages = finalMsgs,
                        isChatLoading = false,
                        lastVoiceReply = response.reply
                    )
                }
                persistCurrentSession(finalMsgs)

                if ((state.settings.voiceRepliesEnabled || fromVoice) && !state.voiceMuted) {
                    speechHelper.speak(
                        text = response.reply,
                        volume = state.settings.voiceVolume,
                        speed = state.settings.speechSpeed,
                        voiceLabel = state.settings.preferredVoice,
                        brainKeysRaw = state.settings.brainKeysRaw,
                        liveVoiceModel = state.settings.liveVoiceModel
                    )
                } else if (fromVoice) {
                    _uiState.update { it.copy(voiceState = VoiceOrbState.IDLE) }
                    if (continuousLiveMode && !state.voiceMuted) {
                        liveListenRetryJob?.cancel()
                        liveListenRetryJob = viewModelScope.launch {
                            delay(450L)
                            if (continuousLiveMode) startVoiceListening(forLiveScreen = true)
                        }
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Chat timed out", e)
                val msg = "উত্তর আসতে দেরি হয়েছে। আবার চেষ্টা করুন।"
                _uiState.update {
                    it.copy(
                        isChatLoading = false,
                        chatError = msg,
                        voiceError = msg,
                        voiceState = VoiceOrbState.IDLE
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Chat request failed", e)
                val msg = e.localizedMessage ?: "AI সংযোগে সমস্যা হয়েছে।"
                _uiState.update {
                    it.copy(
                        isChatLoading = false,
                        chatError = msg,
                        voiceError = msg,
                        voiceState = VoiceOrbState.IDLE
                    )
                }
            }
        }
    }

    private suspend fun persistCurrentSession(msgs: List<ChatMessage>) {
        if (msgs.isEmpty()) return
        val state = _uiState.value
        val title = msgs.firstOrNull { it.fromUser }?.text?.take(40)?.ifBlank { "Conversation" } ?: "Conversation"
        val session = ConversationSession(
            id = state.currentSessionId,
            title = title,
            messages = msgs,
            updatedAt = System.currentTimeMillis()
        )
        val updated = listOf(session) + state.history.filterNot { it.id == session.id }
        store.saveHistory(updated)
    }

    private suspend fun loadScaledBitmap(uri: Uri): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val stream = appContext.contentResolver.openInputStream(uri) ?: return@withContext null
            val original = stream.use { BitmapFactory.decodeStream(it) } ?: return@withContext null
            val maxDim = 1024
            val width = original.width
            val height = original.height
            if (width <= maxDim && height <= maxDim) {
                original
            } else {
                val scale = maxDim.toFloat() / maxOf(width, height)
                Bitmap.createScaledBitmap(
                    original,
                    (width * scale).toInt().coerceAtLeast(1),
                    (height * scale).toInt().coerceAtLeast(1),
                    true
                )
            }
        }.getOrNull()
    }

    // --- Voice / Listening ---

    fun toggleVoiceMute() {
        val next = !_uiState.value.voiceMuted
        if (next) speechHelper.stopSpeaking()
        _uiState.update { it.copy(voiceMuted = next) }
    }

    fun startVoiceListening(forLiveScreen: Boolean = true) {
        val locale = when (_uiState.value.settings.languageMode) {
            LanguageMode.ENGLISH -> "en-US"
            else -> "bn-BD"
        }
        liveListenRetryJob?.cancel()
        if (forLiveScreen) {
            continuousLiveMode = true
            RaisaBackgroundService.setPausedForForeground(true)
        }
        speechHelper.stopSpeaking(notifyComplete = false)
        _uiState.update {
            it.copy(
                voiceState = VoiceOrbState.LISTENING,
                liveTranscript = "",
                voiceError = null
            )
        }
        speechHelper.startListening(
            localeTag = locale,
            onPartial = { partial ->
                _uiState.update { it.copy(liveTranscript = partial) }
            },
            onResult = { transcript ->
                _uiState.update {
                    it.copy(
                        liveTranscript = transcript,
                        voiceState = if (forLiveScreen) VoiceOrbState.THINKING else VoiceOrbState.IDLE
                    )
                }
                sendChatMessage(transcript, fromVoice = forLiveScreen)
            },
            onError = { err, code ->
                val retryable = continuousLiveMode && forLiveScreen && (
                    code == SpeechRecognizer.ERROR_NO_MATCH ||
                        code == SpeechRecognizer.ERROR_SPEECH_TIMEOUT ||
                        code == SpeechRecognizer.ERROR_RECOGNIZER_BUSY
                    )
                if (retryable) {
                    liveListenRetryJob?.cancel()
                    liveListenRetryJob = viewModelScope.launch {
                        delay(if (code == SpeechRecognizer.ERROR_RECOGNIZER_BUSY) 550L else 220L)
                        if (continuousLiveMode && _uiState.value.voiceState != VoiceOrbState.SPEAKING &&
                            _uiState.value.voiceState != VoiceOrbState.THINKING
                        ) {
                            startVoiceListening(forLiveScreen = true)
                        }
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            voiceState = VoiceOrbState.IDLE,
                            voiceError = err
                        )
                    }
                }
            }
        )
    }

    fun stopVoiceListening() {
        continuousLiveMode = false
        liveListenRetryJob?.cancel()
        speechHelper.stopListening()
        speechHelper.stopSpeaking(notifyComplete = false)
        RaisaBackgroundService.setPausedForForeground(false)
        _uiState.update { it.copy(voiceState = VoiceOrbState.IDLE) }
    }

    fun onLiveScreenClosed() {
        if (continuousLiveMode) {
            stopVoiceListening()
        } else {
            RaisaBackgroundService.setPausedForForeground(false)
        }
    }

    fun speakText(text: String, localeTag: String? = null) {
        val s = _uiState.value.settings
        if (!_uiState.value.voiceMuted) {
            speechHelper.speak(
                text = text,
                localeTag = localeTag,
                volume = s.voiceVolume,
                speed = s.speechSpeed,
                voiceLabel = s.preferredVoice,
                brainKeysRaw = s.brainKeysRaw,
                liveVoiceModel = s.liveVoiceModel
            )
        }
    }

    // --- Forge Web Builder ---

    fun selectForgeProject(projectId: String) {
        _uiState.update { it.copy(selectedForgeProjectId = projectId, forgeError = null) }
    }

    fun startNewForgeProject() {
        _uiState.update { it.copy(selectedForgeProjectId = null, forgeStreamingHtml = "", forgeError = null) }
    }

    fun buildForgeProject(prompt: String, newProjectName: String? = null) {
        val trimmed = prompt.trim()
        if (trimmed.isBlank()) return
        val current = _uiState.value.let { st ->
            st.forgeProjects.firstOrNull { it.id == st.selectedForgeProjectId }
        }
        _uiState.update {
            it.copy(
                isForgeBuilding = true,
                forgeStreamingHtml = "",
                forgeError = null
            )
        }
        viewModelScope.launch {
            try {
                val stSettings = _uiState.value.settings
                val html = aiEngine.generateWebsiteHtml(
                    prompt = trimmed,
                    existingHtml = current?.html,
                    brainKeysRaw = stSettings.brainKeysRaw,
                    preferredModel = stSettings.brainModel,
                    onChunk = { partial ->
                        _uiState.update { it.copy(forgeStreamingHtml = partial) }
                    }
                )
                val project = if (current != null) {
                    current.copy(
                        html = html,
                        lastPrompt = trimmed,
                        updatedAt = System.currentTimeMillis()
                    )
                } else {
                    ForgeProject(
                        id = UUID.randomUUID().toString(),
                        name = newProjectName?.take(28)?.ifBlank { null } ?: trimmed.take(26),
                        html = html,
                        lastPrompt = trimmed,
                        updatedAt = System.currentTimeMillis()
                    )
                }
                val updated = listOf(project) + _uiState.value.forgeProjects.filterNot { it.id == project.id }
                store.saveForgeProjects(updated)
                _uiState.update {
                    it.copy(
                        isForgeBuilding = false,
                        selectedForgeProjectId = project.id,
                        forgeStreamingHtml = html
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Forge generation timed out", e)
                _uiState.update {
                    it.copy(isForgeBuilding = false, forgeError = "বিল্ড করতে বেশি সময় লেগেছে। আবার চেষ্টা করুন।")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Forge generation failed", e)
                _uiState.update {
                    it.copy(
                        isForgeBuilding = false,
                        forgeError = e.localizedMessage ?: "ওয়েব পেজ তৈরি করা যায়নি।"
                    )
                }
            }
        }
    }

    // --- Two-Way Voice Translator (দোভাষী) ---

    fun setMyLang(lang: TranslatorLang) = _uiState.update { it.copy(myLang = lang) }
    fun setPartnerLang(lang: TranslatorLang) = _uiState.update { it.copy(partnerLang = lang) }

    fun swapTranslatorLanguages() {
        val st = _uiState.value
        val newPartner = st.myLang
        val newMy = if (st.partnerLang.code == "auto") SupportedLanguages.english else st.partnerLang
        _uiState.update { it.copy(myLang = newMy, partnerLang = newPartner) }
    }

    fun clearTranslatorTurns() {
        viewModelScope.launch {
            store.saveTranslationTurns(emptyList())
        }
    }

    fun startTranslatorVoice(fromMe: Boolean) {
        val st = _uiState.value
        val listenLang = if (fromMe) st.myLang.localeTag else {
            if (st.partnerLang.code == "auto") "en-US" else st.partnerLang.localeTag
        }
        _uiState.update { it.copy(translatorListeningMe = fromMe, translatorError = null) }
        speechHelper.startListening(
            localeTag = listenLang,
            onResult = { spoken ->
                _uiState.update { it.copy(translatorListeningMe = null) }
                translateAndSpeak(spoken, fromMe)
            },
            onError = { err, _ ->
                _uiState.update { it.copy(translatorListeningMe = null, translatorError = err) }
            }
        )
    }

    fun translateAndSpeak(text: String, fromMe: Boolean) {
        val trimmed = text.trim()
        if (trimmed.isBlank()) return
        val st = _uiState.value
        val sourceLang = if (fromMe) st.myLang else st.partnerLang
        val targetLang = if (fromMe) {
            if (st.partnerLang.code == "auto") SupportedLanguages.english else st.partnerLang
        } else {
            st.myLang
        }

        _uiState.update { it.copy(isTranslating = true, translatorError = null) }
        viewModelScope.launch {
            try {
                val res = aiEngine.translate(
                    inputText = trimmed,
                    sourceLang = sourceLang,
                    targetLang = targetLang,
                    brainKeysRaw = st.settings.brainKeysRaw,
                    preferredModel = st.settings.brainModel
                )
                val turn = TranslationTurn(
                    id = UUID.randomUUID().toString(),
                    fromMe = fromMe,
                    sourceLang = res.detectedLanguage.ifBlank { sourceLang.nameEn },
                    targetLang = targetLang.nameEn,
                    originalText = trimmed,
                    translatedText = res.translatedText
                )
                val updated = listOf(turn) + _uiState.value.translationTurns
                store.saveTranslationTurns(updated)
                _uiState.update { it.copy(isTranslating = false) }
                speechHelper.speak(
                    text = res.translatedText,
                    localeTag = targetLang.localeTag,
                    volume = st.settings.voiceVolume,
                    speed = st.settings.speechSpeed,
                    voiceLabel = st.settings.preferredVoice,
                    brainKeysRaw = st.settings.brainKeysRaw,
                    liveVoiceModel = st.settings.liveVoiceModel
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Translation timed out", e)
                _uiState.update { it.copy(isTranslating = false, translatorError = "অনুবাদ টাইমআউট হয়েছে।") }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Translation failed", e)
                _uiState.update {
                    it.copy(
                        isTranslating = false,
                        translatorError = e.localizedMessage ?: "অনুবাদ করা যায়নি।"
                    )
                }
            }
        }
    }

    // --- Away Mode & Scheduled Tasks ---

    fun setAwayMode(enabled: Boolean, reason: String) {
        viewModelScope.launch {
            val updated = _uiState.value.settings.copy(
                awayModeEnabled = enabled,
                awayReason = reason.ifBlank { "একটু বাইরে গেছেন" },
                awayStartedAt = if (enabled) System.currentTimeMillis() else 0L
            )
            store.saveSettings(updated)
        }
    }

    private fun logAwayEvent(notif: NotifItem) {
        viewModelScope.launch {
            val entry = AwayLogEntry(
                id = UUID.randomUUID().toString(),
                sender = notif.sender,
                appName = notif.appName,
                preview = notif.text,
                replyNote = "Logged while away (${_uiState.value.settings.awayReason})"
            )
            val updated = listOf(entry) + _uiState.value.awayLogs
            store.saveAwayLogs(updated)
        }
    }

    fun returnFromAwayMode(): String {
        val logs = _uiState.value.awayLogs
        setAwayMode(false, _uiState.value.settings.awayReason)
        return if (logs.isEmpty()) {
            "আপনি বাইরে থাকাকালীন কোনো নতুন হোয়াটসঅ্যাপ বা মেসেজ আসেনি।"
        } else {
            val summaryLines = logs.take(8).joinToString("\n") {
                "• ${it.sender} (${it.appName}): \"${it.preview}\""
            }
            "আপনি বাইরে থাকাকালীন মোট ${logs.size} টি মেসেজ/কল এসেছে:\n$summaryLines"
        }
    }

    fun clearAwayLogs() {
        viewModelScope.launch { store.saveAwayLogs(emptyList()) }
    }

    fun addScheduledTask(type: String, title: String, detail: String, delayMinutes: Int) {
        val triggerAt = System.currentTimeMillis() + (delayMinutes.coerceAtLeast(1) * 60_000L)
        val task = ScheduledTask(
            id = UUID.randomUUID().toString(),
            type = type,
            title = title.ifBlank { "Raisa Reminder" },
            detail = detail.ifBlank { title },
            triggerAtMillis = triggerAt
        )
        TaskScheduler.schedule(appContext, task)
        viewModelScope.launch {
            store.saveScheduledTasks(listOf(task) + _uiState.value.scheduledTasks)
        }
    }

    fun deleteScheduledTask(taskId: String) {
        TaskScheduler.cancel(appContext, taskId)
        viewModelScope.launch {
            store.saveScheduledTasks(_uiState.value.scheduledTasks.filterNot { it.id == taskId })
        }
    }

    // --- Settings ---

    fun updateUserName(name: String) = updateSettings { it.copy(userName = name.ifBlank { "RAKIB MAHMUD" }) }
    fun updatePersona(mode: PersonaMode) = updateSettings { it.copy(personaMode = mode) }
    fun updateLanguageMode(mode: LanguageMode) = updateSettings { it.copy(languageMode = mode) }
    fun updateResponseStyle(style: ResponseStyle) = updateSettings { it.copy(responseStyle = style) }
    fun updatePreferredVoice(voice: String) = updateSettings { it.copy(preferredVoice = voice) }
    fun updateLiveVoiceModel(model: String) = updateSettings { it.copy(liveVoiceModel = model) }
    fun updateSpeechSpeed(speed: Float) = updateSettings { it.copy(speechSpeed = speed.coerceIn(0.5f, 2.0f)) }
    fun updateVoiceReplies(enabled: Boolean) = updateSettings { it.copy(voiceRepliesEnabled = enabled) }
    fun updateVoiceVolume(volume: Float) = updateSettings { it.copy(voiceVolume = volume.coerceIn(0f, 1f)) }
    fun updateListenOnOpen(enabled: Boolean) = updateSettings { it.copy(listenOnOpen = enabled) }
    fun updateHeyHumu(enabled: Boolean) {
        updateSettings { it.copy(heyHumuEnabled = enabled) }
        if (enabled) {
            RaisaBackgroundService.start(appContext)
        } else {
            RaisaBackgroundService.stop(appContext)
        }
    }
    fun updateBrainModel(model: String) = updateSettings { it.copy(brainModel = model) }

    fun saveBrainKeys(raw: String) {
        val cleaned = raw.trim()
        val count = parseApiKeys(cleaned).size
        updateSettings { it.copy(brainKeysRaw = cleaned) }
        _uiState.update {
            it.copy(
                brainKeyOk = true,
                brainKeyStatus = if (count > 0) "Saved $count brain key${if (count > 1) "s" else ""} on this device." else "Brain key cleared."
            )
        }
    }

    fun saveAndTestBrainKeys(raw: String) {
        val cleaned = raw.trim()
        val keys = parseApiKeys(cleaned)
        updateSettings { it.copy(brainKeysRaw = cleaned) }
        if (keys.isEmpty()) {
            _uiState.update {
                it.copy(
                    brainKeyOk = false,
                    brainKeyStatus = "Paste a Gemini Brain key first, then tap Save and test."
                )
            }
            return
        }
        _uiState.update { it.copy(isTestingBrainKey = true, brainKeyStatus = null, brainKeyOk = null) }
        viewModelScope.launch {
            val res = KeyTester.testGeminiBrainKey(keys.first())
            _uiState.update {
                it.copy(
                    isTestingBrainKey = false,
                    brainKeyOk = res.success,
                    brainKeyStatus = res.message
                )
            }
        }
    }

    fun saveVoiceKeys(raw: String) {
        val cleaned = raw.trim()
        val count = parseApiKeys(cleaned).size
        updateSettings { it.copy(voiceKeysRaw = cleaned) }
        _uiState.update {
            it.copy(
                voiceKeyOk = true,
                voiceKeyStatus = if (count > 0) "Saved $count voice key${if (count > 1) "s" else ""} on this device." else "Voice keys cleared."
            )
        }
    }

    fun saveAndTestVoiceKeys(raw: String) {
        val cleaned = raw.trim()
        val keys = parseApiKeys(cleaned)
        updateSettings { it.copy(voiceKeysRaw = cleaned) }
        if (keys.isEmpty()) {
            _uiState.update {
                it.copy(
                    voiceKeyOk = false,
                    voiceKeyStatus = "Paste a Groq Voice key first, then tap Save and test."
                )
            }
            return
        }
        _uiState.update { it.copy(isTestingVoiceKey = true, voiceKeyStatus = null, voiceKeyOk = null) }
        viewModelScope.launch {
            val res = KeyTester.testGroqVoiceKey(keys.first())
            _uiState.update {
                it.copy(
                    isTestingVoiceKey = false,
                    voiceKeyOk = res.success,
                    voiceKeyStatus = res.message
                )
            }
        }
    }

    fun checkAiConnection() {
        val settings = _uiState.value.settings
        val model = settings.brainModel
        _uiState.update { it.copy(isCheckingConnection = true, connectionCheckMessage = null) }
        viewModelScope.launch {
            try {
                val msg = aiEngine.testConnection(model, settings.brainKeysRaw)
                _uiState.update { it.copy(isCheckingConnection = false, connectionCheckMessage = msg) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isCheckingConnection = false,
                        connectionCheckMessage = e.localizedMessage ?: "Connection check failed."
                    )
                }
            }
        }
    }

    fun previewVoice(voiceLabel: String) {
        val s = _uiState.value.settings
        val voiceName = voiceLabel.substringBefore(" -").trim()
        val sample = if (s.languageMode == LanguageMode.ENGLISH) {
            "Hi, I am Raisa using the $voiceName voice."
        } else {
            "হ্যালো, আমি রাইসা। এখন শুনছো $voiceName ভয়েস।"
        }
        speechHelper.speak(
            text = sample,
            volume = s.voiceVolume,
            speed = s.speechSpeed,
            voiceLabel = voiceLabel,
            brainKeysRaw = s.brainKeysRaw,
            liveVoiceModel = s.liveVoiceModel,
            forceNeuralPreview = true
        )
    }

    fun testVoiceOutput() {
        previewVoice(_uiState.value.settings.preferredVoice)
        _uiState.update { it.copy(connectionCheckMessage = "Playing sample voice output…") }
    }

    fun clearConnectionMessage() = _uiState.update { it.copy(connectionCheckMessage = null) }

    private fun updateSettings(transform: (HumuSettings) -> HumuSettings) {
        val updated = transform(_uiState.value.settings)
        _uiState.update { it.copy(settings = updated) }
        viewModelScope.launch {
            store.saveSettings(updated)
        }
    }

    override fun onCleared() {
        super.onCleared()
        NotificationBridge.onIncoming = null
        speechHelper.release()
    }
}
