package com.stellartimelock.write.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val DarkColors = darkColorScheme(
    primary          = Accent,
    onPrimary        = Background,
    primaryContainer = BackgroundActive,
    onPrimaryContainer = TextPrimary,
    secondary        = TextMuted,
    onSecondary      = Background,
    secondaryContainer = BackgroundSide,
    onSecondaryContainer = TextPrimary,
    background       = Background,
    onBackground     = TextPrimary,
    surface          = BackgroundSide,
    onSurface        = TextPrimary,
    surfaceVariant   = BackgroundModal,
    onSurfaceVariant = TextMuted,
    outline          = Border,
    error            = Danger,
    onError          = Background,
)

@Composable
fun WriteTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColors,
        typography  = Typography,
        content     = content,
    )
}
