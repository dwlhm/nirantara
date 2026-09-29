package com.velocity.launcher.ui.widget

import android.appwidget.AppWidgetHostView
import android.view.ViewGroup

class WidgetViewCache {
    private val views = mutableMapOf<Int, AppWidgetHostView>()
    val savedSnapshotWidgetIds = mutableSetOf<Int>()

    fun get(id: Int): AppWidgetHostView? = views[id]

    fun put(id: Int, view: AppWidgetHostView) {
        views[id] = view
    }

    fun remove(id: Int) {
        views.remove(id)
    }

    fun release(id: Int, view: AppWidgetHostView) {
        (view.parent as? ViewGroup)?.removeView(view)
        views[id] = view
    }
}