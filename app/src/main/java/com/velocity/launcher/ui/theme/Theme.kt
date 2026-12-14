package com.velocity.launcher.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.velocity.launcher.data.BackgroundType
import com.velocity.launcher.data.ColorTone
import com.velocity.launcher.data.ThemeMode

val AppLabelFontSize = 16.sp

val SoftTextShadow = Shadow(
    color = Color.Black.copy(alpha = 0.60f),
    offset = Offset(0f, 2f),
    blurRadius = 8f
)

val ClockTextShadow = Shadow(
    color = Color.Black.copy(alpha = 0.60f),
    offset = Offset(0f, 3f),
    blurRadius = 12f
)

/**
 * Copies the ambient [LocalTextStyle] to attach one of the shadows above. Every text surface wants
 * the same shadow on the ambient style, so the derived style is remembered on the ambient style
 * instead of being rebuilt on each execution of the caller.
 *
 * Only light text gets the dark shadow (it lifts it off a busy wallpaper); dark text in the light
 * theme reads on its own and a dark halo only blurs it (docs/design: no shadow in the light theme).
 */
@Composable
fun shadowedTextStyle(shadow: Shadow): TextStyle {
    val baseStyle = LocalTextStyle.current
    val lightText = calculateLuminance(MaterialTheme.colorScheme.onBackground) >= 0.5f
    return remember(baseStyle, shadow, lightText) {
        if (lightText) baseStyle.copy(shadow = shadow) else baseStyle.copy(shadow = null)
    }
}

fun calculateLuminance(color: Color): Float {
    return (0.299f * color.red + 0.587f * color.green + 0.114f * color.blue)
}

fun calculateLuminance(colorInt: Int): Float {
    val r = ((colorInt shr 16) and 0xFF) / 255f
    val g = ((colorInt shr 8) and 0xFF) / 255f
    val b = (colorInt and 0xFF) / 255f
    return 0.299f * r + 0.587f * g + 0.114f * b
}

/**
 * Whether [background] takes light content (text, system bar icons): white contrasts it at least as
 * much as black. The one dark/light decision for a known background, so the scheme, the Arus tokens
 * and the system bars cannot disagree; one of black or white always reaches 4.58:1.
 */
fun isDarkBackground(background: Color): Boolean =
    contrastRatio(Color.White, background) >= contrastRatio(Color.Black, background)

fun isDarkUi(
    backgroundType: BackgroundType = BackgroundType.WALLPAPER,
    colorTone: ColorTone = ColorTone.ADAPTIVE,
    isSystemInDarkTheme: Boolean = false,
    solidBackgroundColor: Int = 0xFF000000.toInt(),
    adaptiveDarkText: Boolean = false
): Boolean {
    // On a solid background the scheme is built from that background (buildSolidColorScheme), so
    // it decides here too: icons drawn from the tone instead vanished on light colours.
    if (backgroundType == BackgroundType.SOLID) return isDarkBackground(Color(solidBackgroundColor))
    return when (colorTone) {
        ColorTone.DARK -> true
        ColorTone.LIGHT -> false
        ColorTone.SYSTEM -> isSystemInDarkTheme
        // Over the wallpaper Adaptive takes the text colour Legibility chose for it.
        ColorTone.ADAPTIVE -> !adaptiveDarkText
    }
}

fun isDarkUi(
    themeMode: ThemeMode,
    isSystemInDarkTheme: Boolean = false,
    solidBackgroundColor: Int = 0xFF000000.toInt()
): Boolean {
    return when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme
        ThemeMode.SOLID_COLOR -> isDarkBackground(Color(solidBackgroundColor))
        ThemeMode.ADAPTIVE -> true
    }
}

/** WCAG 2 relative luminance of an opaque colour. */
fun relativeLuminance(color: Color): Double {
    fun channel(c: Float): Double = if (c <= 0.03928f) c / 12.92 else Math.pow((c + 0.055) / 1.055, 2.4)
    return 0.2126 * channel(color.red) + 0.7152 * channel(color.green) + 0.0722 * channel(color.blue)
}

