package com.example.tools

import android.Manifest
import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.AlarmClock
import android.provider.ContactsContract
import android.provider.Settings
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.data.AssistantActionResponse
import java.io.File
import java.net.URLEncoder

object PhoneTools {

    @Volatile
    private var torchEnabled = false

    private val appAliases: Map<String, List<String>> = mapOf(
        "whatsapp" to listOf("whatsapp", "হোয়াটসঅ্যাপ", "হোয়াটসঅ্যাপ", "ওয়াটসঅ্যাপ", "ওয়াটসঅ্যাপ", "হোয়াটস আপ", "wa"),
        "youtube" to listOf("youtube", "ইউটিউব", "ইউ টিউব", "yt"),
        "facebook" to listOf("facebook", "ফেসবুক", "ফেস বুক", "fb"),
        "messenger" to listOf("messenger", "মেসেঞ্জার", "মেসেন্জার"),
        "instagram" to listOf("instagram", "ইনস্টাগ্রাম", "ইন্সটাগ্রাম", "insta"),
        "telegram" to listOf("telegram", "টেলিগ্রাম"),
        "tiktok" to listOf("tiktok", "টিকটক", "টিক টক"),
        "imo" to listOf("imo", "ইমো"),
        "chrome" to listOf("chrome", "ক্রোম", "ব্রাউজার", "browser"),
        "gmail" to listOf("gmail", "জিমেইল", "mail", "ইমেইল"),
        "maps" to listOf("maps", "ম্যাপ", "ম্যাপস", "google maps"),
        "camera" to listOf("camera", "ক্যামেরা"),
        "gallery" to listOf("gallery", "photos", "গ্যালারি", "ফটোস", "ফটো"),
        "calculator" to listOf("calculator", "ক্যালকুলেটর"),
        "calendar" to listOf("calendar", "ক্যালেন্ডার"),
        "clock" to listOf("clock", "ঘড়ি", "ঘড়ি", "alarm", "অ্যালার্ম"),
        "contacts" to listOf("contacts", "কন্টাক্ট", "কন্টাক্টস"),
        "phone" to listOf("phone", "ফোন", "dialer", "ডায়ালার"),
        "messages" to listOf("messages", "sms", "মেসেজ"),
        "files" to listOf("files", "ফাইল", "ফাইলস"),
        "play store" to listOf("play store", "প্লে স্টোর", "store"),
        "bkash" to listOf("bkash", "বিকাশ"),
        "nagad" to listOf("nagad", "নগদ"),
        "rocket" to listOf("rocket", "রকেট"),
        "settings" to listOf("settings", "সেটিংস", "সেটিং")
    )

    private val knownPackages: Map<String, List<String>> = mapOf(
        "whatsapp" to listOf("com.whatsapp", "com.whatsapp.w4b"),
        "youtube" to listOf("com.google.android.youtube"),
        "facebook" to listOf("com.facebook.katana", "com.facebook.lite"),
        "messenger" to listOf("com.facebook.orca", "com.facebook.mlite"),
        "instagram" to listOf("com.instagram.android"),
        "telegram" to listOf("org.telegram.messenger"),
        "tiktok" to listOf("com.zhiliaoapp.musically", "com.ss.android.ugc.trill"),
        "imo" to listOf("com.imo.android.imoim"),
        "chrome" to listOf("com.android.chrome"),
        "gmail" to listOf("com.google.android.gm"),
        "maps" to listOf("com.google.android.apps.maps"),
        "gallery" to listOf("com.google.android.apps.photos", "com.miui.gallery", "com.sec.android.gallery3d", "com.coloros.gallery3d"),
        "calculator" to listOf("com.google.android.calculator", "com.android.calculator2", "com.sec.android.app.popupcalculator"),
        "clock" to listOf("com.google.android.deskclock", "com.android.deskclock", "com.sec.android.app.clockpackage"),
        "phone" to listOf("com.google.android.dialer", "com.samsung.android.dialer", "com.android.dialer"),
        "messages" to listOf("com.google.android.apps.messaging", "com.samsung.android.messaging", "com.android.mms"),
        "contacts" to listOf("com.google.android.contacts", "com.samsung.android.app.contacts", "com.android.contacts"),
        "files" to listOf("com.google.android.apps.nbu.files", "com.android.documentsui"),
        "play store" to listOf("com.android.vending"),
        "bkash" to listOf("com.bKash.customerapp"),
        "nagad" to listOf("com.konasl.nagad"),
        "rocket" to listOf("com.dbbl.mbs.apps.main")
    )

