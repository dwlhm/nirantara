package com.velocity.launcher.data

/**
 * A widget that another app asked to pin (LauncherApps.PinItemRequest, ACTION_CONFIRM_PIN_APPWIDGET):
 * allocate an id, bind it (maybe through the system's bind dialog), then accept the request with
 * that id and place the widget. Built on [WidgetAddLedger], so an id is never left behind when the
 * dialog is refused, the request fails, or the process dies meanwhile (spec/widget_lifecycle).
 *
 * The ledger has one pending slot. When the home screen's own add is still waiting for an
 * activity, the pin is refused rather than taking that slot over. Main thread only, like the ledger.
 */
class PinWidgetFlow(private val ledger: WidgetAddLedger, private val store: WidgetAddStore) {

    sealed interface Step {
        /** Another widget add is still waiting; nothing was allocated. */
        data object Busy : Step

        /** The system's bind dialog has to run for [appWidgetId]; report it to [onBindResult]. */
        data class NeedsBind(val appWidgetId: Int) : Step

        /** The user refused to let the launcher bind the widget; its id is freed. */
        data object BindRefused : Step

        /** Done: [added] says whether the request was accepted and the widget placed. */
        data class Finished(val added: Boolean) : Step
    }

    /** [bind] binds the new id without a dialog when allowed; [accept] accepts the request with it. */
    fun start(bind: (Int) -> Boolean, accept: (Int) -> Boolean): Step {
        if (store.pending != null) return Step.Busy
        val id = ledger.begin(targetAppKey = null, spanX = null, spanY = null).appWidgetId
        return if (bind(id)) finish(id, accept) else Step.NeedsBind(id)
    }

    /**
     * The bind dialog returned. The pending add may be gone (a cold start of the home screen
     * abandons it), and then there is nothing left to accept.
     */
    fun onBindResult(ok: Boolean, accept: (Int) -> Boolean): Step {
        val add = store.pending ?: return Step.Finished(added = false)
        if (!ok) {
            ledger.complete(ok = false)
            return Step.BindRefused
        }
        return finish(add.appWidgetId, accept)
    }

    /** The screen goes away for good while its bind dialog was still open: the id is freed. */
    fun abandon(appWidgetId: Int) {
        if (store.pending?.appWidgetId == appWidgetId) ledger.complete(ok = false)
    }

    private fun finish(id: Int, accept: (Int) -> Boolean): Step {
        val added = accept(id)
        ledger.complete(ok = added)
        return Step.Finished(added)
    }
}
