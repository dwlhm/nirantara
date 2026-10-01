package com.velocity.launcher.ui.compose.components

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.velocity.launcher.data.WIDGET_ROW_HEIGHT_DP
import com.velocity.launcher.ui.widget.ScrollAwareAppWidgetHostView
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

    val resolvedHeightDp = customHeightDp?.takeIf { it > 0 }
        ?: (spanY * WIDGET_ROW_HEIGHT_DP).takeIf { it > 0 }
        ?: appWidgetInfo.minHeight.coerceAtLeast(MIN_WIDGET_FALLBACK_HEIGHT_DP)
    val heightModifier = Modifier.height(resolvedHeightDp.dp)

    var liveView by remember(appWidgetId) { mutableStateOf<AppWidgetHostView?>(null) }
    var editSnapshot by remember(appWidgetId) { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(appWidgetId, isEditing) {
        if (isEditing) {
            val view = liveView
            if (view != null && view.width > 0 && view.height > 0) {
                val captured = try {
                    Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888).also { bmp ->
                        view.draw(Canvas(bmp))
                    }
                } catch (e: Exception) {
                    null
                }
                if (captured != null) {
                    editSnapshot = captured.asImageBitmap()
                }
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(heightModifier),
        contentAlignment = Alignment.Center
    ) {
        if (isEditing) {
            val snapshot = editSnapshot
            if (snapshot != null) {
                Image(
                    bitmap = snapshot,
                    contentDescription = null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(heightModifier),
                    contentScale = ContentScale.FillBounds
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(heightModifier)
                )
            }
        } else {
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
                            if (hostView is ScrollAwareAppWidgetHostView) {
                                hostView.onLongPressListener = onLongPress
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
                                } catch (e: Exception) {}
                                hostView.tag = currentDims
                            }
                            liveView = hostView
                            hostView
                        } catch (e: Exception) {
                            AppWidgetHostView(factoryContext)
                        }
                    },
                    update = { hostView ->
                        liveView = hostView
                        try {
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
                                } catch (e: Exception) {}
                                hostView.tag = currentDims
                            }
                        } catch (e: Exception) {}
                    },
                    onRelease = { hostView ->
                        widgetViewCache.release(appWidgetId, hostView)
                    }
                )
            }
        }
    }
}