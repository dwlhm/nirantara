package com.velocity.launcher.ui.widget

/** A widget's rectangle of grid cells: column [x], row [y], [spanX] columns wide, [spanY] rows tall. */
data class CellRect(val x: Int, val y: Int, val spanX: Int, val spanY: Int) {
    val right: Int get() = x + spanX
    val bottom: Int get() = y + spanY

    fun overlaps(other: CellRect): Boolean =
        x < other.right && other.x < right && y < other.bottom && other.y < bottom

    fun movedTo(cell: GridCell): CellRect = copy(x = cell.x, y = cell.y)
}

data class GridCell(val x: Int, val y: Int)

/** The result of holding a dragged widget somewhere: where its ghost sits and where everything ends up. */
data class DragPreview(val ghost: GridCell, val layout: Map<Int, CellRect>)

/**
 * The 2D widget grid of docs/design/components/WidgetFrame.md, mirroring spec/widget_grid
 * (WidgetGrid.tla) operator by operator so the invariants TLC checked there hold here:
 * in bounds, no overlap, no widget lost while dragging, widgets clear of the ghost never move,
 * and the dragged widget sits on its ghost.
 *
 * [rows] is null for a grid that grows downwards (the app); the model bounds it to stay finite.
 */
class WidgetGrid2D(val columns: Int = DEFAULT_COLUMNS, val rows: Int? = null) {

    fun fits(rect: CellRect): Boolean =
        rect.x >= 0 && rect.y >= 0 && rect.spanX >= 1 && rect.spanY >= 1 &&
            rect.right <= columns && (rows == null || rect.bottom <= rows)

    /** LayoutOK in the model: every rectangle fits and no two overlap. */
    fun isValid(layout: Map<Int, CellRect>): Boolean {
        val rects = layout.values.toList()
        if (!rects.all(::fits)) return false
        for (i in rects.indices) for (j in i + 1 until rects.size) {
            if (rects[i].overlaps(rects[j])) return false
        }
        return true
    }

    /** First row that no rectangle reaches, i.e. the grid's current height in rows. */
    fun height(layout: Map<Int, CellRect>): Int = layout.values.maxOfOrNull { it.bottom } ?: 0

    /**
     * [layout] with every row no widget covers taken out, each widget moved up by the empty rows
     * above it (docs/design WidgetFrame: no empty row is drawn). An empty row never lies inside a
     * widget, so columns, sizes and vertical order stay and nothing comes to overlap.
     */
    fun compactRows(layout: Map<Int, CellRect>): Map<Int, CellRect> {
        val covered = BooleanArray(height(layout))
        for (r in layout.values) for (row in r.y until r.bottom) covered[row] = true
        val emptyAbove = IntArray(covered.size + 1)
        for (row in covered.indices) emptyAbove[row + 1] = emptyAbove[row] + if (covered[row]) 0 else 1
        return layout.mapValues { (_, r) -> r.copy(y = r.y - emptyAbove[r.y]) }
    }

    /** Dist in the model: horizontal and vertical moves weighted 25 : 36 (a row costs 1.2 columns). */
    private fun dist(a: GridCell, b: GridCell): Int {
        val dx = a.x - b.x
        val dy = a.y - b.y
        return 25 * dx * dx + 36 * dy * dy
    }

    /** Before in the model: nearer, then upper row, then left column. */
    private fun nearest(candidates: List<GridCell>, origin: GridCell): GridCell? =
        candidates.minWithOrNull(compareBy<GridCell>({ dist(it, origin) }, { it.y }, { it.x }))

    /** Candidate top-left cells for a [spanX] x [spanY] rectangle; an open grid offers one row past [extraRowsFrom]. */
    private fun candidateCells(spanX: Int, spanY: Int, extraRowsFrom: Int): List<GridCell> {
        val lastRow = (rows?.let { it - spanY } ?: extraRowsFrom).coerceAtLeast(-1)
        val lastCol = columns - spanX
        if (lastCol < 0) return emptyList()
        val cells = ArrayList<GridCell>()
        for (y in 0..lastRow) for (x in 0..lastCol) cells += GridCell(x, y)
        return cells
    }

