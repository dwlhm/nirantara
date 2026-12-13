package com.velocity.launcher.data

/** A widget add that is waiting for another app's bind or configure activity to return. */
data class PendingWidgetAdd(
    val appWidgetId: Int,
    /** Package of the app the widget is attached to in the list, or null for the top grid. */
    val targetAppPackage: String?,
    val spanX: Int?,
    val spanY: Int?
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

    fun begin(targetAppPackage: String?, spanX: Int?, spanY: Int?): PendingWidgetAdd {
        val id = host.allocate()
        val add = PendingWidgetAdd(id, targetAppPackage, spanX, spanY)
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
