package com.mokidown.novelaiv5.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.mokidown.novelaiv5.model.ThemeMode

val MokiBlue = Color(0xFF2180FC)
val MokiBlueDark = Color(0xFF5A9FFF)
val MokiBlueSoft = Color(0xFFE8F2FF)
val MokiSlateDeep = Color(0xFF0B1017)

// Kept as geeky blue-white aliases for backward compatibility across screens
val NaiIndigo = Color(0xFF0E1D34)
val NaiCream = Color(0xFFE8F2FF)
val NaiAccent = MokiBlue
val NaiAccentSoft = MokiBlueDark

val LocalAppDarkTheme = staticCompositionLocalOf { false }

private val DarkColors = darkColorScheme(
    primary = Color(0xFF5A9FFF),
    onPrimary = Color(0xFF041E42),
    primaryContainer = Color(0xFF132E53),
    onPrimaryContainer = Color(0xFFD8E9FF),
    secondary = Color(0xFF8AB8FF),
    onSecondary = Color(0xFF0A254B),
    secondaryContainer = Color(0xFF17263B),
    onSecondaryContainer = Color(0xFFD8E8FF),
    tertiary = Color(0xFF38BDF8),
    onTertiary = Color(0xFF052A3D),
    tertiaryContainer = Color(0xFF0D344C),
    onTertiaryContainer = Color(0xFFBAE6FD),
    background = Color(0xFF0B1017),
    onBackground = Color(0xFFE7EEF8),
    surface = Color(0xFF111823),
    onSurface = Color(0xFFE7EEF8),
    surfaceVariant = Color(0xFF192332),
    onSurfaceVariant = Color(0xFF8C9EB6),
    surfaceContainerLowest = Color(0xFF070B10),
    surfaceContainerLow = Color(0xFF0F1620),
    surfaceContainer = Color(0xFF151E2C),
    surfaceContainerHigh = Color(0xFF1B2738),
    surfaceContainerHighest = Color(0xFF233146),
    outline = Color(0xFF32435A),
    outlineVariant = Color(0xFF1E2A3C),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF3E161B),
    onErrorContainer = Color(0xFFFECACA),
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF2180FC),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE8F2FF),
    onPrimaryContainer = Color(0xFF0A4390),
    secondary = Color(0xFF3670C7),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEEF5FF),
    onSecondaryContainer = Color(0xFF14386D),
    tertiary = Color(0xFF0284C7),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFE0F2FE),
    onTertiaryContainer = Color(0xFF075985),
    background = Color(0xFFF4F8FC),
    onBackground = Color(0xFF0F172A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFEDF3FA),
    onSurfaceVariant = Color(0xFF52627A),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF8FAFE),
    surfaceContainer = Color(0xFFF0F5FC),
    surfaceContainerHigh = Color(0xFFE7EFF9),
    surfaceContainerHighest = Color(0xFFDCE7F5),
    outline = Color(0xFFC4D2E3),
    outlineVariant = Color(0xFFE1E9F3),
    error = Color(0xFFEF4444),
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF991B1B),
)

private val AppTypography = Typography(
    titleLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 19.sp,
        lineHeight = 25.sp,
        letterSpacing = (-0.2).sp,
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 21.sp,
        letterSpacing = (-0.1).sp,
    ),
    titleSmall = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.5.sp,
        lineHeight = 19.sp,
    ),
    bodyMedium = TextStyle(
        fontSize = 13.5.sp,
        lineHeight = 19.sp,
    ),
    bodySmall = TextStyle(
        fontSize = 12.sp,
        lineHeight = 17.sp,
    ),
    labelLarge = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 18.sp,
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
    labelSmall = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 15.sp,
    ),
)

val PromptMonoFont = FontFamily.Monospace

@Composable
fun NovelAiV5Theme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    darkTheme: Boolean = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    },
    content: @Composable () -> Unit,
) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !darkTheme
                    isAppearanceLightNavigationBars = !darkTheme
                }
            }
        }
    }

    CompositionLocalProvider(LocalAppDarkTheme provides darkTheme) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            typography = AppTypography,
            content = content,
        )
    }
}
