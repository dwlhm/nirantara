package com.velocity.launcher.ui.compose.components

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.util.SizeF
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.velocity.launcher.ui.widget.ScrollAwareAppWidgetHostView
import com.velocity.launcher.ui.widget.WidgetIdlePausers
import com.velocity.launcher.ui.widget.WidgetViewCache

private const val TAG = "WidgetHostContainer"

/**
 * Tells the provider the size its widget is actually drawn at. On Android 12+ the size goes in the
 * list of sizes responsive widgets pick a layout from; the older overload empties that list.
 */
private fun reportWidgetSize(hostView: AppWidgetHostView, widthDp: Int, heightDp: Int) {
    val size = widthDp to heightDp
    if (hostView.getTag(com.velocity.launcher.R.id.widget_reported_size) == size) return
    try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            hostView.updateAppWidgetSize(Bundle(), listOf(SizeF(widthDp.toFloat(), heightDp.toFloat())))
        } else {
            @Suppress("DEPRECATION")
            hostView.updateAppWidgetSize(Bundle(), widthDp, heightDp, widthDp, heightDp)
        }
        hostView.setTag(com.velocity.launcher.R.id.widget_reported_size, size)
    } catch (e: RuntimeException) {
        // The provider may be gone or its process dead; the next measure tries again.
        Log.w(TAG, "Could not report size for widget ${hostView.appWidgetId}", e)
    }
}

/**
 * Hosts one app widget at exactly [widthDp] x [heightDp], the size of its cells on the grid, and
 * reports that size to the provider.
 */
@Composable
fun WidgetHostContainer(
    appWidgetId: Int,
    appWidgetHost: AppWidgetHost,
    appWidgetManager: AppWidgetManager,
    widgetViewCache: WidgetViewCache,
    widthDp: Int,
    heightDp: Int,
    modifier: Modifier = Modifier,
    isEditing: Boolean = false,
    onLongPress: (() -> Unit)? = null
) {
    if (appWidgetId == -1) return

    val appWidgetInfo = remember(appWidgetId) {
        appWidgetManager.getAppWidgetInfo(appWidgetId)
    }

    if (appWidgetInfo == null) return

    val ownerContext = LocalContext.current
    LaunchedEffect(widgetViewCache, ownerContext) {
        // Cached host views hold this Activity's Context; drop them when it is destroyed.
        widgetViewCache.retainForOwnerContext(ownerContext)
    }

    Box(modifier = modifier.size(widthDp.dp, heightDp.dp)) {
        key(appWidgetId) {
            // Identifies this holder to the cache, so a late release from a parked row cannot
            // take the view away from the row that is showing it now.
            val owner = remember { Any() }
            AndroidView(
                modifier = Modifier.size(widthDp.dp, heightDp.dp),
                factory = { factoryContext: Context ->
                    val cached = widgetViewCache.get(appWidgetId)
                    if (cached != null && cached.appWidgetInfo?.provider != appWidgetInfo.provider) {
                        (cached.parent as? ViewGroup)?.removeView(cached)
                        widgetViewCache.remove(appWidgetId)
                    }
                    val hostView = widgetViewCache.get(appWidgetId) ?: appWidgetHost
                        .createView(factoryContext, appWidgetId, appWidgetInfo)
                        .also { created ->
                            created.layoutParams = FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            created.setAppWidget(appWidgetId, appWidgetInfo)
                            created.setPadding(0, 0, 0, 0)
                            widgetViewCache.put(appWidgetId, created)
                        }
                    widgetViewCache.claim(appWidgetId, owner)
                    (hostView.parent as? ViewGroup)?.removeView(hostView)
                    hostView.visibility = View.VISIBLE
                    if (hostView is ScrollAwareAppWidgetHostView) {
                        hostView.onLongPressListener = onLongPress
                        hostView.touchBlocked = isEditing
                    }
                    reportWidgetSize(hostView, widthDp, heightDp)
                    // Bound and measured: from here on the idle probe may watch this host view
                    // and the idle pauser may hide it.
                    WidgetIdlePausers.current()?.register(appWidgetId, hostView, appWidgetInfo.provider.packageName)
                    hostView
                },
                update = { hostView ->
                    WidgetIdlePausers.current()?.register(appWidgetId, hostView, appWidgetInfo.provider.packageName)
                    if (hostView is ScrollAwareAppWidgetHostView) {
                        hostView.touchBlocked = isEditing
                        hostView.onLongPressListener = onLongPress
                    }
                    reportWidgetSize(hostView, widthDp, heightDp)
                },
                onRelease = { hostView ->
                    widgetViewCache.release(appWidgetId, hostView, owner)
                }
            )
        }
    }
}
