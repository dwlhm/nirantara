package com.velocity.launcher.ui.compose.components

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.velocity.launcher.data.WIDGET_ROW_HEIGHT_DP
import com.velocity.launcher.data.WidgetGridPlacement
import com.velocity.launcher.ui.widget.WidgetViewCache
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlin.math.sign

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

@Composable
fun WidgetFlowGrid(
    widgetIds: List<Int>,
    isContainerEditing: Boolean,
    onTriggerContainerEdit: () -> Unit,
    getWidgetGridPlacement: (Int) -> WidgetGridPlacement?,
    onSaveWidgetGridPlacement: (widgetId: Int, row: Int, startCol: Int, spanX: Int, spanY: Int) -> Unit,
    onResetWidgetGridPlacement: (Int) -> Unit,
    getWidgetCustomHeight: (Int) -> Int? = { null },
    onSaveWidgetPlacements: (Map<Int, WidgetGridPlacement>) -> Unit = { _ -> },
    onConfigureWidgetClick: (Int, AppWidgetProviderInfo) -> Unit,
    onRemoveWidgetClick: (Int) -> Unit,
    appWidgetHost: AppWidgetHost,
    appWidgetManager: AppWidgetManager,
    widgetViewCache: WidgetViewCache,
    widgetsRevision: Long = 0L,
    allowResizeBelowMin: Boolean = false,
    modifier: Modifier = Modifier,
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

    val cellWidthDp = (LocalConfiguration.current.screenWidthDp - 32) / 8f
    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val validItems = remember(widgetIds, widgetsRevision) {
        data class Quadruple(val row: Int, val startCol: Int, val spanX: Int, val spanY: Int)
        widgetIds.mapNotNull { id ->
            val info = appWidgetManager.getAppWidgetInfo(id) ?: return@mapNotNull null
            val gridPlacement = getWidgetGridPlacement(id)
            val customHeight = getWidgetCustomHeight(id)
            val (row, startCol, spanX, spanY) = if (gridPlacement != null) {
                val validRow = gridPlacement.row.coerceAtLeast(0)
                val validStart = gridPlacement.startCol.coerceIn(0, 7)
                val validSpanX = gridPlacement.spanX.coerceIn(1, 8 - validStart)
                Quadruple(validRow, validStart, validSpanX, gridPlacement.spanY.coerceIn(0, 16))
            } else {
                Quadruple(0, 0, defaultSpanX(info, screenWidthDp), defaultSpanY(info))
            }
            GridWidgetItem(
                widgetId = id,
                providerInfo = info,
                row = row,
                startCol = startCol,
                spanX = spanX,
                spanY = spanY,
                customHeightDp = customHeight
            )
        }
    }

    // 2D Row Grouping & Layout
    val rows = remember(validItems) {
        WidgetGridLayoutEngine.packWidgetsIntoRows(validItems)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .wrapContentHeight(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        for (row in rows) {
            if (row.isEmpty()) {
                Spacer(modifier = Modifier.height(WIDGET_ROW_HEIGHT_DP.dp))
            } else {
                val cellOutlineColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.20f)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .wrapContentHeight()
                        .then(
                            if (isContainerEditing) Modifier.drawBehind {
                                val colW = size.width / 8f
                                for (i in 1 until 8) {
                                    drawLine(
                                        color = cellOutlineColor,
                                        start = Offset(i * colW, 0f),
                                        end = Offset(i * colW, size.height),
                                        strokeWidth = 1f
                                    )
                                }
                            } else Modifier
                        ),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    var currentColumnIndex = 0

                    for (item in row) {
                        key(item.widgetId) {
                            val widgetId = item.widgetId
                            val providerInfo = item.providerInfo
                            val itemRow = item.row
                            val itemStartCol = item.startCol
                            val itemSpan = item.spanX
                            val isEditing = isContainerEditing

                            val currentItem by rememberUpdatedState(item)
                            val currentRows by rememberUpdatedState(rows)
                            val currentOnSavePlacement by rememberUpdatedState(onSaveWidgetGridPlacement)
                            val currentOnSavePlacements by rememberUpdatedState(onSaveWidgetPlacements)
                            val currentOnResetPlacement by rememberUpdatedState(onResetWidgetGridPlacement)
                            val currentOnConfigureClick by rememberUpdatedState(onConfigureWidgetClick)
                            val currentOnRemoveClick by rememberUpdatedState(onRemoveWidgetClick)

                            var currentHeightDp by remember(widgetId, item.customHeightDp) {
                                mutableStateOf(item.customHeightDp)
                            }
                            var moveDragOffsetX by remember(widgetId) { mutableFloatStateOf(0f) }
                            var moveDragOffsetY by remember(widgetId) { mutableFloatStateOf(0f) }
                            var leftDragAccumulator by remember(widgetId) { mutableFloatStateOf(0f) }
                            var rightDragAccumulator by remember(widgetId) { mutableFloatStateOf(0f) }
                            var topDragAccumulator by remember(widgetId) { mutableFloatStateOf(0f) }
                            var bottomDragAccumulator by remember(widgetId) { mutableFloatStateOf(0f) }
                            var itemWidthPx by remember(widgetId) { mutableFloatStateOf(0f) }
                            val density = LocalDensity.current.density

                            LaunchedEffect(item.customHeightDp) {
                                currentHeightDp = item.customHeightDp
                            }

                            // If item.startCol > currentColumnIndex, insert leading Spacer
                            if (itemStartCol > currentColumnIndex) {
                                val leadingSpacerWeight = itemStartCol - currentColumnIndex
                                Spacer(modifier = Modifier.weight(leadingSpacerWeight.toFloat()))
                                currentColumnIndex = itemStartCol
                            }

                            val colWidthPx = if (itemSpan > 0 && itemWidthPx > 0f) {
                                itemWidthPx / itemSpan.toFloat()
                            } else {
                                density * 44f
                            }
                            val rowHeightPx = WIDGET_ROW_HEIGHT_DP * density

                            Box(
                                modifier = Modifier
                                    .weight(itemSpan.toFloat())
                                    .wrapContentHeight()
                                    .then(
                                        if (isEditing) {
                                            Modifier
                                                .graphicsLayer {
                                                    val maxLeftPx = -itemStartCol * colWidthPx
                                                    val maxRightPx = (8 - (itemStartCol + itemSpan)) * colWidthPx
                                                    val maxUpPx = -itemRow * rowHeightPx
                                                    val maxDownPx = (15 - itemRow) * rowHeightPx
                                                    translationX = moveDragOffsetX.coerceIn(maxLeftPx, maxRightPx)
                                                    translationY = moveDragOffsetY.coerceIn(maxUpPx, maxDownPx)
                                                }
                                                .border(
                                                    BorderStroke(2.dp, MaterialTheme.colorScheme.primary),
                                                    RoundedCornerShape(16.dp)
                                                )
                                                .onGloballyPositioned { coordinates ->
                                                    itemWidthPx = coordinates.size.width.toFloat()
                                                }
                                        } else {
                                            Modifier
                                                .pointerInput(widgetId) {
                                                    detectTapGestures(
                                                        onLongPress = {
                                                            onTriggerContainerEdit()
                                                        }
                                                    )
                                                }
                                        }
                                    )
                            ) {
                                // Widget Content Container
                                WidgetHostContainer(
                                    appWidgetId = widgetId,
                                    appWidgetHost = appWidgetHost,
                                    appWidgetManager = appWidgetManager,
                                    widgetViewCache = widgetViewCache,
                                    span = item.spanX,
                                    spanY = item.spanY,
                                    customHeightDp = currentHeightDp,
                                    isEditing = isEditing,
                                    onLongPress = onTriggerContainerEdit,
                                    modifier = Modifier.fillMaxWidth()
                                )

                                val minSpanX = if (allowResizeBelowMin) 1 else spanXFromMinWidth(providerInfo.minResizeWidth, cellWidthDp)
                                val minSpanY = if (allowResizeBelowMin) 1 else spanYFromMinHeight(providerInfo.minResizeHeight)

                                if (isEditing) {
                                    Box(
                                        modifier = Modifier
                                            .matchParentSize()
                                            .padding(start = 28.dp, end = 28.dp, bottom = 36.dp)
                                            .pointerInput(widgetId) {
                                                detectDragGestures(
                                                    onDragStart = {
                                                        moveDragOffsetX = 0f
                                                        moveDragOffsetY = 0f
                                                    },
                                                    onDragEnd = {
                                                        val colStep = colWidthPx.coerceAtLeast(20f)
                                                        val rowStep = rowHeightPx.coerceAtLeast(20f)
                                                        val colDelta = (moveDragOffsetX / colStep).roundToInt()
                                                        val rowDelta = (moveDragOffsetY / rowStep).roundToInt()
                                                        if (colDelta != 0 || rowDelta != 0) {
                                                            val dirX = colDelta.sign
                                                            val dirY = rowDelta.sign
                                                            val target = WidgetGridLayoutEngine.pushAside(
                                                                allItems = validItems,
                                                                movingId = widgetId,
                                                                targetRow = (currentItem.row + rowDelta).coerceAtLeast(0),
                                                                targetCol = (currentItem.startCol + colDelta).coerceIn(0, 8 - currentItem.spanX),
                                                                dragDirX = dirX,
                                                                dragDirY = dirY
                                                            )
                                                            if (target.any { it.row != validItems.first { v -> v.widgetId == it.widgetId }.row || it.startCol != validItems.first { v -> v.widgetId == it.widgetId }.startCol }) {
                                                                currentOnSavePlacements(target.associate { it.widgetId to WidgetGridPlacement(it.row, it.startCol, it.spanX, it.spanY) })
                                                            }
                                                        }
                                                        moveDragOffsetX = 0f
                                                        moveDragOffsetY = 0f
                                                    },
                                                    onDragCancel = {
                                                        moveDragOffsetX = 0f
                                                        moveDragOffsetY = 0f
                                                    }
                                                ) { change, dragAmount ->
                                                    change.consume()
                                                    moveDragOffsetX += dragAmount.x
                                                    moveDragOffsetY += dragAmount.y
                                                }
                                            }
                                    )

                                    val leftResizeActive = currentItem.startCol > 0
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.CenterStart)
                                            .size(width = 28.dp, height = 48.dp)
                                            .then(
                                                if (leftResizeActive) {
                                                    Modifier.pointerInput(widgetId) {
                                                        detectHorizontalDragGestures(
                                                            onDragStart = { leftDragAccumulator = 0f },
                                                            onDragEnd = { leftDragAccumulator = 0f },
                                                            onDragCancel = { leftDragAccumulator = 0f }
                                                        ) { change, dragAmount ->
                                                            change.consume()
                                                            leftDragAccumulator += -dragAmount
                                                            val stepPx = colWidthPx * WidgetGridLayoutEngine.RESIZE_SNAP_THRESHOLD
                                                            if (abs(leftDragAccumulator) > stepPx) {
                                                                val delta = (leftDragAccumulator / colWidthPx).roundToInt()
                                                                val proposed = WidgetGridLayoutEngine.resizePlacement(
                                                                    item = currentItem,
                                                                    edge = 0,
                                                                    deltaCells = delta,
                                                                    minSpanX = minSpanX,
                                                                    minSpanY = minSpanY
                                                                )
                                                                if (proposed != null) {
                                                                    val hasCollision = validItems.any { other ->
                                                                        other.widgetId != widgetId && WidgetGridLayoutEngine.itemOverlaps(other, proposed)
                                                                    }
                                                                    if (!hasCollision) {
                                                                        currentOnSavePlacement(widgetId, proposed.row, proposed.startCol, proposed.spanX, proposed.spanY)
                                                                        leftDragAccumulator -= delta * colWidthPx
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    }
                                                } else {
                                                    Modifier
                                                }
                                            )
                                            .then(if (leftResizeActive) Modifier else Modifier.alpha(0.3f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(width = 12.dp, height = 36.dp)
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.90f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(width = 2.dp, height = 16.dp)
                                                    .clip(RoundedCornerShape(1.dp))
                                                    .background(MaterialTheme.colorScheme.onPrimary)
                                            )
                                        }
                                    }

                                    val rightResizeActive = true
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.CenterEnd)
                                            .size(width = 28.dp, height = 48.dp)
                                            .then(
                                                if (rightResizeActive) {
                                                    Modifier.pointerInput(widgetId) {
                                                        detectHorizontalDragGestures(
                                                            onDragStart = {
                                                                rightDragAccumulator = 0f
                                                            },
                                                            onDragEnd = {
                                                                rightDragAccumulator = 0f
                                                            },
                                                            onDragCancel = { rightDragAccumulator = 0f }
                                                        ) { change, dragAmount ->
                                                            change.consume()
                                                            rightDragAccumulator += dragAmount
                                                            val stepPx = colWidthPx * WidgetGridLayoutEngine.RESIZE_SNAP_THRESHOLD
                                                            if (abs(rightDragAccumulator) > stepPx) {
                                                                val delta = (rightDragAccumulator / colWidthPx).roundToInt()
                                                                val proposed = WidgetGridLayoutEngine.resizePlacement(
                                                                    item = currentItem,
                                                                    edge = 2,
                                                                    deltaCells = delta,
                                                                    minSpanX = minSpanX,
                                                                    minSpanY = minSpanY
                                                                )
                                                                if (proposed != null) {
                                                                    val hasCollision = validItems.any { other ->
                                                                        other.widgetId != widgetId && WidgetGridLayoutEngine.itemOverlaps(other, proposed)
                                                                    }
                                                                    if (!hasCollision) {
                                                                        currentOnSavePlacement(widgetId, proposed.row, proposed.startCol, proposed.spanX, proposed.spanY)
                                                                        rightDragAccumulator -= delta * colWidthPx
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    }
                                                } else {
                                                    Modifier
                                                }
                                            )
                                            .then(if (rightResizeActive) Modifier else Modifier.alpha(0.3f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(width = 12.dp, height = 36.dp)
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.90f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(width = 2.dp, height = 16.dp)
                                                    .clip(RoundedCornerShape(1.dp))
                                                    .background(MaterialTheme.colorScheme.onPrimary)
                                            )
                                        }
                                    }

                                    val topResizeActive = true
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopCenter)
                                            .size(width = 48.dp, height = 28.dp)
                                            .then(
                                                if (topResizeActive) {
                                                    Modifier.pointerInput(widgetId) {
                                                        detectVerticalDragGestures(
                                                            onDragStart = { topDragAccumulator = 0f },
                                                            onDragEnd = { topDragAccumulator = 0f },
                                                            onDragCancel = { topDragAccumulator = 0f }
                                                        ) { change, dragAmount ->
                                                            change.consume()
                                                            topDragAccumulator += -dragAmount
                                                            val stepPx = rowHeightPx * WidgetGridLayoutEngine.RESIZE_SNAP_THRESHOLD
                                                            if (abs(topDragAccumulator) > stepPx) {
                                                                val delta = (topDragAccumulator / rowHeightPx).roundToInt()
                                                                val proposed = WidgetGridLayoutEngine.resizePlacement(
                                                                    item = currentItem,
                                                                    edge = 1,
                                                                    deltaCells = delta,
                                                                    minSpanX = minSpanX,
                                                                    minSpanY = minSpanY
                                                                )
                                                                if (proposed != null) {
                                                                    val hasCollision = validItems.any { other ->
                                                                        other.widgetId != widgetId && WidgetGridLayoutEngine.itemOverlaps(other, proposed)
                                                                    }
                                                                    if (!hasCollision) {
                                                                        currentOnSavePlacement(widgetId, proposed.row, proposed.startCol, proposed.spanX, proposed.spanY)
                                                                        topDragAccumulator -= delta * rowHeightPx
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    }
                                                } else {
                                                    Modifier
                                                }
                                            )
                                            .then(if (topResizeActive) Modifier else Modifier.alpha(0.3f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(width = 36.dp, height = 12.dp)
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.90f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(width = 16.dp, height = 2.dp)
                                                    .clip(RoundedCornerShape(1.dp))
                                                    .background(MaterialTheme.colorScheme.onPrimary)
                                            )
                                        }
                                    }

                                    val bottomResizeActive = true
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .size(width = 48.dp, height = 28.dp)
                                            .then(
                                                if (bottomResizeActive) {
                                                    Modifier.pointerInput(widgetId) {
                                                        detectVerticalDragGestures(
                                                            onDragStart = { bottomDragAccumulator = 0f },
                                                            onDragEnd = { bottomDragAccumulator = 0f },
                                                            onDragCancel = { bottomDragAccumulator = 0f }
                                                        ) { change, dragAmount ->
                                                            change.consume()
                                                            bottomDragAccumulator += dragAmount
                                                            val stepPx = rowHeightPx * WidgetGridLayoutEngine.RESIZE_SNAP_THRESHOLD
                                                            if (abs(bottomDragAccumulator) > stepPx) {
                                                                val delta = (bottomDragAccumulator / rowHeightPx).roundToInt()
                                                                val proposed = WidgetGridLayoutEngine.resizePlacement(
                                                                    item = currentItem,
                                                                    edge = 3,
                                                                    deltaCells = delta,
                                                                    minSpanX = minSpanX,
                                                                    minSpanY = minSpanY
                                                                )
                                                                if (proposed != null) {
                                                                    val hasCollision = validItems.any { other ->
                                                                        other.widgetId != widgetId && WidgetGridLayoutEngine.itemOverlaps(other, proposed)
                                                                    }
                                                                    if (!hasCollision) {
                                                                        currentOnSavePlacement(widgetId, proposed.row, proposed.startCol, proposed.spanX, proposed.spanY)
                                                                        bottomDragAccumulator -= delta * rowHeightPx
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    }
                                                } else {
                                                    Modifier
                                                }
                                            )
                                            .then(if (bottomResizeActive) Modifier else Modifier.alpha(0.3f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(width = 36.dp, height = 12.dp)
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.90f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(width = 16.dp, height = 2.dp)
                                                    .clip(RoundedCornerShape(1.dp))
                                                    .background(MaterialTheme.colorScheme.onPrimary)
                                            )
                                        }
                                    }

                                    val displayHeight = currentHeightDp ?: (currentItem.spanY.takeIf { it > 0 }?.let { it * WIDGET_ROW_HEIGHT_DP } ?: providerInfo.minHeight.coerceAtLeast(80))
                                    val hasCustomPlacement = getWidgetGridPlacement(widgetId) != null

                                    Row(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(top = 6.dp, end = 6.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(Color.Black.copy(alpha = 0.85f))
                                            .padding(horizontal = 6.dp, vertical = 3.dp),
                                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${displayHeight}dp",
                                            fontSize = 9.sp,
                                            color = Color.White.copy(alpha = 0.85f),
                                            modifier = Modifier.padding(horizontal = 3.dp)
                                        )

                                        if (itemRow > 0) {
                                            IconButton(
                                                onClick = {
                                                    val targetRow = itemRow - 1
                                                    val targetRowItems = currentRows.getOrNull(targetRow) ?: emptyList()
                                                    val bestSlot = WidgetGridLayoutEngine.findFirstAvailableSlot(
                                                        span = itemSpan,
                                                        existingItems = targetRowItems,
                                                        preferredStartCol = itemStartCol.coerceIn(0, 8 - itemSpan)
                                                    ) ?: itemStartCol.coerceIn(0, 8 - itemSpan)
                                                    currentOnSavePlacement(widgetId, targetRow, bestSlot, itemSpan, currentItem.spanY)
                                                },
                                                modifier = Modifier.size(24.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.KeyboardArrowUp,
                                                    contentDescription = "Move Up",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                            }
                                        }

                                        IconButton(
                                            onClick = {
                                                val targetRow = itemRow + 1
                                                val targetRowItems = currentRows.getOrNull(targetRow) ?: emptyList()
                                                val bestSlot = WidgetGridLayoutEngine.findFirstAvailableSlot(
                                                    span = itemSpan,
                                                    existingItems = targetRowItems,
                                                    preferredStartCol = itemStartCol.coerceIn(0, 8 - itemSpan)
                                                ) ?: itemStartCol.coerceIn(0, 8 - itemSpan)
                                                currentOnSavePlacement(widgetId, targetRow, bestSlot, itemSpan, currentItem.spanY)
                                            },
                                            modifier = Modifier.size(24.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.KeyboardArrowDown,
                                                contentDescription = "Move Down",
                                                tint = Color.White,
                                                modifier = Modifier.size(13.dp)
                                            )
                                        }

                                        if (currentHeightDp != null || hasCustomPlacement) {
                                            IconButton(
                                                onClick = {
                                                    currentHeightDp = null
                                                    currentOnResetPlacement(widgetId)
                                                },
                                                modifier = Modifier.size(24.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.RestartAlt,
                                                    contentDescription = "Reset Size",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                            }
                                        }

                                        if (providerInfo.configure != null) {
                                            IconButton(
                                                onClick = { currentOnConfigureClick(widgetId, providerInfo) },
                                                modifier = Modifier.size(24.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Edit,
                                                    contentDescription = "Configure Widget",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                            }
                                        }

                                        IconButton(
                                            onClick = { currentOnRemoveClick(widgetId) },
                                            modifier = Modifier.size(24.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.DeleteOutline,
                                                contentDescription = "Remove Widget",
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(13.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            currentColumnIndex = item.startCol + item.spanX
                        }
                    }

                // If row columns end < 8, insert trailing Spacer
                    if (currentColumnIndex < 8) {
                        val trailingSpacerWeight = 8 - currentColumnIndex
                        Spacer(modifier = Modifier.weight(trailingSpacerWeight.toFloat()))
                    }
                }
            }
        }

        // Optional Trailing Controls (Add Widget & Done Buttons)
        if ((showAddWidgetButton || isContainerEditing) && (onAddWidgetClick != null || (isContainerEditing && onFinishEditing != null))) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .wrapContentHeight(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onAddWidgetClick != null) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.08f))
                            .clickable(onClick = onAddWidgetClick)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Add Widget",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Add Widget",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                if (isContainerEditing && onFinishEditing != null) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
                            .clickable(onClick = onFinishEditing)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "Done",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Done",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

