package com.velocity.launcher.data

/** A widget add that is waiting for another app's bind or configure activity to return. */
data class PendingWidgetAdd(
    val appWidgetId: Int,
    /** AppKey token of the app the widget is attached to in the list, or null for the top grid. */
    val targetAppKey: String?,
    val spanX: Int?,
    val spanY: Int?,
    /** Started by a pin request from another app (PinWidgetFlow), not by the home screen. */
    val fromPin: Boolean = false,
    /**
     * The space active when the add started: a top widget lands there, wherever the user is when
     * the result comes back (spec/widget_lifecycle LandsWhereStarted).
     */
    val spaceId: String = Spaces.BIASA_ID
)

/** The widget ids AppWidgetService holds for this launcher's host. */
interface WidgetHostIds {
    fun allocate(): Int
    fun delete(id: Int)
    fun ids(): Set<Int>
}

/** Where the launcher keeps the widgets it shows and the add in progress. */
interface WidgetAddStore {
    var pending: PendingWidgetAdd?
    fun storedWidgetIds(): Set<Int>
    fun place(add: PendingWidgetAdd)
    /** Forgets every top widget of [spaceId] and returns their ids. */
    fun removeSpace(spaceId: String): Set<Int>
}

/**
 * Keeps every widget id allocated in AppWidgetService accounted for: shown, or the one add still
 * waiting for an activity result. Anything else is leaked, and the service keeps it (and its
 * provider's updates) alive forever. Model and proof: spec/widget_lifecycle (design "fixed").
 *
 * All calls must run on one thread (the main thread), so an allocation and the write of its
 * pending entry are never observed apart by [sweep].
 */
class WidgetAddLedger(private val host: WidgetHostIds, private val store: WidgetAddStore) {

    fun begin(targetAppKey: String?, spanX: Int?, spanY: Int?, spaceId: String, fromPin: Boolean = false): PendingWidgetAdd {
        val id = host.allocate()
        val add = PendingWidgetAdd(id, targetAppKey, spanX, spanY, fromPin, spaceId)
        return add.also { store.pending = it }
    }

    /** The bind or configure activity returned; [ok] places the widget, otherwise its id is freed. */
    fun complete(ok: Boolean): PendingWidgetAdd? {
        val add = store.pending ?: return null
        store.pending = null
        return if (ok) {
            store.place(add)
            add
        } else {
            host.delete(add.appWidgetId)
            null
        }
    }

    /**
     * Frees [id] unless it is shown or is the pending add: an add whose pending entry another add
     * replaced, so its result can no longer complete it.
     */
    fun release(id: Int) {
        if (id !in store.storedWidgetIds() && store.pending?.appWidgetId != id) host.delete(id)
    }

    /**
     * A space is deleted: its top widgets are forgotten and their ids freed, and a top widget add
     * still pending for it is cancelled (its result is then ignored). Widgets attached to apps
     * belong to no space and are left alone. Without this a deleted space leaks its ids
     * (spec/widget_lifecycle SpacesKeepIds) or a late result lands in it (SpacesKeepPending).
     */
    fun deleteSpace(spaceId: String) {
        val pending = store.pending
        if (pending != null && pending.targetAppKey == null && pending.spaceId == spaceId) {
            store.pending = null
            host.delete(pending.appWidgetId)
        }
        store.removeSpace(spaceId).forEach(host::delete)
    }

    /**
     * Frees host ids that are neither shown nor pending. On a [freshStart] no activity result can
     * arrive any more (the result registry did not survive), so a pending add is abandoned too.
     */
    fun sweep(freshStart: Boolean) {
        if (freshStart) {
            store.pending?.let { host.delete(it.appWidgetId) }
            store.pending = null
        }
        val keep = store.storedWidgetIds() + setOfNotNull(store.pending?.appWidgetId)
        (host.ids() - keep).forEach(host::delete)
    }
}
