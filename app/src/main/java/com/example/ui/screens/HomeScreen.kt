package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.ui.HumuUiState
import com.example.ui.components.AnimatedHeroImage
import com.example.ui.theme.AmberAway
import com.example.ui.theme.BorderGlow
import com.example.ui.theme.CardViolet
import com.example.ui.theme.CyanSpark
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.HumuGradients
import com.example.ui.theme.NeonOrchid
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.RoseGlow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidMidnight
import kotlin.math.sin

@Composable
fun HomeScreen(
    uiState: HumuUiState,
    onOpenChat: () -> Unit,
    onOpenForge: () -> Unit,
    onOpenTranslator: () -> Unit,
    onOpenControl: () -> Unit,
    onOpenTalk: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenSettings: () -> Unit,
    onQuickSend: (String) -> Unit,
    onPhotoSelected: (Uri?) -> Unit,
    onReturnFromAway: () -> Unit
) {
    val context = LocalContext.current
    var draft by remember { mutableStateOf("") }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onPhotoSelected(uri)
            onOpenChat()
        }
    }

    val micPerm = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) onOpenTalk()
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidMidnight)
    ) {
        val heroAspect = 480f / 850f
        val isWideScreen = maxWidth > maxHeight * 0.72f
        val heroWidth = if (isWideScreen) (maxHeight * 0.62f).coerceAtMost(maxWidth) else maxWidth
        val heroHeight = (heroWidth / heroAspect).coerceAtMost(maxHeight * 0.88f)

        // Live animated portrait hero anchored from the very top so face, eyes & bindi stay intact
        Box(
            modifier = Modifier
                .width(heroWidth)
                .height(heroHeight)
                .align(Alignment.TopCenter)
        ) {
            AnimatedHeroImage(
                modifier = Modifier.fillMaxSize()
            )
            // Soft top & bottom vertical fade keeping the face crystal clear
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.00f to Color(0x5A120A1E),
                            0.14f to Color(0x18120A1E),
                            0.20f to Color.Transparent,
                            0.52f to Color.Transparent,
                            0.66f to Color(0xA6120A1E),
                            0.84f to Color(0xEE120A1E),
                            1.00f to VoidMidnight
                        )
                    )
            )
            if (isWideScreen) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                0.00f to VoidMidnight,
                                0.14f to Color.Transparent,
                                0.86f to Color.Transparent,
                                1.00f to VoidMidnight
                            )
                        )
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 98.dp) // reserve room for floating HumuBottomDock
        ) {
            // Top bar matching Screenshot 1
            Row(
                verticalAlignment = Alignment.Top,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp)
            ) {
                IconButton(
                    onClick = onOpenHistory,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0x88150E2A))
                        .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
                        .testTag("home_history_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Menu,
                        contentDescription = stringResource(R.string.cd_history),
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .padding(top = 2.dp)
                ) {
                    Text(
                        text = buildAnnotatedString {
                            withStyle(SpanStyle(color = Color.White)) { append("RAI") }
                            withStyle(SpanStyle(color = Color(0xFFF9A8D4))) { append("SA") }
                        },
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontFamily = OutfitFontFamily,
                            fontSize = 32.sp,
                            letterSpacing = 1.8.sp,
                            fontWeight = FontWeight.ExtraBold,
                            shadow = Shadow(
                                color = Color(0xCC120A1E),
                                offset = Offset(0f, 2f),
                                blurRadius = 10f
                            )
                        )
                    )
                    Text(
                        text = "YOUR AI ASSISTANT",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.5.sp,
                            letterSpacing = 2.6.sp,
                            fontWeight = FontWeight.SemiBold,
                            shadow = Shadow(
                                color = Color(0xCC120A1E),
                                offset = Offset(0f, 1.5f),
                                blurRadius = 8f
                            )
                        ),
                        color = Color.White.copy(alpha = 0.86f)
                    )
                }

                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0x88150E2A))
                        .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
                        .testTag("home_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Settings,
                        contentDescription = stringResource(R.string.cd_settings),
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            if (uiState.settings.awayModeEnabled) {
                Spacer(Modifier.height(10.dp))
                Surface(
                    color = Color(0xCC3B2206),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, AmberAway.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                        .clickable(onClick = onReturnFromAway)
                        .testTag("home_away_return_banner")
                ) {
                    Text(
                        text = "বাইরে আছি মোড চালু • ${uiState.awayLogs.size} টি মেসেজ • ফিরে এলে ট্যাপ করুন",
                        style = MaterialTheme.typography.labelLarge,
                        color = AmberAway,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            Spacer(Modifier.weight(1f))

            // Center glowing circular Mic Ring ("Tap to Talk") matching Screenshot 1
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(104.dp)
                    .clip(CircleShape)
                    .background(
                        brush = HumuGradients.micRing
                    )
                    .clickable {
                        val granted = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.RECORD_AUDIO
                        ) == PackageManager.PERMISSION_GRANTED
                        if (granted) onOpenTalk() else micPerm.launch(Manifest.permission.RECORD_AUDIO)
                    }
                    .testTag("home_talk_button")
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(94.dp)
                        .clip(CircleShape)
                        .background(VoidMidnight)
                        .padding(6.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                            .background(Color(0xFF28163D))
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Mic,
                            contentDescription = stringResource(R.string.cd_mic),
                            tint = Color(0xFFFCE7F3),
                            modifier = Modifier.size(36.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            Text(
                text = "Tap to Talk",
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontFamily = OutfitFontFamily,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = Color.White
            )

            Spacer(Modifier.height(8.dp))

            // Audio equalizer waveform bars matching Screenshot 1
            HomeWaveformBars(
                modifier = Modifier
                    .fillMaxWidth(0.76f)
                    .height(22.dp)
            )

            Spacer(Modifier.height(18.dp))

            // Rounded "Ask me anything..." composer pill
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp)
                    .clip(RoundedCornerShape(29.dp))
                    .background(CardViolet)
                    .border(1.dp, BorderGlow, RoundedCornerShape(29.dp))
                    .padding(start = 6.dp, end = 6.dp)
            ) {
                IconButton(
                    onClick = {
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF331E4A))
                        .testTag("home_photo_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.AddPhotoAlternate,
                        contentDescription = stringResource(R.string.cd_photo),
                        tint = Color(0xFFF5B5DC),
                        modifier = Modifier.size(22.dp)
                    )
                }

                Spacer(Modifier.width(12.dp))

                Box(
                    contentAlignment = Alignment.CenterStart,
                    modifier = Modifier.weight(1f)
                ) {
                    if (draft.isEmpty()) {
                        Text(
                            text = "Ask me anything...",
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp),
                            color = TextMuted
                        )
                    }
                    BasicTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.titleMedium.copy(
                            color = Color.White,
                            fontSize = 16.sp
                        ),
                        cursorBrush = SolidColor(NeonOrchid),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = {
                            if (draft.isNotBlank()) {
                                onQuickSend(draft)
                                draft = ""
                            }
                        }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("home_prompt_input")
                    )
                }

                Spacer(Modifier.width(8.dp))

                IconButton(
                    onClick = {
                        if (draft.isNotBlank()) {
                            onQuickSend(draft)
                            draft = ""
                        } else {
                            onOpenChat()
                        }
                    },
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(ElectricViolet)
                        .testTag("home_send_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = stringResource(R.string.cd_send),
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            // 4-column Quick Action Cards: Chat, Translate, Forge, Control
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                QuickTile(
                    title = "Chat",
                    subtitle = "Ask anything",
                    icon = Icons.Filled.Chat,
                    tag = "home_card_chat",
                    onClick = onOpenChat,
                    modifier = Modifier.weight(1f)
                )
                QuickTile(
                    title = "Translate",
                    subtitle = "2-way voice",
                    icon = Icons.Filled.Translate,
                    tag = "home_card_translator",
                    onClick = onOpenTranslator,
                    modifier = Modifier.weight(1f)
                )
                QuickTile(
                    title = "Forge",
                    subtitle = "Build sites",
                    icon = Icons.Filled.Code,
                    tag = "home_card_forge",
                    onClick = onOpenForge,
                    modifier = Modifier.weight(1f)
                )
                QuickTile(
                    title = "Control",
                    subtitle = "Tap, type",
                    icon = Icons.Filled.TouchApp,
                    tag = "home_card_control",
                    onClick = onOpenControl,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun QuickTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = CardViolet,
        shape = RoundedCornerShape(20.dp),
        modifier = modifier
            .height(108.dp)
            .border(1.dp, BorderGlow, RoundedCornerShape(20.dp))
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp, vertical = 8.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF321E4A))
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = Color(0xFFF9A8D4),
                    modifier = Modifier.size(19.dp)
                )
            }
            Spacer(Modifier.height(7.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = OutfitFontFamily,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = Color.White,
                maxLines = 1
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun HomeWaveformBars(modifier: Modifier = Modifier) {
    val infinite = rememberInfiniteTransition(label = "wave")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "phase"
    )

    Canvas(modifier = modifier) {
        val barCount = 39
        val barWidth = 3.dp.toPx()
        val gap = (size.width - barCount * barWidth) / (barCount - 1)
        val centerY = size.height / 2f
        val peakIndices = setOf(6, 18, 30)

        for (i in 0 until barCount) {
            val isPeak = i in peakIndices
            val wave = ((sin(phase + i * 0.45f) + 1f) / 2f)
            val h = if (isPeak) {
                size.height * (0.65f + 0.3f * wave)
            } else {
                size.height * (0.16f + 0.14f * wave)
            }
            val color = if (isPeak) Color(0xFFF472B6) else Color(0xFF5D3A78)
            drawRoundRect(
                color = color,
                topLeft = Offset(x = i * (barWidth + gap), y = centerY - h / 2f),
                size = Size(width = barWidth, height = h),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}
