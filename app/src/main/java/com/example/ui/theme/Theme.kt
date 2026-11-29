package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val SoundStickDarkColorScheme = darkColorScheme(
    primary = EmeraldPrimary,
    onPrimary = EmeraldOnPrimary,
    primaryContainer = EmeraldContainer,
    onPrimaryContainer = EmeraldOnContainer,
    secondary = EmeraldBright,
    onSecondary = EmeraldOnPrimary,
    secondaryContainer = CharcoalSurfaceBright,
    onSecondaryContainer = InkPrimary,
    tertiary = AmberWarning,
    onTertiary = CharcoalBackground,
    tertiaryContainer = AmberContainer,
    onTertiaryContainer = AmberOnContainer,
    error = CoralError,
    onError = InkPrimary,
    errorContainer = CoralContainer,
    onErrorContainer = CoralOnContainer,
    background = CharcoalBackground,
    onBackground = InkPrimary,
    surface = CharcoalSurface,
    onSurface = InkPrimary,
    surfaceVariant = CharcoalSurfaceElevated,
    onSurfaceVariant = InkSecondary,
    surfaceContainerLowest = CharcoalBackground,
    surfaceContainerLow = CharcoalSurface,
    surfaceContainer = CharcoalSurfaceElevated,
    surfaceContainerHigh = CharcoalSurfaceBright,
    outline = CharcoalOutline,
    outlineVariant = CharcoalOutlineSubtle
)

val SoundStickShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun SoundStickTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = SoundStickDarkColorScheme,
        typography = SoundStickTypography,
        shapes = SoundStickShapes,
        content = content
    )
}
