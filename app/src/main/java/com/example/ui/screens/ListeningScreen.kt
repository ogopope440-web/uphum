package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.VoiceOrbState
import com.example.ui.HumuUiState
import com.example.ui.components.VoiceOrb
import com.example.ui.theme.BorderGlow
import com.example.ui.theme.CardViolet
import com.example.ui.theme.CoralError
import com.example.ui.theme.HumuGradients
import com.example.ui.theme.NeonOrchid
import com.example.ui.theme.TextSecondary

@Composable
fun ListeningScreen(
    uiState: HumuUiState,
    onStartListening: () -> Unit,
    onStopListening: () -> Unit,
    onToggleMute: () -> Unit,
    onMinimize: () -> Unit,
    onEnd: () -> Unit
) {
    val context = LocalContext.current
    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) onStartListening()
    }

    LaunchedEffect(Unit) {
        if (uiState.settings.listenOnOpen && uiState.voiceState == VoiceOrbState.IDLE) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) onStartListening()
        }
    }

    val stateLabel = when (uiState.voiceState) {
        VoiceOrbState.LISTENING -> stringResource(R.string.listening_state)
        VoiceOrbState.THINKING -> stringResource(R.string.thinking_state)
        VoiceOrbState.SPEAKING -> stringResource(R.string.speaking_state)
        VoiceOrbState.IDLE -> stringResource(R.string.idle_voice_state)
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxSize()
            .background(HumuGradients.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
        // Top row
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            IconButton(
                onClick = onMinimize,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(CardViolet)
                    .testTag("listening_minimize_top")
            ) {
                Icon(
                    imageVector = Icons.Filled.KeyboardArrowDown,
                    contentDescription = stringResource(R.string.cd_minimize),
                    tint = Color.White
                )
            }
            Spacer(Modifier.weight(1f))
            Text(
                text = "Raisa Live Voice",
                style = MaterialTheme.typography.titleLarge,
                color = Color.White
            )
            Spacer(Modifier.weight(1f))
            Spacer(Modifier.size(48.dp))
        }

        Spacer(Modifier.weight(1f))

        // Animated Cosmic Planet Orb
        VoiceOrb(
            state = uiState.voiceState,
            size = 240.dp,
            tag = "listening_planet",
            onClick = {
                if (uiState.voiceState == VoiceOrbState.LISTENING || uiState.voiceState == VoiceOrbState.SPEAKING) {
                    onStopListening()
                } else {
                    val granted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED
                    if (granted) onStartListening()
                    else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
            }
        )

        Spacer(Modifier.height(28.dp))

        Text(
            text = stateLabel,
            style = MaterialTheme.typography.headlineMedium,
            color = NeonOrchid,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(14.dp))

        if (uiState.liveTranscript.isNotBlank()) {
            Surface(
                color = CardViolet,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, BorderGlow, RoundedCornerShape(18.dp))
            ) {
                Text(
                    text = "“${uiState.liveTranscript}”",
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(16.dp)
                )
            }
            Spacer(Modifier.height(12.dp))
        }

        if (uiState.lastVoiceReply.isNotBlank()) {
            Text(
                text = uiState.lastVoiceReply,
                style = MaterialTheme.typography.bodyLarge,
                color = TextSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 8.dp)
            )
        }

        if (!uiState.voiceError.isNullOrBlank()) {
            Spacer(Modifier.height(12.dp))
            Text(
                text = uiState.voiceError,
                style = MaterialTheme.typography.bodyMedium,
                color = CoralError,
                textAlign = TextAlign.Center
            )
        }

        Spacer(Modifier.weight(1f))

        // Bottom controls
        Row(
            horizontalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp)
        ) {
            IconButton(
                onClick = onToggleMute,
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(if (uiState.voiceMuted) CoralError.copy(alpha = 0.25f) else CardViolet)
                    .border(1.dp, BorderGlow, CircleShape)
                    .testTag("listening_mute_button")
            ) {
                Icon(
                    imageVector = if (uiState.voiceMuted) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp,
                    contentDescription = stringResource(R.string.cd_mute),
                    tint = if (uiState.voiceMuted) CoralError else Color.White
                )
            }

            IconButton(
                onClick = {
                    if (uiState.voiceState == VoiceOrbState.LISTENING) {
                        onStopListening()
                    } else {
                        val granted = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.RECORD_AUDIO
                        ) == PackageManager.PERMISSION_GRANTED
                        if (granted) onStartListening()
                        else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                },
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(HumuGradients.accent)
                    .testTag("listening_start_button")
            ) {
                Icon(
                    imageVector = if (uiState.voiceState == VoiceOrbState.LISTENING) Icons.Filled.Stop else Icons.Filled.Mic,
                    contentDescription = stringResource(R.string.cd_mic),
                    tint = Color.White,
                    modifier = Modifier.size(32.dp)
                )
            }

            IconButton(
                onClick = onEnd,
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(CoralError.copy(alpha = 0.2f))
                    .border(1.dp, CoralError.copy(alpha = 0.5f), CircleShape)
                    .testTag("listening_end_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "End voice session",
                    tint = CoralError
                )
            }
        }
    }
}
