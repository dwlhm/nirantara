package com.velocity.launcher

import com.velocity.launcher.ui.widget.CellRect
import com.velocity.launcher.ui.widget.GridCell
import com.velocity.launcher.ui.widget.WidgetGrid2D
import io.kotest.property.Arb
import io.kotest.property.PropTestConfig
import io.kotest.property.arbitrary.arbitrary
import io.kotest.property.arbitrary.element
import io.kotest.property.arbitrary.int
import io.kotest.property.arbitrary.list
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Random walks over the actions of spec/widget_grid (Add, Remove, Resize, StartDrag, Hover, Drop,
 * Cancel) on [WidgetGrid2D], checking the model's invariants after every step: TypeOK is the
 * Kotlin types, InBoundsNoOverlap, PreviewOK, PreviewNoLoss, GhostIsDragged, ReflowStable and
 * DropKeepsWidgets. Runs both the model's bounded 4x4 grid and the app's open grid.
 */
class WidgetGrid2DPropertiesTest {

    private sealed interface Action
    private data class Add(val id: Int) : Action
    private data class Remove(val id: Int) : Action
    private data class Resize(val id: Int, val spanX: Int, val spanY: Int) : Action
    private data class StartDrag(val id: Int) : Action
    private data class Hover(val x: Int, val y: Int) : Action
    private object Drop : Action
    private object Cancel : Action

    private val sizes = listOf(1 to 1, 2 to 1, 2 to 2, 4 to 1)
    private val initialSize = mapOf(1 to (2 to 2), 2 to (2 to 1), 3 to (1 to 1), 4 to (4 to 1))

    private val arbAction: Arb<Action> = arbitrary {
        val id = Arb.int(1..4).bind()
        when (Arb.int(0..9).bind()) {
            0, 1 -> Add(id)
            2 -> Remove(id)
            3 -> Arb.element(sizes).bind().let { (x, y) -> Resize(id, x, y) }
            4, 5 -> StartDrag(id)
            6, 7 -> Hover(Arb.int(-1..4).bind(), Arb.int(-1..6).bind())
            8 -> Drop
            else -> Cancel
        }
    }

    private fun walk(grid: WidgetGrid2D, actions: List<Action>) {
        var layout = LinkedHashMap<Int, CellRect>()
        val order = listOf(1, 2, 3, 4)
        var dragged: Int? = null
        var ghost: GridCell? = null
        var preview: Map<Int, CellRect>? = null
        val trace = ArrayList<String>()

        for (action in actions) {
            trace += action.toString()
            when (action) {
                is Add -> if (dragged == null && action.id !in layout) {
                    val (sx, sy) = initialSize.getValue(action.id)
                    grid.placeNew(layout, sx, sy)?.let { layout[action.id] = it }
                }
                is Remove -> if (dragged == null) layout.remove(action.id)
                is Resize -> if (dragged == null) {
                    val rect = layout[action.id]
                    if (rect != null) {
                        grid.resize(layout, action.id, rect.copy(spanX = action.spanX, spanY = action.spanY))
                            ?.let { layout = LinkedHashMap(it) }
                    }
                }
                is StartDrag -> if (dragged == null && action.id in layout) {
                    dragged = action.id
                    ghost = GridCell(layout.getValue(action.id).x, layout.getValue(action.id).y)
                    preview = layout.toMap()
                }
                is Hover -> dragged?.let { d ->
                    grid.preview(layout, order, d, GridCell(action.x, action.y))?.let {
                        ghost = it.ghost
                        preview = it.layout
                    }
                }
                Drop -> dragged?.let {
                    val before = layout.keys.toSet()
                    layout = LinkedHashMap(preview!!)
                    assertEquals("DropKeepsWidgets after $trace", before, layout.keys)
                    dragged = null; ghost = null; preview = null
                }
                Cancel -> { dragged = null; ghost = null; preview = null }
            }

            assertTrue("InBoundsNoOverlap after $trace: $layout", grid.isValid(layout))
            val d = dragged
            if (d != null) {
                val p = preview!!
                assertTrue("PreviewOK after $trace: $p", grid.isValid(p))
                assertEquals("PreviewNoLoss after $trace", layout.keys, p.keys)
                assertEquals("GhostIsDragged after $trace", ghost, GridCell(p.getValue(d).x, p.getValue(d).y))
                val ghostRect = p.getValue(d)
                for ((id, rect) in layout) {
                    if (id != d && !rect.overlaps(ghostRect)) {
                        assertEquals("ReflowStable: $id moved after $trace", rect, p[id])
                    }
                }
            }
        }
    }

    private val config = PropTestConfig(seed = 20261213L, iterations = 400)

    @Test
    fun boundedGridOfTheModelKeepsEveryInvariant() = runBlocking<Unit> {
        checkAll(config, Arb.list(arbAction, 1..40)) { actions -> walk(WidgetGrid2D(columns = 4, rows = 4), actions) }
    }

    @Test
    fun openGridOfTheAppKeepsEveryInvariant() = runBlocking<Unit> {
        checkAll(config, Arb.list(arbAction, 1..40)) { actions -> walk(WidgetGrid2D(columns = 4, rows = null), actions) }
    }

    @Test
    fun openGridAlwaysHasRoomToAddAndToDrop() {
        val grid = WidgetGrid2D(columns = 4, rows = null)
        val layout = LinkedHashMap<Int, CellRect>()
        repeat(12) { i -> layout[i] = assertNotNullAndGet(grid.placeNew(layout, 2, 2)) }
        assertTrue(grid.isValid(layout))
        // Drag the first widget anywhere: the open grid always finds a ghost.
        for (x in 0..3) for (y in 0..12) {
            assertNotNull("no preview for finger $x,$y", grid.preview(layout, layout.keys.toList(), 0, GridCell(x, y)))
        }
    }

    private fun <T> assertNotNullAndGet(value: T?): T {
        assertNotNull(value)
        return value!!
    }
}
