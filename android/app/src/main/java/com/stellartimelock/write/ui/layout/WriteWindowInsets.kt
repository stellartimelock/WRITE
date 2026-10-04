package com.stellartimelock.write.ui.layout

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.runtime.Composable

/**
 * Window insets that keep Write chrome and text out of the status bar,
 * navigation bar, IME, and display cutout.
 *
 * Material3 [androidx.compose.material3.Scaffold] in Compose BOM 2024.08
 * pads [WindowInsets.systemBars] only. That misses the punch-hole / cutout
 * on phones such as the OnePlus 13R (CPH2647) once Android 15 forces
 * edge-to-edge (`targetSdk` 35).
 */
object WriteWindowInsets {
    val content: WindowInsets
        @Composable get() = WindowInsets.safeDrawing

    val topBar: WindowInsets
        @Composable get() = WindowInsets.safeDrawing.only(
            WindowInsetsSides.Horizontal + WindowInsetsSides.Top,
        )

    val horizontal: WindowInsets
        @Composable get() = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)

    val bottom: WindowInsets
        @Composable get() = WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)

    val floating: WindowInsets
        @Composable get() = WindowInsets.safeDrawing.only(
            WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom,
        )
}
