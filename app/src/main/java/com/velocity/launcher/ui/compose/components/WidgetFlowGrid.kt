package com.velocity.launcher.ui.compose.components

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.os.Build
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateIntOffsetAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.velocity.launcher.data.WIDGET_ROW_HEIGHT_DP
import com.velocity.launcher.ui.theme.ArusTokens
import com.velocity.launcher.ui.widget.CellRect
import com.velocity.launcher.ui.widget.DragPreview
import com.velocity.launcher.ui.widget.GridCell
import com.velocity.launcher.ui.widget.WidgetConfigurePolicy
import com.velocity.launcher.ui.widget.WidgetGrid2D
import com.velocity.launcher.ui.widget.WidgetViewCache
import kotlin.math.ceil
import kotlin.math.roundToInt

private const val GRID_COLUMNS = 8
private const val STOCK_REFERENCE_COLUMNS = 4

data class GridWidgetItem(
    val widgetId: Int,
    val providerInfo: AppWidgetProviderInfo,
    val row: Int,
    val startCol: Int, // 0..7
    val spanX: Int, // 1..8 (startCol + spanX <= 8)
    val spanY: Int = 0, // 0 = unset (fall back to provider minHeight)
    val customHeightDp: Int? = null
)

object WidgetGridLayoutEngine {
    fun isOverlapping(start1: Int, span1: Int, start2: Int, span2: Int): Boolean {
        val end1 = start1 + span1 - 1
        val end2 = start2 + span2 - 1
        return maxOf(start1, start2) <= minOf(end1, end2)
    }

    fun findFirstAvailableSlot(
        span: Int,
        existingItems: List<GridWidgetItem>,
        preferredStartCol: Int = 0
    ): Int? {
        val clampedSpan = span.coerceIn(1, 8)
        val maxStart = 8 - clampedSpan
        if (maxStart < 0) return null

        val validPreferred = preferredStartCol.coerceIn(0, maxStart)
        val collidesPreferred = existingItems.any { other ->
            isOverlapping(validPreferred, clampedSpan, other.startCol, other.spanX)
        }
        if (!collidesPreferred) return validPreferred

        return (0..maxStart).firstOrNull { col ->
            existingItems.none { other ->
                isOverlapping(col, clampedSpan, other.startCol, other.spanX)
            }
        }
    }

    fun packWidgetsIntoRows(items: List<GridWidgetItem>): List<List<GridWidgetItem>> {
        if (items.isEmpty()) return emptyList()
        val byRow = items.groupBy { it.row.coerceAtLeast(0) }
        val maxRow = byRow.keys.maxOrNull() ?: 0
        val placedByRow = mutableMapOf<Int, MutableList<GridWidgetItem>>()
        val overflow = mutableListOf<GridWidgetItem>()

        for (row in 0..maxRow) {
            val candidates = (byRow[row] ?: emptyList()) + overflow
            overflow.clear()
            for (item in candidates) {
                val slot = findFirstAvailableSlot(item.spanX, placedByRow[row] ?: emptyList(), item.startCol)
                if (slot != null) {
                    placedByRow.getOrPut(row) { mutableListOf() }.add(
                        // Overflow from an earlier row lands here too, so the row is rewritten: drag
                        // and resize read it back as the row the item is rendered on.
                        item.copy(row = row, startCol = slot, spanX = item.spanX.coerceIn(1, 8 - slot))
                    )
                } else {
                    overflow.add(item)
                }
            }
        }

        while (overflow.isNotEmpty()) {
            val nextRow = (placedByRow.keys.maxOrNull() ?: -1) + 1
            val remaining = mutableListOf<GridWidgetItem>()
            for (item in overflow) {
                val slot = findFirstAvailableSlot(item.spanX, placedByRow[nextRow] ?: emptyList(), item.startCol)
                if (slot != null) {
                    placedByRow.getOrPut(nextRow) { mutableListOf() }.add(
                        item.copy(row = nextRow, startCol = slot, spanX = item.spanX.coerceIn(1, 8 - slot))
                    )
                } else {
                    remaining.add(item)
                }
            }
            if (remaining.size == overflow.size) break
            overflow.clear()
            overflow.addAll(remaining)
        }

        val finalMaxRow = placedByRow.keys.maxOrNull() ?: -1
        val result = mutableListOf<List<GridWidgetItem>>()
        for (row in 0..finalMaxRow) {
            result.add((placedByRow[row] ?: emptyList()).sortedBy { it.startCol })
        }
        return result
    }

