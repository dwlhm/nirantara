package com.velocity.launcher.ui.widget

import kotlin.math.ceil

/**
 * A widget as the 8-column row engine stored it: a row line, a start column and span out of 8,
 * and the height the renderer gave it (custom height, else rows of 70dp, else unknown).
 */
data class LegacyWidgetPlacement(val row: Int, val startCol: Int, val spanX8: Int, val heightDp: Int?)

/**
 * Moves one widget container from the 8-column row model to the 4-column 2D grid.
 *
 * Columns halve (start rounds down, span rounds up). Rows were independent lines, so each line is
 * stacked below the tallest widget of the lines above it. Widgets that now collide keep the order
 * of the container and move to the free rectangle nearest where they would have been; widgets
 * without a stored placement are added afterwards at their default size.
 */
object WidgetCellMigration {

    fun cellsForHeight(heightDp: Int, cellDp: Float, gapDp: Float): Int =
        ceil((heightDp + gapDp) / (cellDp + gapDp)).toInt().coerceAtLeast(1)

    fun migrate(
        order: List<Int>,
        legacy: Map<Int, LegacyWidgetPlacement>,
        defaultSize: (Int) -> Pair<Int, Int>,
        cellDp: Float,
        gapDp: Float,
        grid: WidgetGrid2D = WidgetGrid2D()
    ): Map<Int, CellRect> {
        val ids = order.distinct()
        val columns = grid.columns

        // Each widget's size in cells, then each legacy row line's height in cells.
        val mapped = LinkedHashMap<Int, CellRect>()
        val lineHeight = sortedMapOf<Int, Int>()
        for (id in ids) {
            val old = legacy[id] ?: continue
            val rect = mapLegacy(id, old, defaultSize, cellDp, gapDp, columns)
            mapped[id] = rect
            lineHeight[rect.y] = maxOf(lineHeight[rect.y] ?: 0, rect.spanY)
        }
        val lineTop = HashMap<Int, Int>()
        var top = 0
        for ((row, height) in lineHeight) {
            lineTop[row] = top
            top += height
        }

        val layout = LinkedHashMap<Int, CellRect>()
        val legacyOrder = mapped.entries
            .map { (id, r) -> id to r.copy(y = lineTop.getValue(r.y)) }
            .sortedWith(compareBy({ it.second.y }, { it.second.x }, { ids.indexOf(it.first) }))
        for ((id, wanted) in legacyOrder) {
            layout[id] = grid.placeNear(layout, wanted) ?: continue
        }
        for (id in ids) {
            if (id in layout) continue
            val (sx, sy) = defaultSize(id)
            grid.placeNew(layout, sx, sy)?.let { layout[id] = it }
        }
        return ids.filter { it in layout }.associateWithTo(LinkedHashMap()) { layout.getValue(it) }
    }

    /** One legacy placement on the 4-column grid, still on its old row line (y = legacy row). */
    private fun mapLegacy(
        id: Int,
        old: LegacyWidgetPlacement,
        defaultSize: (Int) -> Pair<Int, Int>,
        cellDp: Float,
        gapDp: Float,
        columns: Int
    ): CellRect {
        val spanX = ceil(old.spanX8.coerceIn(1, 8) / 2.0).toInt().coerceIn(1, columns)
        val x = (old.startCol.coerceIn(0, 7) / 2).coerceIn(0, columns - spanX)
        val spanY = old.heightDp?.let { cellsForHeight(it, cellDp, gapDp) } ?: defaultSize(id).second.coerceAtLeast(1)
        return CellRect(x, old.row.coerceAtLeast(0), spanX, spanY)
    }

    /**
     * The cells for a container whose widgets are partly on the grid already: stored cells stay
     * where they are (a stored cell that no longer fits or collides moves to the nearest free
     * rectangle), then each remaining widget is placed from its legacy placement, or at its
     * default size, near the top. Returned in [order], like [migrate].
     */
    fun complete(
        existing: Map<Int, CellRect>,
        order: List<Int>,
        legacy: Map<Int, LegacyWidgetPlacement>,
        defaultSize: (Int) -> Pair<Int, Int>,
        cellDp: Float,
        gapDp: Float,
        grid: WidgetGrid2D = WidgetGrid2D()
    ): Map<Int, CellRect> {
        val ids = order.distinct()
        if (ids.none { it in existing }) return migrate(ids, legacy, defaultSize, cellDp, gapDp, grid)
        val layout = LinkedHashMap<Int, CellRect>()
        for (id in ids) {
            val stored = existing[id] ?: continue
            val fitted = if (grid.fits(stored) && layout.values.none { it.overlaps(stored) }) stored else grid.placeNear(layout, stored)
            fitted?.let { layout[id] = it }
        }
        for (id in ids) {
            if (id in layout) continue
            val old = legacy[id]
            val placed = if (old != null) {
                grid.placeNear(layout, mapLegacy(id, old, defaultSize, cellDp, gapDp, grid.columns).copy(y = 0))
            } else {
                val (sx, sy) = defaultSize(id)
                grid.placeNew(layout, sx, sy)
            }
            placed?.let { layout[id] = it }
        }
        return ids.filter { it in layout }.associateWithTo(LinkedHashMap()) { layout.getValue(it) }
    }

}
