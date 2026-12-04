package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class ElimuColors(
    val bg: Color,
    val surf: Color,
    val surf2: Color,
    val ink: Color,
    val mute: Color,
    val line: Color,
    val teal: Color,
    val tealInk: Color,
    val warn: Color,
    val bad: Color,
    val ok: Color,
    val isDark: Boolean
)

private val LightElimuColors = ElimuColors(
    bg = LightBg,
    surf = LightSurf,
    surf2 = LightSurf2,
    ink = LightInk,
    mute = LightMute,
    line = LightLine,
    teal = LightTeal,
    tealInk = LightTealInk,
    warn = LightWarn,
    bad = LightBad,
    ok = LightOk,
    isDark = false
)

private val DarkElimuColors = ElimuColors(
    bg = DarkBg,
    surf = DarkSurf,
    surf2 = DarkSurf2,
    ink = DarkInk,
    mute = DarkMute,
    line = DarkLine,
    teal = DarkTeal,
    tealInk = DarkTealInk,
    warn = DarkWarn,
    bad = DarkBad,
    ok = DarkOk,
    isDark = true
)

val LocalElimuColors = staticCompositionLocalOf { LightElimuColors }

private val LightMaterialScheme = lightColorScheme(
    primary = LightTeal,
    onPrimary = LightTealInk,
    primaryContainer = LightSurf2,
    onPrimaryContainer = LightInk,
    secondary = LightOk,
    onSecondary = Color.White,
    background = LightBg,
    onBackground = LightInk,
    surface = LightSurf,
    onSurface = LightInk,
    surfaceVariant = LightSurf2,
    onSurfaceVariant = LightMute,
    outline = LightLine,
    error = LightBad,
    onError = Color.White
)

private val DarkMaterialScheme = darkColorScheme(
    primary = DarkTeal,
    onPrimary = DarkTealInk,
    primaryContainer = DarkSurf2,
    onPrimaryContainer = DarkInk,
    secondary = DarkOk,
    onSecondary = DarkTealInk,
    background = DarkBg,
    onBackground = DarkInk,
    surface = DarkSurf,
    onSurface = DarkInk,
    surfaceVariant = DarkSurf2,
    onSurfaceVariant = DarkMute,
    outline = DarkLine,
    error = DarkBad,
    onError = DarkTealInk
)

enum class ThemeMode { SYSTEM, LIGHT, DARK }

@Composable
fun ElimuTrackTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val elimuColors = if (useDark) DarkElimuColors else LightElimuColors
    val colorScheme = if (useDark) DarkMaterialScheme else LightMaterialScheme

    CompositionLocalProvider(LocalElimuColors provides elimuColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = ElimuTypography,
            content = content
        )
    }
}

object ElimuTheme {
    val colors: ElimuColors
        @Composable get() = LocalElimuColors.current
}
