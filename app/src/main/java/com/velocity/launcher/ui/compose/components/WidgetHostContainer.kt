package com.velocity.launcher.ui.compose.components

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.velocity.launcher.data.WIDGET_ROW_HEIGHT_DP
import com.velocity.launcher.ui.widget.ScrollAwareAppWidgetHostView
import com.velocity.launcher.ui.widget.WidgetIdlePausers
import com.velocity.launcher.ui.widget.WidgetViewCache

private const val MIN_WIDGET_FALLBACK_HEIGHT_DP = 80

@Composable
fun WidgetHostContainer(
    appWidgetId: Int,
    appWidgetHost: AppWidgetHost,
    appWidgetManager: AppWidgetManager,
    widgetViewCache: WidgetViewCache,
    span: Int = 8,
    spanY: Int = 0,
    customHeightDp: Int? = null,
    isEditing: Boolean = false,
    onLongPress: (() -> Unit)? = null,
    modifier: Modifier = Modifier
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

    val resolvedHeightDp = customHeightDp?.takeIf { it > 0 }
        ?: (spanY * WIDGET_ROW_HEIGHT_DP).takeIf { it > 0 }
        ?: appWidgetInfo.minHeight.coerceAtLeast(MIN_WIDGET_FALLBACK_HEIGHT_DP)
    val heightModifier = Modifier.height(resolvedHeightDp.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(heightModifier),
        contentAlignment = Alignment.Center
    ) {
        key(appWidgetId) {
            AndroidView(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(heightModifier),
                factory = { factoryContext: Context ->
                    try {
                        val cached = widgetViewCache.get(appWidgetId)
                        val isStale = cached != null && cached.appWidgetInfo?.provider != appWidgetInfo.provider
                        if (isStale) {
                            (cached?.parent as? ViewGroup)?.removeView(cached)
                            widgetViewCache.remove(appWidgetId)
                        }
                        val hostView = widgetViewCache.get(appWidgetId) ?: run {
                            appWidgetHost.createView(factoryContext, appWidgetId, appWidgetInfo).also { created ->
                                created.layoutParams = FrameLayout.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                                created.setAppWidget(appWidgetId, appWidgetInfo)
                                created.setPadding(0, 0, 0, 0)
                                widgetViewCache.put(appWidgetId, created)
                            }
                        }
                        (hostView.parent as? ViewGroup)?.removeView(hostView)
                        hostView.visibility = View.VISIBLE
                        if (hostView is ScrollAwareAppWidgetHostView) {
                            hostView.onLongPressListener = onLongPress
                        }
                        if (hostView is ScrollAwareAppWidgetHostView) {
                            hostView.touchBlocked = isEditing
                        }
                        val density = factoryContext.resources.displayMetrics.density
                        val screenWidthPx = factoryContext.resources.displayMetrics.widthPixels
                        val totalWidthDp = (screenWidthPx / density - 32f).coerceAtLeast(100f)
                        val widthDp = ((totalWidthDp * (span / 8.0f)).toInt()).coerceAtLeast(80)
                        val heightDp = resolvedHeightDp
                        val currentDims = (widthDp to heightDp)
                        if (hostView.tag != currentDims) {
                            val options = android.os.Bundle().apply {
                                putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, widthDp)
                                putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, widthDp)
                                putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, heightDp)
                                putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, heightDp)
                            }
                            try {
                                hostView.updateAppWidgetSize(options, widthDp, heightDp, widthDp, heightDp)
                                appWidgetManager.updateAppWidgetOptions(appWidgetId, options)
                            } catch (e: Exception) {
                            }
                            hostView.tag = currentDims
                        }
                        // Bound and measured: from here on the idle probe may watch this host view
                        // and the idle pauser may hide it.
                        WidgetIdlePausers.current()?.register(
                            appWidgetId,
                            hostView,
                            appWidgetInfo.provider.packageName
                        )
                        hostView
                    } catch (e: Exception) {
                        AppWidgetHostView(factoryContext)
                    }
                },
                update = { hostView ->
                    try {
                        WidgetIdlePausers.current()?.register(
                            appWidgetId,
                            hostView,
                            appWidgetInfo.provider.packageName
                        )
                        if (hostView is ScrollAwareAppWidgetHostView) {
                            hostView.touchBlocked = isEditing
                        }
                        if (hostView is ScrollAwareAppWidgetHostView) {
                            hostView.onLongPressListener = onLongPress
                        }
                        val density = hostView.context.resources.displayMetrics.density
                        val screenWidthPx = hostView.context.resources.displayMetrics.widthPixels
                        val totalWidthDp = (screenWidthPx / density - 32f).coerceAtLeast(100f)
                        val widthDp = ((totalWidthDp * (span / 8.0f)).toInt()).coerceAtLeast(80)
                        val heightDp = resolvedHeightDp
                        val currentDims = (widthDp to heightDp)
                        if (hostView.tag != currentDims) {
                            val options = android.os.Bundle().apply {
                                putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, widthDp)
                                putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, widthDp)
                                putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, heightDp)
                                putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, heightDp)
                            }
                            try {
                                hostView.updateAppWidgetSize(options, widthDp, heightDp, widthDp, heightDp)
                                appWidgetManager.updateAppWidgetOptions(appWidgetId, options)
                            } catch (e: Exception) {
                            }
                            hostView.tag = currentDims
                        }
                    } catch (e: Exception) {
                    }
                },
                onRelease = { hostView ->
                    widgetViewCache.release(appWidgetId, hostView)
                }
            )
        }
    }
}
