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

    private var torchEnabled = false

    private val appAliases: Map<String, List<String>> = mapOf(
        "whatsapp" to listOf("whatsapp", "হোয়াটসঅ্যাপ", "হোয়াটসঅ্যাপ", "ওয়াটসঅ্যাপ", "wa"),
        "youtube" to listOf("youtube", "ইউটিউব", "yt"),
        "facebook" to listOf("facebook", "ফেসবুক", "fb"),
        "messenger" to listOf("messenger", "মেসেঞ্জার"),
        "instagram" to listOf("instagram", "ইনস্টাগ্রাম", "insta"),
        "telegram" to listOf("telegram", "টেলিগ্রাম"),
        "tiktok" to listOf("tiktok", "টিকটক"),
        "imo" to listOf("imo", "ইমো"),
        "chrome" to listOf("chrome", "ক্রোম", "browser"),
        "gmail" to listOf("gmail", "জিমেইল", "mail"),
        "maps" to listOf("maps", "ম্যাপ", "ম্যাপস", "google maps"),
        "camera" to listOf("camera", "ক্যামেরা"),
        "gallery" to listOf("gallery", "photos", "গ্যালারি", "ফটোস"),
        "calculator" to listOf("calculator", "ক্যালকুলেটর"),
        "calendar" to listOf("calendar", "ক্যালেন্ডার"),
        "clock" to listOf("clock", "ঘড়ি", "alarm", "অ্যালার্ম"),
        "contacts" to listOf("contacts", "কন্টাক্ট"),
        "phone" to listOf("phone", "ফোন", "dialer"),
        "messages" to listOf("messages", "sms", "মেসেজ"),
        "files" to listOf("files", "ফাইল", "ফাইলস"),
        "play store" to listOf("play store", "প্লে স্টোর", "store"),
        "bkash" to listOf("bkash", "বিকাশ"),
        "nagad" to listOf("nagad", "নগদ"),
        "rocket" to listOf("rocket", "রকেট"),
        "settings" to listOf("settings", "সেটিংস")
    )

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
        val launchIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val installed = pm.queryIntentActivities(launchIntent, 0)

        val canonical = appAliases.entries.firstOrNull { (_, aliases) ->
            aliases.any { query.contains(it) || it.contains(query) }
        }?.key ?: query

        val matched = installed.firstOrNull { ri ->
            val label = ri.loadLabel(pm).toString().lowercase()
            val pkg = ri.activityInfo.packageName.lowercase()
            label.contains(query) || pkg.contains(query) ||
                label.contains(canonical) || pkg.contains(canonical)
        }

        return if (matched != null) {
            val intent = pm.getLaunchIntentForPackage(matched.activityInfo.packageName)
            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                runCatching { context.startActivity(intent) }
                "Opened ${matched.loadLabel(pm)}"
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

            val nextState = when (mode.lowercase()) {
                "on", "enable", "true" -> true
                "off", "disable", "false" -> false
                else -> !torchEnabled
            }
            cm.setTorchMode(cameraId, nextState)
            torchEnabled = nextState
            if (nextState) "Flashlight turned ON" else "Flashlight turned OFF"
        }.getOrElse { "Could not toggle flashlight." }
    }

    fun lookupContactNumber(context: Context, nameOrNumber: String): String? {
        val clean = nameOrNumber.trim()
        if (clean.any { it.isDigit() } && clean.replace(Regex("[^0-9+]"), "").length >= 5) {
            return clean.replace(Regex("[^0-9+]"), "")
        }
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return null
        }
        return runCatching {
            val uri = Uri.withAppendedPath(
                ContactsContract.CommonDataKinds.Phone.CONTENT_FILTER_URI,
                Uri.encode(clean)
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
    }

    fun placeCall(context: Context, target: String): String {
        val number = lookupContactNumber(context, target)
            ?: return "No contact number found for \"$target\"."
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
        val number = lookupContactNumber(context, target)?.replace(Regex("[^0-9]"), "")
        val encoded = URLEncoder.encode(message, "UTF-8")
        val url = if (!number.isNullOrBlank()) {
            "https://wa.me/$number?text=$encoded"
        } else {
            return openAppByName(context, "WhatsApp")
        }
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            "Opened WhatsApp chat with $target"
        }.getOrElse { "WhatsApp is not installed or could not be opened." }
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
            "wifi" -> Settings.ACTION_WIFI_SETTINGS
            "bluetooth" -> Settings.ACTION_BLUETOOTH_SETTINGS
            "display" -> Settings.ACTION_DISPLAY_SETTINGS
            "sound" -> Settings.ACTION_SOUND_SETTINGS
            "apps" -> Settings.ACTION_APPLICATION_SETTINGS
            "battery" -> Settings.ACTION_BATTERY_SAVER_SETTINGS
            "location" -> Settings.ACTION_LOCATION_SOURCE_SETTINGS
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
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        val intent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://www.youtube.com/results?search_query=$encoded")
        ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        return runCatching {
            context.startActivity(intent)
            "Showing YouTube results for \"$query\""
        }.getOrElse { "Could not open YouTube." }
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

    fun setMediaVolumePercent(context: Context, percent: Int): String {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return "Audio unavailable."
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val clamped = percent.coerceIn(0, 100)
        val targetVol = (max * clamped / 100f).toInt()
        am.setStreamVolume(AudioManager.STREAM_MUSIC, targetVol, 0)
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
