package com.mokidown.novelaiv5.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val NaiIndigo = Color(0xFF13142C)
val NaiCream = Color(0xFFF5F3C2)
val NaiAccent = Color(0xFF6366F1)
val NaiAccentSoft = Color(0xFF818CF8)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFA5B4FC),
    onPrimary = Color(0xFF171A4B),
    primaryContainer = Color(0xFF2B2F6C),
    onPrimaryContainer = Color(0xFFE0E7FF),
    secondary = NaiCream,
    onSecondary = Color(0xFF28260B),
    secondaryContainer = Color(0xFF3E3B18),
    onSecondaryContainer = Color(0xFFF8F6D0),
    tertiary = Color(0xFF38BDF8),
    background = Color(0xFF0B0D18),
    onBackground = Color(0xFFECEEF8),
    surface = Color(0xFF111424),
    onSurface = Color(0xFFECEEF8),
    surfaceVariant = Color(0xFF1C2036),
    onSurfaceVariant = Color(0xFFA9B1CC),
    surfaceContainerLowest = Color(0xFF080A14),
    surfaceContainerLow = Color(0xFF131628),
    surfaceContainer = Color(0xFF181C31),
    surfaceContainerHigh = Color(0xFF212640),
    surfaceContainerHighest = Color(0xFF2B3150),
    outline = Color(0xFF394063),
    outlineVariant = Color(0xFF252A44),
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF4338CA),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0E7FF),
    onPrimaryContainer = Color(0xFF1E1B4B),
    secondary = Color(0xFFB45309),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFEF3C7),
    onSecondaryContainer = Color(0xFF451A03),
    tertiary = Color(0xFF0284C7),
    background = Color(0xFFF7F7FB),
    onBackground = Color(0xFF131626),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF131626),
    surfaceVariant = Color(0xFFECEEF7),
    onSurfaceVariant = Color(0xFF4B5370),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF4F5FA),
    surfaceContainer = Color(0xFFEDEFF7),
    surfaceContainerHigh = Color(0xFFE5E8F2),
    surfaceContainerHighest = Color(0xFFDCE0EE),
    outline = Color(0xFFC2C8DE),
    outlineVariant = Color(0xFFE1E5F2),
)

private val AppTypography = Typography(
    titleLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
)

val PromptMonoFont = FontFamily.Monospace

@Composable
fun NovelAiV5Theme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = AppTypography,
        content = content,
    )
}