/** WCAG 2 contrast ratio between two opaque colours (1..21). */
fun contrastRatio(a: Color, b: Color): Double {
    val la = relativeLuminance(a)
    val lb = relativeLuminance(b)
    return (maxOf(la, lb) + 0.05) / (minOf(la, lb) + 0.05)
}

/**
 * Text colour for [background]: white, Arus ground or pure black, whichever contrasts most. Black or
 * white always reaches at least 4.58:1; the Arus ground alone does not (e.g. #C141B3).
 */
fun readableOn(background: Color): Color =
    listOf(Color.White, Color(0xFF0B0F10), Color.Black).maxBy { contrastRatio(it, background) }

/** Arus accent (docs/design `arus`, dark theme value): the fallback when no accent was chosen or extracted. */
const val ARUS_ACCENT = 0xFF5CC9BC.toInt()

private val ArusDarkScheme = darkColorScheme(
    primary = Color(0xFF5CC9BC),
    onPrimary = Color(0xFF0B0F10),
    primaryContainer = Color(0xFF16332F),
    onPrimaryContainer = Color(0xFFECF1EF),
    secondary = Color(0xFF5CC9BC),
    onSecondary = Color(0xFF0B0F10),
    tertiary = Color(0xFFF2B14C),
    onTertiary = Color(0xFF1B1204),
    background = Color(0xFF0B0F10),
    onBackground = Color(0xFFECF1EF),
    surface = Color(0xFF141A1C),
    onSurface = Color(0xFFECF1EF),
    surfaceVariant = Color(0xFF1C2427),
    onSurfaceVariant = Color(0xFF9AA9AC),
    surfaceContainer = Color(0xFF141A1C),
    surfaceContainerHigh = Color(0xFF1C2427),
    surfaceContainerLow = Color(0xFF0B0F10),
    outline = Color(0xFF62747A),
    outlineVariant = Color(0xFF2A3437),
    error = Color(0xFFFF8A73),
    onError = Color(0xFF1B1204)
)

private val ArusLightScheme = lightColorScheme(
    primary = Color(0xFF0E6A64),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD3EBE7),
    onPrimaryContainer = Color(0xFF101719),
    secondary = Color(0xFF0E6A64),
    onSecondary = Color(0xFFFFFFFF),
    tertiary = Color(0xFF94560A),
    onTertiary = Color(0xFFFFFFFF),
    background = Color(0xFFEDF0EE),
    onBackground = Color(0xFF101719),
    surface = Color(0xFFF7F9F8),
    onSurface = Color(0xFF101719),
    surfaceVariant = Color(0xFFFFFFFF),
    onSurfaceVariant = Color(0xFF4C5A5E),
    surfaceContainer = Color(0xFFF7F9F8),
    surfaceContainerHigh = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFEDF0EE),
    outline = Color(0xFF768487),
    outlineVariant = Color(0xFFC9D2D0),
    error = Color(0xFFA9341F),
    onError = Color(0xFFFFFFFF)
)

/**
 * The Arus scheme (docs/design/tokens.json) with [accent] in place of `arus`: wallpaper or user
 * colours may replace arus, never kunyit (tertiary) or the neutrals.
 */
private fun arusScheme(dark: Boolean, accent: Color?): ColorScheme {
    val base = if (dark) ArusDarkScheme else ArusLightScheme
    if (accent == null) return base
    val onAccent = readableOn(accent)
    return base.copy(
        primary = accent,
        onPrimary = onAccent,
        secondary = accent,
        onSecondary = onAccent,
        primaryContainer = accent.copy(alpha = if (dark) 0.30f else 0.15f).compositeOver(base.surface)
    )
}

fun buildAdaptiveColorScheme(adaptiveAccentColor: Int?, darkText: Boolean = false): ColorScheme {
    // Drawn over the wallpaper: transparent ground, sheets on a slightly translucent surface. The
    // transparent ground keeps its colour channels (black, or white for dark text) so that
    // isDarkBackground, which reads only those, still picks the matching Arus tokens.
    val scheme = arusScheme(dark = !darkText, accent = Color(adaptiveAccentColor ?: ARUS_ACCENT))
    val ground = (if (darkText) Color.White else Color.Black).copy(alpha = 0f)
    return scheme.copy(
        background = ground,
        surface = ground,
        surfaceVariant = scheme.surfaceVariant.copy(alpha = 0.92f)
    )
}

