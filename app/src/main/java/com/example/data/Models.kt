package com.example.data

import kotlinx.serialization.Serializable

@Serializable
enum class PersonaMode(val labelEn: String, val labelBn: String, val description: String) {
    ASSISTANT("Assistant", "সহকারী", "Polite, smart, helpful personal AI agent"),
    FRIEND("Friendly", "বন্ধু", "Warm, cheerful, relaxed everyday companion"),
    GF_MODE("GF Mode", "কেয়ারিং মোড", "Loving, sweet, caring and playful"),
    PROFESSIONAL("Professional", "প্রফেশনাল", "Crisp, focused, concise executive style")
}

@Serializable
enum class LanguageMode(val label: String) {
    AUTO_MIRROR("Auto (Mirror Bangla / English)"),
    ALWAYS_BANGLA("বাংলা (Always Bangla)"),
    ENGLISH("English")
}

@Serializable
data class ChatMessage(
    val id: String,
    val fromUser: Boolean,
    val text: String,
    val imageUri: String? = null,
    val toolNote: String? = null,
    val timestamp: Long = System.currentTimeMillis()
)

@Serializable
data class ConversationSession(
    val id: String,
    val title: String,
    val messages: List<ChatMessage>,
    val updatedAt: Long = System.currentTimeMillis()
)

@Serializable
data class ForgeProject(
    val id: String,
    val name: String,
    val html: String,
    val lastPrompt: String,
    val updatedAt: Long = System.currentTimeMillis()
)

@Serializable
data class TranslatorLang(
    val code: String,
    val nameBn: String,
    val nameEn: String,
    val localeTag: String
)

@Serializable
data class TranslationTurn(
    val id: String,
    val fromMe: Boolean,
    val sourceLang: String,
    val targetLang: String,
    val originalText: String,
    val translatedText: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Serializable
data class ScheduledTask(
    val id: String,
    val type: String, // "reminder" | "whatsapp_msg" | "news_watch" | "facebook_post" | "agent_task"
    val title: String,
    val detail: String,
    val triggerAtMillis: Long,
    val repeatMinutes: Int = 0,
    val active: Boolean = true
)

@Serializable
data class AwayLogEntry(
    val id: String,
    val sender: String,
    val appName: String,
    val preview: String,
    val replyNote: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Serializable
data class NotifItem(
    val key: String,
    val packageName: String,
    val appName: String,
    val sender: String,
    val text: String,
    val timestamp: Long
)

@Serializable
enum class ResponseStyle(val label: String, val instruction: String) {
    CONCISE("Concise", "Keep replies short, crisp, and direct (1-2 sentences)."),
    BALANCED("Balanced", "Give warm, clear, well-balanced answers."),
    DETAILED("Detailed", "Give thorough, rich explanations with helpful context.")
}

@Serializable
data class HumuSettings(
    val assistantName: String = "Raisa",
    val userName: String = "RAKIB MAHMUD",
    val personaMode: PersonaMode = PersonaMode.PROFESSIONAL,
    val languageMode: LanguageMode = LanguageMode.ALWAYS_BANGLA,
    val responseStyle: ResponseStyle = ResponseStyle.BALANCED,
    val voiceRepliesEnabled: Boolean = true,
    val voiceVolume: Float = 1.0f,
    val speechSpeed: Float = 1.0f,
    val listenOnOpen: Boolean = true,
    val heyHumuEnabled: Boolean = false,
    val awayModeEnabled: Boolean = false,
    val awayReason: String = "একটু বাইরে গেছেন",
    val awayStartedAt: Long = 0L,
    val preferredVoice: String = "Aoede - Soft Female",
    val liveVoiceModel: String = "Auto - Natural Female (Gemini TTS)",
    val brainModel: String = "gemini-3.5-flash-lite",
    val brainKeysRaw: String = "",
    val voiceKeysRaw: String = ""
)

fun parseApiKeys(raw: String): List<String> =
    raw.split(',', '\n', ';')
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinct()

object SupportedLanguages {
    val auto = TranslatorLang("auto", "স্বয়ংক্রিয়", "Auto Detect", "en-US")
    val bangla = TranslatorLang("bn", "বাংলা", "Bangla", "bn-BD")
    val english = TranslatorLang("en", "ইংরেজি", "English", "en-US")

    val all: List<TranslatorLang> = listOf(
        bangla,
        english,
        TranslatorLang("ar", "আরবি", "Arabic", "ar-SA"),
        TranslatorLang("hi", "হিন্দি", "Hindi", "hi-IN"),
        TranslatorLang("ur", "উর্দু", "Urdu", "ur-PK"),
        TranslatorLang("ja", "জাপানি", "Japanese", "ja-JP"),
        TranslatorLang("ko", "কোরিয়ান", "Korean", "ko-KR"),
        TranslatorLang("zh", "চাইনিজ", "Chinese", "zh-CN"),
        TranslatorLang("es", "স্প্যানিশ", "Spanish", "es-ES"),
        TranslatorLang("fr", "ফ্রেঞ্চ", "French", "fr-FR"),
        TranslatorLang("de", "জার্মান", "German", "de-DE"),
        TranslatorLang("it", "ইতালীয়", "Italian", "it-IT"),
        TranslatorLang("pt", "পর্তুগিজ", "Portuguese", "pt-BR"),
        TranslatorLang("ru", "রাশিয়ান", "Russian", "ru-RU"),
        TranslatorLang("id", "ইন্দোনেশিয়ান", "Indonesian", "id-ID"),
        TranslatorLang("ms", "মালয়", "Malay", "ms-MY"),
        TranslatorLang("tr", "তুর্কি", "Turkish", "tr-TR"),
        TranslatorLang("th", "থাই", "Thai", "th-TH")
    )

    val partnerOptions: List<TranslatorLang> = listOf(auto) + all
}

enum class VoiceOrbState {
    IDLE, LISTENING, THINKING, SPEAKING
}

data class GeminiFemaleVoice(
    val name: String,
    val style: String,
    val label: String = "$name - $style Female"
)

object GeminiFemaleVoices {
    val all: List<GeminiFemaleVoice> = listOf(
        GeminiFemaleVoice("Aoede", "Breezy"),
        GeminiFemaleVoice("Kore", "Firm"),
        GeminiFemaleVoice("Leda", "Youthful"),
        GeminiFemaleVoice("Zephyr", "Bright"),
        GeminiFemaleVoice("Callirrhoe", "Easy-going"),
        GeminiFemaleVoice("Autonoe", "Cheerful"),
        GeminiFemaleVoice("Despina", "Smooth"),
        GeminiFemaleVoice("Erinome", "Clear"),
        GeminiFemaleVoice("Laomedeia", "Upbeat"),
        GeminiFemaleVoice("Achernar", "Soft"),
        GeminiFemaleVoice("Gacrux", "Mature"),
        GeminiFemaleVoice("Pulcherrima", "Forward"),
        GeminiFemaleVoice("Sulafat", "Warm"),
        GeminiFemaleVoice("Vindemiatrix", "Gentle")
    )
}

@Serializable
data class AssistantActionResponse(
    val reply: String,
    val action: String = "none", // none | open_app | alarm | timer | flashlight | call | whatsapp | sms | settings | youtube | open_url | volume | open_translator | start_away | stop_away | schedule_task | build_website | device_info
    val target: String = "",
    val extra: String = "",
    val hour: Int = -1,
    val minute: Int = -1,
    val seconds: Int = 0
)