    const val RESIZE_SNAP_THRESHOLD = 0.66f

    private const val MAX_GRID_ROW = 15

    fun resizePlacement(
        item: GridWidgetItem,
        edge: Int,
        deltaCells: Int,
        minSpanX: Int,
        minSpanY: Int
    ): GridWidgetItem? {
        var newCol = item.startCol
        var newSpanX = item.spanX
        val currentSpanY = item.spanY.takeIf { it > 0 } ?: 1
        var newSpanY = currentSpanY
        // The dragged edge moves and the opposite edge stays put. A span never shrinks below its
        // min, but one that is already below it (the min was raised after it was sized, by the
        // below-min toggle or a new screen width) may still grow; clamping it up to the min instead
        // would move the opposite edge, or leave an empty range when the grid edge is in the way.
        val floorX = minOf(minSpanX.coerceAtLeast(1), item.spanX)
        val floorY = minOf(minSpanY.coerceAtLeast(1), currentSpanY)
        when (edge) {
            0 -> {
                val currentEnd = item.startCol + item.spanX - 1
                newCol = (item.startCol - deltaCells).coerceIn(0, currentEnd - floorX + 1)
                newSpanX = currentEnd - newCol + 1
            }
            2 -> {
                newSpanX = (item.spanX + deltaCells).coerceIn(floorX, 8 - item.startCol)
            }
            // Rows are laid out one after another and spanY is only the widget's height, so both
            // vertical handles resize in place: the row never changes and nothing reaches into the
            // next row.
            1, 3 -> {
                newSpanY = (currentSpanY + deltaCells).coerceIn(floorY, 16)
            }
        }
        val newItem = item.copy(startCol = newCol, spanX = newSpanX, spanY = newSpanY)
        if (newItem.spanX == item.spanX && newItem.spanY == item.spanY && newItem.startCol == item.startCol) return null
        return newItem
    }

    fun pushAside(
        allItems: List<GridWidgetItem>,
        movingId: Int,
        targetRow: Int,
        targetCol: Int,
        dragDirX: Int,
        dragDirY: Int
    ): List<GridWidgetItem> {
        val moving = allItems.first { it.widgetId == movingId }
        val movingSpanX = moving.spanX
        var layout = allItems.map { item ->
            if (item.widgetId == movingId) item.copy(row = targetRow, startCol = targetCol) else item
        }

        var iterations = 0
        while (iterations < 256) {
            iterations++
            var pair: Pair<GridWidgetItem, GridWidgetItem>? = null
            outer@ for (i in layout.indices) {
                for (j in i + 1 until layout.size) {
                    if (itemOverlaps(layout[i], layout[j])) {
                        pair = layout[i] to layout[j]
                        break@outer
                    }
                }
            }
            val (a, b) = pair ?: return layout

            when {
                dragDirX > 0 -> {
                    val rightId = when {
                        a.widgetId == movingId -> b.widgetId
                        b.widgetId == movingId -> a.widgetId
                        a.startCol >= b.startCol -> a.widgetId
                        else -> b.widgetId
                    }
                    val rightItem = if (rightId == a.widgetId) a else b
                    val shiftStart = rightItem.startCol + movingSpanX
                    if (shiftStart + rightItem.spanX > 8) {
                        if (rightItem.row + 1 > MAX_GRID_ROW) return allItems
                        layout = layout.map { if (it.widgetId == rightId) it.copy(row = it.row + 1) else it }
                    } else {
                        layout = layout.map { if (it.widgetId == rightId) it.copy(startCol = shiftStart) else it }
                    }
                }
                dragDirX < 0 -> {
                    val leftId = when {
                        a.widgetId == movingId -> b.widgetId
                        b.widgetId == movingId -> a.widgetId
                        a.startCol <= b.startCol -> a.widgetId
                        else -> b.widgetId
                    }
                    val leftItem = if (leftId == a.widgetId) a else b
                    val rightItem = if (leftId == a.widgetId) b else a
                    val shiftStart = rightItem.startCol - leftItem.spanX
                    if (shiftStart < 0) return allItems
                    layout = layout.map { if (it.widgetId == leftId) it.copy(startCol = shiftStart) else it }
                }
                dragDirY > 0 -> {
                    val upper = if (a.widgetId == movingId) a
                    else if (b.widgetId == movingId) b
                    else if (a.row <= b.row) a
                    else b
                    val lower = if (upper.widgetId == a.widgetId) b else a
                    val newRow = upper.row + 1
                    if (newRow > MAX_GRID_ROW) return allItems
                    layout = layout.map { if (it.widgetId == lower.widgetId) it.copy(row = newRow) else it }
                }
                dragDirY < 0 -> return allItems
            }
        }
        return allItems
    }

