package com.velocity.launcher

import com.velocity.launcher.ui.widget.CellRect
import com.velocity.launcher.ui.widget.LegacyWidgetPlacement
import com.velocity.launcher.ui.widget.WidgetCellMigration
import com.velocity.launcher.ui.widget.WidgetGrid2D
import io.kotest.property.Arb
import io.kotest.property.PropTestConfig
import io.kotest.property.arbitrary.arbitrary
import io.kotest.property.arbitrary.int
import io.kotest.property.arbitrary.orNull
import io.kotest.property.arbitrary.set
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetCellMigrationTest {

    // A 411dp-wide phone: content 379dp, four columns with three 8dp gaps.
    private val cellDp = (411f - 32f - 3 * 8f) / 4f
    private val gapDp = 8f
    private val grid = WidgetGrid2D()
    private val defaultSize: (Int) -> Pair<Int, Int> = { 2 to 1 }

    @Test
    fun emulatorLayoutMigratesWithoutOverlap() {
        // Stored on the emulator: widget_grid_12 = 0_3_5_4, widget_grid_13 = 0_0_5_1, top ids 12,13.
        val legacy = mapOf(
            12 to LegacyWidgetPlacement(row = 0, startCol = 3, spanX8 = 5, heightDp = 4 * 70),
            13 to LegacyWidgetPlacement(row = 0, startCol = 0, spanX8 = 5, heightDp = 70)
        )
        val cells = WidgetCellMigration.migrate(listOf(12, 13), legacy, defaultSize, cellDp, gapDp, grid)

        assertEquals(setOf(12, 13), cells.keys)
        assertTrue("migrated layout must be valid: $cells", grid.isValid(cells))
        assertEquals("280dp is three cells of ~89dp", 3, cells.getValue(12).spanY)
        assertEquals(3, cells.getValue(12).spanX)
        assertEquals(1, cells.getValue(13).spanY)
    }

    @Test
    fun separateRowsStackBelowTheTallestWidgetOfTheRowsAbove() {
        val legacy = mapOf(
            1 to LegacyWidgetPlacement(row = 0, startCol = 0, spanX8 = 4, heightDp = 200),
            2 to LegacyWidgetPlacement(row = 1, startCol = 4, spanX8 = 4, heightDp = 70)
        )
        val cells = WidgetCellMigration.migrate(listOf(1, 2), legacy, defaultSize, cellDp, gapDp, grid)

        assertEquals(CellRect(0, 0, 2, 3), cells[1])
        assertEquals(CellRect(2, 3, 2, 1), cells[2])
    }

    private data class Input(val order: List<Int>, val legacy: Map<Int, LegacyWidgetPlacement>)

    private val arbInput = arbitrary {
        val ids = Arb.set(Arb.int(1..20), 0..6).bind().toList()
        val legacy = ids.mapNotNull { id ->
            if (Arb.int(0..3).bind() == 0) null else {
                val span = Arb.int(1..8).bind()
                id to LegacyWidgetPlacement(
                    row = Arb.int(0..4).bind(),
                    startCol = Arb.int(0..(8 - span)).bind(),
                    spanX8 = span,
                    heightDp = Arb.int(40..600).orNull(0.3).bind()
                )
            }
        }.toMap()
        Input(ids, legacy)
    }

    @Test
    fun migrationKeepsEveryWidgetAndYieldsAValidGrid() = runBlocking<Unit> {
        checkAll(PropTestConfig(seed = 20261213L, iterations = 500), arbInput) { input ->
            val cells = WidgetCellMigration.migrate(input.order, input.legacy, defaultSize, cellDp, gapDp, grid)
            assertEquals("lost or invented a widget: $input -> $cells", input.order.toSet(), cells.keys)
            assertTrue("invalid grid: $input -> $cells", grid.isValid(cells))
            assertEquals("not deterministic: $input", cells, WidgetCellMigration.migrate(input.order, input.legacy, defaultSize, cellDp, gapDp, grid))
        }
    }

    @Test
    fun completingAContainerKeepsStoredCellsAndPlacesTheRest() = runBlocking<Unit> {
        checkAll(PropTestConfig(seed = 20261213L, iterations = 500), arbInput, Arb.int(0..6)) { input, storedCount ->
            // Some widgets already on the grid (a valid layout), the others still legacy or new.
            val stored = WidgetCellMigration.migrate(input.order.take(storedCount), input.legacy, defaultSize, cellDp, gapDp, grid)
            val cells = WidgetCellMigration.complete(stored, input.order, input.legacy, defaultSize, cellDp, gapDp, grid)

            assertEquals("lost or invented a widget: $input", input.order.toSet(), cells.keys)
            assertTrue("invalid grid: $input -> $cells", grid.isValid(cells))
            for ((id, rect) in stored) assertEquals("stored cell of $id moved", rect, cells[id])
            assertEquals("not in container order", input.order, cells.keys.toList())
        }
    }

}
