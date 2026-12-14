package com.velocity.launcher

import androidx.compose.ui.graphics.Color
import com.velocity.launcher.data.ColorTone
import com.velocity.launcher.ui.theme.Legibility
import com.velocity.launcher.ui.theme.contrastRatio
import io.kotest.property.Arb
import io.kotest.property.PropTestConfig
import io.kotest.property.arbitrary.arbitrary
import io.kotest.property.arbitrary.float
import io.kotest.property.arbitrary.int
import io.kotest.property.arbitrary.list
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Text over the wallpaper reaches 4.5:1 (docs/design "Status dan aksesibilitas"): measured before
 * this change, section letters fell to 2.35:1 and rail letters to 1.3:1 over bright or busy
 * wallpapers. The mist behind text is exactly as strong as the wallpaper needs.
 */
class LegibilityTest {

    private val darkTokens = Legibility.tokens(darkText = false)
    private val lightTokens = Legibility.tokens(darkText = true)
    private val arbColor = arbitrary { Color(Arb.int(0, 0xFFFFFF).bind() or 0xFF000000.toInt()) }
    private val config = PropTestConfig(seed = 20261214L, iterations = 1000)

    @Test
    fun theMistReachesTheTargetForEveryTokenOverEveryWallpaperColour() = runBlocking<Unit> {
        checkAll(config, Arb.list(arbColor, 1..4), Arb.int(0..1)) { wallpaper, ink ->
            val darkText = ink == 1
            val alpha = Legibility.mistAlpha(wallpaper, darkText)
            if (alpha < Legibility.MAX_MIST) {
                val mist = Legibility.mistColor(darkText)
                for (bg in wallpaper) for (token in Legibility.tokens(darkText)) {
                    val under = Legibility.over(bg, mist, alpha)
                    assertTrue("$token on $under: ${contrastRatio(token, under)}", contrastRatio(token, under) >= 4.5 - 1e-3)
                }
            }
        }
    }

    @Test
    fun theMistIsNoStrongerThanNeeded() = runBlocking<Unit> {
        checkAll(config, Arb.list(arbColor, 1..4), Arb.int(0..1)) { wallpaper, ink ->
            val darkText = ink == 1
            val alpha = Legibility.mistAlpha(wallpaper, darkText)
            // Also at MAX_MIST: the maximum is given only when even a little less falls short.
            if (alpha > 0.02f) {
                val weaker = alpha - 0.02f
                val mist = Legibility.mistColor(darkText)
                val stillFine = wallpaper.all { bg ->
                    Legibility.tokens(darkText).all { contrastRatio(it, Legibility.over(bg, mist, weaker)) >= 4.5 }
                }
                assertFalse("a mist of $weaker would already do", stillFine)
            }
        }
    }

    @Test
    fun aDarkWallpaperNeedsNoMistUnderLightText() {
        assertEquals(0f, Legibility.mistAlpha(listOf(Color(0xFF07070B), Color(0xFF101418)), darkText = false), 0f)
    }

    @Test
    fun adaptiveFollowsTheSystemThemeWhateverTheWallpaper() {
        // Adaptive takes light or dark from the system, like Sistem; only its accent comes from the
        // wallpaper. The mist, not the text colour, adapts to the wallpaper.
        val light = listOf(Color(0xFFF2F2F2), Color(0xFFDDE3EA))
        val dark = listOf(Color(0xFF07070B), Color(0xFF1E2A3A))
        for (wallpaper in listOf(light, dark)) {
            assertFalse(Legibility.resolve(ColorTone.ADAPTIVE, systemDark = true, wallpaper, Color.Black, 0.4f, hasPicture = true).darkText)
            assertTrue(Legibility.resolve(ColorTone.ADAPTIVE, systemDark = false, wallpaper, Color.Black, 0.4f, hasPicture = true).darkText)
        }
    }

    @Test
    fun theLayersBelowTextBlendInOrder() = runBlocking<Unit> {
        checkAll(config, arbColor, Arb.float(0f, 1f), Arb.float(0f, 1f)) { wallpaper, filterAlpha, scrimAlpha ->
            val under = Legibility.backgroundUnderText(wallpaper, Color.Black, filterAlpha, Color.White, scrimAlpha)
            val manual = Legibility.over(Legibility.over(wallpaper, Color.Black, filterAlpha), Color.White, scrimAlpha)
            assertEquals(manual, under)
        }
    }

    @Test
    fun theResolvedMistKeepsEveryTokenReadableOverTheLayeredWallpaper() = runBlocking<Unit> {
        checkAll(config, Arb.list(arbColor, 1..3), arbColor, Arb.float(0f, 1f), Arb.int(0..3), Arb.int(0..1)) { wallpaper, filter, filterAlpha, tone, sys ->
            val colorTone = ColorTone.entries[tone]
            val r = Legibility.resolve(colorTone, sys == 1, wallpaper, filter, filterAlpha, hasPicture = true)
            if (r.mistAlpha < Legibility.MAX_MIST) {
                for (bg in wallpaper) {
                    val under = Legibility.over(
                        Legibility.backgroundUnderText(bg, filter, filterAlpha, r.scrim, r.scrimAlpha),
                        Legibility.mistColor(r.darkText), r.mistAlpha
                    )
                    for (token in Legibility.tokens(r.darkText)) assertTrue(contrastRatio(token, under) >= 4.5 - 1e-3)
                }
            }
        }
    }

    @Test
    fun reportedCentroidsAreTreatedAsSpreadNotAsExtremes() {
        // The emulator wallpaper as WallpaperColors reports it; its light band is brighter than #adc1e4.
        val centroids = listOf(Color(0xFF343E65), Color(0xFF100F19), Color(0xFFADC1E4))
        val asExtremes = Legibility.resolve(ColorTone.ADAPTIVE, true, centroids, Color.Black, 0.4f, hasPicture = false)
        val asCentroids = Legibility.resolve(ColorTone.ADAPTIVE, true, centroids, Color.Black, 0.4f, hasPicture = false, centroids = true)
        assertTrue("${asCentroids.mistAlpha} vs ${asExtremes.mistAlpha}", asCentroids.mistAlpha > asExtremes.mistAlpha)
    }

    @Test
    fun aHeavyMistCoversTheScreenAndALightOneOnlyTheColumns() {
        val dark = listOf(Color(0xFF07070B), Color(0xFF1E2A3A))
        val lightOverDark = Legibility.resolve(ColorTone.ADAPTIVE, systemDark = false, dark, Color.Black, 0.4f, hasPicture = true)
        assertTrue("mist ${lightOverDark.mistAlpha}", lightOverDark.fullScreen)
        val darkOverDark = Legibility.resolve(ColorTone.ADAPTIVE, systemDark = true, dark, Color.Black, 0.4f, hasPicture = true)
        assertFalse(darkOverDark.fullScreen)
    }

    @Test
    fun tokensAreTheArusOnes() {
        assertEquals(3, darkTokens.size)
        assertEquals(3, lightTokens.size)
    }
}