    /**
     * Same model as [packWidgetsIntoRows] and the renderer: each row is its own line, so two items
     * collide only on the same row. A tall widget makes its row taller, it does not occupy the next.
     */
    fun itemOverlaps(a: GridWidgetItem, b: GridWidgetItem): Boolean =
        a.row == b.row && isOverlapping(a.startCol, a.spanX, b.startCol, b.spanX)
}

internal fun scaleStockCellsToGrid(stockCells: Int): Int =
    (stockCells * GRID_COLUMNS / STOCK_REFERENCE_COLUMNS).coerceIn(1, GRID_COLUMNS)

internal fun resolveSpanX(fromMinWidth: Int, scaledTargetCellWidth: Int): Int = maxOf(fromMinWidth, scaledTargetCellWidth).coerceIn(1, 8)

internal fun resolveSpanY(fromMinHeight: Int, targetCellHeight: Int): Int = maxOf(fromMinHeight, targetCellHeight.coerceIn(1, 16))

internal fun defaultSpanX(info: AppWidgetProviderInfo, screenWidthDp: Int): Int {
    val ourCellWidth = (screenWidthDp - 32) / GRID_COLUMNS.toFloat()
    val fromMinWidth = ceil(info.minWidth / ourCellWidth).roundToInt().coerceIn(1, GRID_COLUMNS)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && info.targetCellWidth > 0) {
        return resolveSpanX(fromMinWidth, scaleStockCellsToGrid(info.targetCellWidth))
    }
    return fromMinWidth
}

internal fun defaultSpanY(info: AppWidgetProviderInfo): Int {
    val fromMinHeight = ceil(info.minHeight / WIDGET_ROW_HEIGHT_DP.toFloat()).roundToInt().coerceIn(1, 16)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && info.targetCellHeight > 0) {
        return resolveSpanY(fromMinHeight, info.targetCellHeight)
    }
    return fromMinHeight
}

internal fun spanXFromMinWidth(minWidth: Int, cellWidthDp: Float): Int =
    ceil(minWidth / cellWidthDp).roundToInt().coerceIn(1, 8)

internal fun spanYFromMinHeight(minHeight: Int, rowHeightDp: Float = WIDGET_ROW_HEIGHT_DP.toFloat()): Int =
    ceil(minHeight / rowHeightDp).roundToInt().coerceIn(1, 16)

internal fun smallSpanX(info: AppWidgetProviderInfo, screenWidthDp: Int): Int =
    spanXFromMinWidth(info.minResizeWidth, (screenWidthDp - 32) / GRID_COLUMNS.toFloat())

