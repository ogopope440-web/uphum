package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.SentimentSatisfied
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.GeminiFemaleVoices
import com.example.data.LanguageMode
import com.example.data.PersonaMode
import com.example.data.ResponseStyle
import com.example.data.parseApiKeys
import com.example.tools.PhoneTools
import com.example.ui.HumuUiState
import com.example.ui.theme.BorderGlow
import com.example.ui.theme.CardViolet
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.IconTilePurple
import com.example.ui.theme.NeonOrchid
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.SwitchTrackOff
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidMidnight

private val liveVoiceModels = listOf(
    "Auto - Natural Female (Gemini TTS)",
    "Device Natural TTS"
)

private val speedOptions = listOf(0.75f, 0.90f, 1.00f, 1.15f, 1.30f, 1.50f)

private val brainModels = listOf(
    "gemini-3.5-flash-lite",
    "gemini-4-hydrogen"
)

@Composable
fun SettingsScreen(
    uiState: HumuUiState,
    onUpdateUserName: (String) -> Unit,
    onUpdatePersona: (PersonaMode) -> Unit,
    onUpdateLanguage: (LanguageMode) -> Unit,
    onUpdateResponseStyle: (ResponseStyle) -> Unit,
    onUpdatePreferredVoice: (String) -> Unit,
    onUpdateLiveVoiceModel: (String) -> Unit,
    onUpdateSpeechSpeed: (Float) -> Unit,
    onUpdateVoiceReplies: (Boolean) -> Unit,
    onUpdateVoiceVolume: (Float) -> Unit,
    onUpdateListenOnOpen: (Boolean) -> Unit,
    onUpdateHeyHumu: (Boolean) -> Unit,
    onUpdateBrainModel: (String) -> Unit,
    onSaveBrainKeys: (String) -> Unit,
    onSaveAndTestBrainKeys: (String) -> Unit,
    onSaveVoiceKeys: (String) -> Unit,
    onSaveAndTestVoiceKeys: (String) -> Unit,
    onCheckConnection: () -> Unit,
    onTestVoice: () -> Unit,
    onPreviewVoice: (String) -> Unit,
    onClearConnectionMessage: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val s = uiState.settings

    var showNameDialog by remember { mutableStateOf(false) }
    var showPersonaDialog by remember { mutableStateOf(false) }
    var showLangDialog by remember { mutableStateOf(false) }
    var showStyleDialog by remember { mutableStateOf(false) }
    var showVoiceDialog by remember { mutableStateOf(false) }
    var showLiveModelDialog by remember { mutableStateOf(false) }
    var showSpeedDialog by remember { mutableStateOf(false) }
    var showVolumeDialog by remember { mutableStateOf(false) }
    var showBrainModelDialog by remember { mutableStateOf(false) }
    var permRefreshKey by remember { mutableIntStateOf(0) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) permRefreshKey++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notifAccessOn = remember(permRefreshKey) { PhoneTools.isNotificationAccessEnabled(context) }
    val overlayOn = remember(permRefreshKey) { Settings.canDrawOverlays(context) }
    val writeSettingsOn = remember(permRefreshKey) { Settings.System.canWrite(context) }
    val contactsOn = remember(permRefreshKey) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED
    }
    val callPhoneOn = remember(permRefreshKey) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED
    }
    val batteryIgnored = remember(permRefreshKey) {
        val pm = context.getSystemService(PowerManager::class.java)
        pm?.isIgnoringBatteryOptimizations(context.packageName) == true
    }

    val contactsCallPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        permRefreshKey++
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidMidnight)
            .statusBarsPadding()
    ) {
        // Header matching Screenshot 2 verbatim
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_humu_logo),
                contentDescription = stringResource(R.string.cd_humu_portrait),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(50.dp)
                    .clip(CircleShape)
                    .border(1.5.dp, IconTilePurple, CircleShape)
            )
            Spacer(Modifier.width(14.dp))
            Text(
                text = "Settings",
                style = MaterialTheme.typography.displayLarge.copy(
                    fontFamily = OutfitFontFamily,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = Color.White
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 122.dp)
        ) {
            // 1. ABOUT HER
            SectionLabel("ABOUT HER")
            SettingsGroupCard {
                SettingsRowItem(
                    icon = Icons.Filled.AutoAwesome,
                    title = "Assistant name",
                    subtitle = s.assistantName,
                    showChevron = false,
                    onClick = {}
                )
                SettingsRowItem(
                    icon = Icons.Filled.Person,
                    title = "Your name",
                    subtitle = s.userName,
                    tag = "settings_your_name",
                    onClick = { showNameDialog = true }
                )
                SettingsRowItem(
                    icon = Icons.Filled.SentimentSatisfied,
                    title = "Personality",
                    subtitle = s.personaMode.labelEn,
                    onClick = { showPersonaDialog = true }
                )
                SettingsRowItem(
                    icon = Icons.Filled.Language,
                    title = "Language",
                    subtitle = s.languageMode.label,
                    onClick = { showLangDialog = true }
                )
                SettingsRowItem(
                    icon = Icons.Filled.Tune,
                    title = "Response style",
                    subtitle = s.responseStyle.label,
                    onClick = { showStyleDialog = true }
                )
            }

            // 2. HOW SHE SOUNDS
            SectionLabel("HOW SHE SOUNDS")
            SettingsGroupCard {
                SettingsRowItem(
                    icon = Icons.Filled.RecordVoiceOver,
                    title = "Voice",
                    subtitle = s.preferredVoice,
                    onClick = { showVoiceDialog = true }
                )
                SettingsSwitchRow(
                    icon = Icons.Filled.GraphicEq,
                    title = "Human-like voice in chat",
                    subtitle = if (s.voiceRepliesEnabled) "On - natural voice for replies" else "Off - phone's silent replies",
                    checked = s.voiceRepliesEnabled,
                    onCheckedChange = onUpdateVoiceReplies
                )
                SettingsRowItem(
                    icon = Icons.Filled.AutoAwesome,
                    title = "Live voice model",
                    subtitle = s.liveVoiceModel,
                    onClick = { showLiveModelDialog = true }
                )
                SettingsRowItem(
                    icon = Icons.Filled.Speed,
                    title = "Speech speed",
                    subtitle = String.format("%.2fx", s.speechSpeed),
                    onClick = { showSpeedDialog = true }
                )
                SettingsRowItem(
                    icon = Icons.Filled.VolumeUp,
                    title = "Voice volume",
                    subtitle = "${(s.voiceVolume * 100).toInt()}%",
                    onClick = { showVolumeDialog = true }
                )
                SettingsRowItem(
                    icon = Icons.Filled.PlayArrow,
                    title = "Test current voice",
                    subtitle = "Hear ${s.preferredVoice.substringBefore(" -")} aloud",
                    tag = "settings_test_voice",
                    showChevron = false,
                    onClick = onTestVoice
                )
            }

            // 3. LISTENING
            SectionLabel("LISTENING")
            SettingsGroupCard {
                SettingsSwitchRow(
                    icon = Icons.Filled.Hearing,
                    title = "Listen when the app opens",
                    subtitle = "Starts listening as soon as you open Raisa",
                    checked = s.listenOnOpen,
                    onCheckedChange = onUpdateListenOnOpen
                )
                val bgPermLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestMultiplePermissions()
                ) { grants ->
                    if (grants[Manifest.permission.RECORD_AUDIO] == true) {
                        onUpdateHeyHumu(true)
                    }
                }
                SettingsSwitchRow(
                    icon = Icons.Filled.Mic,
                    title = "Hey Raisa (Background)",
                    subtitle = if (uiState.isBackgroundListening) {
                        "Active • listening in background (say \"রাইসা\")"
                    } else {
                        "Wakes up when you say \"Raisa\", even when app is closed"
                    },
                    checked = s.heyHumuEnabled,
                    onCheckedChange = { enable ->
                        if (enable) {
                            val hasMic = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED
                            val needsNotif = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.POST_NOTIFICATIONS
                                ) != PackageManager.PERMISSION_GRANTED
                            if (hasMic && !needsNotif) {
                                onUpdateHeyHumu(true)
                            } else {
                                val perms = buildList {
                                    if (!hasMic) add(Manifest.permission.RECORD_AUDIO)
                                    if (needsNotif) add(Manifest.permission.POST_NOTIFICATIONS)
                                }.toTypedArray()
                                bgPermLauncher.launch(perms)
                            }
                        } else {
                            onUpdateHeyHumu(false)
                        }
                    }
                )
                SettingsRowItem(
                    icon = Icons.Filled.Layers,
                    title = "Colorful display over apps",
                    subtitle = if (overlayOn) "On" else "Off - tap to allow",
                    showChevron = false,
                    onClick = {
                        runCatching {
                            val intent = Intent(
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:${context.packageName}")
                            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            context.startActivity(intent)
                        }
                    }
                )
                SettingsRowItem(
                    icon = Icons.Filled.BatteryChargingFull,
                    title = "Keep running in background",
                    subtitle = if (batteryIgnored) "On - battery limit removed" else "Off - tap to remove battery limit",
                    onClick = {
                        runCatching {
                            val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            context.startActivity(intent)
                        }
                    }
                )
            }

            // 4. CONNECTIONS — exact Brain key & Voice keys cards matching screenshot
            SectionLabel("CONNECTIONS")
            Text(
                text = "Raisa talks and chats through your own keys. They are stored only on this phone. You can paste several keys separated by commas; they take turns if one hits its limit.",
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.5.sp, lineHeight = 21.sp),
                color = TextSecondary,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
            )
            Spacer(Modifier.height(8.dp))

            var brainKeyDraft by remember(s.brainKeysRaw) { mutableStateOf(s.brainKeysRaw) }
            var voiceKeyDraft by remember(s.voiceKeysRaw) { mutableStateOf(s.voiceKeysRaw) }
            val brainKeyCount = remember(s.brainKeysRaw) { parseApiKeys(s.brainKeysRaw).size }
            val voiceKeyCount = remember(s.voiceKeysRaw) { parseApiKeys(s.voiceKeysRaw).size }

            ApiKeyCard(
                title = "Brain key",
                subtitle = "Powers chat, live voice, phone control and Forge.",
                readyLabel = if (brainKeyCount > 0) "$brainKeyCount key${if (brainKeyCount > 1) "s" else ""} ready" else "Built-in ready",
                keyValue = brainKeyDraft,
                onKeyChange = { brainKeyDraft = it },
                placeholder = "Paste Gemini API key(s)...",
                saveButtonText = "Save brain key",
                isTesting = uiState.isTestingBrainKey,
                statusText = uiState.brainKeyStatus,
                statusOk = uiState.brainKeyOk,
                saveTag = "settings_save_brain_key",
                testTag = "settings_test_brain_key",
                onSave = { onSaveBrainKeys(brainKeyDraft) },
                onSaveAndTest = { onSaveAndTestBrainKeys(brainKeyDraft) },
                onGetFreeKey = { PhoneTools.openSafeUrl(context, "https://aistudio.google.com/apikey") }
            )

            Spacer(Modifier.height(14.dp))

            ApiKeyCard(
                title = "Voice keys",
                subtitle = "Understands your speech, fast.",
                readyLabel = if (voiceKeyCount > 0) "$voiceKeyCount key${if (voiceKeyCount > 1) "s" else ""} ready" else "No key yet",
                readyIsPositive = voiceKeyCount > 0,
                keyValue = voiceKeyDraft,
                onKeyChange = { voiceKeyDraft = it },
                placeholder = "Paste Groq API key(s)...",
                saveButtonText = "Save voice keys",
                isTesting = uiState.isTestingVoiceKey,
                statusText = uiState.voiceKeyStatus,
                statusOk = uiState.voiceKeyOk,
                saveTag = "settings_save_voice_key",
                testTag = "settings_test_voice_key",
                onSave = { onSaveVoiceKeys(voiceKeyDraft) },
                onSaveAndTest = { onSaveAndTestVoiceKeys(voiceKeyDraft) },
                onGetFreeKey = { PhoneTools.openSafeUrl(context, "https://console.groq.com/keys") }
            )

            if (!uiState.connectionCheckMessage.isNullOrBlank()) {
                Spacer(Modifier.height(8.dp))
                Surface(
                    color = Color(0xFF17263C),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onClearConnectionMessage)
                ) {
                    Text(
                        text = uiState.connectionCheckMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = EmeraldOnline,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            // 5. PHONE CONTROL
            SectionLabel("PHONE CONTROL")
            SettingsGroupCard {
                SettingsRowItem(
                    icon = Icons.Filled.TouchApp,
                    title = "Screen control",
                    subtitle = "Tap to open Accessibility settings",
                    onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    }
                )
                SettingsRowItem(
                    icon = Icons.Filled.Notifications,
                    title = "Notification access\n(Phone monitor)",
                    subtitle = if (notifAccessOn) "On - can read & reply to messages" else "Off - tap to allow",
                    onClick = { PhoneTools.openSettings(context, "notification_listener") }
                )
                SettingsRowItem(
                    icon = Icons.Filled.Tune,
                    title = "System settings access",
                    subtitle = if (writeSettingsOn) "On - can adjust brightness & rotation" else "Off - tap to allow",
                    onClick = { PhoneTools.openSettings(context, "write_settings") }
                )
                SettingsRowItem(
                    icon = Icons.Filled.Person,
                    title = "Contacts & Phone access",
                    subtitle = if (contactsOn && callPhoneOn) {
                        "On - calls & WhatsApp ready"
                    } else {
                        "Off - tap to allow calling & contacts"
                    },
                    onClick = {
                        if (contactsOn && callPhoneOn) {
                            PhoneTools.openSettings(context, "apps")
                        } else {
                            val perms = buildList {
                                if (!contactsOn) add(Manifest.permission.READ_CONTACTS)
                                if (!callPhoneOn) add(Manifest.permission.CALL_PHONE)
                            }.toTypedArray()
                            contactsCallPermLauncher.launch(perms)
                        }
                    }
                )
            }

            // 6. ADVANCED
            SectionLabel("ADVANCED")
            SettingsGroupCard {
                SettingsRowItem(
                    icon = Icons.Filled.Tune,
                    title = "Brain model",
                    subtitle = s.brainModel,
                    onClick = { showBrainModelDialog = true }
                )
            }
            Spacer(Modifier.height(12.dp))
            OutlinedButton(
                onClick = onCheckConnection,
                shape = RoundedCornerShape(28.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, BorderGlow),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("settings_check_live_button")
            ) {
                Text(
                    text = "Check live and natural voice models",
                    color = Color(0xFFA78BFA),
                    style = MaterialTheme.typography.titleMedium
                )
            }

            // 7. ABOUT
            SectionLabel("ABOUT")
            SettingsGroupCard {
                SettingsRowItem(
                    icon = Icons.Filled.AutoAwesome,
                    title = "Raisa Version",
                    subtitle = "0.2.0 • Native Compose",
                    showChevron = false,
                    onClick = {}
                )
            }
        }
    }

    // --- Dialogs ---
    if (showNameDialog) {
        var draft by remember { mutableStateOf(s.userName) }
        AlertDialog(
            onDismissRequest = { showNameDialog = false },
            containerColor = CardViolet,
            title = { Text("Your name", color = Color.White) },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onUpdateUserName(draft)
                    showNameDialog = false
                }) { Text("Save", color = NeonOrchid) }
            },
            dismissButton = {
                TextButton(onClick = { showNameDialog = false }) { Text("Cancel", color = TextSecondary) }
            }
        )
    }

    if (showPersonaDialog) {
        OptionPickerDialog(
            title = "Personality",
            options = PersonaMode.entries.map { it.labelEn to "${it.labelBn} — ${it.description}" },
            selectedIndex = PersonaMode.entries.indexOf(s.personaMode),
            onSelect = { idx ->
                onUpdatePersona(PersonaMode.entries[idx])
                showPersonaDialog = false
            },
            onDismiss = { showPersonaDialog = false }
        )
    }

    if (showLangDialog) {
        OptionPickerDialog(
            title = "Language",
            options = LanguageMode.entries.map { it.label to "" },
            selectedIndex = LanguageMode.entries.indexOf(s.languageMode),
            onSelect = { idx ->
                onUpdateLanguage(LanguageMode.entries[idx])
                showLangDialog = false
            },
            onDismiss = { showLangDialog = false }
        )
    }

    if (showStyleDialog) {
        OptionPickerDialog(
            title = "Response style",
            options = ResponseStyle.entries.map { it.label to it.instruction },
            selectedIndex = ResponseStyle.entries.indexOf(s.responseStyle),
            onSelect = { idx ->
                onUpdateResponseStyle(ResponseStyle.entries[idx])
                showStyleDialog = false
            },
            onDismiss = { showStyleDialog = false }
        )
    }

    if (showVoiceDialog) {
        val currentVoiceName = s.preferredVoice.substringBefore(" -").trim().lowercase()
        val matchedIdx = GeminiFemaleVoices.all.indexOfFirst {
            it.name.lowercase() == currentVoiceName
        }.coerceAtLeast(0)
        OptionPickerDialog(
            title = "Gemini Female Voices (${GeminiFemaleVoices.all.size})",
            options = GeminiFemaleVoices.all.map { it.name to "${it.style} • Female" },
            selectedIndex = matchedIdx,
            onPreview = { idx -> onPreviewVoice(GeminiFemaleVoices.all[idx].label) },
            onSelect = { idx ->
                onUpdatePreferredVoice(GeminiFemaleVoices.all[idx].label)
                showVoiceDialog = false
            },
            onDismiss = { showVoiceDialog = false }
        )
    }

    if (showLiveModelDialog) {
        OptionPickerDialog(
            title = "Live voice model",
            options = liveVoiceModels.map { it to "" },
            selectedIndex = liveVoiceModels.indexOf(s.liveVoiceModel).coerceAtLeast(0),
            onSelect = { idx ->
                onUpdateLiveVoiceModel(liveVoiceModels[idx])
                showLiveModelDialog = false
            },
            onDismiss = { showLiveModelDialog = false }
        )
    }

    if (showSpeedDialog) {
        OptionPickerDialog(
            title = "Speech speed",
            options = speedOptions.map { String.format("%.2fx", it) to "" },
            selectedIndex = speedOptions.indexOfFirst { kotlin.math.abs(it - s.speechSpeed) < 0.02f }.coerceAtLeast(2),
            onSelect = { idx ->
                onUpdateSpeechSpeed(speedOptions[idx])
                showSpeedDialog = false
            },
            onDismiss = { showSpeedDialog = false }
        )
    }

    if (showVolumeDialog) {
        var vol by remember { mutableFloatStateOf(s.voiceVolume) }
        AlertDialog(
            onDismissRequest = { showVolumeDialog = false },
            containerColor = CardViolet,
            title = { Text("Voice volume (${(vol * 100).toInt()}%)", color = Color.White) },
            text = {
                Slider(
                    value = vol,
                    onValueChange = { vol = it },
                    colors = SliderDefaults.colors(thumbColor = ElectricViolet, activeTrackColor = ElectricViolet)
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onUpdateVoiceVolume(vol)
                    showVolumeDialog = false
                }) { Text("Save", color = NeonOrchid) }
            },
            dismissButton = {
                TextButton(onClick = { showVolumeDialog = false }) { Text("Cancel", color = TextSecondary) }
            }
        )
    }

    if (showBrainModelDialog) {
        OptionPickerDialog(
            title = "Brain model",
            options = brainModels.map { it to if (it.contains("lite")) "Ultra-fast responses" else "Higher reasoning quality" },
            selectedIndex = brainModels.indexOf(s.brainModel).coerceAtLeast(0),
            onSelect = { idx ->
                onUpdateBrainModel(brainModels[idx])
                showBrainModelDialog = false
            },
            onDismiss = { showBrainModelDialog = false }
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(top = 20.dp, bottom = 10.dp, start = 4.dp)
    ) {
        Icon(
            imageVector = Icons.Filled.AutoAwesome,
            contentDescription = null,
            tint = Color(0xFFBBA8FF),
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(
                fontFamily = OutfitFontFamily,
                fontSize = 13.sp,
                letterSpacing = 2.6.sp,
                fontWeight = FontWeight.Medium
            ),
            color = Color.White.copy(alpha = 0.88f)
        )
    }
}

