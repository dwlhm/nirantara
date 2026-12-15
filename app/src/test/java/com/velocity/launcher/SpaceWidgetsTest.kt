package com.velocity.launcher

import com.velocity.launcher.data.PendingWidgetAdd
import com.velocity.launcher.data.PreferencesManager
import com.velocity.launcher.data.Space
import com.velocity.launcher.data.Spaces
import com.velocity.launcher.data.WidgetAddLedger
import com.velocity.launcher.data.WidgetAddStore
import com.velocity.launcher.data.WidgetHostIds
import com.velocity.launcher.ui.widget.CellRect
import io.kotest.property.Arb
import io.kotest.property.PropTestConfig
import io.kotest.property.arbitrary.boolean
import io.kotest.property.arbitrary.choice
import io.kotest.property.arbitrary.constant
import io.kotest.property.arbitrary.element
import io.kotest.property.arbitrary.int
import io.kotest.property.arbitrary.list
import io.kotest.property.arbitrary.map
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Top widgets per space, checked against the invariants spec/widget_lifecycle proves for the
 * Spaces design (Spaces.cfg): no id leaks, every shown widget is in a space that exists, and a
 * widget lands in the space that was active when its add started.
 */
class SpaceWidgetsTest {

    private class FakeHost : WidgetHostIds {
        val ids = mutableSetOf<Int>()
        private var next = 1
        override fun allocate(): Int = next++.also { ids += it }
        override fun delete(id: Int) { ids -= id }
        override fun ids(): Set<Int> = ids.toSet()
    }

    /** Shown widget id to its space. */
    private class FakeStore : WidgetAddStore {
        val at = mutableMapOf<Int, String>()
        override var pending: PendingWidgetAdd? = null
        override fun storedWidgetIds(): Set<Int> = at.keys.toSet()
        override fun place(add: PendingWidgetAdd) { at[add.appWidgetId] = add.spaceId }
        override fun removeSpace(spaceId: String): Set<Int> =
            at.filterValues { it == spaceId }.keys.toSet().also { ids -> ids.forEach { at -= it } }
    }

    private sealed interface Op
    private data class Create(val space: String) : Op
    private data class Switch(val space: String) : Op
    private data class Delete(val space: String) : Op
    private data object AddViaActivity : Op
    private data class ActivityReturns(val ok: Boolean) : Op
    private data class Remove(val pick: Int) : Op
    private data object Sweep : Op

    private val arbSpace = Arb.element(Spaces.BIASA_ID, "s1", "s2")
    private val arbOp = Arb.choice(
        arbSpace.map { Create(it) }, arbSpace.map { Switch(it) }, arbSpace.map { Delete(it) },
        Arb.constant(AddViaActivity), Arb.boolean().map { ActivityReturns(it) },
        Arb.int(0..5).map { Remove(it) }, Arb.constant(Sweep)
    )
    private val config = PropTestConfig(seed = 20261215L, iterations = 2000)

    @Test
    fun `no id leaks and every widget lands in its own space, whatever the user does meanwhile`() = runBlocking<Unit> {
        checkAll(config, Arb.list(arbOp, 1..30)) { ops ->
            val host = FakeHost()
            val store = FakeStore()
            val ledger = WidgetAddLedger(host, store)
            val spaces = mutableSetOf(Spaces.BIASA_ID)
            val made = mutableSetOf(Spaces.BIASA_ID)
            var active = Spaces.BIASA_ID
            var activityOpen = false
            val origin = mutableMapOf<Int, String>()

            for (op in ops) {
                when (op) {
                    is Create -> if (op.space !in made) { spaces += op.space; made += op.space }
                    is Switch -> if (op.space in spaces) active = op.space
                    is Delete -> if (op.space in spaces && op.space != Spaces.BIASA_ID) {
                        ledger.deleteSpace(op.space)
                        spaces -= op.space
                        if (active == op.space) active = Spaces.BIASA_ID
                    }
                    AddViaActivity -> if (!activityOpen) {
                        val add = ledger.begin(targetAppKey = null, spanX = 2, spanY = 2, spaceId = active)
                        origin[add.appWidgetId] = active
                        activityOpen = true
                    }
                    is ActivityReturns -> if (activityOpen) {
                        ledger.complete(op.ok)
                        activityOpen = false
                    }
                    is Remove -> store.at.keys.sorted().getOrNull(op.pick)?.let { id ->
                        store.at -= id
                        host.delete(id)
                    }
                    Sweep -> if (!activityOpen) ledger.sweep(freshStart = false)
                }

                // PlacedInLiveSpace and LandsWhereStarted.
                for ((id, space) in store.at) {
                    assertTrue("widget $id is in deleted space $space after $ops", space in spaces)
                    assertEquals("widget $id after $ops", origin[id], space)
                }
                // NoLeak, when nothing is in flight.
                if (!activityOpen) {
                    val held = store.at.keys + setOfNotNull(store.pending?.appWidgetId)
                    assertTrue("leaked ${host.ids - held} after $ops", host.ids.all { it in held })
                }
            }
        }
    }

