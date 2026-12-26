package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

data class StudyOsExtraColors(
    val cardBorder: Color,
    val glassSurface: Color,
    val physics: Color,
    val chemistry: Color,
    val math: Color,
    val success: Color,
    val warning: Color,
    val danger: Color,
    val mutedText: Color,
    val isDark: Boolean
)

val LocalStudyOsColors = staticCompositionLocalOf {
    StudyOsExtraColors(
        cardBorder = ObsidianBorder,
        glassSurface = ObsidianSurface,
        physics = SubjectPhysics,
        chemistry = SubjectChemistry,
        math = SubjectMath,
        success = StatusMastered,
        warning = StatusWarning,
        danger = StatusError,
        mutedText = TextMutedDark,
        isDark = true
    )
}

private val StudyOsDarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = CyanOnPrimary,
    primaryContainer = CyanContainerDark,
    onPrimaryContainer = ElectricCyan,
    secondary = IceSky,
    onSecondary = CyanOnPrimary,
    secondaryContainer = Color(0xFF0C2D48),
    onSecondaryContainer = IceSky,
    tertiary = SubjectChemistry,
    onTertiary = CyanOnPrimary,
    tertiaryContainer = Color(0xFF0B3529),
    onTertiaryContainer = SubjectChemistry,
    background = ObsidianVoid,
    onBackground = TextPrimaryDark,
    surface = ObsidianSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = ObsidianElevated,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerLowest = ObsidianVoid,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianElevated,
    surfaceContainerHigh = ObsidianHighlight,
    surfaceContainerHighest = Color(0xFF243044),
    outline = ObsidianBorder,
    outlineVariant = Color(0xFF162032),
    error = StatusError,
    onError = Color.White,
    errorContainer = Color(0xFF4C0519),
    onErrorContainer = Color(0xFFFECDD3)
)

private val StudyOsLightColorScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = Color.White,
    primaryContainer = LightPrimaryContainer,
    onPrimaryContainer = Color(0xFF002026),
    secondary = Color(0xFF0369A1),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0F2FE),
    onSecondaryContainer = Color(0xFF082F49),
    tertiary = Color(0xFF047857),
    onTertiary = Color.White,
    background = LightBackground,
    onBackground = LightOnBackground,
    surface = LightSurface,
    onSurface = LightOnBackground,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = LightBorder,
    outlineVariant = Color(0xFFE2E8F0),
    error = Color(0xFFE11D48),
    onError = Color.White
)

private val StudyOsShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun StudyOsTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) StudyOsDarkColorScheme else StudyOsLightColorScheme
    val extras = if (darkTheme) {
        StudyOsExtraColors(
            cardBorder = ObsidianBorder,
            glassSurface = ObsidianSurface,
            physics = SubjectPhysics,
            chemistry = SubjectChemistry,
            math = SubjectMath,
            success = StatusMastered,
            warning = StatusWarning,
            danger = StatusError,
            mutedText = TextMutedDark,
            isDark = true
        )
    } else {
        StudyOsExtraColors(
            cardBorder = LightBorder,
            glassSurface = LightSurface,
            physics = Color(0xFF0284C7),
            chemistry = Color(0xFF059669),
            math = Color(0xFF7C3AED),
            success = Color(0xFF059669),
            warning = Color(0xFFD97706),
            danger = Color(0xFFE11D48),
            mutedText = Color(0xFF64748B),
            isDark = false
        )
    }

    CompositionLocalProvider(LocalStudyOsColors provides extras) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = StudyOsTypography,
            shapes = StudyOsShapes,
            content = content
        )
    }
}