@Composable
private fun SettingsGroupCard(content: @Composable () -> Unit) {
    Surface(
        color = CardViolet,
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, BorderGlow, RoundedCornerShape(24.dp))
    ) {
        Column(modifier = Modifier.padding(vertical = 6.dp)) {
            content()
        }
    }
}

@Composable
private fun SettingsRowItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    showChevron: Boolean = true,
    tag: String = "",
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .then(if (tag.isNotEmpty()) Modifier.testTag(tag) else Modifier)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(IconTilePurple)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = Color.White,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 16.5.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = Color.White
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                color = TextSecondary
            )
        }
        if (showChevron) {
            Icon(
                imageVector = Icons.Filled.ChevronRight,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.72f),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(IconTilePurple)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = Color.White,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 16.5.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = Color.White
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                color = TextSecondary
            )
        }
        Spacer(Modifier.width(10.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = Color(0xFF9353FA),
                uncheckedThumbColor = Color(0xFF6B6285),
                uncheckedTrackColor = SwitchTrackOff,
                uncheckedBorderColor = BorderGlow
            )
        )
    }
}

@Composable
private fun OptionPickerDialog(
    title: String,
    options: List<Pair<String, String>>,
    selectedIndex: Int,
    onPreview: ((Int) -> Unit)? = null,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardViolet,
        title = { Text(title, color = Color.White) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                options.forEachIndexed { idx, (label, desc) ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (idx == selectedIndex) Color(0xFF281A52) else Color.Transparent)
                            .clickable { onSelect(idx) }
                            .padding(start = 12.dp, end = if (onPreview != null) 4.dp else 12.dp, top = 8.dp, bottom = 8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(label, color = if (idx == selectedIndex) Color(0xFFD8B4FE) else Color.White, style = MaterialTheme.typography.titleMedium)
                            if (desc.isNotBlank()) {
                                Text(desc, color = TextSecondary, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                        if (onPreview != null) {
                            IconButton(
                                onClick = { onPreview(idx) },
                                modifier = Modifier.testTag("preview_voice_$idx")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PlayArrow,
                                    contentDescription = "Preview $label",
                                    tint = NeonOrchid
                                )
                            }
                        }
                        if (idx == selectedIndex) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = NeonOrchid,
                                modifier = Modifier.padding(end = if (onPreview != null) 8.dp else 0.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = TextSecondary) }
        }
    )
}

