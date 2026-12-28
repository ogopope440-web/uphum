package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.VoiceOrbState

private val OrbCyanGlow = Color(0xFF22D3EE)
private val OrbAmberGlow = Color(0xFFFF7A18)
private val OrbGoldGlow = Color(0xFFFFC83D)

@Composable
fun VoiceOrb(
    state: VoiceOrbState,
    size: Dp = 240.dp,
    tag: String = "listening_planet",
    onClick: () -> Unit = {}
) {
    val infinite = rememberInfiniteTransition(label = "voice_orb")

    val pulse by infinite.animateFloat(
        initialValue = 0.96f,
        targetValue = when (state) {
            VoiceOrbState.LISTENING -> 1.07f
            VoiceOrbState.SPEAKING -> 1.09f
            VoiceOrbState.THINKING -> 1.04f
            VoiceOrbState.IDLE -> 1.01f
        },
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (state) {
                    VoiceOrbState.LISTENING -> 750
                    VoiceOrbState.SPEAKING -> 560
                    VoiceOrbState.THINKING -> 1000
                    VoiceOrbState.IDLE -> 2400
                },
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    val haloColor = when (state) {
        VoiceOrbState.IDLE -> OrbCyanGlow
        VoiceOrbState.LISTENING -> OrbCyanGlow
        VoiceOrbState.THINKING -> OrbGoldGlow
        VoiceOrbState.SPEAKING -> OrbAmberGlow
    }

    val haloSecondary = when (state) {
        VoiceOrbState.IDLE -> OrbAmberGlow
        VoiceOrbState.LISTENING -> OrbGoldGlow
        VoiceOrbState.THINKING -> OrbCyanGlow
        VoiceOrbState.SPEAKING -> OrbCyanGlow
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size * 1.18f)
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        // Ambient reactive outer aura behind the spinning energy orb
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val maxR = this.size.minDimension / 2f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        haloColor.copy(alpha = if (state == VoiceOrbState.IDLE) 0.30f else 0.48f),
                        haloSecondary.copy(alpha = if (state == VoiceOrbState.IDLE) 0.14f else 0.22f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = maxR * (0.94f + (pulse - 0.96f) * 0.4f)
                ),
                radius = maxR * (0.94f + (pulse - 0.96f) * 0.4f),
                center = center
            )
        }

        // Premium animated spinning cyan-and-gold sphere core
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(size)
                .graphicsLayer {
                    scaleX = pulse
                    scaleY = pulse
                }
                .clip(CircleShape)
                .background(Color.Black)
        ) {
            AnimatedOrbMedia(
                contentDescription = "Raisa animated voice orb (${state.name})",
                modifier = Modifier.fillMaxSize()
            )
            // Soft outer feathered vignette so the black orb blends smoothly into the dark screen
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(this.size.width / 2f, this.size.height / 2f)
                val r = this.size.minDimension / 2f
                drawCircle(
                    brush = Brush.radialGradient(
                        0.00f to Color.Transparent,
                        0.76f to Color.Transparent,
                        0.93f to Color(0x880B0614),
                        1.00f to Color(0xEB0B0614),
                        center = center,
                        radius = r
                    ),
                    radius = r,
                    center = center
                )
            }
        }
    }
}
