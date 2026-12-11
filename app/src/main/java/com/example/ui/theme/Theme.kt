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
import com.example.data.model.ThemeMode

@Immutable
data class FintechColors(
    val income: Color,
    val incomeContainer: Color,
    val expense: Color,
    val expenseContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val accentCyan: Color,
    val accentCyanContainer: Color,
    val cardElevated: Color,
    val cardBorder: Color,
    val heroStart: Color,
    val heroMid: Color,
    val heroEnd: Color
)

private val DarkFintechColors = FintechColors(
    income = Emerald400,
    incomeContainer = Color(0xFF0A2E2A),
    expense = Rose400,
    expenseContainer = Color(0xFF361425),
    warning = Amber400,
    warningContainer = Color(0xFF33260F),
    accentCyan = Cyan400,
    accentCyanContainer = Color(0xFF0B2B3C),
    cardElevated = Navy800,
    cardBorder = Color(0xFF233561),
    heroStart = Color(0xFF0E1D42),
    heroMid = Color(0xFF10284F),
    heroEnd = Color(0xFF0B3646)
)

private val LightFintechColors = FintechColors(
    income = Emerald600,
    incomeContainer = Emerald100,
    expense = Rose600,
    expenseContainer = Rose100,
    warning = Amber600,
    warningContainer = Amber100,
    accentCyan = Cyan600,
    accentCyanContainer = Cyan100,
    cardElevated = Color.White,
    cardBorder = Slate200,
    heroStart = Color(0xFF0A1432),
    heroMid = Color(0xFF10254D),
    heroEnd = Color(0xFF0C3B4E)
)

val LocalFintechColors = staticCompositionLocalOf { DarkFintechColors }

private val PennyTrackDarkColorScheme = darkColorScheme(
    primary = Emerald400,
    onPrimary = Navy950,
    primaryContainer = Color(0xFF0B3530),
    onPrimaryContainer = Emerald100,
    secondary = Cyan400,
    onSecondary = Navy950,
    secondaryContainer = Color(0xFF0C3042),
    onSecondaryContainer = Cyan100,
    tertiary = Amber400,
    onTertiary = Navy950,
    background = Navy950,
    onBackground = TextPrimaryDark,
    surface = Navy900,
    onSurface = TextPrimaryDark,
    surfaceVariant = Navy850,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerLowest = Navy950,
    surfaceContainerLow = Navy900,
    surfaceContainer = Navy850,
    surfaceContainerHigh = Navy800,
    surfaceContainerHighest = Navy700,
    outline = Navy600,
    outlineVariant = Color(0xFF1C2B52),
    error = Rose400,
    onError = Navy950,
    errorContainer = Color(0xFF3B1324),
    onErrorContainer = Rose100
)

private val PennyTrackLightColorScheme = lightColorScheme(
    primary = Emerald600,
    onPrimary = Color.White,
    primaryContainer = Emerald100,
    onPrimaryContainer = Emerald900,
    secondary = Cyan600,
    onSecondary = Color.White,
    secondaryContainer = Cyan100,
    onSecondaryContainer = Color(0xFF083344),
    tertiary = Amber600,
    onTertiary = Color.White,
    background = Slate50,
    onBackground = TextPrimaryLight,
    surface = Color.White,
    onSurface = TextPrimaryLight,
    surfaceVariant = Slate100,
    onSurfaceVariant = TextSecondaryLight,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Slate50,
    surfaceContainer = Color.White,
    surfaceContainerHigh = Slate100,
    surfaceContainerHighest = Slate200,
    outline = Slate300,
    outlineVariant = Slate200,
    error = Rose600,
    onError = Color.White,
    errorContainer = Rose100,
    onErrorContainer = Color(0xFF881337)
)

val PennyTrackShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun PennyTrackTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val colorScheme = if (darkTheme) PennyTrackDarkColorScheme else PennyTrackLightColorScheme
    val fintechColors = if (darkTheme) DarkFintechColors else LightFintechColors

    CompositionLocalProvider(LocalFintechColors provides fintechColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = PennyTrackTypography,
            shapes = PennyTrackShapes,
            content = content
        )
    }
}

object PennyTrackThemeTokens {
    val colors: FintechColors
        @Composable get() = LocalFintechColors.current
}
