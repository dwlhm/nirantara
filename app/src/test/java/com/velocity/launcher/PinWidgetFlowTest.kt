package com.velocity.launcher

import com.velocity.launcher.data.PendingWidgetAdd
import com.velocity.launcher.data.Spaces
import com.velocity.launcher.data.PinWidgetFlow
import com.velocity.launcher.data.PinWidgetFlow.Step
import com.velocity.launcher.data.PreferencesManager
import com.velocity.launcher.data.WidgetAddLedger
import com.velocity.launcher.data.WidgetAddStore
import com.velocity.launcher.data.WidgetHostIds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** A widget pinned from another app: every allocated id ends up shown or freed (spec/widget_lifecycle). */
class PinWidgetFlowTest {

    private class FakeHost(initial: Set<Int> = emptySet()) : WidgetHostIds {
        val ids = initial.toMutableSet()
        private var next = (initial.maxOrNull() ?: 0) + 1
        override fun allocate(): Int = next++.also { ids += it }
        override fun delete(id: Int) { ids -= id }
        override fun ids(): Set<Int> = ids.toSet()
    }

    private class FakeStore(val shown: MutableSet<Int> = mutableSetOf()) : WidgetAddStore {
        override var pending: PendingWidgetAdd? = null
        override fun storedWidgetIds(): Set<Int> = shown.toSet()
        override fun place(add: PendingWidgetAdd) { shown += add.appWidgetId }
        override fun removeSpace(spaceId: String): Set<Int> = emptySet()
    }

    private val host = FakeHost()
    private val store = FakeStore()
    private fun flow() = PinWidgetFlow(WidgetAddLedger(host, store), store)

    @Test
    fun boundWithoutDialogIsAcceptedWithItsIdAndPlaced() {
        var acceptedId: Int? = null
        val step = flow().start(bind = { true }, accept = { acceptedId = it; true })

        assertEquals(Step.Finished(added = true), step)
        assertEquals(setOf(acceptedId), store.shown)
        assertEquals(store.shown, host.ids)
        assertNull(store.pending)
    }

    @Test
    fun refusedAcceptFreesTheId() {
        assertEquals(Step.Finished(added = false), flow().start(bind = { true }, accept = { false }))
        assertEquals(emptySet<Int>(), host.ids)
        assertEquals(emptySet<Int>(), store.shown)
        assertNull(store.pending)
    }

    @Test
    fun bindDialogOkAfterProcessDeathPlacesTheWidget() {
        val step = flow().start(bind = { false }, accept = { error("not before the bind") })
        val id = (step as Step.NeedsBind).appWidgetId

        // The process dies under the bind dialog; a new flow is built from what was persisted.
        assertEquals(Step.Finished(added = true), flow().onBindResult(id, ok = true) { assertEquals(id, it); true })
        assertEquals(setOf(id), store.shown)
        assertEquals(store.shown, host.ids)
    }

    @Test
    fun bindDialogRefusedFreesTheIdAndAllowsAnotherTry() {
        val id = (flow().start(bind = { false }, accept = { true }) as Step.NeedsBind).appWidgetId

        assertEquals(Step.BindRefused, flow().onBindResult(id, ok = false) { true })
        assertEquals(emptySet<Int>(), host.ids)
        assertNull(store.pending)
        assertEquals(Step.Finished(added = true), flow().start(bind = { true }, accept = { true }))
    }

    @Test
    fun homeAddStillWaitingRefusesThePinWithoutAllocating() {
        val homeAdd = WidgetAddLedger(host, store).begin(targetAppKey = null, spanX = 2, spanY = 2, spaceId = Spaces.BIASA_ID)

        assertEquals(Step.Busy, flow().start(bind = { true }, accept = { error("must not accept") }))
        assertEquals(homeAdd, store.pending)
        assertEquals(setOf(homeAdd.appWidgetId), host.ids)
    }

