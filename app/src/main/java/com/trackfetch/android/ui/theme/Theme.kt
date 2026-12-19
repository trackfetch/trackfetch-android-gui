package com.trackfetch.android.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

/**
 * trackfetch brand palette: deep ink navy and warm amber from the app icon,
 * with restrained lavender and teal accents for status colours.
 */
private val DarkColors = darkColorScheme(
    primary = Color(0xFFF6C453),
    onPrimary = Color(0xFF2B1E00),
    primaryContainer = Color(0xFF4D3900),
    onPrimaryContainer = Color(0xFFFFE7B0),
    inversePrimary = Color(0xFF7A5600),
    secondary = Color(0xFFC9C3E6),
    onSecondary = Color(0xFF2E2947),
    secondaryContainer = Color(0xFF3D3759),
    onSecondaryContainer = Color(0xFFE8E2FF),
    tertiary = Color(0xFF7FD6C2),
    onTertiary = Color(0xFF00382E),
    tertiaryContainer = Color(0xFF174A3F),
    onTertiaryContainer = Color(0xFFA9F3E1),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF101019),
    onBackground = Color(0xFFF1EFF8),
    surface = Color(0xFF101019),
    onSurface = Color(0xFFF1EFF8),
    surfaceVariant = Color(0xFF262431),
    onSurfaceVariant = Color(0xFFC9C4D6),
    outline = Color(0xFF918CA1),
    outlineVariant = Color(0xFF3B3749),
    inverseSurface = Color(0xFFF1EFF8),
    inverseOnSurface = Color(0xFF2F2D38),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFF353240),
    surfaceDim = Color(0xFF101019),
    surfaceContainerLowest = Color(0xFF0B0A12),
    surfaceContainerLow = Color(0xFF17161F),
    surfaceContainer = Color(0xFF1C1A25),
    surfaceContainerHigh = Color(0xFF24212E),
    surfaceContainerHighest = Color(0xFF2E2B3A),
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF2B2748),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFE4A3),
    onPrimaryContainer = Color(0xFF2A1D00),
    inversePrimary = Color(0xFFF6C453),
    secondary = Color(0xFF5D5777),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE6E0F5),
    onSecondaryContainer = Color(0xFF1C1733),
    tertiary = Color(0xFF006B5C),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFB8F0E2),
    onTertiaryContainer = Color(0xFF00201A),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFF7F6FB),
    onBackground = Color(0xFF1B1A22),
    surface = Color(0xFFF7F6FB),
    onSurface = Color(0xFF1B1A22),
    surfaceVariant = Color(0xFFE9E5F1),
    onSurfaceVariant = Color(0xFF4B4859),
    outline = Color(0xFF7A7689),
    outlineVariant = Color(0xFFD4CFDF),
    inverseSurface = Color(0xFF302E3A),
    inverseOnSurface = Color(0xFFF3EFFA),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFFF7F6FB),
    surfaceDim = Color(0xFFDCD8E6),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF1EFF7),
    surfaceContainer = Color(0xFFEBE8F3),
    surfaceContainerHigh = Color(0xFFE5E1EE),
    surfaceContainerHighest = Color(0xFFDED9E9),
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

private val DefaultTypography = Typography()

private val AppTypography = DefaultTypography.copy(
    displaySmall = DefaultTypography.displaySmall.copy(
        fontWeight = FontWeight.ExtraBold,
        fontSize = 32.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.6).sp,
    ),
    headlineLarge = DefaultTypography.headlineLarge.copy(
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.3).sp,
    ),
    headlineMedium = DefaultTypography.headlineMedium.copy(
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.2).sp,
    ),
    headlineSmall = DefaultTypography.headlineSmall.copy(
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
    ),
    titleLarge = DefaultTypography.titleLarge.copy(
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
    ),
    titleMedium = DefaultTypography.titleMedium.copy(
        fontWeight = FontWeight.SemiBold,
    ),
    titleSmall = DefaultTypography.titleSmall.copy(
        fontWeight = FontWeight.SemiBold,
    ),
    labelLarge = DefaultTypography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
    labelMedium = DefaultTypography.labelMedium.copy(fontWeight = FontWeight.Medium),
    labelSmall = DefaultTypography.labelSmall.copy(fontWeight = FontWeight.Medium),
)

@Composable
fun TrackFetchTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme: ColorScheme = if (darkTheme) DarkColors else LightColors
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            (view.context as? Activity)?.window?.let { window ->
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }
    MaterialTheme(
        colorScheme = colorScheme,
        shapes = AppShapes,
        typography = AppTypography,
        content = content,
    )
}
