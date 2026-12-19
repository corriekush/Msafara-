package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColors = lightColorScheme(
    primary = SavannahForest,
    onPrimary = Color.White,
    primaryContainer = SavannahSageContainer,
    onPrimaryContainer = SavannahOnSage,
    secondary = RiftTerracotta,
    onSecondary = Color.White,
    secondaryContainer = RiftClayContainer,
    onSecondaryContainer = RiftOnClay,
    tertiary = OceanTeal,
    onTertiary = Color.White,
    tertiaryContainer = OceanMistContainer,
    onTertiaryContainer = OceanOnMist,
    background = SandCanvas,
    onBackground = EspressoInk,
    surface = PurePaper,
    onSurface = EspressoInk,
    surfaceVariant = LinenTint,
    onSurfaceVariant = OliveMuted,
    surfaceContainerLowest = PurePaper,
    surfaceContainerLow = LinenElevated,
    surfaceContainer = LinenTint,
    surfaceContainerHigh = Color(0xFFE9E3D7),
    surfaceContainerHighest = Color(0xFFE1DACB),
    outline = SandOutline,
    outlineVariant = SandOutlineSubtle,
    error = ErrorCrimson,
    onError = Color.White,
    errorContainer = ErrorSoftContainer,
    onErrorContainer = Color(0xFF410002)
)

private val DarkColors = darkColorScheme(
    primary = DarkPrimaryGreen,
    onPrimary = Color(0xFF0A2918),
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = Color(0xFFC5EBD3),
    secondary = DarkTerracotta,
    onSecondary = Color(0xFF471B00),
    secondaryContainer = DarkTerracottaContainer,
    onSecondaryContainer = Color(0xFFFFDEC9),
    tertiary = DarkTeal,
    onTertiary = Color(0xFF00363C),
    tertiaryContainer = DarkTealContainer,
    onTertiaryContainer = Color(0xFFB3EEF4),
    background = DarkForestBg,
    onBackground = DarkInk,
    surface = DarkForestSurface,
    onSurface = DarkInk,
    surfaceVariant = DarkForestSurfaceHigh,
    onSurfaceVariant = DarkInkMuted,
    surfaceContainerLowest = Color(0xFF0C100D),
    surfaceContainerLow = DarkForestSurface,
    surfaceContainer = DarkForestSurfaceHigh,
    surfaceContainerHigh = Color(0xFF28342C),
    surfaceContainerHighest = Color(0xFF313F36),
    outline = DarkForestOutline,
    outlineVariant = Color(0xFF253028),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6)
)

val MsafaraShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun MsafaraTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColors else LightColors
    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = MsafaraShapes,
        content = content
    )
}
