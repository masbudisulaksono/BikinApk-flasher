package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class HardwareStatusColors(
    val connected: Color,
    val connectedContainer: Color,
    val success: Color,
    val successContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val fault: Color,
    val faultContainer: Color,
    val terminalSurface: Color,
    val terminalText: Color,
    val mutedText: Color
)

val DarkHardwareStatusColors = HardwareStatusColors(
    connected = ElectricCyan,
    connectedContainer = ElectricCyanContainer,
    success = EmeraldSuccess,
    successContainer = EmeraldSuccessContainer,
    warning = AmberWarning,
    warningContainer = AmberWarningContainer,
    fault = CrimsonError,
    faultContainer = CrimsonErrorContainer,
    terminalSurface = TerminalBackgroundDark,
    terminalText = ElectricCyanOnContainer,
    mutedText = TextSecondaryDark
)

val LightHardwareStatusColors = HardwareStatusColors(
    connected = CyanPrimaryLight,
    connectedContainer = CyanContainerLight,
    success = EmeraldSuccessLight,
    successContainer = EmeraldSuccessContainerLight,
    warning = AmberWarningLight,
    warningContainer = AmberWarningContainerLight,
    fault = CrimsonErrorLight,
    faultContainer = CrimsonErrorContainerLight,
    terminalSurface = TerminalBackgroundLight,
    terminalText = ElectricCyan,
    mutedText = TextSecondaryLight
)

val LocalHardwareStatusColors = staticCompositionLocalOf { DarkHardwareStatusColors }

private val DarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = Color(0xFF002730),
    primaryContainer = ElectricCyanContainer,
    onPrimaryContainer = ElectricCyanOnContainer,
    secondary = SteelBlue,
    onSecondary = Color(0xFF0D1E2E),
    secondaryContainer = SteelBlueContainer,
    onSecondaryContainer = SteelBlueOnContainer,
    tertiary = EmeraldSuccess,
    onTertiary = Color(0xFF002914),
    tertiaryContainer = EmeraldSuccessContainer,
    onTertiaryContainer = Color(0xFFA7F9C8),
    background = CarbonBackground,
    onBackground = TextPrimaryDark,
    surface = CarbonSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = CarbonSurfaceContainer,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerLow = CarbonSurface,
    surfaceContainer = CarbonSurfaceContainer,
    surfaceContainerHigh = CarbonSurfaceHigh,
    outline = CarbonOutline,
    outlineVariant = CarbonOutlineVariant,
    error = CrimsonError,
    onError = Color(0xFF3E000D),
    errorContainer = CrimsonErrorContainer,
    onErrorContainer = Color(0xFFFFD9DF)
)

private val LightColorScheme = lightColorScheme(
    primary = CyanPrimaryLight,
    onPrimary = Color.White,
    primaryContainer = CyanContainerLight,
    onPrimaryContainer = CyanOnContainerLight,
    secondary = Color(0xFF425E7A),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD5E5F6),
    onSecondaryContainer = Color(0xFF102438),
    tertiary = EmeraldSuccessLight,
    onTertiary = Color.White,
    tertiaryContainer = EmeraldSuccessContainerLight,
    onTertiaryContainer = Color(0xFF002914),
    background = LightBackground,
    onBackground = TextPrimaryLight,
    surface = LightSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = LightSurfaceContainer,
    onSurfaceVariant = TextSecondaryLight,
    surfaceContainerLow = LightSurface,
    surfaceContainer = LightSurfaceContainer,
    surfaceContainerHigh = LightSurfaceHigh,
    outline = LightOutline,
    outlineVariant = Color(0xFFD6E0EC),
    error = CrimsonErrorLight,
    onError = Color.White,
    errorContainer = CrimsonErrorContainerLight,
    onErrorContainer = Color(0xFF41000D)
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp)
)

@Composable
fun B860HFlasherTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val statusColors = if (darkTheme) DarkHardwareStatusColors else LightHardwareStatusColors

    CompositionLocalProvider(LocalHardwareStatusColors provides statusColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content
        )
    }
}