@Composable
private fun ApiKeyCard(
    title: String,
    subtitle: String,
    readyLabel: String,
    readyIsPositive: Boolean = true,
    keyValue: String,
    onKeyChange: (String) -> Unit,
    placeholder: String,
    saveButtonText: String,
    isTesting: Boolean,
    statusText: String?,
    statusOk: Boolean?,
    saveTag: String,
    testTag: String,
    onSave: () -> Unit,
    onSaveAndTest: () -> Unit,
    onGetFreeKey: () -> Unit
) {
    var showKey by remember { mutableStateOf(false) }

    SettingsGroupCard {
        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 18.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = OutfitFontFamily,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = Color.White,
                    modifier = Modifier.weight(1f)
                )
                if (readyIsPositive) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = readyLabel,
                        tint = Color(0xFF2DD4BF),
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = readyLabel,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = Color(0xFF2DD4BF)
                    )
                } else {
                    Text(
                        text = readyLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
                color = TextSecondary
            )

            Spacer(Modifier.height(16.dp))

            OutlinedTextField(
                value = keyValue,
                onValueChange = onKeyChange,
                placeholder = {
                    Text(
                        text = placeholder,
                        color = TextSecondary.copy(alpha = 0.55f)
                    )
                },
                singleLine = true,
                visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation('•'),
                trailingIcon = {
                    IconButton(onClick = { showKey = !showKey }) {
                        Icon(
                            imageVector = if (showKey) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                            contentDescription = if (showKey) "Hide key" else "Show key",
                            tint = TextSecondary
                        )
                    }
                },
                shape = RoundedCornerShape(30.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = VoidMidnight,
                    unfocusedContainerColor = VoidMidnight,
                    focusedBorderColor = NeonOrchid,
                    unfocusedBorderColor = BorderGlow,
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("${saveTag}_input")
            )

            Spacer(Modifier.height(14.dp))

            Button(
                onClick = onSave,
                shape = RoundedCornerShape(28.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF9B6BFF)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag(saveTag)
            ) {
                Text(
                    text = saveButtonText,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = Color.White
                )
            }

            Spacer(Modifier.height(12.dp))

            OutlinedButton(
                onClick = onSaveAndTest,
                enabled = !isTesting,
                shape = RoundedCornerShape(28.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, BorderGlow),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag(testTag)
            ) {
                if (isTesting) {
                    CircularProgressIndicator(
                        color = Color(0xFFBBA8FF),
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                } else {
                    Text(
                        text = "Save and test",
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.5.sp),
                        color = Color(0xFFA78BFA)
                    )
                }
            }

            if (!statusText.isNullOrBlank()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (statusOk == true) Color(0xFF2DD4BF) else Color(0xFFFB7185)
                )
            }

            Spacer(Modifier.height(14.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onGetFreeKey)
                    .padding(horizontal = 4.dp, vertical = 8.dp)
            ) {
                Text(
                    text = "Get a free key",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = Color(0xFFBBA8FF)
                )
                Spacer(Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.Filled.OpenInNew,
                    contentDescription = "Open key portal",
                    tint = Color(0xFFBBA8FF),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