    /**
     * Converts Bangla numerals (০-৯) to ASCII digits (0-9) so voice-dictated phone numbers work reliably.
     */
    fun normalizeBanglaDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                in '০'..'৯' -> sb.append((ch - '০' + '0'.code).toChar())
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    /**
     * Ultra-fast local router (<50ms, zero network wait) for simple unmistakable device commands.
     * Returns null for complex/conversational prompts so Gemini AI handles them normally.
     */
    fun tryFastLocalCommand(
        context: Context,
        rawText: String,
        englishOnly: Boolean = false
    ): Pair<AssistantActionResponse, String>? {
        val text = rawText.trim().lowercase().trimEnd('।', '?', '!', '.')
        if (text.isEmpty() || text.length > 48) return null

        // Flashlight ON / OFF
        val hasFlashWord = listOf("টর্চ", "ফ্ল্যাশলাইট", "ফ্ল্যাশ", "torch", "flashlight", "লাইট").any { it in text }
        if (hasFlashWord) {
            val turnOn = listOf("জ্বালাও", "চালু", "অন", "খোলো", "on", "enable", "start").any { it in text }
            val turnOff = listOf("বন্ধ", "নিভাও", "অফ", "নেভাও", "off", "disable", "stop").any { it in text }
            if (turnOn != turnOff) {
                val mode = if (turnOn) "on" else "off"
                val note = toggleFlashlight(context, mode)
                val reply = if (turnOn) {
                    if (englishOnly) "Flashlight turned on." else "টর্চ চালু করে দিয়েছি।"
                } else {
                    if (englishOnly) "Flashlight turned off." else "টর্চ বন্ধ করে দিয়েছি।"
                }
                return AssistantActionResponse(reply = reply, action = "flashlight", target = mode) to note
            }
        }

        // Volume UP / DOWN / MUTE / FULL
        val hasVolumeWord = listOf("ভলিউম", "সাউন্ড", "আওয়াজ", "আওয়াজ", "volume", "sound").any { it in text }
        if (hasVolumeWord) {
            val volTarget = when {
                listOf("বাড়াও", "বাড়াও", "বেশি", "up", "increase", "raise", "louder").any { it in text } -> "up"
                listOf("কমাও", "কম", "down", "decrease", "lower", "quieter").any { it in text } -> "down"
                listOf("মিউট", "বন্ধ", "mute", "silent", "zero").any { it in text } -> "mute"
                listOf("ফুল", "পুরো", "১০০", "100", "full", "max").any { it in text } -> "full"
                else -> null
            }
            if (volTarget != null) {
                val note = adjustVolume(context, volTarget)
                val reply = when (volTarget) {
                    "up" -> if (englishOnly) "Volume increased." else "ভলিউম বাড়িয়ে দিয়েছি।"
                    "down" -> if (englishOnly) "Volume decreased." else "ভলিউম কমিয়ে দিয়েছি।"
                    "mute" -> if (englishOnly) "Volume muted." else "ভলিউম মিউট করে দিয়েছি।"
                    else -> if (englishOnly) "Volume set to full." else "ভলিউম ফুল করে দিয়েছি।"
                }
                return AssistantActionResponse(reply = reply, action = "volume", target = volTarget) to note
            }
        }

        // Battery quick status
        if (listOf("ব্যাটারি কত", "চার্জ কত", "battery level", "how much battery").any { it in text }) {
            val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
            val pct = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
            if (pct >= 0) {
                val reply = if (englishOnly) {
                    "Your battery is at $pct percent."
                } else {
                    "তোমার ফোনে এখন $pct শতাংশ চার্জ আছে।"
                }
                return AssistantActionResponse(reply = reply, action = "device_info") to getDeviceInfoSummary(context)
            }
        }

        // Direct "open <app>" command only (short phrase without search/message intent)
        val openTriggers = listOf("খোলো", "খুলো", "ওপেন করো", "ওপেন", "চালু করো", "open ", "launch ")
        val isOpenIntent = openTriggers.any { it in text } &&
            listOf("সার্চ", "খোঁজো", "খোজো", "search", "মেসেজ", "message", "কল", "call", "গান", "ভিডিও", "play").none { it in text }
        if (isOpenIntent) {
            val matchedApp = appAliases.entries.firstOrNull { (_, aliases) ->
                aliases.any { alias ->
                    alias.length >= 2 && text.contains(alias)
                }
            }?.key
            if (matchedApp != null) {
                val note = openAppByName(context, matchedApp)
                if (!note.startsWith("App not found") && !note.startsWith("Could not")) {
                    val reply = if (englishOnly) {
                        "Opening ${matchedApp.replaceFirstChar { it.uppercase() }}."
                    } else {
                        "${matchedApp.replaceFirstChar { it.uppercase() }} খুলে দিচ্ছি।"
                    }
                    return AssistantActionResponse(reply = reply, action = "open_app", target = matchedApp) to note
                }
            }
        }

        return null
    }

