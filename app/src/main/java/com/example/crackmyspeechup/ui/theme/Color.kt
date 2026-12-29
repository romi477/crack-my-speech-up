package com.example.crackmyspeechup.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

private val Ink = Color(0xFF15171A)
private val Orange = Color(0xFFFF5A1F)
private val Paper = Color(0xFFF1F2F0)

/** Orange, the only accent, is `tertiary`: recording, progress, headings, and an available Fix button. `primary` is black or white. */
internal val LightColors = lightColorScheme(
    primary = Ink,
    onPrimary = Color.White,
    secondaryContainer = Color(0xFFECEEEB),
    onSecondaryContainer = Ink,
    tertiary = Orange,
    onTertiary = Ink,
    background = Color(0xFFF3F4F2),
    onBackground = Ink,
    surface = Color.White,
    onSurface = Ink,
    onSurfaceVariant = Color(0xFF5E636B),
    surfaceContainerHighest = Color(0xFFECEEEB),
    outline = Color(0xFF8A8F96),
    inverseSurface = Ink,
    inverseOnSurface = Color.White,
    inversePrimary = Orange,
)

internal val DarkColors = darkColorScheme(
    primary = Paper,
    onPrimary = Ink,
    secondaryContainer = Color(0xFF2A2E32),
    onSecondaryContainer = Paper,
    tertiary = Orange,
    onTertiary = Ink,
    background = Color(0xFF101214),
    onBackground = Paper,
    surface = Color(0xFF1B1E21),
    onSurface = Paper,
    onSurfaceVariant = Color(0xFFA2A7AE),
    surfaceContainerHighest = Color(0xFF2A2E32),
    outline = Color(0xFF7C828A),
    inverseSurface = Color(0xFF24282C),
    inverseOnSurface = Paper,
    inversePrimary = Orange,
)
