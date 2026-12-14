package com.velocity.launcher.ui.theme

import androidx.compose.ui.graphics.Color
import com.velocity.launcher.data.ColorTone

/**
 * Keeps text over the wallpaper at 4.5:1 (docs/design "Status dan aksesibilitas"). A global scrim
 * strong enough for small coloured text over a bright wallpaper hides the wallpaper, so the
 * launcher puts a soft mist behind the text columns only, exactly as strong as the wallpaper needs:
 * none over a dark one. The wallpaper is known by a few representative colours (its extremes).
 */
object Legibility {
    const val TARGET = 4.5

    /**
     * What [resolve] sizes the mist for: the wallpaper is known by a few sampled colours, and on
     * the emulator a mist sized for exactly 4.5 measured 4.48 over pixels the sample missed.
     */
    const val TARGET_WITH_MARGIN = 4.8

    /**
     * The strongest mist. A mist that strong covers the whole screen ([Resolved.fullScreen]), so it
     * may go fully opaque: capped at 0.92 it let enough of a dark wallpaper through to hold the
     * light theme's kunyit at 4.48:1.
     */
    const val MAX_MIST = 1f

    /** The Arus tokens drawn as text over the wallpaper: ink (labels, rail), arus (section letters), kunyit (active rail letter). */
    fun tokens(darkText: Boolean): List<Color> =
        if (darkText) listOf(Color(0xFF101719), Color(0xFF0E6A64), Color(0xFF94560A))
        else listOf(Color(0xFFECF1EF), Color(0xFF5CC9BC), Color(0xFFF2B14C))

    /** The mist is the Arus ground of the text's theme. */
    fun mistColor(darkText: Boolean): Color = if (darkText) Color(0xFFEDF0EE) else Color(0xFF0B0F10)

    /** [over] drawn at [alpha] on an opaque [under], blended per sRGB channel as the canvas does. */
    fun over(under: Color, over: Color, alpha: Float): Color {
        val a = alpha.coerceIn(0f, 1f)
        return Color(
            red = under.red + (over.red - under.red) * a,
            green = under.green + (over.green - under.green) * a,
            blue = under.blue + (over.blue - under.blue) * a
        )
    }

    /** What lies under the text: the wallpaper, then the user's filter, then the tone scrim. */
    fun backgroundUnderText(wallpaper: Color, filter: Color, filterAlpha: Float, scrim: Color, scrimAlpha: Float): Color =
        over(over(wallpaper, filter, filterAlpha), scrim, scrimAlpha)

    /**
     * The weakest mist that brings every token to [TARGET] over every colour in [backgrounds], or
     * [MAX_MIST] when even that falls short. Moving a background toward the mist only raises its
     * contrast with the tokens of that theme, so the search is a bisection.
     */
    fun mistAlpha(backgrounds: List<Color>, darkText: Boolean, target: Double = TARGET): Float {
        val mist = mistColor(darkText)
        val tokens = tokens(darkText)
        fun fine(alpha: Float) = backgrounds.all { bg ->
            val under = over(bg, mist, alpha)
            tokens.all { contrastRatio(it, under) >= target }
        }
        if (fine(0f)) return 0f
        if (!fine(MAX_MIST)) return MAX_MIST
        var low = 0f
        var high = MAX_MIST
        repeat(20) {
            val mid = (low + high) / 2f
            if (fine(mid)) high = mid else low = mid
        }
        return high
    }

    /** How text is kept legible over the wallpaper right now. */
    data class Resolved(val darkText: Boolean, val scrim: Color, val scrimAlpha: Float, val mistAlpha: Float) {
        /**
         * A mist this strong covers the whole screen evenly: as two columns it left the wallpaper
         * as a stark band between them (seen with the system light over a dark wallpaper).
         */
        val fullScreen: Boolean get() = mistAlpha >= FULL_SCREEN_MIST
    }

    /** From this mist strength on, the mist covers the screen instead of the text columns. */
    const val FULL_SCREEN_MIST = 0.5f

    /**
     * How far real pixels may lie from a reported colour. The system reports its wallpaper as
     * population centroids (WallpaperColors), not extremes: on the emulator's wallpaper, text over
     * the light band read 3.8:1 with the mist sized for the centroid #adc1e4 alone.
     */
    const val CENTROID_SPREAD = 0.5f

    /** [colors] with each one also pushed [CENTROID_SPREAD] toward white and toward black. */
    fun spread(colors: List<Color>): List<Color> =
        colors.flatMap { listOf(it, over(it, Color.White, CENTROID_SPREAD), over(it, Color.Black, CENTROID_SPREAD)) }

    /** Stands in for a wallpaper whose colours are not known: anything from black to white. */
    private val UNKNOWN_WALLPAPER = listOf(Color.Black, Color(0xFF808080), Color.White)

    /**
     * The full-screen scrim of a colour tone over the wallpaper. Adaptive scrims toward the text's
     * own ground, so dark text over a light wallpaper is not dimmed toward grey.
     */
    fun scrim(tone: ColorTone, darkText: Boolean, hasPicture: Boolean): Pair<Color, Float> = when (tone) {
        ColorTone.DARK -> Color.Black to 0.45f
        ColorTone.LIGHT -> Color.White to 0.60f
        ColorTone.SYSTEM -> if (darkText) Color.White to 0.60f else Color.Black to 0.45f
        ColorTone.ADAPTIVE -> (if (darkText) Color.White else Color.Black) to (if (hasPicture) 0.35f else 0.20f)
    }

    /**
     * Text colour, scrim and mist for [wallpaper] (its representative colours, empty when unknown)
     * under the user's [filter]. Gelap and Terang fix the text colour; Sistem and Adaptif follow
     * [systemDark]. [centroids] marks colours that are averages rather than
     * measured extremes, which are then [spread].
     */
    fun resolve(
        tone: ColorTone,
        systemDark: Boolean,
        wallpaper: List<Color>,
        filter: Color,
        filterAlpha: Float,
        hasPicture: Boolean,
        centroids: Boolean = false
    ): Resolved {
        val colors = when {
            wallpaper.isEmpty() -> UNKNOWN_WALLPAPER
            centroids -> spread(wallpaper)
            else -> wallpaper
        }
        fun forText(darkText: Boolean): Resolved {
            val (scrim, scrimAlpha) = scrim(tone, darkText, hasPicture)
            val under = colors.map { backgroundUnderText(it, filter, filterAlpha, scrim, scrimAlpha) }
            return Resolved(darkText, scrim, scrimAlpha, mistAlpha(under, darkText, TARGET_WITH_MARGIN))
        }
        return when (tone) {
            ColorTone.DARK -> forText(false)
            ColorTone.LIGHT -> forText(true)
            // Adaptive follows the system's light or dark like Sistem; it differs in its accent,
            // taken from the wallpaper (Theme.kt). The mist adapts to the wallpaper either way.
            ColorTone.SYSTEM, ColorTone.ADAPTIVE -> forText(!systemDark)
        }
    }
}