internal fun largeSpanX(): Int = GRID_COLUMNS

internal fun smallSpanY(info: AppWidgetProviderInfo): Int =
    spanYFromMinHeight(info.minResizeHeight)

/** Gap between grid cells, `space-2` in docs/design/tokens.json. */
const val WIDGET_GRID_GAP_DP = 8f

/** Cells of a [cellDp]-sized grid needed to show [lengthDp] with [gapDp] gutters between cells. */
internal fun cellsFor(lengthDp: Int, cellDp: Float, gapDp: Float = WIDGET_GRID_GAP_DP): Int =
    ceil((lengthDp + gapDp) / (cellDp + gapDp)).toInt().coerceAtLeast(1)

/**
 * A provider's default size in cells: its Android 12 target cells when it declares them, otherwise
 * enough cells for its minimum size (the host guide's rule).
 */
fun defaultWidgetCells(info: AppWidgetProviderInfo, cellDp: Float, gapDp: Float = WIDGET_GRID_GAP_DP): Pair<Int, Int> {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && info.targetCellWidth > 0 && info.targetCellHeight > 0) {
        return info.targetCellWidth.coerceIn(1, WidgetGrid2D.DEFAULT_COLUMNS) to info.targetCellHeight.coerceAtLeast(1)
    }
    return cellsFor(info.minWidth, cellDp, gapDp).coerceAtMost(WidgetGrid2D.DEFAULT_COLUMNS) to cellsFor(info.minHeight, cellDp, gapDp)
}

/** Smallest and largest cells a provider allows, per axis, honouring its resize mode. */
private data class ResizeBounds(val minX: Int, val maxX: Int, val minY: Int, val maxY: Int, val horizontal: Boolean, val vertical: Boolean)

private fun resizeBounds(info: AppWidgetProviderInfo, cellDp: Float, belowMin: Boolean): ResizeBounds {
    val horizontal = info.resizeMode and AppWidgetProviderInfo.RESIZE_HORIZONTAL != 0
    val vertical = info.resizeMode and AppWidgetProviderInfo.RESIZE_VERTICAL != 0
    // minResize* is ignored when larger than min* (provider docs).
    val minW = info.minResizeWidth.takeIf { it in 1..info.minWidth } ?: info.minWidth
    val minH = info.minResizeHeight.takeIf { it in 1..info.minHeight } ?: info.minHeight
    var maxX = WidgetGrid2D.DEFAULT_COLUMNS
    var maxY = MAX_WIDGET_ROWS
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (info.maxResizeWidth >= info.minWidth && info.maxResizeWidth > 0) maxX = cellsFor(info.maxResizeWidth, cellDp).coerceIn(1, maxX)
        if (info.maxResizeHeight >= info.minHeight && info.maxResizeHeight > 0) maxY = cellsFor(info.maxResizeHeight, cellDp).coerceIn(1, maxY)
    }
    val minX = if (belowMin) 1 else cellsFor(minW, cellDp).coerceAtMost(maxX)
    val minY = if (belowMin) 1 else cellsFor(minH, cellDp).coerceAtMost(maxY)
    return ResizeBounds(minX, maxX, minY, maxY, horizontal, vertical)
}

private const val MAX_WIDGET_ROWS = 8

/** Which edge a resize handle moves. */
private enum class Edge { LEFT, TOP, RIGHT, BOTTOM }

private fun resized(rect: CellRect, edge: Edge, delta: Int, b: ResizeBounds): CellRect = when (edge) {
    Edge.LEFT -> {
        val spanX = (rect.spanX - delta).coerceIn(b.minX, b.maxX).coerceAtMost(rect.right)
        rect.copy(x = rect.right - spanX, spanX = spanX)
    }
    Edge.RIGHT -> rect.copy(spanX = (rect.spanX + delta).coerceIn(b.minX, b.maxX))
    Edge.TOP -> {
        val spanY = (rect.spanY - delta).coerceIn(b.minY, b.maxY).coerceAtMost(rect.bottom)
        rect.copy(y = rect.bottom - spanY, spanY = spanY)
    }
    Edge.BOTTOM -> rect.copy(spanY = (rect.spanY + delta).coerceIn(b.minY, b.maxY))
}

