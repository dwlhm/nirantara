package com.velocity.launcher

import com.velocity.launcher.data.Spaces
import com.velocity.launcher.data.PreferencesManager
import com.velocity.launcher.ui.widget.CellRect
import com.velocity.launcher.ui.widget.WidgetGrid2D
import io.kotest.property.Arb
import io.kotest.property.PropTestConfig
import io.kotest.property.arbitrary.arbitrary
import io.kotest.property.arbitrary.int
import io.kotest.property.arbitrary.shuffle
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Removing a widget is undoable (LauncherViewModel.PendingUndo.RemovedWidget): removeWidget then
 * restoreWidget puts back exactly what was stored, and a restore never makes two widgets share a cell.
 */
class WidgetUndoPropertiesTest {

    private data class Layout(val top: List<Int>, val popups: Map<String, List<Int>>)

    /** Up to 9 distinct ids split between the top grid and two apps, each stacked in its own rows. */
    private val arbLayout = arbitrary {
        val ids = Arb.shuffle((1..9).toList()).bind().take(Arb.int(1..9).bind())
        val cut1 = Arb.int(0..ids.size).bind()
        val cut2 = Arb.int(cut1..ids.size).bind()
        Layout(
            top = ids.subList(0, cut1),
            popups = mapOf("a.pkg" to ids.subList(cut1, cut2), "b.pkg" to ids.subList(cut2, ids.size)).filterValues { it.isNotEmpty() }
        )
    }

    private fun load(layout: Layout): PreferencesManager {
        val pm = PreferencesManager(PrefsContext(MapPrefs()))
        pm.setTopWidgetIds(Spaces.BIASA_ID, layout.top)
        layout.popups.forEach { (pkg, ids) -> ids.forEach { pm.addPopupWidgetForApp(pkg, it) } }
        (layout.top + layout.popups.values.flatten()).forEach { id ->
            val row = (layout.top.indexOf(id).takeIf { it >= 0 } ?: layout.popups.values.first { id in it }.indexOf(id)) * 2
            pm.setWidgetCells(mapOf(id to CellRect(id % 3, row, 1 + id % 2, 1 + id % 2)))
            if (id % 2 == 0) pm.setWidgetCustomHeight(id, 80 + id)
            if (id % 3 == 0) pm.setWidgetCustomSpan(id, 1 + id % 4)
        }
        return pm
    }

    private fun PreferencesManager.everything(ids: Collection<Int>) = Triple(
        getTopWidgetIds(Spaces.BIASA_ID),
        getPopupWidgets(),
        ids.associateWith { listOf(getWidgetCell(it), getWidgetCustomSpan(it), getWidgetCustomHeight(it), getWidgetGridPlacement(it)) }
    )

    private val config = PropTestConfig(seed = 20261214L, iterations = 400)

    @Test
    fun removeThenRestoreGivesBackExactlyWhatWasStored() = runBlocking<Unit> {
        checkAll(config, arbLayout, Arb.int(0..8)) { layout, pick ->
            val ids = layout.top + layout.popups.values.flatten()
            val id = ids[pick % ids.size]
            val pm = load(layout)
            val before = pm.everything(ids)

            val snapshot = pm.removeWidget(id)
            assertTrue("removed from every container", id !in pm.getTopWidgetIds(Spaces.BIASA_ID) && pm.getPopupWidgets().values.none { id in it })
            pm.restoreWidget(snapshot)

            assertEquals(before, pm.everything(ids))
        }
    }

    @Test
    fun aRestoreNeverOverlapsAWidgetThatTookTheFreedCells() = runBlocking<Unit> {
        checkAll(config, arbLayout, Arb.int(0..8)) { layout, pick ->
            val container = (listOf(layout.top) + layout.popups.values).filter { it.size >= 2 }.firstOrNull() ?: return@checkAll
            val id = container[pick % container.size]
            val pm = load(layout)
            val freed = pm.getWidgetCell(id)!!
            val snapshot = pm.removeWidget(id)
            // While the undo is offered, another widget of the same container moves onto the freed cells.
            val mover = container.first { it != id }
            pm.setWidgetCells(mapOf(mover to freed))

            pm.restoreWidget(snapshot)

            val cells = container.mapNotNull { other -> pm.getWidgetCell(other)?.let { other to it } }.toMap()
            assertTrue("cells overlap after restore: $cells", WidgetGrid2D().isValid(cells))
            assertTrue("the widget is back in its container", id in pm.getTopWidgetIds(Spaces.BIASA_ID) || pm.getPopupWidgets().values.any { id in it })
        }
    }
}