fun buildSolidColorScheme(solidBackgroundColor: Int, solidAccentColor: Int): ColorScheme {
    val bg = Color(solidBackgroundColor)
    val dark = isDarkBackground(bg)
    // The chosen background and accent stay; neutrals and kunyit come from Arus.
    return arusScheme(dark, Color(solidAccentColor)).copy(background = bg, surface = bg)
}

/**
 * Last [isDark] value written to the window's insets controller. Deliberately plain state rather
 * than snapshot state: recording the write must not itself invalidate the composition that produced
 * it. One instance per window view, so a recreated view replays the appearance once.
 */
private class AppliedUiAppearance {
    var isDark: Boolean? = null
}

@Composable
fun NirantaraTheme(
    backgroundType: BackgroundType = BackgroundType.WALLPAPER,
    colorTone: ColorTone = ColorTone.ADAPTIVE,
    themeMode: ThemeMode = when (backgroundType) {
        BackgroundType.SOLID -> ThemeMode.SOLID_COLOR
        BackgroundType.WALLPAPER -> when (colorTone) {
            ColorTone.ADAPTIVE -> ThemeMode.ADAPTIVE
            ColorTone.DARK -> ThemeMode.DARK
            ColorTone.LIGHT -> ThemeMode.LIGHT
            ColorTone.SYSTEM -> ThemeMode.SYSTEM
        }
    },
    adaptiveAccentColor: Int? = null,
    solidBackgroundColor: Int = 0xFF000000.toInt(),
    solidAccentColor: Int = ARUS_ACCENT,
    isSystemInDarkTheme: Boolean = isSystemInDarkTheme(),
    adaptiveDarkText: Boolean = false,
    content: @Composable () -> Unit
) {
    // A fresh ColorScheme changes LocalColorScheme, which invalidates every consumer of
    // MaterialTheme.colorScheme, so the scheme is memoized on the inputs that actually build it.
    val colorScheme = remember(
        backgroundType,
        colorTone,
        adaptiveAccentColor,
        solidBackgroundColor,
        solidAccentColor,
        isSystemInDarkTheme,
        adaptiveDarkText
    ) {
        when (backgroundType) {
            // The background sets dark or light; settings offers no tone here, only the accent.
            BackgroundType.SOLID -> buildSolidColorScheme(solidBackgroundColor, adaptiveAccentColor ?: solidAccentColor)
            BackgroundType.WALLPAPER -> {
                when (colorTone) {
                    ColorTone.ADAPTIVE -> buildAdaptiveColorScheme(adaptiveAccentColor, adaptiveDarkText)
                    ColorTone.DARK -> ArusDarkScheme
                    ColorTone.LIGHT -> ArusLightScheme
                    ColorTone.SYSTEM -> if (isSystemInDarkTheme) ArusDarkScheme else ArusLightScheme
                }
            }
        }
    }

    val isDark = remember(backgroundType, colorTone, isSystemInDarkTheme, solidBackgroundColor, adaptiveDarkText) {
        isDarkUi(
            backgroundType = backgroundType,
            colorTone = colorTone,
            isSystemInDarkTheme = isSystemInDarkTheme,
            solidBackgroundColor = solidBackgroundColor,
            adaptiveDarkText = adaptiveDarkText
        )
    }

    val view = LocalView.current
    val appliedUiAppearance = remember(view) { AppliedUiAppearance() }
    if (!view.isInEditMode && appliedUiAppearance.isDark != isDark) {
        // Only isDark is written here, so the window round trip runs when that value changes rather
        // than after every successful recomposition.
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val insetsController = WindowCompat.getInsetsController(window, view)
                insetsController.show(WindowInsetsCompat.Type.statusBars())
                insetsController.show(WindowInsetsCompat.Type.navigationBars())
                insetsController.isAppearanceLightStatusBars = !isDark
                insetsController.isAppearanceLightNavigationBars = !isDark
            }
            appliedUiAppearance.isDark = isDark
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = ArusFonts.typography,
        content = content
    )
}
