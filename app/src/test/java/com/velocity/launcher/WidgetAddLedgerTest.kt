package com.velocity.launcher

import com.velocity.launcher.data.PendingWidgetAdd
import com.velocity.launcher.data.Spaces
import com.velocity.launcher.data.WidgetAddLedger
import com.velocity.launcher.data.WidgetAddStore
import com.velocity.launcher.data.WidgetHostIds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Regression tests for the leaked widget ids found by spec/widget_lifecycle (Current.cfg) and seen
 * on a device: AppWidgetService held ids 10 and 11 that no pref referenced.
 */
class WidgetAddLedgerTest {

    private class FakeHost(initial: Set<Int> = emptySet()) : WidgetHostIds {
        val ids = initial.toMutableSet()
        private var next = (initial.maxOrNull() ?: 0) + 1
        override fun allocate(): Int = next++.also { ids += it }
        override fun delete(id: Int) { ids -= id }
        override fun ids(): Set<Int> = ids.toSet()
    }

    /** Survives a process death: only what it holds is persisted. */
    private class FakeStore(val shown: MutableSet<Int> = mutableSetOf()) : WidgetAddStore {
        override var pending: PendingWidgetAdd? = null
        override fun storedWidgetIds(): Set<Int> = shown.toSet()
        override fun place(add: PendingWidgetAdd) { shown += add.appWidgetId }
        override fun removeSpace(spaceId: String): Set<Int> = emptySet()
    }

    @Test
    fun configureOkAfterProcessDeathPlacesTheWidget() {
        val host = FakeHost()
        val store = FakeStore()
        val id = WidgetAddLedger(host, store).begin(targetAppKey = null, spanX = 2, spanY = 2, spaceId = Spaces.BIASA_ID).appWidgetId

        // The launcher process is killed while the configure activity is on screen, then restored.
        val restored = WidgetAddLedger(host, store)
        restored.sweep(freshStart = false)
        val placed = restored.complete(ok = true)

        assertEquals(id, placed?.appWidgetId)
        assertEquals(setOf(id), store.shown)
        assertEquals("no id may be left over", store.shown, host.ids)
        assertNull(store.pending)
    }

    @Test
    fun cancelledConfigureFreesTheId() {
        val host = FakeHost()
        val store = FakeStore()
        val ledger = WidgetAddLedger(host, store)
        ledger.begin(targetAppKey = "com.example", spanX = null, spanY = null, spaceId = Spaces.BIASA_ID)

        assertNull(ledger.complete(ok = false))
        assertEquals(emptySet<Int>(), host.ids)
        assertNull(store.pending)
    }

    @Test
    fun sweepFreesIdsNobodyShows() {
        // The state seen on the emulator: host ids 10..13, prefs only know 12 and 13.
        val host = FakeHost(setOf(10, 11, 12, 13))
        val store = FakeStore(mutableSetOf(12, 13))

        WidgetAddLedger(host, store).sweep(freshStart = false)

        assertEquals(setOf(12, 13), host.ids)
    }

    @Test
    fun sweepKeepsThePendingAddWhileItsActivityMayStillReturn() {
        val host = FakeHost(setOf(12))
        val store = FakeStore(mutableSetOf(12))
        val ledger = WidgetAddLedger(host, store)
        val id = ledger.begin(targetAppKey = null, spanX = null, spanY = null, spaceId = Spaces.BIASA_ID).appWidgetId

        ledger.sweep(freshStart = false)

        assertEquals(setOf(12, id), host.ids)
        assertEquals(id, store.pending?.appWidgetId)
    }

    @Test
    fun freshStartAbandonsThePendingAdd() {
        val host = FakeHost(setOf(12))
        val store = FakeStore(mutableSetOf(12))
        WidgetAddLedger(host, store).begin(targetAppKey = null, spanX = null, spanY = null, spaceId = Spaces.BIASA_ID)

        // Cold start (no saved instance state): the old activity result can never be delivered.
        WidgetAddLedger(host, store).sweep(freshStart = true)

        assertEquals(setOf(12), host.ids)
        assertNull(store.pending)
    }
}