    fun executeAction(context: Context, action: AssistantActionResponse): String? {
        return when (action.action) {
            "open_app" -> openAppByName(context, action.target)
            "alarm" -> setAlarm(context, action.hour, action.minute, action.extra)
            "timer" -> startTimer(context, action.seconds, action.extra)
            "flashlight" -> toggleFlashlight(context, action.target)
            "call" -> placeCall(context, action.target)
            "whatsapp" -> openWhatsApp(context, action.target, action.extra)
            "sms" -> openSms(context, action.target, action.extra)
            "settings" -> openSettings(context, action.target)
            "youtube" -> searchYouTube(context, action.target)
            "open_url" -> openSafeUrl(context, action.target)
            "volume" -> adjustVolume(context, action.target)
            "device_info" -> getDeviceInfoSummary(context)
            else -> null
        }
    }

    fun openAppByName(context: Context, rawName: String): String {
        val query = rawName.trim().lowercase()
        if (query.isEmpty()) return "কোন অ্যাপ খুলতে চান?"

        if (appAliases["settings"]!!.any { query.contains(it) }) {
            return openSettings(context, "")
        }

        val pm = context.packageManager
        val canonical = appAliases.entries.firstOrNull { (key, aliases) ->
            key == query || aliases.any { it.length >= 2 && (query.contains(it) || it.contains(query)) }
        }?.key ?: query

        // 1. Try known package IDs first (fast & rock-solid on Samsung/Xiaomi/Vivo/Pixel)
        knownPackages[canonical]?.forEach { pkg ->
            val directIntent = pm.getLaunchIntentForPackage(pkg)
            if (directIntent != null) {
                directIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                val started = runCatching { context.startActivity(directIntent) }.isSuccess
                if (started) return "Opened ${canonical.replaceFirstChar { it.uppercase() }}"
            }
        }

        // 2. Fallback: scan installed launcher apps with scoring
        val launchIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val installed = pm.queryIntentActivities(launchIntent, 0)
        val normalizedQuery = query.replace(" ", "")

        val matched = installed.mapNotNull { ri ->
            val label = ri.loadLabel(pm).toString().lowercase()
            val normalizedLabel = label.replace(" ", "")
            val pkg = ri.activityInfo.packageName.lowercase()
            val score = when {
                label == query || label == canonical -> 100
                normalizedLabel == normalizedQuery -> 95
                label.startsWith(query) || label.startsWith(canonical) -> 80
                label.contains(query) || label.contains(canonical) -> 65
                pkg.contains(canonical.replace(" ", "")) || pkg.contains(normalizedQuery) -> 50
                else -> 0
            }
            if (score > 0) ri to score else null
        }.maxByOrNull { it.second }?.first

        return if (matched != null) {
            val intent = pm.getLaunchIntentForPackage(matched.activityInfo.packageName)
            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                runCatching { context.startActivity(intent) }
                    .fold(
                        onSuccess = { "Opened ${matched.loadLabel(pm)}" },
                        onFailure = { "Could not launch ${matched.loadLabel(pm)}" }
                    )
            } else {
                "Could not launch ${matched.loadLabel(pm)}"
            }
        } else {
            "App not found: $rawName"
        }
    }

    fun setAlarm(context: Context, hour: Int, minute: Int, label: String): String {
        val h = if (hour in 0..23) hour else 7
        val m = if (minute in 0..59) minute else 0
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, h)
            putExtra(AlarmClock.EXTRA_MINUTES, m)
            putExtra(AlarmClock.EXTRA_MESSAGE, label.ifBlank { "Raisa Alarm" })
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            String.format("Alarm set for %02d:%02d", h, m)
        }.getOrElse { "Could not open Alarm app." }
    }

    fun startTimer(context: Context, seconds: Int, label: String): String {
        val secs = if (seconds > 0) seconds else 60
        val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
            putExtra(AlarmClock.EXTRA_LENGTH, secs)
            putExtra(AlarmClock.EXTRA_MESSAGE, label.ifBlank { "Raisa Timer" })
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            "Timer started for ${secs}s"
        }.getOrElse { "Could not start Timer." }
    }

    fun toggleFlashlight(context: Context, mode: String): String {
        val cm = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
            ?: return "Flashlight unavailable."
        return runCatching {
            val cameraId = cm.cameraIdList.firstOrNull { id ->
                cm.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return "This device does not have a flashlight."

            val m = mode.lowercase().trim()
            val nextState = when {
                m in listOf("on", "enable", "true", "চালু", "জ্বালাও", "অন") -> true
                m in listOf("off", "disable", "false", "বন্ধ", "নিভাও", "অফ") -> false
                else -> !torchEnabled
            }
            cm.setTorchMode(cameraId, nextState)
            torchEnabled = nextState
            if (nextState) "Flashlight turned ON" else "Flashlight turned OFF"
        }.getOrElse { "Could not toggle flashlight." }
    }

    fun lookupContactNumber(context: Context, nameOrNumber: String): String? {
        val normalized = normalizeBanglaDigits(nameOrNumber.trim())
        val onlyPhoneChars = normalized.replace(Regex("[^0-9+]"), "")
        if (onlyPhoneChars.length >= 5 && onlyPhoneChars.count { it.isDigit() } >= 5) {
            return onlyPhoneChars
        }
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return null
        }

        // 1. Standard Android contact filter lookup
        val filteredMatch = runCatching {
            val uri = Uri.withAppendedPath(
                ContactsContract.CommonDataKinds.Phone.CONTENT_FILTER_URI,
                Uri.encode(normalized)
            )
            context.contentResolver.query(
                uri,
                arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull()
        if (!filteredMatch.isNullOrBlank()) return normalizeBanglaDigits(filteredMatch)

        // 2. Fallback substring scan (handles partial Bangla/English names)
        val needle = normalized.lowercase()
        if (needle.length < 2) return null
        return runCatching {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                    ContactsContract.CommonDataKinds.Phone.NUMBER
                ),
                null,
                null,
                null
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    val name = cursor.getString(0).orEmpty().lowercase()
                    val num = cursor.getString(1).orEmpty()
                    if (name.contains(needle) || needle.contains(name) && name.length >= 2) {
                        return@use normalizeBanglaDigits(num)
                    }
                }
                null
            }
        }.getOrNull()
    }

    private fun normalizeWhatsAppNumber(raw: String): String {
        val digits = normalizeBanglaDigits(raw).replace(Regex("[^0-9]"), "")
        return when {
            // Bangladesh local mobile numbers: 01XXXXXXXXX -> 8801XXXXXXXXX
            digits.length == 11 && digits.startsWith("01") -> "88$digits"
            // If user gave 00 prefix, strip it
            digits.startsWith("00") -> digits.removePrefix("00")
            else -> digits
        }
    }

    fun placeCall(context: Context, target: String): String {
        val hasContactsPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
        val number = lookupContactNumber(context, target)
            ?: return if (!hasContactsPerm && target.none { it.isDigit() }) {
                "কন্টাক্ট পারমিশন দেওয়া নেই। Settings থেকে Contacts & Phone allow করো।"
            } else {
                "No contact number found for \"$target\"."
            }

        val hasCallPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CALL_PHONE
        ) == PackageManager.PERMISSION_GRANTED
        val intent = Intent(if (hasCallPerm) Intent.ACTION_CALL else Intent.ACTION_DIAL).apply {
            data = Uri.parse("tel:$number")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            if (hasCallPerm) "Calling $target" else "Opened dialer for $target"
        }.getOrElse { "Could not open phone dialer." }
    }

    fun openWhatsApp(context: Context, target: String, message: String): String {
        val rawNumber = lookupContactNumber(context, target)
        if (rawNumber.isNullOrBlank()) {
            return openAppByName(context, "WhatsApp")
        }
        val waNumber = normalizeWhatsAppNumber(rawNumber)
        val encoded = URLEncoder.encode(message, "UTF-8")
        val uri = Uri.parse("https://wa.me/$waNumber?text=$encoded")

        val pm = context.packageManager
        val preferredPkg = listOf("com.whatsapp", "com.whatsapp.w4b")
            .firstOrNull { pm.getLaunchIntentForPackage(it) != null }

        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                if (preferredPkg != null) setPackage(preferredPkg)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            "Opened WhatsApp chat with $target"
        }.getOrElse {
            runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                "Opened WhatsApp chat with $target"
            }.getOrElse { "WhatsApp is not installed or could not be opened." }
        }
    }

    fun openSms(context: Context, target: String, body: String): String {
        val number = lookupContactNumber(context, target).orEmpty()
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$number")).apply {
            if (body.isNotBlank()) putExtra("sms_body", body)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            "Opened SMS to $target"
        }.getOrElse { "Could not open Messages app." }
    }

    fun openSettings(context: Context, section: String): String {
        val action = when (section.lowercase().trim()) {
            "wifi", "ওয়াইফাই", "ওয়াইফাই" -> Settings.ACTION_WIFI_SETTINGS
            "bluetooth", "ব্লুটুথ" -> Settings.ACTION_BLUETOOTH_SETTINGS
            "display", "ডিসপ্লে", "ব্রাইটনেস" -> Settings.ACTION_DISPLAY_SETTINGS
            "sound", "সাউন্ড" -> Settings.ACTION_SOUND_SETTINGS
            "apps", "অ্যাপস" -> Settings.ACTION_APPLICATION_SETTINGS
            "battery", "ব্যাটারি" -> Settings.ACTION_BATTERY_SAVER_SETTINGS
            "location", "লোকেশন" -> Settings.ACTION_LOCATION_SOURCE_SETTINGS
            "notification_listener" -> Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS
            "write_settings" -> Settings.ACTION_MANAGE_WRITE_SETTINGS
            else -> Settings.ACTION_SETTINGS
        }
        return runCatching {
            val intent = Intent(action).apply {
                if (action == Settings.ACTION_MANAGE_WRITE_SETTINGS) {
                    data = Uri.parse("package:${context.packageName}")
                }
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            "Opened Settings (${section.ifBlank { "main" }})"
        }.getOrElse { "Could not open Settings." }
    }

    fun searchYouTube(context: Context, query: String): String {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return openAppByName(context, "YouTube")
        val encoded = URLEncoder.encode(trimmed, "UTF-8")
        val uri = Uri.parse("https://www.youtube.com/results?search_query=$encoded")
        return runCatching {
            val appIntent = Intent(Intent.ACTION_SEARCH).apply {
                setPackage("com.google.android.youtube")
                putExtra("query", trimmed)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (appIntent.resolveActivity(context.packageManager) != null) {
                context.startActivity(appIntent)
            } else {
                val webIntent = Intent(Intent.ACTION_VIEW, uri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(webIntent)
            }
            "Showing YouTube results for \"$trimmed\""
        }.getOrElse {
            runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                "Showing YouTube results for \"$trimmed\""
            }.getOrElse { "Could not open YouTube." }
        }
    }

    fun openSafeUrl(context: Context, rawUrl: String): String {
        val normalized = if (rawUrl.startsWith("http://") || rawUrl.startsWith("https://")) {
            rawUrl
        } else {
            "https://$rawUrl"
        }
        val uri = Uri.parse(normalized)
        if (uri.scheme !in listOf("http", "https")) {
            return "Blocked unsupported URL scheme."
        }
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            "Opened $normalized"
        }.getOrElse { "Could not open link." }
    }

    fun adjustVolume(context: Context, command: String): String {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return "Audio unavailable."
        val cmd = normalizeBanglaDigits(command.lowercase().trim())
        val numeric = Regex("\\d+").find(cmd)?.value?.toIntOrNull()
        return when {
            numeric != null -> setMediaVolumePercent(context, numeric)
            cmd in listOf("up", "increase", "raise", "louder", "বাড়াও", "বাড়াও") -> {
                am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
                "Volume increased"
            }
            cmd in listOf("down", "decrease", "lower", "quieter", "কমাও") -> {
                am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
                "Volume decreased"
            }
            cmd in listOf("mute", "silent", "মিউট") -> setMediaVolumePercent(context, 0)
            cmd in listOf("full", "max", "ফুল") -> setMediaVolumePercent(context, 100)
            else -> "Volume adjusted"
        }
    }

    fun setMediaVolumePercent(context: Context, percent: Int): String {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return "Audio unavailable."
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val clamped = percent.coerceIn(0, 100)
        val targetVol = (max * clamped / 100f).toInt()
        am.setStreamVolume(AudioManager.STREAM_MUSIC, targetVol, AudioManager.FLAG_SHOW_UI)
        return "Volume set to $clamped%"
    }

    fun isNotificationAccessEnabled(context: Context): Boolean {
        val flat = Settings.Secure.getString(
            context.contentResolver,
            "enabled_notification_listeners"
        ).orEmpty()
        return flat.contains(context.packageName)
    }

    fun getDeviceInfoSummary(context: Context): String {
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        val batteryPct = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
        val stat = StatFs(Environment.getDataDirectory().path)
        val freeGb = (stat.availableBlocksLong * stat.blockSizeLong) / (1024.0 * 1024.0 * 1024.0)
        val totalGb = (stat.blockCountLong * stat.blockSizeLong) / (1024.0 * 1024.0 * 1024.0)
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(memInfo)
        val freeRamGb = memInfo.availMem / (1024.0 * 1024.0 * 1024.0)
        val totalRamGb = memInfo.totalMem / (1024.0 * 1024.0 * 1024.0)
        return String.format(
            "Device: %s %s\nAndroid: %s (API %d)\nBattery: %d%%\nRAM: %.1f / %.1f GB free\nStorage: %.1f / %.1f GB free",
            Build.MANUFACTURER,
            Build.MODEL,
            Build.VERSION.RELEASE,
            Build.VERSION.SDK_INT,
            batteryPct,
            freeRamGb,
            totalRamGb,
            freeGb,
            totalGb
        )
    }

    fun shareHtmlFile(context: Context, projectName: String, html: String) {
        val dir = File(context.cacheDir, "forge").apply { mkdirs() }
        val safeName = projectName.lowercase().replace(Regex("[^a-z0-9]+"), "_").ifBlank { "humu_forge" }
        val file = File(dir, "$safeName.html")
        file.writeText(html)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/html"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, projectName)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, "Share $projectName").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }
}
