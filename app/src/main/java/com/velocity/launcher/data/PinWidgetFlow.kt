package com.velocity.launcher.data

/**
 * A widget that another app asked to pin (LauncherApps.PinItemRequest, ACTION_CONFIRM_PIN_APPWIDGET):
 * allocate an id, bind it (maybe through the system's bind dialog), then accept the request with
 * that id and place the widget. Built on [WidgetAddLedger], so an id is never left behind when the
 * dialog is refused, the request fails, or the process dies meanwhile (spec/widget_lifecycle).
 *
 * The ledger has one pending slot, shared with the home screen. A pin is refused only while the
 * home screen's own add waits for its activity; an older pin's add, whose dialog may have been
 * left open behind another app, is taken over. A bind result completes the pending add only when
 * that is still its own id, since the home screen's add may have replaced it meanwhile. Model:
 * spec/widget_lifecycle, Pin.cfg (PinUnchecked.cfg is the first version, which broke both).
 * Main thread only, like the ledger.
 */
class PinWidgetFlow(private val ledger: WidgetAddLedger, private val store: WidgetAddStore) {

    sealed interface Step {
        /** The home screen's widget add is still waiting; nothing was allocated. */
        data object Busy : Step

        /** The system's bind dialog has to run for [appWidgetId]; report it to [onBindResult]. */
        data class NeedsBind(val appWidgetId: Int) : Step

        /** The user refused to let the launcher bind the widget; its id is freed. */
        data object BindRefused : Step

        /** Done: [added] says whether the request was accepted and the widget placed. */
        data class Finished(val added: Boolean) : Step
    }

    /**
     * [bind] binds the new id without a dialog when allowed; [accept] accepts the request with it.
     * The widget lands in [spaceId], the space active when the request came.
     */
    fun start(bind: (Int) -> Boolean, accept: (Int) -> Boolean, spaceId: String = Spaces.BIASA_ID): Step {
        val pending = store.pending
        if (pending != null && !pending.fromPin) return Step.Busy
        if (pending != null) ledger.complete(ok = false)
        val id = ledger.begin(targetAppKey = null, spanX = null, spanY = null, spaceId = spaceId, fromPin = true).appWidgetId
        return if (bind(id)) finish(id, accept) else Step.NeedsBind(id)
    }

    /**
     * The bind dialog for [appWidgetId] returned. Its add may no longer be the pending one (a cold
     * start of the home screen abandons it, the home screen's own add or a newer pin replaces it);
     * then nothing is accepted and the id is freed unless something else holds it.
     */
    fun onBindResult(appWidgetId: Int, ok: Boolean, accept: (Int) -> Boolean): Step {
        if (store.pending?.appWidgetId != appWidgetId) {
            ledger.release(appWidgetId)
            return Step.Finished(added = false)
        }
        if (!ok) {
            ledger.complete(ok = false)
            return Step.BindRefused
        }
        return finish(appWidgetId, accept)
    }

    /** The screen goes away for good while its bind dialog was still open: the id is freed. */
    fun abandon(appWidgetId: Int) {
        if (store.pending?.appWidgetId == appWidgetId) ledger.complete(ok = false) else ledger.release(appWidgetId)
    }

    private fun finish(id: Int, accept: (Int) -> Boolean): Step {
        val added = accept(id)
        ledger.complete(ok = added)
        return Step.Finished(added)
    }
}
