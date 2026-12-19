package com.trackfetch.android.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val DarkColors = darkColorScheme(
    primary = Color(0xFFFFB547),
    onPrimary = Color(0xFF15122B),
    secondary = Color(0xFF9B8CFF),
    background = Color(0xFF15122B),
    onBackground = Color(0xFFF7F3EA),
    surface = Color(0xFF211C3D),
    onSurface = Color(0xFFF7F3EA),
    surfaceVariant = Color(0xFF2C2748),
    outline = Color(0xFF6E678E),
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF7A4F00),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFDDB0),
    onPrimaryContainer = Color(0xFF261900),
    secondary = Color(0xFF5B4FA8),
    onSecondary = Color(0xFFFFFFFF),
    background = Color(0xFFFFF8F0),
    onBackground = Color(0xFF211A14),
    surface = Color(0xFFFFF8F0),
    onSurface = Color(0xFF211A14),
    surfaceVariant = Color(0xFFF0E4D6),
    outline = Color(0xFF7F7264),
)

@Composable
fun TrackFetchTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColors else LightColors
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            (view.context as? Activity)?.window?.let { window ->
                window.statusBarColor = colorScheme.background.toArgb()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    WindowCompat.setDecorFitsSystemWindows(window, false)
                }
            }
        }
    }
    MaterialTheme(colorScheme = colorScheme, content = content)
}
