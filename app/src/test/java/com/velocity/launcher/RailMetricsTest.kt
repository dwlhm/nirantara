package com.velocity.launcher

import com.velocity.launcher.ui.compose.components.RailMetrics
import io.kotest.property.Arb
import io.kotest.property.PropTestConfig
import io.kotest.property.arbitrary.float
import io.kotest.property.arbitrary.int
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The rail follows the user's font size (seen at font scale 2.0 on the emulator: the 16sp letters
 * grew to 32dp in 22dp entries and ran into each other).
 */
class RailMetricsTest {

    private val labelSp = 16f
    private val config = PropTestConfig(seed = 20261214L, iterations = 2000)

    /** The rail as WaveAlphabetScrollbar lays it out: preferred height per entry, capped as a whole. */
    private fun layout(fontScale: Float, entries: Int, maxRailDp: Float): Pair<Float, Float> {
        val fontDp = labelSp * fontScale
        val railDp = (RailMetrics.preferredItemDp(fontDp) * entries).coerceIn(100f, maxRailDp)
        val itemDp = railDp / entries
        return itemDp to RailMetrics.fittedFontDp(fontDp, itemDp)
    }

    @Test
    fun lettersAndIconsFitTheirEntryWhateverTheFontScale() = runBlocking<Unit> {
        checkAll(config, Arb.float(0.85f, 2.0f), Arb.int(2..30), Arb.float(300f, 500f)) { scale, entries, maxRail ->
            val (itemDp, fontDp) = layout(scale, entries, maxRail)
            // Icons are drawn 1.15x the letter size; letters are smaller than that.
            assertTrue("icon ${fontDp * 1.15f}dp in a ${itemDp}dp entry", fontDp * 1.15f <= itemDp + 0.001f)
            assertTrue("never larger than the user's font", fontDp <= labelSp * scale + 0.001f)
        }
    }

    @Test
    fun aLargerFontMakesLargerLettersWhileThereIsRoom() {
        val (_, normal) = layout(1.0f, entries = 14, maxRailDp = 500f)
        val (_, large) = layout(2.0f, entries = 14, maxRailDp = 500f)
        assertTrue("2.0 gives $large dp, 1.0 gives $normal dp", large > normal)
    }

    @Test
    fun theDefaultFontScaleKeepsTodaysRail() {
        val (itemDp, fontDp) = layout(1.0f, entries = 14, maxRailDp = 500f)
        assertEquals(22f, itemDp, 0.001f)
        assertEquals(16f, fontDp, 0.001f)
    }
}
