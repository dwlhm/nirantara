package com.velocity.launcher.ui.compose.components

import android.appwidget.AppWidgetProviderInfo
import android.content.pm.ShortcutInfo
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import com.velocity.launcher.data.AppIconLoader
import com.velocity.launcher.data.AppModel
import kotlin.math.max

/**
 * Compose bindings for [AppIconLoader].
 *
 * Every helper returns the cached raster immediately when one exists and otherwise emits `null`
 * while the load runs on `Dispatchers.IO`, so the caller renders its placeholder for one frame
 * instead of decoding inside composition. The injected `cachedIcon` accessor is a cache-only read;
 * it exists purely to avoid a placeholder flash for already loaded icons.
 */

/** Remembers the loader for the current composition. */
@Composable
fun rememberAppIconLoader(): AppIconLoader {
    val context = LocalContext.current
    return remember(context) { AppIconLoader.get(context) }
}

/** Loads the launcher icon of [app] asynchronously. */
@Composable
fun rememberAppIconBitmap(
    app: AppModel,
    cachedIcon: ImageBitmap? = null,
    sizePx: Int = AppIconLoader.APP_ICON_SIZE_PX
): ImageBitmap? {
    val loader = rememberAppIconLoader()
    // A new icon style (shape, theming, pack) or a picked icon loads the icon again.
    val style by loader.style.collectAsState()
    val override = loader.overrides.collectAsState().value[app.appKey]
    return produceState(initialValue = cachedIcon, app, sizePx, loader, style, override) {
        // Assign first: when the row is recycled the previous app's raster must not survive a frame.
        value = cachedIcon
        if (cachedIcon == null) {
            value = loader.loadAppIcon(app, sizePx)
        }
    }.value
}

/** Loads the launcher icon of [shortcut] asynchronously. */
@Composable
fun rememberShortcutIconBitmap(
    shortcut: ShortcutInfo,
    cachedIcon: ImageBitmap? = null,
    sizePx: Int = AppIconLoader.SHORTCUT_ICON_SIZE_PX
): ImageBitmap? {
    val loader = rememberAppIconLoader()
    val style by loader.style.collectAsState()
    return produceState(initialValue = cachedIcon, shortcut.id, shortcut.`package`, sizePx, loader, style) {
        value = cachedIcon
        if (cachedIcon == null) {
            value = loader.loadShortcutIcon(shortcut, sizePx)
        }
    }.value
}

/**
 * Loads the installed-package application icon of [packageName] asynchronously. Used by the widget
 * picker, whose group headers previously rasterized one PackageManager icon per provider package
 * inside composition.
 */
@Composable
fun rememberPackageIconBitmap(packageName: String, sizePx: Int): ImageBitmap? {
    val loader = rememberAppIconLoader()
    return produceState<ImageBitmap?>(initialValue = null, packageName, sizePx, loader) {
        value = null
        value = loader.loadPackageIcon(packageName, sizePx)
    }.value
}

/**
 * Loads the provider preview of [providerInfo] asynchronously, rasterized so that neither dimension
 * exceeds [maxPx]. Provider preview assets are commonly several hundred pixels wide; decoding them
 * at intrinsic size retained roughly a megabyte per visible row.
 */
@Composable
fun rememberWidgetPreviewBitmap(providerInfo: AppWidgetProviderInfo, maxPx: Int): ImageBitmap? {
    val context = LocalContext.current
    val loader = rememberAppIconLoader()
    val maxDimension = max(1, maxPx)
    val previewKey = remember(providerInfo.provider, maxDimension) {
        "widgetPreview#${providerInfo.provider.flattenToString()}#$maxDimension"
    }
    return produceState<ImageBitmap?>(initialValue = null, previewKey, loader) {
        value = null
        value = loader.loadDrawable(
            key = previewKey,
            widthPx = maxDimension,
            heightPx = maxDimension,
            iconScope = AppIconLoader.IconScope.APP,
            fitWithinCap = true
        ) {
            try {
                providerInfo.loadPreviewImage(context, 0) ?: providerInfo.loadIcon(context, 0)
            } catch (e: Exception) {
                Log.w(TAG, "Provider preview unavailable for ${providerInfo.provider}", e)
                null
            }
        }
    }.value
}

private const val TAG = "AppIconBitmap"