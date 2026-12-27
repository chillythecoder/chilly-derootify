package com.chilly.derootify.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val BackgroundCharcoal = Color(0xFF121214)
val SurfaceBlack = Color(0xFF1A1A1D)
val SurfaceElevated = Color(0xFF222226)
val TextPrimary = Color(0xFFF5F5F7)
val TextSecondary = Color(0xFFA0A0A8)
val AccentBlue = Color(0xFF7AC1F7)
val WarningRed = Color(0xFFE5484D)
val SuccessGreen = Color(0xFF3FB950)
val AmberIncomplete = Color(0xFFE3A008)

private val DeRootifyColorScheme = darkColorScheme(
    primary = AccentBlue,
    background = BackgroundCharcoal,
    surface = SurfaceBlack,
    surfaceVariant = SurfaceElevated,
    onBackground = TextPrimary,
    onSurface = TextPrimary,
    error = WarningRed
)

@Composable
fun ChillyDeRootifyTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DeRootifyColorScheme,
        content = content
    )
}
