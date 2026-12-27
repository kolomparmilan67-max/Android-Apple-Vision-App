package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.unit.dp

private val FfvDarkColorScheme = darkColorScheme(
    primary = FfvIceBlue,
    onPrimary = FfvVoidBlack,
    primaryContainer = FfvGlassSurface,
    onPrimaryContainer = FfvWhite,
    secondary = FfvCyanGlow,
    onSecondary = FfvVoidBlack,
    secondaryContainer = FfvGlassMid,
    onSecondaryContainer = FfvWhiteSoft,
    tertiary = FfvMint,
    background = FfvVoidBlack,
    onBackground = FfvWhite,
    surface = FfvGlassDark,
    onSurface = FfvWhite,
    surfaceVariant = FfvGlassMid,
    onSurfaceVariant = FfvWhiteSoft,
    outline = FfvBorderLight,
    outlineVariant = FfvGlassSurface,
    error = FfvRed,
    onError = FfvWhite
)

private val FfvShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

/** Global window opacity fed live from SettingsStore */
val LocalWindowOpacity = compositionLocalOf { 0.80f }

@Composable
fun FfvTheme(
    windowOpacity: Float = 0.80f,
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(LocalWindowOpacity provides windowOpacity) {
        MaterialTheme(
            colorScheme = FfvDarkColorScheme,
            typography = FfvTypography,
            shapes = FfvShapes,
            content = content
        )
    }
}
