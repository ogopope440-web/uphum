package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val HumuColorScheme = darkColorScheme(
    primary = NeonOrchid,
    onPrimary = Color(0xFF1E0228),
    primaryContainer = DeepPurpleContainer,
    onPrimaryContainer = SoftLavender,
    secondary = ElectricViolet,
    onSecondary = Color(0xFF18032C),
    secondaryContainer = CardVioletElevated,
    onSecondaryContainer = SoftLavender,
    tertiary = CyanSpark,
    onTertiary = Color(0xFF001E33),
    tertiaryContainer = CyanContainer,
    onTertiaryContainer = Color(0xFFBAE6FD),
    background = VoidMidnight,
    onBackground = TextPrimary,
    surface = DeepCosmic,
    onSurface = TextPrimary,
    surfaceVariant = CardViolet,
    onSurfaceVariant = TextSecondary,
    outline = BorderGlow,
    outlineVariant = Color(0xFF2E1E52),
    error = CoralError,
    onError = Color(0xFF2B000B)
)

val HumuShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

object HumuGradients {
    val background = Brush.verticalGradient(
        colors = listOf(Color(0xFF070412), VoidMidnight, Color(0xFF05030D))
    )
    val accent = Brush.linearGradient(
        colors = listOf(ElectricViolet, NeonOrchid, HotMagenta)
    )
    val micRing = Brush.sweepGradient(
        colors = listOf(
            CyanSpark,
            RoseGlow,
            NeonOrchid,
            Color(0xFFC4B5FD),
            CyanSpark
        )
    )
    val coolAccent = Brush.linearGradient(
        colors = listOf(Color(0xFF6366F1), CyanSpark)
    )
    val warmCard = Brush.linearGradient(
        colors = listOf(Color(0xFF1B1238), Color(0xFF0E0A20))
    )
    val heroScrim = Brush.verticalGradient(
        colors = listOf(
            Color(0x2806040F),
            Color(0x1006040F),
            Color(0x8806040F),
            VoidMidnight
        )
    )
}

@Composable
fun HumuTheme(content: @Composable () -> Unit) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = false
                isAppearanceLightNavigationBars = false
            }
        }
    }

    MaterialTheme(
        colorScheme = HumuColorScheme,
        typography = HumuTypography,
        shapes = HumuShapes,
        content = content
    )
}
