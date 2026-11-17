package com.saif.alarmtimer.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.saif.alarmtimer.R
import com.saif.alarmtimer.data.ThemeMode

data class ThemeVisualSpec(
    val borderWidth: Dp = 0.75.dp,
    val cardElevation: Dp = 2.dp,
    val heroContainer: Color = Color(0xFF1D2742),
    val onHeroContainer: Color = Color(0xFFFFFFFF),
    val navBarContainer: Color = Color(0xFF1A2238),
    val onNavBarContainer: Color = Color(0xFFFFFFFF)
)

val LocalThemeVisualSpec = staticCompositionLocalOf { ThemeVisualSpec() }

@Composable
fun appCardBorder(): BorderStroke? {
    val width = LocalThemeVisualSpec.current.borderWidth
    return if (width > 0.dp) {
        BorderStroke(width, MaterialTheme.colorScheme.outlineVariant)
    } else {
        null
    }
}

private val AppLightColors = lightColorScheme(
    primary = Color(0xFF1D2742),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE3E8F4),
    onPrimaryContainer = Color(0xFF1D2742),
    secondary = Color(0xFF3B6291),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE8EEF7),
    onSecondaryContainer = Color(0xFF1D2742),
    tertiary = Color(0xFFF05454),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFE4E4),
    onTertiaryContainer = Color(0xFF6B1010),
    error = Color(0xFFEF4444),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D),
    background = Color(0xFFF4F6FA),
    onBackground = Color(0xFF1A2238),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1A2238),
    surfaceVariant = Color(0xFFEAEFF7),
    onSurfaceVariant = Color(0xFF64748B),
    outline = Color(0xFF94A3B8),
    outlineVariant = Color(0xFFE5E9F2),
    surfaceTint = Color(0xFF1D2742)
)

private val AppDarkColors = darkColorScheme(
    primary = Color(0xFF5CA4FF),
    onPrimary = Color(0xFF0A1930),
    primaryContainer = Color(0xFF233252),
    onPrimaryContainer = Color(0xFFE2EEFF),
    secondary = Color(0xFF94A3B8),
    onSecondary = Color(0xFF0F172A),
    secondaryContainer = Color(0xFF222D48),
    onSecondaryContainer = Color(0xFFE2E8F0),
    tertiary = Color(0xFFFF6B6B),
    onTertiary = Color(0xFF3D0808),
    tertiaryContainer = Color(0xFF5C1D24),
    onTertiaryContainer = Color(0xFFFFE4E4),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = Color(0xFFFEE2E2),
    background = Color(0xFF0F1422),
    onBackground = Color(0xFFF1F5F9),
    surface = Color(0xFF192238),
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = Color(0xFF232F4D),
    onSurfaceVariant = Color(0xFF94A3B8),
    outline = Color(0xFF475569),
    outlineVariant = Color(0xFF2A385B),
    surfaceTint = Color(0xFF5CA4FF)
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

private val AppFont = FontFamily(
    Font(R.font.ibm_plex_sans_arabic_regular, FontWeight.Normal),
    Font(R.font.ibm_plex_sans_arabic_semibold, FontWeight.SemiBold),
    Font(R.font.ibm_plex_sans_arabic_bold, FontWeight.Bold)
)

private val AppTypography = Typography().let { base ->
    Typography(
        displayLarge = base.displayLarge.copy(fontFamily = AppFont, fontWeight = FontWeight.Bold),
        displayMedium = base.displayMedium.copy(fontFamily = AppFont, fontWeight = FontWeight.Bold),
        displaySmall = base.displaySmall.copy(fontFamily = AppFont, fontWeight = FontWeight.Bold),
        headlineLarge = base.headlineLarge.copy(fontFamily = AppFont, fontWeight = FontWeight.Bold),
        headlineMedium = base.headlineMedium.copy(fontFamily = AppFont, fontWeight = FontWeight.Bold),
        headlineSmall = base.headlineSmall.copy(fontFamily = AppFont, fontWeight = FontWeight.SemiBold),
        titleLarge = base.titleLarge.copy(fontFamily = AppFont, fontWeight = FontWeight.Bold),
        titleMedium = base.titleMedium.copy(fontFamily = AppFont, fontWeight = FontWeight.SemiBold),
        titleSmall = base.titleSmall.copy(fontFamily = AppFont, fontWeight = FontWeight.SemiBold),
        bodyLarge = base.bodyLarge.copy(fontFamily = AppFont),
        bodyMedium = base.bodyMedium.copy(fontFamily = AppFont),
        bodySmall = base.bodySmall.copy(fontFamily = AppFont),
        labelLarge = base.labelLarge.copy(fontFamily = AppFont, fontWeight = FontWeight.SemiBold),
        labelMedium = base.labelMedium.copy(fontFamily = AppFont),
        labelSmall = base.labelSmall.copy(fontFamily = AppFont)
    )
}

@Composable
fun AlarmTimerTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val dark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val visualSpec = if (dark) {
        ThemeVisualSpec(
            borderWidth = 0.75.dp,
            cardElevation = 0.dp,
            heroContainer = Color(0xFF1F2B47),
            onHeroContainer = Color(0xFFFFFFFF),
            navBarContainer = Color(0xFF151C2E),
            onNavBarContainer = Color(0xFFFFFFFF)
        )
    } else {
        ThemeVisualSpec(
            borderWidth = 0.75.dp,
            cardElevation = 2.dp,
            heroContainer = Color(0xFF1D2742),
            onHeroContainer = Color(0xFFFFFFFF),
            navBarContainer = Color(0xFF1A2238),
            onNavBarContainer = Color(0xFFFFFFFF)
        )
    }
    CompositionLocalProvider(LocalThemeVisualSpec provides visualSpec) {
        MaterialTheme(
            colorScheme = if (dark) AppDarkColors else AppLightColors,
            shapes = AppShapes,
            typography = AppTypography,
            content = content
        )
    }
}
