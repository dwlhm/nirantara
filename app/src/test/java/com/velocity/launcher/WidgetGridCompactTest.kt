package com.velocity.launcher

import com.velocity.launcher.ui.widget.CellRect
import com.velocity.launcher.ui.widget.WidgetGrid2D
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
 * docs/design WidgetFrame: "Tidak ada baris kosong yang tergambar". Removing a widget left its rows
 * empty above the rest (seen on the emulator after deleting the top widget). Leaving edit mode closes
 * such rows: widgets keep their columns, sizes and order, and nothing overlaps.
 */
class WidgetGridCompactTest {

    private val grid = WidgetGrid2D()

    /** Random valid layouts: widgets dropped at random cells, kept only where they fit. */
    private val arbLayout = arbitrary {
        val layout = mutableMapOf<Int, CellRect>()
        repeat(Arb.int(0..6).bind()) { id ->
            val w = Arb.int(1..4).bind(); val h = Arb.int(1..3).bind()
            val rect = CellRect(Arb.int(0..(4 - w)).bind(), Arb.int(0..10).bind(), w, h)
            if (grid.isValid(layout + (id to rect))) layout[id] = rect
        }
        layout.toMap()
    }

    private fun emptyRows(layout: Map<Int, CellRect>): List<Int> =
        (0 until grid.height(layout)).filter { row -> layout.values.none { row >= it.y && row < it.bottom } }

    @Test
    fun compactingLeavesNoEmptyRowAndKeepsEverythingElse() = runBlocking<Unit> {
        checkAll(PropTestConfig(seed = 20261215L, iterations = 2000), arbLayout) { layout ->
            val compact = grid.compactRows(layout)
            assertTrue("valid: $compact", grid.isValid(compact))
            assertEquals("no empty row in $compact", emptyList<Int>(), emptyRows(compact))
            assertEquals(layout.keys, compact.keys)
            for ((id, r) in layout) {
                val c = compact.getValue(id)
                assertEquals("columns and size of $id", listOf(r.x, r.spanX, r.spanY), listOf(c.x, c.spanX, c.spanY))
                assertEquals("moved up by the empty rows above", r.y - emptyRows(layout).count { it < r.y }, c.y)
            }
            assertEquals("idempotent", compact, grid.compactRows(compact))
        }
    }

    @Test
    fun theReportedCaseClosesTheGapLeftByARemovedWidget() {
        // A 3x1 widget on row 0 was removed; the 4x2 widget below it stayed on row 1.
        assertEquals(mapOf(7 to CellRect(0, 0, 4, 2)), grid.compactRows(mapOf(7 to CellRect(0, 1, 4, 2))))
    }
}
