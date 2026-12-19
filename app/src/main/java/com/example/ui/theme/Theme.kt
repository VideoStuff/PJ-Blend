package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class StudioSemanticColors(
    val blendAccent: Color,
    val blendFill: Color,
    val nominal: Color,
    val nominalContainer: Color,
    val beamFill: Color,
    val gridLine: Color,
    val diagramBg: Color,
)

val LocalStudioColors = staticCompositionLocalOf {
    StudioSemanticColors(
        blendAccent = SignalAmber,
        blendFill = SignalAmber.copy(alpha = 0.28f),
        nominal = EmeraldNominal,
        nominalContainer = EmeraldContainer,
        beamFill = LaserCyan.copy(alpha = 0.16f),
        gridLine = BlueprintHairline,
        diagramBg = ObsidianCanvas,
    )
}

private val DarkFohColorScheme = darkColorScheme(
    primary = LaserCyan,
    onPrimary = OnLaserCyan,
    primaryContainer = LaserCyanContainer,
    onPrimaryContainer = LaserCyan,
    secondary = SignalAmber,
    onSecondary = OnSignalAmber,
    secondaryContainer = SignalAmberContainer,
    onSecondaryContainer = SignalAmber,
    tertiary = EmeraldNominal,
    onTertiary = OnLaserCyan,
    tertiaryContainer = EmeraldContainer,
    onTertiaryContainer = EmeraldNominal,
    error = CoralAlert,
    onError = Color.White,
    errorContainer = CoralContainer,
    onErrorContainer = CoralAlert,
    background = ObsidianCanvas,
    onBackground = TextPrimaryDark,
    surface = SlateSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = GraphiteCard,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerLowest = ObsidianCanvas,
    surfaceContainerLow = SlateSurface,
    surfaceContainer = GraphiteCard,
    surfaceContainerHigh = GraphiteHigh,
    surfaceContainerHighest = Color(0xFF2B3548),
    outline = BlueprintHairline,
    outlineVariant = Color(0xFF1F2838),
)

private val LightBlueprintColorScheme = lightColorScheme(
    primary = DeepCyanLight,
    onPrimary = Color.White,
    primaryContainer = DeepCyanContainerLight,
    onPrimaryContainer = Color(0xFF0C4A6E),
    secondary = TechnicalAmberLight,
    onSecondary = Color.White,
    secondaryContainer = TechnicalAmberContainerLight,
    onSecondaryContainer = Color(0xFF78350F),
    tertiary = EmeraldLight,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD1FAE5),
    onTertiaryContainer = Color(0xFF065F46),
    error = CoralLight,
    onError = Color.White,
    errorContainer = Color(0xFFFFE4E6),
    onErrorContainer = Color(0xFF9F1239),
    background = BlueprintPaper,
    onBackground = TextPrimaryLight,
    surface = BlueprintSheet,
    onSurface = TextPrimaryLight,
    surfaceVariant = BlueprintCard,
    onSurfaceVariant = TextSecondaryLight,
    surfaceContainerLowest = BlueprintSheet,
    surfaceContainerLow = BlueprintPaper,
    surfaceContainer = BlueprintCard,
    surfaceContainerHigh = BlueprintCardHigh,
    surfaceContainerHighest = Color(0xFFD6E0EC),
    outline = BlueprintHairlineLight,
    outlineVariant = Color(0xFFE2E8F0),
)

private val ThrowMapShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun ThrowMapTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkFohColorScheme else LightBlueprintColorScheme
    val studioColors = if (darkTheme) {
        StudioSemanticColors(
            blendAccent = SignalAmber,
            blendFill = SignalAmber.copy(alpha = 0.28f),
            nominal = EmeraldNominal,
            nominalContainer = EmeraldContainer,
            beamFill = LaserCyan.copy(alpha = 0.16f),
            gridLine = BlueprintHairline,
            diagramBg = Color(0xFF080B10),
        )
    } else {
        StudioSemanticColors(
            blendAccent = TechnicalAmberLight,
            blendFill = TechnicalAmberLight.copy(alpha = 0.24f),
            nominal = EmeraldLight,
            nominalContainer = Color(0xFFD1FAE5),
            beamFill = DeepCyanLight.copy(alpha = 0.14f),
            gridLine = Color(0xFFCBD5E1),
            diagramBg = Color(0xFFF0F4F8),
        )
    }

    CompositionLocalProvider(LocalStudioColors provides studioColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = ThrowMapTypography,
            shapes = ThrowMapShapes,
            content = content,
        )
    }
}
