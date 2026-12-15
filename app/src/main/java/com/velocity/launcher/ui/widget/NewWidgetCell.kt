package com.velocity.launcher.ui.widget

import com.velocity.launcher.data.PreferencesManager

/**
 * Gives a just-added widget the free cells nearest the top of its container, [spanX] × [spanY]
 * cells, and stores them. The other widgets of the container keep their cells.
 */
fun placeNewWidgetCell(prefs: PreferencesManager, widgetId: Int, containerIds: List<Int>, spanX: Int, spanY: Int) {
    val layout = containerIds.filter { it != widgetId }
        .mapNotNull { id -> prefs.getWidgetCell(id)?.let { id to it } }.toMap()
    WidgetGrid2D().placeNew(layout, spanX, spanY)?.let { prefs.setWidgetCells(mapOf(widgetId to it)) }
}