    /** FreeSlots then Nearest in the model. */
    private fun nearestFree(spanX: Int, spanY: Int, occupied: List<CellRect>, origin: GridCell): GridCell? {
        val extra = (occupied.maxOfOrNull { it.bottom } ?: 0)
        val free = candidateCells(spanX, spanY, extra).filter { cell ->
            val rect = CellRect(cell.x, cell.y, spanX, spanY)
            occupied.none { it.overlaps(rect) }
        }
        return nearest(free, origin)
    }

    /** Add in the model: the free slot nearest the top-left corner, or null when a bounded grid is full. */
    fun placeNew(layout: Map<Int, CellRect>, spanX: Int, spanY: Int): CellRect? {
        val sx = spanX.coerceIn(1, columns)
        val cell = nearestFree(sx, spanY.coerceAtLeast(1), layout.values.toList(), GridCell(0, 0)) ?: return null
        return CellRect(cell.x, cell.y, sx, spanY.coerceAtLeast(1))
    }

    /**
     * Reflow in the model: [dragged] claims its rectangle at [target]; every other widget keeps its
     * rectangle if it is clear of the claim, otherwise (in [order]) moves to the free rectangle
     * nearest its old position. Null when a displaced widget finds no room (bounded grid only).
     */
    fun reflow(layout: Map<Int, CellRect>, order: List<Int>, dragged: Int, target: GridCell): Map<Int, CellRect>? {
        val draggedRect = layout[dragged]?.movedTo(target) ?: return null
        if (!fits(draggedRect)) return null
        val result = LinkedHashMap<Int, CellRect>()
        result[dragged] = draggedRect
        val occupied = mutableListOf(draggedRect)
        val displaced = ArrayList<Int>()
        // Ids missing from [order] go last rather than being dropped (the model's Order lists all).
        val fullOrder = order.filter { it in layout } + layout.keys.filter { it !in order }
        for (id in fullOrder.distinct()) {
            if (id == dragged) continue
            val rect = layout[id] ?: continue
            if (rect.overlaps(draggedRect)) displaced += id else {
                result[id] = rect
                occupied += rect
            }
        }
        for (id in displaced) {
            val old = layout.getValue(id)
            val cell = nearestFree(old.spanX, old.spanY, occupied, GridCell(old.x, old.y)) ?: return null
            val moved = old.movedTo(cell)
            result[id] = moved
            occupied += moved
        }
        return result
    }

    /**
     * Hover in the model: the ghost snaps to the valid target nearest [finger] (in cells). An open
     * grid considers rows down to one past the current bottom.
     */
    fun preview(layout: Map<Int, CellRect>, order: List<Int>, dragged: Int, finger: GridCell): DragPreview? {
        val rect = layout[dragged] ?: return null
        val targets = candidateCells(rect.spanX, rect.spanY, height(layout))
            .mapNotNull { cell -> reflow(layout, order, dragged, cell)?.let { cell to it } }
        val best = nearest(targets.map { it.first }, finger) ?: return null
        return DragPreview(best, targets.first { it.first == best }.second)
    }

    /** The free rectangle of [rect]'s size nearest [rect]'s own cell (the rectangle itself when free). */
    fun placeNear(layout: Map<Int, CellRect>, rect: CellRect): CellRect? {
        val sx = rect.spanX.coerceIn(1, columns)
        val sy = rect.spanY.coerceAtLeast(1)
        val origin = GridCell(rect.x.coerceIn(0, columns - sx), rect.y.coerceAtLeast(0))
        val cell = nearestFree(sx, sy, layout.values.toList(), origin) ?: return null
        return CellRect(cell.x, cell.y, sx, sy)
    }

    /** Resize in the model: allowed only when the new rectangle fits and overlaps nobody. */
    fun resize(layout: Map<Int, CellRect>, id: Int, newRect: CellRect): Map<Int, CellRect>? {
        if (id !in layout || !fits(newRect)) return null
        if (layout.any { (other, rect) -> other != id && rect.overlaps(newRect) }) return null
        return LinkedHashMap(layout).apply { put(id, newRect) }
    }

    companion object {
        const val DEFAULT_COLUMNS = 4
    }
}
