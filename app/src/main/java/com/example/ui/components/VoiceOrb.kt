package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.VoiceOrbState
import com.example.ui.theme.CyanSpark
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.HotMagenta
import com.example.ui.theme.NeonOrchid

@Composable
fun VoiceOrb(
    state: VoiceOrbState,
    size: Dp = 180.dp,
    tag: String = "listening_planet",
    onClick: () -> Unit = {}
) {
    val infinite = rememberInfiniteTransition(label = "voice_orb")

    val pulse by infinite.animateFloat(
        initialValue = 0.92f,
        targetValue = when (state) {
            VoiceOrbState.LISTENING -> 1.14f
            VoiceOrbState.SPEAKING -> 1.18f
            VoiceOrbState.THINKING -> 1.06f
            VoiceOrbState.IDLE -> 1.02f
        },
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (state) {
                    VoiceOrbState.LISTENING -> 650
                    VoiceOrbState.SPEAKING -> 500
                    VoiceOrbState.THINKING -> 900
                    VoiceOrbState.IDLE -> 2200
                },
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    val ringRotation by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (state) {
                    VoiceOrbState.THINKING -> 2400
                    VoiceOrbState.LISTENING -> 4200
                    VoiceOrbState.SPEAKING -> 3200
                    VoiceOrbState.IDLE -> 12000
                },
                easing = LinearEasing
            )
        ),
        label = "rotation"
    )

    val primaryGlow = when (state) {
        VoiceOrbState.IDLE -> ElectricViolet
        VoiceOrbState.LISTENING -> NeonOrchid
        VoiceOrbState.THINKING -> CyanSpark
        VoiceOrbState.SPEAKING -> HotMagenta
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val baseRadius = this.size.minDimension / 2f

            // Outer ambient halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryGlow.copy(alpha = 0.45f),
                        primaryGlow.copy(alpha = 0.14f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = baseRadius * pulse
                ),
                radius = baseRadius * pulse,
                center = center
            )

            // Rotating neon orbital ring 1
            rotate(degrees = ringRotation, pivot = center) {
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            Color.Transparent,
                            primaryGlow.copy(alpha = 0.9f),
                            CyanSpark.copy(alpha = 0.7f),
                            Color.Transparent
                        ),
                        center = center
                    ),
                    startAngle = 0f,
                    sweepAngle = 290f,
                    useCenter = false,
                    topLeft = Offset(center.x - baseRadius * 0.78f, center.y - baseRadius * 0.78f),
                    size = androidx.compose.ui.geometry.Size(baseRadius * 1.56f, baseRadius * 1.56f),
                    style = Stroke(width = baseRadius * 0.045f)
                )
            }

            // Counter-rotating ring 2
            rotate(degrees = -ringRotation * 0.65f, pivot = center) {
                drawArc(
                    color = HotMagenta.copy(alpha = 0.45f),
                    startAngle = 40f,
                    sweepAngle = 150f,
                    useCenter = false,
                    topLeft = Offset(center.x - baseRadius * 0.66f, center.y - baseRadius * 0.66f),
                    size = androidx.compose.ui.geometry.Size(baseRadius * 1.32f, baseRadius * 1.32f),
                    style = Stroke(width = baseRadius * 0.025f)
                )
            }

            // Core glowing planet sphere
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFFDF2FF),
                        primaryGlow,
                        Color(0xFF3B0764),
                        Color(0xFF140529)
                    ),
                    center = Offset(center.x - baseRadius * 0.14f, center.y - baseRadius * 0.14f),
                    radius = baseRadius * 0.64f
                ),
                radius = baseRadius * 0.54f * (0.95f + (pulse - 0.92f) * 0.35f),
                center = center
            )
        }

        val icon = when (state) {
            VoiceOrbState.IDLE -> Icons.Filled.Mic
            VoiceOrbState.LISTENING -> Icons.Filled.GraphicEq
            VoiceOrbState.THINKING -> Icons.Filled.Psychology
            VoiceOrbState.SPEAKING -> Icons.Filled.VolumeUp
        }
        Icon(
            imageVector = icon,
            contentDescription = state.name,
            tint = Color.White,
            modifier = Modifier.size(size * 0.24f)
        )
    }
}
