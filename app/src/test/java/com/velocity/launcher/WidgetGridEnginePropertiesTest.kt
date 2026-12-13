package com.velocity.launcher

import android.appwidget.AppWidgetProviderInfo
import com.velocity.launcher.ui.compose.components.GridWidgetItem
import com.velocity.launcher.ui.compose.components.WidgetGridLayoutEngine
import io.kotest.property.Arb
import io.kotest.property.PropTestConfig
import io.kotest.property.arbitrary.arbitrary
import io.kotest.property.arbitrary.int
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The layout invariants of spec/widget_grid (InBounds, NoOverlap, NoLoss) checked against the
 * current row-based engine on random layouts and random drags.
 */
class WidgetGridEnginePropertiesTest {

    private val info = AppWidgetProviderInfo()
    private val config = PropTestConfig(seed = 20261213L, iterations = 500)

    /** Up to four widgets on rows 0..3 of the 8-column row model; overlaps are allowed going in. */
    private val arbLayout = arbitrary { rs ->
        val n = Arb.int(1..4).bind()
        List(n) { i ->
            val span = Arb.int(1..8).bind()
            GridWidgetItem(
                widgetId = i + 1,
                providerInfo = info,
                row = Arb.int(0..3).bind(),
                startCol = Arb.int(0..(8 - span)).bind(),
                spanX = span
            )
        }
    }

    private fun assertLayoutOk(input: List<GridWidgetItem>, output: List<GridWidgetItem>, what: String) {
        assertEquals("$what lost or duplicated a widget: $output", input.map { it.widgetId }.sorted(), output.map { it.widgetId }.sorted())
        for (it in output) {
            assertTrue("$what placed ${it.widgetId} out of bounds: $it", it.startCol >= 0 && it.spanX >= 1 && it.startCol + it.spanX <= 8 && it.row >= 0)
        }
        for (a in output) for (b in output) {
            if (a.widgetId < b.widgetId) {
                assertTrue("$what overlaps ${a.widgetId} and ${b.widgetId}: $output", !WidgetGridLayoutEngine.itemOverlaps(a, b))
            }
        }
    }

    @Test
    fun packingKeepsEveryWidgetInBoundsWithoutOverlap() = runBlocking<Unit> {
        checkAll(config, arbLayout) { layout ->
            val packed = WidgetGridLayoutEngine.packWidgetsIntoRows(layout).flatten()
            assertLayoutOk(layout, packed, "packWidgetsIntoRows")
        }
    }

    @Test
    fun pushAsideKeepsEveryWidgetInBoundsWithoutOverlap() = runBlocking<Unit> {
        checkAll(config, arbLayout, Arb.int(0..3), Arb.int(0..7), Arb.int(-1..1), Arb.int(-1..1)) { raw, row, col, dx, dy ->
            // pushAside starts from a rendered layout, i.e. one the packer produced.
            val layout = WidgetGridLayoutEngine.packWidgetsIntoRows(raw).flatten()
            val moving = layout.first()
            val targetCol = col.coerceAtMost(8 - moving.spanX)
            val result = WidgetGridLayoutEngine.pushAside(layout, moving.widgetId, row, targetCol, dx, dy)
            assertLayoutOk(layout, result, "pushAside(${moving.widgetId} -> r$row c$targetCol, dir $dx,$dy)")
        }
    }
}
