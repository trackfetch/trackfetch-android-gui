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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

/**
 * Brand Material Expressive palette: the dark navy and warm amber of the
 * trackfetch avatar, extended with lavender and mint tonal accents.
 */
private val DarkColors = darkColorScheme(
    primary = Color(0xFFFFD166),
    onPrimary = Color(0xFF2C1F00),
    primaryContainer = Color(0xFF5E4300),
    onPrimaryContainer = Color(0xFFFFE6AE),
    inversePrimary = Color(0xFF7A5600),
    secondary = Color(0xFFCFC2FF),
    onSecondary = Color(0xFF34275E),
    secondaryContainer = Color(0xFF4B3E78),
    onSecondaryContainer = Color(0xFFE9DFFF),
    tertiary = Color(0xFF8FE3CC),
    onTertiary = Color(0xFF00382D),
    tertiaryContainer = Color(0xFF0F5142),
    onTertiaryContainer = Color(0xFFADF5E0),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF12101F),
    onBackground = Color(0xFFF4F0FA),
    surface = Color(0xFF12101F),
    onSurface = Color(0xFFF4F0FA),
    surfaceVariant = Color(0xFF2A253C),
    onSurfaceVariant = Color(0xFFCFC6DC),
    outline = Color(0xFF978FA8),
    outlineVariant = Color(0xFF49435B),
    inverseSurface = Color(0xFFF4F0FA),
    inverseOnSurface = Color(0xFF312E3F),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFF393447),
    surfaceDim = Color(0xFF12101F),
    surfaceContainerLowest = Color(0xFF0D0B17),
    surfaceContainerLow = Color(0xFF1A1729),
    surfaceContainer = Color(0xFF1F1C2F),
    surfaceContainerHigh = Color(0xFF2A263B),
    surfaceContainerHighest = Color(0xFF353047),
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF7A5600),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFDF9E),
    onPrimaryContainer = Color(0xFF281A00),
    inversePrimary = Color(0xFFFFD166),
    secondary = Color(0xFF5C4F9E),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE6DFFF),
    onSecondaryContainer = Color(0xFF1B1148),
    tertiary = Color(0xFF006B58),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFF8CF8DC),
    onTertiaryContainer = Color(0xFF00201A),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFFFF9F1),
    onBackground = Color(0xFF1E1A24),
    surface = Color(0xFFFFF9F1),
    onSurface = Color(0xFF1E1A24),
    surfaceVariant = Color(0xFFECE2EC),
    onSurfaceVariant = Color(0xFF4B4656),
    outline = Color(0xFF7C7588),
    outlineVariant = Color(0xFFCDC4D6),
    inverseSurface = Color(0xFF33303E),
    inverseOnSurface = Color(0xFFF6EFFA),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFFFFF9F1),
    surfaceDim = Color(0xFFE1D9E7),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFF4E6),
    surfaceContainer = Color(0xFFFAEEDD),
    surfaceContainerHigh = Color(0xFFF4E8D8),
    surfaceContainerHighest = Color(0xFFEEE2D3),
)

private val ExpressiveShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp),
)

private val DefaultTypography = Typography()

private val ExpressiveTypography = DefaultTypography.copy(
    displayLarge = DefaultTypography.displayLarge.copy(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Black,
        letterSpacing = (-1.2).sp,
    ),
    displayMedium = DefaultTypography.displayMedium.copy(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Black,
        letterSpacing = (-0.8).sp,
    ),
    displaySmall = DefaultTypography.displaySmall.copy(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = (-0.4).sp,
    ),
    headlineLarge = DefaultTypography.headlineLarge.copy(
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = (-0.4).sp,
    ),
    headlineMedium = DefaultTypography.headlineMedium.copy(
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.25).sp,
    ),
    headlineSmall = DefaultTypography.headlineSmall.copy(fontWeight = FontWeight.Bold),
    titleLarge = DefaultTypography.titleLarge.copy(fontWeight = FontWeight.Bold),
    titleMedium = DefaultTypography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    titleSmall = DefaultTypography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
    labelLarge = DefaultTypography.labelLarge.copy(fontWeight = FontWeight.Bold),
    labelMedium = DefaultTypography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
    labelSmall = DefaultTypography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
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
        shapes = ExpressiveShapes,
        typography = ExpressiveTypography,
        content = content,
    )
}
