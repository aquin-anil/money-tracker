package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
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
import com.example.data.model.AccentPalette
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

private val AmoledFintechColors = DarkFintechColors.copy(
    cardElevated = AmoledElevated,
    cardBorder = AmoledBorder,
    heroStart = Color(0xFF040914),
    heroMid = Color(0xFF081629),
    heroEnd = Color(0xFF07232B)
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

private fun buildDarkColorScheme(isAmoled: Boolean, accentPalette: AccentPalette): ColorScheme {
    val primary = if (accentPalette == AccentPalette.CYAN) Cyan400 else Emerald400
    val primaryContainer = if (accentPalette == AccentPalette.CYAN) Color(0xFF0C3042) else Color(0xFF0B3530)
    val onPrimaryContainer = if (accentPalette == AccentPalette.CYAN) Cyan100 else Emerald100
    val secondary = if (accentPalette == AccentPalette.CYAN) Emerald400 else Cyan400
    val secondaryContainer = if (accentPalette == AccentPalette.CYAN) Color(0xFF0B3530) else Color(0xFF0C3042)
    val onSecondaryContainer = if (accentPalette == AccentPalette.CYAN) Emerald100 else Cyan100

    return darkColorScheme(
        primary = primary,
        onPrimary = Navy950,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        secondary = secondary,
        onSecondary = Navy950,
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = onSecondaryContainer,
        tertiary = Amber400,
        onTertiary = Navy950,
        background = if (isAmoled) AmoledBlack else Navy950,
        onBackground = TextPrimaryDark,
        surface = if (isAmoled) AmoledBlack else Navy900,
        onSurface = TextPrimaryDark,
        surfaceVariant = if (isAmoled) AmoledSurface else Navy850,
        onSurfaceVariant = TextSecondaryDark,
        surfaceContainerLowest = if (isAmoled) AmoledBlack else Navy950,
        surfaceContainerLow = if (isAmoled) AmoledSurface else Navy900,
        surfaceContainer = if (isAmoled) AmoledSurface else Navy850,
        surfaceContainerHigh = if (isAmoled) AmoledElevated else Navy800,
        surfaceContainerHighest = if (isAmoled) AmoledBorder else Navy700,
        outline = if (isAmoled) AmoledBorder else Navy600,
        outlineVariant = if (isAmoled) AmoledBorder else Color(0xFF1C2B52),
        error = Rose400,
        onError = Navy950,
        errorContainer = Color(0xFF3B1324),
        onErrorContainer = Rose100
    )
}

private fun buildLightColorScheme(accentPalette: AccentPalette): ColorScheme {
    val primary = if (accentPalette == AccentPalette.CYAN) Cyan600 else Emerald600
    val primaryContainer = if (accentPalette == AccentPalette.CYAN) Cyan100 else Emerald100
    val onPrimaryContainer = if (accentPalette == AccentPalette.CYAN) Color(0xFF083344) else Emerald900
    val secondary = if (accentPalette == AccentPalette.CYAN) Emerald600 else Cyan600
    val secondaryContainer = if (accentPalette == AccentPalette.CYAN) Emerald100 else Cyan100
    val onSecondaryContainer = if (accentPalette == AccentPalette.CYAN) Emerald900 else Color(0xFF083344)

    return lightColorScheme(
        primary = primary,
        onPrimary = Color.White,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        secondary = secondary,
        onSecondary = Color.White,
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = onSecondaryContainer,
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
}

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
    accentPalette: AccentPalette = AccentPalette.EMERALD,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val isDark = when (themeMode) {
        ThemeMode.DARK, ThemeMode.AMOLED -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> systemDark
    }
    val isAmoled = themeMode == ThemeMode.AMOLED

    val colorScheme = if (isDark) buildDarkColorScheme(isAmoled, accentPalette) else buildLightColorScheme(accentPalette)
    val fintechColors = when {
        isAmoled -> AmoledFintechColors
        isDark -> DarkFintechColors
        else -> LightFintechColors
    }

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
