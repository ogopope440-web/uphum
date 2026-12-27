package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.SupportedLanguages
import com.example.data.TranslatorLang
import com.example.ui.HumuUiState
import com.example.ui.theme.BorderGlow
import com.example.ui.theme.CardViolet
import com.example.ui.theme.CoralError
import com.example.ui.theme.CyanSpark
import com.example.ui.theme.DeepPurpleContainer
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.HotMagenta
import com.example.ui.theme.HumuGradients
import com.example.ui.theme.NeonOrchid
import com.example.ui.theme.TextSecondary

@Composable
fun TranslatorScreen(
    uiState: HumuUiState,
    onBack: () -> Unit,
    onSetMyLang: (TranslatorLang) -> Unit,
    onSetPartnerLang: (TranslatorLang) -> Unit,
    onSwapLangs: () -> Unit,
    onSpeakMe: () -> Unit,
    onSpeakPartner: () -> Unit,
    onTranslateText: (String) -> Unit,
    onReplay: (String, String) -> Unit,
    onClear: () -> Unit
) {
    val context = LocalContext.current
    var draft by remember { mutableStateOf("") }
    var showMyMenu by remember { mutableStateOf(false) }
    var showPartnerMenu by remember { mutableStateOf(false) }
    var pendingMe by remember { mutableStateOf(true) }

    val micPerm = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            if (pendingMe) onSpeakMe() else onSpeakPartner()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(HumuGradients.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        // Header
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("translator_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back),
                    tint = Color.White
                )
            }
            Icon(Icons.Filled.Translate, contentDescription = null, tint = HotMagenta)
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.translator_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White
                )
                Text(
                    text = stringResource(R.string.translator_subtitle),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }
            IconButton(
                onClick = onClear,
                modifier = Modifier.testTag("translator_clear_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.DeleteOutline,
                    contentDescription = stringResource(R.string.cd_delete),
                    tint = TextSecondary
                )
            }
        }

        // Language picker bar
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 6.dp)
        ) {
            Surface(
                color = CardViolet,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .weight(1f)
                    .border(1.dp, NeonOrchid.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { showMyMenu = true }
                    .testTag("translator_my_lang")
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(12.dp)
                ) {
                    Text("আমার ভাষা", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    Text(
                        text = uiState.myLang.nameBn,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White
                    )
                }
                DropdownMenu(expanded = showMyMenu, onDismissRequest = { showMyMenu = false }) {
                    SupportedLanguages.all.forEach { lang ->
                        DropdownMenuItem(
                            text = { Text("${lang.nameBn} (${lang.nameEn})") },
                            onClick = {
                                onSetMyLang(lang)
                                showMyMenu = false
                            }
                        )
                    }
                }
            }

            IconButton(
                onClick = onSwapLangs,
                modifier = Modifier
                    .padding(horizontal = 6.dp)
                    .clip(CircleShape)
                    .background(DeepPurpleContainer)
                    .testTag("translator_swap_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.SwapHoriz,
                    contentDescription = stringResource(R.string.cd_swap_lang),
                    tint = NeonOrchid
                )
            }

            Surface(
                color = CardViolet,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .weight(1f)
                    .border(1.dp, CyanSpark.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { showPartnerMenu = true }
                    .testTag("translator_partner_lang")
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(12.dp)
                ) {
                    Text("সামনের জনের ভাষা", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    Text(
                        text = uiState.partnerLang.nameBn,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White
                    )
                }
                DropdownMenu(expanded = showPartnerMenu, onDismissRequest = { showPartnerMenu = false }) {
                    SupportedLanguages.partnerOptions.forEach { lang ->
                        DropdownMenuItem(
                            text = { Text("${lang.nameBn} (${lang.nameEn})") },
                            onClick = {
                                onSetPartnerLang(lang)
                                showPartnerMenu = false
                            }
                        )
                    }
                }
            }
        }

        if (!uiState.translatorError.isNullOrBlank()) {
            Text(
                text = uiState.translatorError,
                style = MaterialTheme.typography.bodyMedium,
                color = CoralError,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )
        }

        // Translation history
        LazyColumn(
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            reverseLayout = true,
            modifier = Modifier.weight(1f)
        ) {
            if (uiState.isTranslating) {
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(CardViolet)
                            .padding(12.dp)
                    ) {
                        CircularProgressIndicator(color = NeonOrchid, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(10.dp))
                        Text("অনুবাদ হচ্ছে…", color = TextSecondary)
                    }
                }
            }

            if (uiState.translationTurns.isEmpty()) {
                item {
                    Surface(
                        color = CardViolet.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(R.string.translator_guide),
                            style = MaterialTheme.typography.bodyLarge,
                            color = TextSecondary,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(uiState.translationTurns, key = { it.id }) { turn ->
                    Surface(
                        color = if (turn.fromMe) DeepPurpleContainer else CardViolet,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                1.dp,
                                if (turn.fromMe) NeonOrchid.copy(alpha = 0.5f) else CyanSpark.copy(alpha = 0.45f),
                                RoundedCornerShape(18.dp)
                            )
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 12.dp, bottom = 12.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${if (turn.fromMe) "আমি" else "সামনের জন"} • ${turn.sourceLang} → ${turn.targetLang}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (turn.fromMe) NeonOrchid else CyanSpark
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = turn.originalText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = turn.translatedText,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            IconButton(
                                onClick = {
                                    val locale = if (turn.fromMe) {
                                        if (uiState.partnerLang.code == "auto") "en-US" else uiState.partnerLang.localeTag
                                    } else {
                                        uiState.myLang.localeTag
                                    }
                                    onReplay(turn.translatedText, locale)
                                },
                                modifier = Modifier.testTag("translator_replay_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.VolumeUp,
                                    contentDescription = stringResource(R.string.cd_replay),
                                    tint = Color.White
                                )
                            }
                        }
                    }
                }
            }
        }

        // Typed translation input
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
        ) {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                placeholder = { Text(stringResource(R.string.translator_text_hint), color = TextSecondary.copy(alpha = 0.7f)) },
                singleLine = true,
                shape = RoundedCornerShape(22.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = CardViolet,
                    unfocusedContainerColor = CardViolet,
                    focusedBorderColor = NeonOrchid,
                    unfocusedBorderColor = BorderGlow,
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("translator_text_input")
            )
            Spacer(Modifier.width(8.dp))
            IconButton(
                onClick = {
                    if (draft.isNotBlank()) {
                        onTranslateText(draft)
                        draft = ""
                    }
                },
                modifier = Modifier
                    .clip(CircleShape)
                    .background(ElectricViolet)
                    .testTag("translator_send_text_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = stringResource(R.string.cd_send), tint = Color.White)
            }
        }

        // Dual Big Voice Buttons: আমি বলছি | সামনের জন বলছে
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Button(
                onClick = {
                    pendingMe = true
                    val granted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED
                    if (granted) onSpeakMe()
                    else micPerm.launch(Manifest.permission.RECORD_AUDIO)
                },
                shape = RoundedCornerShape(20.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (uiState.translatorListeningMe == true) HotMagenta else NeonOrchid
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(58.dp)
                    .testTag("translator_mic_me")
            ) {
                Icon(Icons.Filled.Mic, contentDescription = null, tint = Color.White)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (uiState.translatorListeningMe == true) "শুনছি…" else stringResource(R.string.translator_i_speak),
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            }

            Button(
                onClick = {
                    pendingMe = false
                    val granted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED
                    if (granted) onSpeakPartner()
                    else micPerm.launch(Manifest.permission.RECORD_AUDIO)
                },
                shape = RoundedCornerShape(20.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (uiState.translatorListeningMe == false) ElectricViolet else CyanSpark
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(58.dp)
                    .testTag("translator_mic_partner")
            ) {
                Icon(Icons.Filled.Mic, contentDescription = null, tint = Color(0xFF001E33))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (uiState.translatorListeningMe == false) "শুনছি…" else stringResource(R.string.translator_partner_speaks),
                    color = Color(0xFF001E33),
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }
    }
}
