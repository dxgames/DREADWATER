package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val DreadwaterColorScheme = darkColorScheme(
    primary = SonarCyan,
    onPrimary = AbyssBlack,
    primaryContainer = HullSurface,
    onPrimaryContainer = MistWhite,
    secondary = BiolumTeal,
    onSecondary = AbyssBlack,
    secondaryContainer = DeepTrench,
    onSecondaryContainer = MistWhite,
    tertiary = AbyssCrimson,
    onTertiary = AbyssBlack,
    background = AbyssBlack,
    onBackground = MistWhite,
    surface = DeepTrench,
    onSurface = MistWhite,
    surfaceVariant = HullSurface,
    onSurfaceVariant = SlateMist,
    outline = HullBorder,
    error = AbyssCrimson,
    onError = AbyssBlack,
)

@Composable
fun DreadwaterTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = DreadwaterColorScheme,
        typography = Typography,
        content = content,
    )
}