    @Test
    fun bindResultAfterTheAddWasAbandonedDoesNothing() {
        val id = (flow().start(bind = { false }, accept = { true }) as Step.NeedsBind).appWidgetId
        // A cold start of the home screen abandons the pending add.
        WidgetAddLedger(host, store).sweep(freshStart = true)

        assertEquals(Step.Finished(added = false), flow().onBindResult(id, ok = true) { error("nothing to accept") })
        assertEquals(emptySet<Int>(), host.ids)
    }

    /**
     * spec/widget_lifecycle PinUnchecked.cfg, PinTouchesOnlyItsId: the pin's dialog is left open,
     * the home screen starts its own add, then the dialog returns OK. The pin must not complete the
     * home screen's add (it used to place widget 2 and leave its own id 1 behind).
     */
    @Test
    fun bindResultAfterTheHomeReplacedThePendingAddLeavesThatAddAlone() {
        val pinId = (flow().start(bind = { false }, accept = { true }) as Step.NeedsBind).appWidgetId
        val homeAdd = WidgetAddLedger(host, store).begin(targetAppKey = null, spanX = 2, spanY = 2, spaceId = Spaces.BIASA_ID)

        assertEquals(Step.Finished(added = false), flow().onBindResult(pinId, ok = true) { error("not the pin's add") })
        assertEquals(homeAdd, store.pending)
        assertEquals(emptySet<Int>(), store.shown)
        assertEquals(setOf(homeAdd.appWidgetId), host.ids)

        WidgetAddLedger(host, store).complete(ok = true)
        assertEquals(setOf(homeAdd.appWidgetId), store.shown)
        assertEquals(store.shown, host.ids)
    }

    /** spec/widget_lifecycle PinUnchecked.cfg, NoLeak: a direct add on the home screen drops the pin's pending entry. */
    @Test
    fun pinScreenClosedAfterTheHomeReplacedItsAddFreesItsId() {
        val pinId = (flow().start(bind = { false }, accept = { true }) as Step.NeedsBind).appWidgetId
        val ledger = WidgetAddLedger(host, store)
        ledger.begin(targetAppKey = null, spanX = 1, spanY = 1, spaceId = Spaces.BIASA_ID)
        ledger.complete(ok = true)

        flow().abandon(pinId)
        assertEquals(store.shown, host.ids)
    }

    /** spec/widget_lifecycle PinUnchecked.cfg, PinNeverBlocksPin: an older pin's open dialog does not refuse a new pin. */
    @Test
    fun newPinTakesOverAnOlderPinsAdd() {
        val oldId = (flow().start(bind = { false }, accept = { true }) as Step.NeedsBind).appWidgetId

        assertEquals(Step.Finished(added = true), flow().start(bind = { true }, accept = { true }))
        assertEquals(Step.Finished(added = false), flow().onBindResult(oldId, ok = true) { error("taken over") })
        assertEquals(1, store.shown.size)
        assertEquals(store.shown, host.ids)
        assertNull(store.pending)
    }

    @Test
    fun pendingAddKeepsWhoStartedItAcrossAProcessDeath() {
        val prefs = MapPrefs()
        val pm = PreferencesManager(PrefsContext(prefs))
        pm.pendingWidgetAdd = PendingWidgetAdd(7, null, null, null, fromPin = true)
        assertEquals(PendingWidgetAdd(7, null, null, null, fromPin = true), PreferencesManager(PrefsContext(prefs)).pendingWidgetAdd)

        // Written before pins existed: four fields, a home screen add.
        prefs.data["pending_widget_add"] = "8||2|1"
        assertEquals(PendingWidgetAdd(8, null, 2, 1, fromPin = false), pm.pendingWidgetAdd)
    }

    @Test
    fun abandonFreesOnlyItsOwnPendingId() {
        val id = (flow().start(bind = { false }, accept = { true }) as Step.NeedsBind).appWidgetId

        flow().abandon(id + 1)
        assertEquals(setOf(id), host.ids)
        flow().abandon(id)
        assertEquals(emptySet<Int>(), host.ids)
        assertNull(store.pending)
    }
}