/**
 * Widgets on the 4-column 2D grid (docs/design/components/WidgetFrame.md). At rest a widget is its
 * content in a `radius-lg` frame. Holding a widget opens the container's edit mode: occupancy dots
 * at cell corners, drag with a ghost on the nearest valid slot and the other widgets already at
 * their final cells ([WidgetGrid2D.preview], spec/widget_grid), and resize handles only on the
 * widget selected after a drop or tap.
 */
@Composable
fun WidgetFlowGrid(
    widgetIds: List<Int>,
    isContainerEditing: Boolean,
    onTriggerContainerEdit: () -> Unit,
    resolveCells: (ids: List<Int>, cellDp: Float, gapDp: Float) -> Map<Int, CellRect>,
    onSaveCells: (Map<Int, CellRect>) -> Unit,
    onConfigureWidgetClick: (Int, AppWidgetProviderInfo) -> Unit,
    onRemoveWidgetClick: (Int) -> Unit,
    appWidgetHost: AppWidgetHost,
    appWidgetManager: AppWidgetManager,
    widgetViewCache: WidgetViewCache,
    modifier: Modifier = Modifier,
    widgetsRevision: Long = 0L,
    allowResizeBelowMin: Boolean = false,
    showAddWidgetButton: Boolean = false,
    onAddWidgetClick: (() -> Unit)? = null,
    onFinishEditing: (() -> Unit)? = null
) {
    // A widget that leaves this list has been detached from the launcher: tear its cached host view
    // down instead of retaining the whole widget hierarchy for the rest of the session. Scrolling the
    // grid off screen must not do this, because that path reuses the cached view on the way back.
    // Declared before the early return so that removing every widget of a container still evicts.
    val trackedWidgetIds = remember { HashSet<Int>() }
    LaunchedEffect(widgetViewCache, widgetIds) {
        val current = widgetIds.toSet()
        trackedWidgetIds.filter { it !in current }.forEach { widgetViewCache.remove(it) }
        trackedWidgetIds.clear()
        trackedWidgetIds.addAll(current)
    }

    if (widgetIds.isEmpty() && !((showAddWidgetButton || isContainerEditing) && (onAddWidgetClick != null || onFinishEditing != null))) return

    val colors = ArusTokens.colors
    val density = LocalDensity.current
    val grid = remember { WidgetGrid2D() }
    val currentOnSaveCells by rememberUpdatedState(onSaveCells)

    var selectedId by remember { mutableStateOf<Int?>(null) }
    var draggedId by remember { mutableStateOf<Int?>(null) }
    var dragOffset by remember { mutableStateOf(Offset.Zero) }
    var preview by remember { mutableStateOf<DragPreview?>(null) }
    // Measured cell size, read by the actions row below the grid ("Ukuran awal").
    var measuredCellDp by remember { mutableFloatStateOf(0f) }
    var cells by remember { mutableStateOf<Map<Int, CellRect>>(emptyMap()) }
    LaunchedEffect(isContainerEditing) {
        if (!isContainerEditing) {
            selectedId = null; draggedId = null; preview = null; dragOffset = Offset.Zero
        }
    }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(ArusTokens.space2)) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val gapDp = WIDGET_GRID_GAP_DP
            val widthDp = maxWidth.value
            val cellDp = ((widthDp - gapDp * (grid.columns - 1)) / grid.columns).coerceAtLeast(1f)
            val pitchPx = with(density) { (cellDp + gapDp).dp.toPx() }
            SideEffect { measuredCellDp = cellDp }

            val infos = remember(widgetIds, widgetsRevision) {
                widgetIds.mapNotNull { id -> appWidgetManager.getAppWidgetInfo(id)?.let { id to it } }.toMap()
            }
            val shownIds = remember(infos) { widgetIds.filter { it in infos } }
            val resolved = remember(shownIds, widgetsRevision, cellDp) {
                if (shownIds.isEmpty()) emptyMap() else resolveCells(shownIds, cellDp, gapDp)
            }
            SideEffect { cells = resolved }
            @Suppress("NAME_SHADOWING") val cells = resolved
            val layout = preview?.layout ?: cells
            val rows = grid.height(layout).let { if (isContainerEditing && it == 0) 1 else it }
            val heightDp = if (rows == 0) 0f else rows * (cellDp + gapDp) - gapDp

            fun spanDp(span: Int) = span * cellDp + (span - 1) * gapDp

            Box(modifier = Modifier.fillMaxWidth().height(heightDp.dp)) {
                if (isContainerEditing) {
                    // Occupancy dots at every cell corner, `outline` (3:1 on every surface).
                    Canvas(modifier = Modifier.fillMaxWidth().height(heightDp.dp)) {
                        val step = (cellDp + gapDp).dp.toPx()
                        val half = (gapDp / 2f).dp.toPx()
                        for (r in 0..rows) for (c in 0..grid.columns) {
                            val x = (c * step - if (c > 0) half else 0f).coerceAtMost(size.width)
                            val y = (r * step - if (r > 0) half else 0f).coerceAtMost(size.height)
                            drawCircle(colors.outline, radius = 2.dp.toPx(), center = Offset(x, y))
                        }
                    }
                }

                // Ghost on the slot the dragged widget will land on.
                val ghost = preview?.ghost
                val dragged = draggedId
                if (ghost != null && dragged != null) {
                    val rect = cells.getValue(dragged)
                    Box(
                        modifier = Modifier
                            .offset { IntOffset((ghost.x * pitchPx).roundToInt(), (ghost.y * pitchPx).roundToInt()) }
                            .size(spanDp(rect.spanX).dp, spanDp(rect.spanY).dp)
                            .clip(RoundedCornerShape(ArusTokens.radiusLg))
                            .background(colors.arusTint)
                            .border(2.dp, colors.arus, RoundedCornerShape(ArusTokens.radiusLg))
                    )
                }

                // No early return inside key {}: a non-local return from an inline composable
                // lambda produces bytecode D8 cannot dex.
                for (id in shownIds.filter { layout[it] != null || cells[it] != null }) {
                    key(id) {
                        val info = infos.getValue(id)
                        val rect = layout[id] ?: cells.getValue(id)
                        val isDragged = id == draggedId
                        val isSelected = id == selectedId && draggedId == null
                        val target = IntOffset((rect.x * pitchPx).roundToInt(), (rect.y * pitchPx).roundToInt())
                        // spring-settle (docs/design): widgets reflowing around the drag glide into place.
                        val animated by animateIntOffsetAsState(
                            targetValue = target,
                            animationSpec = spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow),
                            label = "widget-cell"
                        )
                        val home = cells[id] ?: rect
                        val position = if (isDragged) {
                            IntOffset((home.x * pitchPx + dragOffset.x).roundToInt(), (home.y * pitchPx + dragOffset.y).roundToInt())
                        } else animated
                        val sizeRect = if (isDragged) home else rect

                        Box(
                            modifier = Modifier
                                .offset { position }
                                .size(spanDp(sizeRect.spanX).dp, spanDp(sizeRect.spanY).dp)
                                .graphicsLayer {
                                    alpha = if (draggedId != null && !isDragged) ArusTokens.OPACITY_DIMMED else 1f
                                    scaleX = if (isDragged) 1.03f else 1f
                                    scaleY = if (isDragged) 1.03f else 1f
                                }
                                .then(if (isDragged) Modifier.shadow(12.dp, RoundedCornerShape(ArusTokens.radiusLg), ambientColor = colors.liftShadow, spotColor = colors.liftShadow) else Modifier)
                                .clip(RoundedCornerShape(ArusTokens.radiusLg))
                        ) {
                            WidgetHostContainer(
                                appWidgetId = id,
                                appWidgetHost = appWidgetHost,
                                appWidgetManager = appWidgetManager,
                                widgetViewCache = widgetViewCache,
                                widthDp = spanDp(sizeRect.spanX).roundToInt(),
                                heightDp = spanDp(sizeRect.spanY).roundToInt(),
                                isEditing = isContainerEditing,
                                onLongPress = onTriggerContainerEdit
                            )
                            if (isContainerEditing) {
                                // Catches every touch in edit mode: drag moves, tap selects.
                                Box(
                                    modifier = Modifier
                                        .matchParentSize()
                                        .pointerInput(id, cells, pitchPx) {
                                            detectDragGestures(
                                                onDragStart = {
                                                    selectedId = null
                                                    draggedId = id
                                                    dragOffset = Offset.Zero
                                                    preview = DragPreview(GridCell(home.x, home.y), cells)
                                                },
                                                onDragEnd = {
                                                    preview?.let { if (it.layout != cells) currentOnSaveCells(it.layout) }
                                                    selectedId = id
                                                    draggedId = null
                                                    preview = null
                                                    dragOffset = Offset.Zero
                                                },
                                                onDragCancel = {
                                                    draggedId = null
                                                    preview = null
                                                    dragOffset = Offset.Zero
                                                }
                                            ) { change, amount ->
                                                change.consume()
                                                dragOffset += amount
                                                val finger = GridCell(
                                                    ((home.x * pitchPx + dragOffset.x) / pitchPx).roundToInt(),
                                                    ((home.y * pitchPx + dragOffset.y) / pitchPx).roundToInt()
                                                )
                                                grid.preview(cells, shownIds, id, finger)?.let { preview = it }
                                            }
                                        }
                                        .pointerInput(id) {
                                            detectTapGestures(onTap = { selectedId = if (selectedId == id) null else id })
                                        }
                                        .then(
                                            if (isSelected) Modifier.border(2.dp, colors.arus, RoundedCornerShape(ArusTokens.radiusLg)) else Modifier
                                        )
                                )
                            }
                        }

                        if (isSelected) {
                            val bounds = remember(info, cellDp, allowResizeBelowMin) { resizeBounds(info, cellDp, allowResizeBelowMin) }
                            ResizeHandles(
                                rect = rect,
                                origin = position,
                                pitchPx = pitchPx,
                                widthDp = spanDp(rect.spanX),
                                heightDp = spanDp(rect.spanY),
                                bounds = bounds,
                                onResize = { proposed -> grid.resize(cells, id, proposed)?.let(currentOnSaveCells) }
                            )
                        }
                    }
                }
            }
        }

        // Bottom row, inside the thumb zone: the selected widget's actions, then add and done.
        if (isContainerEditing || (showAddWidgetButton && onAddWidgetClick != null)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(ArusTokens.space2),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val selected = selectedId
                val selectedInfo = selected?.let { appWidgetManager.getAppWidgetInfo(it) }
                if (selected != null && selectedInfo != null) {
                    if (WidgetConfigurePolicy.canReconfigure(selectedInfo)) {
                        GridAction(Icons.Default.Edit, "Atur ulang", colors.ink) { onConfigureWidgetClick(selected, selectedInfo) }
                    }
                    GridAction(Icons.Default.RestartAlt, "Ukuran awal", colors.ink) {
                        val current = cells[selected]
                        if (current != null && measuredCellDp > 0f) {
                            val (sx, sy) = defaultWidgetCells(selectedInfo, measuredCellDp)
                            grid.resize(cells, selected, current.copy(spanX = sx.coerceAtMost(grid.columns - current.x), spanY = sy))
                                ?.let(currentOnSaveCells)
                        }
                    }
                    GridAction(Icons.Default.DeleteOutline, "Hapus", colors.danger) {
                        selectedId = null
                        onRemoveWidgetClick(selected)
                    }
                    Spacer(modifier = Modifier.weight(1f))
                } else if (onAddWidgetClick != null) {
                    GridAction(Icons.Default.Add, "Tambah widget", colors.ink, onAddWidgetClick)
                    Spacer(modifier = Modifier.weight(1f))
                }
                if (isContainerEditing && onFinishEditing != null) {
                    GridAction(Icons.Default.Check, "Selesai", colors.arus, onFinishEditing)
                }
            }
        }
    }
}

