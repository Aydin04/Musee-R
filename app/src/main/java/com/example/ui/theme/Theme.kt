package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.AppThemeMode

// Muse-R Signature Palette: Calm Editorial Minimalism inspired by Gemini, Muse, and Dots
private val MuseLightColorScheme = lightColorScheme(
    primary = Color(0xFF4F46E5),            // Luminous Cobalt Indigo
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFEEF2FF),   // Whisper Periwinkle
    onPrimaryContainer = Color(0xFF312E81),
    secondary = Color(0xFF6366F1),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFF3F4F8),
    onSecondaryContainer = Color(0xFF1E2433),
    tertiary = Color(0xFF0D9488),           // Subtle Teal
    onTertiary = Color(0xFFFFFFFF),
    background = Color(0xFFF7F8FA),         // Alabaster Porcelain Canvas
    onBackground = Color(0xFF0F141E),       // Deep Carbon Ink
    surface = Color(0xFFFFFFFF),            // Pure Crisp Card
    onSurface = Color(0xFF0F141E),
    surfaceVariant = Color(0xFFF1F3F7),
    onSurfaceVariant = Color(0xFF5D6679),   // Editorial Muted Slate
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF4F6FA),
    surfaceContainer = Color(0xFFEDEFF5),
    surfaceContainerHigh = Color(0xFFE6E9F0),
    outline = Color(0xFFD5DAE5),
    outlineVariant = Color(0xFFE7EAF2),     // Whisper Hairline
    error = Color(0xFFDC2626),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFEF2F2),
    onErrorContainer = Color(0xFF991B1B),
)

private val MuseDarkColorScheme = darkColorScheme(
    primary = Color(0xFF818CF8),            // Luminous Soft Iris
    onPrimary = Color(0xFF0B0E17),
    primaryContainer = Color(0xFF1E2442),   // Deep Indigo Glow
    onPrimaryContainer = Color(0xFFE0E7FF),
    secondary = Color(0xFFA78BFA),          // Soft Aurora Violet
    onSecondary = Color(0xFF130D29),
    secondaryContainer = Color(0xFF1C2233),
    onSecondaryContainer = Color(0xFFDCE3F4),
    tertiary = Color(0xFF2DD4BF),
    onTertiary = Color(0xFF042F2E),
    background = Color(0xFF0A0D14),         // Obsidian Matte (Gemini/Muse Dark)
    onBackground = Color(0xFFF1F5F9),       // Soft Pearl
    surface = Color(0xFF111622),            // Elevated Deep Slate
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = Color(0xFF181F30),
    onSurfaceVariant = Color(0xFF94A3B8),   // Calm Mist
    surfaceContainerLowest = Color(0xFF07090F),
    surfaceContainerLow = Color(0xFF151B2A),
    surfaceContainer = Color(0xFF1A2234),
    surfaceContainerHigh = Color(0xFF222B40),
    outline = Color(0xFF2D374E),
    outlineVariant = Color(0xFF1E2638),     // Ultra-Crisp Hairline
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF3F1519),
    onErrorContainer = Color(0xFFFECACA),
)

val DisplayFontFamily = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans, FontWeight.Bold),
)

val BodyFontFamily = FontFamily(
    Font(R.font.inter, FontWeight.Normal),
    Font(R.font.inter, FontWeight.Medium),
    Font(R.font.inter, FontWeight.SemiBold),
)

private val MuseTypography = Typography(
    headlineMedium = TextStyle(
        fontFamily = DisplayFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.5).sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = DisplayFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.3).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = DisplayFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.25).sp,
    ),
    titleMedium = TextStyle(
        fontFamily = DisplayFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.5.sp,
        lineHeight = 21.sp,
        letterSpacing = (-0.1).sp,
    ),
    titleSmall = TextStyle(
        fontFamily = DisplayFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.5.sp,
        lineHeight = 18.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = BodyFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = BodyFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = BodyFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = DisplayFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = BodyFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.5.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.25.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = BodyFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 10.5.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.2.sp,
    ),
)

object ToneColors {
    val Indigo = Color(0xFF6366F1)
    val Blue = Color(0xFF3B82F6)
    val Emerald = Color(0xFF10B981)
    val Purple = Color(0xFF8B5CF6)
    val Amber = Color(0xFFF59E0B)
    val Cyan = Color(0xFF06B6D4)
    val Slate = Color(0xFF64748B)
    val Rose = Color(0xFFF43F5E)
    val AuroraStart = Color(0xFF6366F1)
    val AuroraMid = Color(0xFF8B5CF6)
    val AuroraEnd = Color(0xFF06B6D4)
}

@Composable
fun DiehaoTheme(
    themeMode: AppThemeMode,
    fontScale: Float,
    useDynamicColor: Boolean,
    content: @Composable () -> Unit,
) {
    val darkTheme = when (themeMode) {
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
        AppThemeMode.DARK -> true
        AppThemeMode.LIGHT -> false
    }
    val context = LocalContext.current
    val colorScheme = when {
        useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> MuseDarkColorScheme
        else -> MuseLightColorScheme
    }

    val currentDensity = LocalDensity.current
    val scaledDensity = Density(
        density = currentDensity.density,
        fontScale = currentDensity.fontScale * fontScale.coerceIn(0.85f, 1.25f),
    )

    CompositionLocalProvider(LocalDensity provides scaledDensity) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = MuseTypography,
            content = content,
        )
    }
}
