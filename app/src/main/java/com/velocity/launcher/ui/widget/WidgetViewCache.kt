package com.velocity.launcher.ui.widget

import android.app.Activity
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.ContextWrapper
import android.view.View
import android.view.ViewGroup
import androidx.collection.LruCache
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner

/**
 * Bounded cache of [AppWidgetHostView] instances keyed by app widget id.
 *
 * Cached host views are expensive to rebuild and are reused when a row scrolls off screen, but they
 * retain a whole widget view hierarchy plus the composition-scoped callbacks assigned to them, so the
 * cache is capped at [MAX_CACHED_VIEWS] entries and every eviction performs a real teardown: detach
 * from the parent, drop the retained callbacks, unbind the widget id and release the inflated
 * hierarchy.
 *
 * The cache is also bound to the Activity that owns the views (see [retainForOwnerContext]): a host
 * view created with a destroyed Activity's Context must never be handed to the next Activity
 * instance, so the whole cache is torn down when that Activity is destroyed.
 */
class WidgetViewCache(private val maxViews: Int = MAX_CACHED_VIEWS) {

    private val views = object : LruCache<Int, AppWidgetHostView>(maxViews.coerceAtLeast(1)) {
        override fun entryRemoved(
            evicted: Boolean,
            key: Int,
            oldValue: AppWidgetHostView,
            newValue: AppWidgetHostView?
        ) {
            // Re-caching or updating the same view instance on release must not tear it down.
            if (oldValue === newValue) return
            tearDown(oldValue)
        }
    }

    /** The composition currently showing each widget's view; see [claim]. */
    private val owners = mutableMapOf<Int, Any>()

    private var ownerLifecycle: Lifecycle? = null

    fun get(id: Int): AppWidgetHostView? = views.get(id)

    fun put(id: Int, view: AppWidgetHostView) {
        views.put(id, view)
    }

    /** Drops [id] and tears its host view down. */
    fun remove(id: Int) {
        owners.remove(id)
        views.remove(id)
    }

    /**
     * Records [owner] as the composition now showing widget [id]. The newest claim wins: a lazy
     * list parks a row that scrolled away and disposes it later, after the row scrolled back has
     * already moved the cached view into its own holder.
     */
    fun claim(id: Int, owner: Any) {
        owners[id] = owner
    }

    /**
     * Detaches [view] from its parent, drops the callbacks that captured the current composition,
     * and returns it to the cache so the next composition of the same widget reuses it instead of
     * rebuilding the widget hierarchy. Both callbacks are reassigned when the view is reused.
     *
     * A release from an [owner] that no longer holds the view is ignored: detaching then would pull
     * the view out of the holder that is showing it and leave an empty slot.
     */
    fun release(id: Int, view: AppWidgetHostView, owner: Any) {
        if (owners[id] !== owner) return
        owners.remove(id)
        // Detaching from the parent does not restore a view the idle pauser had hidden, and the
        // cache hands the very same view back to the next composition of this widget.
        WidgetIdlePausers.current()?.unregister(view)
        view.visibility = View.VISIBLE
        detach(view)
        severRetainedCallbacks(view)
        views.put(id, view)
    }

    /** Tears down every cached host view. */
    fun clear() {
        owners.clear()
        views.evictAll()
    }

    /**
     * Ties this cache's lifetime to the Activity behind [context]: all cached host views are created
     * with that Activity's Context, so they must be released when it is destroyed. Repeated calls for
     * the same owner are ignored.
     */
    fun retainForOwnerContext(context: Context) {
        val owner = context.findLifecycleOwner() ?: return
        val lifecycle = owner.lifecycle
        if (ownerLifecycle === lifecycle) return
        ownerLifecycle = lifecycle
        lifecycle.addObserver(object : LifecycleEventObserver {
            override fun onStateChanged(source: LifecycleOwner, event: Lifecycle.Event) {
                if (event == Lifecycle.Event.ON_DESTROY) {
                    clear()
                }
            }
        })
    }

    private fun tearDown(view: AppWidgetHostView) {
        WidgetIdlePausers.current()?.unregister(view)
        detach(view)
        severRetainedCallbacks(view)
        // Unbind the widget id and release the inflated hierarchy so the provider's view tree does
        // not outlive the cache entry.
        view.setAppWidget(AppWidgetManager.INVALID_APPWIDGET_ID, null)
        (view as? ViewGroup)?.removeAllViews()
        view.tag = null
    }

    private fun severRetainedCallbacks(view: AppWidgetHostView) {
        if (view is ScrollAwareAppWidgetHostView) {
            // Both fields hold composition-scoped lambdas that transitively capture the ViewModel
            // and therefore every cache it owns.
            view.onLongPressListener = null
            view.touchBlocked = false
        }
    }

    private fun detach(view: AppWidgetHostView) {
        (view.parent as? ViewGroup)?.removeView(view)
    }

    companion object {
        /**
         * A home screen rarely shows more than a handful of widgets at once, and a cap keeps a
         * session of repeated widget add/remove cycles from accumulating view hierarchies.
         */
        const val MAX_CACHED_VIEWS = 64
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private tailrec fun Context.findLifecycleOwner(): LifecycleOwner? = when (this) {
    is LifecycleOwner -> this
    is ContextWrapper -> baseContext.findLifecycleOwner()
    else -> null
}