@Composable
private fun GridAction(icon: ImageVector, label: String, tint: androidx.compose.ui.graphics.Color, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(ArusTokens.radiusSm))
            .clickable(onClick = onClick)
            .height(ArusTokens.space12)
            .padding(horizontal = ArusTokens.space3),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ArusTokens.space1)
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        Text(text = label, color = tint, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}

/**
 * `kunyit` pills on the edges the provider lets the widget grow along, and the size in cells
 * (`numeric` on `kunyit`). Dragging a pill by a cell's pitch resizes by one cell; a size that would
 * overlap another widget or break the provider's bounds is refused.
 */
@Composable
private fun ResizeHandles(
    rect: CellRect,
    origin: IntOffset,
    pitchPx: Float,
    widthDp: Float,
    heightDp: Float,
    bounds: ResizeBounds,
    onResize: (CellRect) -> Unit
) {
    val colors = ArusTokens.colors
    val currentRect by rememberUpdatedState(rect)
    val currentOnResize by rememberUpdatedState(onResize)

    Box(modifier = Modifier.offset { origin }.size(widthDp.dp, heightDp.dp)) {
        val edges = buildList {
            if (bounds.horizontal) { add(Edge.LEFT); add(Edge.RIGHT) }
            if (bounds.vertical) { add(Edge.TOP); add(Edge.BOTTOM) }
        }
        for (edge in edges) {
            val horizontal = edge == Edge.LEFT || edge == Edge.RIGHT
            val align = when (edge) {
                Edge.LEFT -> Alignment.CenterStart
                Edge.RIGHT -> Alignment.CenterEnd
                Edge.TOP -> Alignment.TopCenter
                Edge.BOTTOM -> Alignment.BottomCenter
            }
            Box(
                modifier = Modifier
                    .align(align)
                    .size(if (horizontal) 32.dp else ArusTokens.space12, if (horizontal) ArusTokens.space12 else 32.dp)
                    .pointerInput(edge, pitchPx) {
                        var accumulated = 0f
                        detectDragGestures(
                            onDragStart = { accumulated = 0f },
                            onDragEnd = { accumulated = 0f },
                            onDragCancel = { accumulated = 0f }
                        ) { change, amount ->
                            change.consume()
                            accumulated += if (horizontal) amount.x else amount.y
                            val steps = (accumulated / pitchPx).roundToInt()
                            if (steps != 0) {
                                val proposed = resized(currentRect, edge, steps, bounds)
                                if (proposed != currentRect) currentOnResize(proposed)
                                accumulated -= steps * pitchPx
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(if (horizontal) 6.dp else 28.dp, if (horizontal) 28.dp else 6.dp)
                        .clip(RoundedCornerShape(50))
                        .background(colors.kunyit)
                )
            }
        }
        Text(
            text = "${rect.spanX} × ${rect.spanY} sel",
            color = colors.onKunyit,
            fontSize = 13.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Medium,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = ArusTokens.space2)
                .clip(RoundedCornerShape(ArusTokens.radiusXs))
                .background(colors.kunyit)
                .padding(horizontal = ArusTokens.space2, vertical = 2.dp)
        )
    }
}