    @Test
    fun `deleting a space leaves widgets attached to apps alone`() {
        val host = FakeHost()
        val store = FakeStore()
        val ledger = WidgetAddLedger(host, store)
        val add = ledger.begin(targetAppKey = "p|A|0", spanX = null, spanY = null, spaceId = "s1")
        ledger.deleteSpace("s1")
        assertEquals(add, store.pending)
        assertEquals(setOf(add.appWidgetId), host.ids)
    }

    @Test
    fun `each space keeps its own top widgets and Biasa keeps the keys from before spaces`() {
        val prefs = MapPrefs()
        prefs.data["top_widget_ids"] = "4,5"
        val pm = PreferencesManager(PrefsContext(prefs))
        pm.migrateToSpaces()
        pm.spaces = pm.spaces + Space("s1", "Kerja", "work")

        pm.addTopWidgetId("s1", 9)
        pm.setWidgetCells(mapOf(9 to CellRect(0, 0, 2, 2)))

        assertEquals(listOf(4, 5), pm.getTopWidgetIds(Spaces.BIASA_ID))
        assertEquals(listOf(9), pm.getTopWidgetIds("s1"))
        assertEquals("s1", pm.topWidgetSpace(9))
        assertTrue(pm.allStoredWidgetIds().containsAll(setOf(4, 5, 9)))

        assertEquals(setOf(9), pm.removeSpaceWidgets("s1"))
        assertEquals(emptyList<Int>(), pm.getTopWidgetIds("s1"))
        assertNull(pm.getWidgetCell(9))
        assertTrue(9 !in pm.allStoredWidgetIds())
        assertEquals(emptySet<Int>(), pm.removeSpaceWidgets(Spaces.BIASA_ID))
        assertEquals(listOf(4, 5), pm.getTopWidgetIds(Spaces.BIASA_ID))
    }

    @Test
    fun `the pending add keeps its space across a process death, and an old entry is Biasa's`() {
        val prefs = MapPrefs()
        val pm = PreferencesManager(PrefsContext(prefs))
        pm.pendingWidgetAdd = PendingWidgetAdd(7, null, 2, 1, fromPin = false, spaceId = "s|1")
        assertEquals(PendingWidgetAdd(7, null, 2, 1, fromPin = false, spaceId = "s|1"), PreferencesManager(PrefsContext(prefs)).pendingWidgetAdd)

        prefs.data["pending_widget_add"] = "8||2|1|1"
        assertEquals(PendingWidgetAdd(8, null, 2, 1, fromPin = true, spaceId = Spaces.BIASA_ID), pm.pendingWidgetAdd)
    }

    @Test
    fun `undoing a widget removal puts it back in its space, or in Biasa when that space is gone`() {
        val pm = PreferencesManager(PrefsContext(MapPrefs()))
        pm.migrateToSpaces()
        pm.spaces = pm.spaces + Space("s1", "Kerja", "work")
        pm.addTopWidgetId("s1", 3)

        val snapshot = pm.removeWidget(3)
        assertEquals("s1", snapshot.topSpaceId)
        pm.restoreWidget(snapshot)
        assertEquals(listOf(3), pm.getTopWidgetIds("s1"))

        val again = pm.removeWidget(3)
        pm.spaces = pm.spaces.filter { it.id != "s1" }
        pm.restoreWidget(again)
        assertEquals(listOf(3), pm.getTopWidgetIds(Spaces.BIASA_ID))
    }
}
