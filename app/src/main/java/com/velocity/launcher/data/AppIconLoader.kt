package com.velocity.launcher.data

import android.content.Context
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.util.Log
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Process-wide owner of every rasterized launcher icon.
 *
 * Responsibilities:
 * - performs the LauncherApps / PackageManager Binder lookups and the drawable rasterization on
 *   [Dispatchers.IO], never on the caller's thread;
 * - collapses concurrent requests for the same cache key into a single decode, so a screen full of
 *   rows costs at most one decode per distinct key;
 * - bounds every cache by *bytes* rather than by entry count, so a device with 300 apps cannot grow
 *   the icon footprint past the configured budget;
 * - never returns a recycled bitmap to Compose.
 *
 * Drawables are deliberately not cached: an [android.graphics.drawable.AdaptiveIconDrawable] keeps
 * two layer bitmaps alive at full device density, which costs an order of magnitude more than the
 * small raster that is actually drawn. Caching only the raster means a row never re-decodes as long
 * as its raster survives eviction pressure.
 */
class AppIconLoader private constructor(context: Context) {

    private val context: Context = context.applicationContext ?: context

    /**
     * Guards every cache read/write. [LruCache] is not thread-safe and is touched both from the
     * main thread (cache-only peeks during composition) and from [Dispatchers.IO] (decode results).
     */
    private val lock = Any()

    private val appIconCache = byteBudgetedCache(APP_ICON_CACHE_BUDGET_BYTES)
    private val shortcutIconCache = byteBudgetedCache(SHORTCUT_ICON_CACHE_BUDGET_BYTES)

    private val inFlight = HashMap<String, Deferred<ImageBitmap?>>()

    private val _style = MutableStateFlow(IconStyle())

    /** The shape and theming every app and shortcut icon is drawn in (Pengaturan › Tampilan). */
    val style: StateFlow<IconStyle> = _style.asStateFlow()

    /** Draws icons in [style] from now on; icons in the old style stay cached under their own keys. */
    fun setStyle(style: IconStyle) {
        _style.value = style
    }

    private val _overrides = MutableStateFlow<Map<String, IconOverride>>(emptyMap())

    /** Icons the user picked for single apps, by [AppModel.appKey] (sheet › Ganti ikon). */
    val overrides: StateFlow<Map<String, IconOverride>> = _overrides.asStateFlow()

    fun setOverrides(overrides: Map<String, IconOverride>) {
        _overrides.value = overrides
    }

    private val packSource = IconPackSource(context)

    /** Recently loaded icon packs, bounded so mixed per-app overrides do not re-parse appfilter.xml. */
    private val loadedPacksLock = Any()
    private val loadedPacks = LruCache<String, LoadedIconPack>(ICON_PACK_CACHE_LIMIT)

    /** [packageName]'s icon pack, loaded once while in the cache. IO dispatcher only. */
    fun iconPack(packageName: String): LoadedIconPack? {
        synchronized(loadedPacksLock) { loadedPacks.get(packageName) }?.let { return it }
        return packSource.load(packageName)?.also { loaded ->
            synchronized(loadedPacksLock) { loadedPacks.put(packageName, loaded) }
        }
    }

    /** Installed ADW icon packs. IO dispatcher only. */
    fun installedIconPacks(): List<InstalledIconPack> = packSource.installed()

    /** One icon of [pack] as the picker shows it. */
    suspend fun loadPackIcon(pack: String, drawable: String, sizePx: Int): ImageBitmap? =
        loadDrawable("packicon#$pack#$drawable#$sizePx", sizePx, sizePx, IconScope.SHORTCUT) {
            iconPack(pack)?.drawable(drawable)
        }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /**
     * Cache-only read of an already rasterized app icon. Never performs IPC or rasterization, so it
     * is safe to call during composition as the initial value of an async load.
     */
    fun peekAppIcon(app: AppModel, sizePx: Int = APP_ICON_SIZE_PX): ImageBitmap? =
        peek(appIconKey(app, sizePx, _style.value, _overrides.value[app.appKey]), IconScope.APP)

    /** See [peekAppIcon]. */
    suspend fun loadAppIcon(app: AppModel, sizePx: Int = APP_ICON_SIZE_PX): ImageBitmap? {
        val style = _style.value
        val override = _overrides.value[app.appKey]
        return loadDrawable(appIconKey(app, sizePx, style, override), sizePx, sizePx, IconScope.APP) {
            if (style.isSystemDefault && override == null) getAppIconDrawable(app) else styledAppIcon(app, sizePx, style, override)
        }
    }

    /** Cache-only read of an already rasterized shortcut icon. See [peekAppIcon]. */
    fun peekShortcutIcon(shortcut: ShortcutInfo, sizePx: Int = SHORTCUT_ICON_SIZE_PX): ImageBitmap? =
        peek(shortcutIconKey(shortcut, sizePx, _style.value), IconScope.SHORTCUT)

    /** See [peekAppIcon]. */
    suspend fun loadShortcutIcon(shortcut: ShortcutInfo, sizePx: Int = SHORTCUT_ICON_SIZE_PX): ImageBitmap? {
        val style = _style.value
        return loadDrawable(shortcutIconKey(shortcut, sizePx, style), sizePx, sizePx, IconScope.SHORTCUT) {
            val icon = getShortcutIconDrawable(shortcut, badged = style.isSystemDefault)
            if (style.isSystemDefault || icon == null) icon else badged(IconRenderer.render(icon, sizePx, style), shortcut.userHandle)
        }
    }

    /**
     * [app]'s icon cut to [style]: drawn from the unbadged icon, whose adaptive layers the shape
     * needs, and badged afterwards, so a work app still carries the system's work badge.
     */
    private fun styledAppIcon(app: AppModel, sizePx: Int, style: IconStyle, override: IconOverride?): Drawable? {
        // An icon picked for this app, then the selected pack's icon for it. A pack's own icon is
        // drawn as its designer drew it; only an adaptive one takes the shape and theming.
        val chosen = override?.let { iconPack(it.pack)?.drawable(it.drawable) }
        val pack = style.iconPack?.let(::iconPack)
        val packIcon = chosen ?: pack?.filter?.iconFor(app.packageName, app.className)?.let(pack::drawable)
        if (packIcon != null) {
            val bitmap = if (packIcon is android.graphics.drawable.AdaptiveIconDrawable) IconRenderer.render(packIcon, sizePx, style)
            else packIcon.toBitmap(sizePx, sizePx)
            return badged(bitmap, app.userHandle)
        }
        val icon = getAppIconDrawable(app, badged = false) ?: return null
        if (pack != null && pack.filter.dressesOthers) {
            val dressed = IconRenderer.dress(
                icon,
                IconPacks.backFor(pack.filter, app.packageName)?.let(pack::drawable),
                pack.filter.mask?.let(pack::drawable),
                pack.filter.upon?.let(pack::drawable),
                pack.filter.scale,
                sizePx
            )
            return badged(dressed, app.userHandle)
        }
        return badged(IconRenderer.render(icon, sizePx, style), app.userHandle)
    }

    private fun badged(bitmap: Bitmap, user: android.os.UserHandle?): Drawable {
        val drawable = BitmapDrawable(context.resources, bitmap)
        if (user == null || user == android.os.Process.myUserHandle()) return drawable
        return try {
            context.packageManager.getUserBadgedIcon(drawable, user)
        } catch (e: Exception) {
            Log.w(TAG, "Work badge unavailable", e)
            drawable
        }
    }

    /** See [peekAppIcon]. */
    suspend fun loadPackageIcon(packageName: String, sizePx: Int): ImageBitmap? =
        loadDrawable(packageIconKey(packageName, sizePx), sizePx, sizePx, IconScope.APP) {
            try {
                context.packageManager.getApplicationIcon(packageName)
            } catch (e: Exception) {
                Log.w(TAG, "Application icon unavailable for $packageName", e)
                null
            }
        }

    /**
     * Rasterizes [drawableProvider] on [Dispatchers.IO], deduplicated by [key] and bounded by the
     * byte budget of [iconScope]'s cache.
     *
     * [widthPx] and [heightPx] are the exact raster dimensions unless [fitWithinCap] is true, in
     * which case they act as an upper bound and the drawable's intrinsic aspect ratio is preserved.
     * The provider runs on the loader's IO dispatcher, so the Binder lookup and the decode both stay
     * off the caller's thread.
     *
     * Returns null when the drawable cannot be produced or rasterized; callers render their
     * placeholder in that case.
     */
    suspend fun loadDrawable(
        key: String,
        widthPx: Int,
        heightPx: Int,
        iconScope: IconScope,
        fitWithinCap: Boolean = false,
        drawableProvider: () -> Drawable?
    ): ImageBitmap? {
        if (widthPx <= 0 || heightPx <= 0) {
            Log.w(TAG, "Rejecting icon decode '$key' with non-positive size ${widthPx}x$heightPx")
            return null
        }
        peek(key, iconScope)?.let { return it }

        val cache = cacheFor(iconScope)
        val deferred = synchronized(lock) {
            inFlight[key] ?: scope.async(start = CoroutineStart.LAZY) {
                val rasterized = rasterize(key, widthPx, heightPx, fitWithinCap, drawableProvider)
                if (rasterized != null) {
                    synchronized(lock) { cache.put(key, rasterized) }
                }
                rasterized
            }.also { inFlight[key] = it }
        }

        return try {
            deferred.await()
        } finally {
            synchronized(lock) {
                if (inFlight[key] === deferred) {
                    inFlight.remove(key)
                }
            }
        }
    }

    /**
     * Fetches the launcher icon drawable for [app]. Performs a LauncherApps Binder call, so it must
     * only be invoked from a background dispatcher.
     */
    fun getAppIconDrawable(app: AppModel, badged: Boolean = true): Drawable? {
        val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps
            ?: return null
        val infoList = try {
            launcherApps.getActivityList(app.packageName, app.userHandle)
        } catch (e: Exception) {
            Log.w(TAG, "Activity list unavailable for ${app.packageName}", e)
            null
        }
        val info = infoList?.firstOrNull { it.name == app.className } ?: infoList?.firstOrNull()
        return try {
            // Badged: a work app carries the system's own work badge, the one every launcher shows.
            if (badged) info?.getBadgedIcon(0) else info?.getIcon(0)
        } catch (e: Exception) {
            Log.w(TAG, "Icon unavailable for ${app.packageName}", e)
            null
        }
    }

    /**
     * Fetches the badged shortcut icon drawable for [shortcut]. Performs a LauncherApps Binder call,
     * so it must only be invoked from a background dispatcher.
     */
    fun getShortcutIconDrawable(shortcut: ShortcutInfo, badged: Boolean = true): Drawable? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N_MR1) return null
        val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps ?: return null
        val density = context.resources.displayMetrics.densityDpi
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                try {
                    if (badged) launcherApps.getShortcutBadgedIconDrawable(shortcut, density)
                    else launcherApps.getShortcutIconDrawable(shortcut, density)
                } catch (e: Exception) {
                    launcherApps.getShortcutIconDrawable(shortcut, density)
                }
            } else {
                launcherApps.getShortcutIconDrawable(shortcut, density)
            }
        } catch (e: SecurityException) {
            Log.w(TAG, "Shortcut host permission missing for ${shortcut.id}", e)
            null
        } catch (e: Exception) {
            Log.w(TAG, "Shortcut icon unavailable for ${shortcut.id}", e)
            null
        }
    }

    private fun cacheFor(iconScope: IconScope): LruCache<String, ImageBitmap> = when (iconScope) {
        IconScope.APP -> appIconCache
        IconScope.SHORTCUT -> shortcutIconCache
    }

    private fun peek(key: String, iconScope: IconScope): ImageBitmap? = synchronized(lock) {
        val cache = cacheFor(iconScope)
        val cached = cache.get(key) ?: return null
        if (isRenderable(cached)) {
            cached
        } else {
            // Never hand a recycled raster to Compose; drop it so the next load re-decodes.
            cache.remove(key)
            null
        }
    }

    private fun rasterize(
        key: String,
        widthPx: Int,
        heightPx: Int,
        fitWithinCap: Boolean,
        drawableProvider: () -> Drawable?
    ): ImageBitmap? {
        val drawable = try {
            drawableProvider()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Drawable lookup failed for '$key'", e)
            null
        } ?: return null

        val targetWidth: Int
        val targetHeight: Int
        if (fitWithinCap) {
            val intrinsicWidth = drawable.intrinsicWidth.takeIf { it > 0 } ?: widthPx
            val intrinsicHeight = drawable.intrinsicHeight.takeIf { it > 0 } ?: heightPx
            val scale = minOf(1f, minOf(widthPx, heightPx).toFloat() / max(intrinsicWidth, intrinsicHeight).toFloat())
            targetWidth = (intrinsicWidth * scale).roundToInt().coerceAtLeast(1)
            targetHeight = (intrinsicHeight * scale).roundToInt().coerceAtLeast(1)
        } else {
            targetWidth = widthPx
            targetHeight = heightPx
        }

        return try {
            drawable.toBitmap(targetWidth, targetHeight).asImageBitmap().takeIf { isRenderable(it) }
        } catch (e: Exception) {
            Log.w(TAG, "Rasterization failed for '$key' at ${targetWidth}x$targetHeight", e)
            null
        }
    }

    enum class IconScope {
        APP,
        SHORTCUT
    }

    companion object {
        private const val TAG = "AppIconLoader"

        /** Raster size used for launcher app icons. */
        const val APP_ICON_SIZE_PX = 128

        /** Raster size used for shortcut icons. */
        const val SHORTCUT_ICON_SIZE_PX = 96

        /** How many parsed ADW icon packs stay hot in memory at once. */
        private const val ICON_PACK_CACHE_LIMIT = 4

        /**
         * Byte budget for app, package and widget-preview rasters. A 128 px ARGB_8888 raster costs
         * 64 KiB, so this holds the 192 most recently used icons: more than the number of apps a
         * typical device has, while staying near one eighth of a 128 MiB heap.
         */
        private const val APP_ICON_CACHE_BUDGET_BYTES = 12L * 1024L * 1024L

        /**
         * Byte budget for shortcut rasters, deliberately separate from the app budget so opening a
         * shortcut sheet can never evict app icons. A 96 px ARGB_8888 raster costs 36 KiB, so this
         * holds ~113 shortcuts, far more than any app exposes.
         */
        private const val SHORTCUT_ICON_CACHE_BUDGET_BYTES = 4L * 1024L * 1024L

        @Volatile
        private var instance: AppIconLoader? = null

        /**
         * Returns the process-wide loader for [context]. The icon caches must be shared across
         * Activities and across every screen of the launcher, so they cannot be scoped to a
         * composition or to a single repository instance.
         */
        fun get(context: Context): AppIconLoader {
            instance?.let { return it }
            return synchronized(this) {
                instance ?: AppIconLoader(context).also { instance = it }
            }
        }

        private fun appIconKey(app: AppModel, sizePx: Int, style: IconStyle, override: IconOverride?): String =
            "${app.packageName}#${app.className}#${app.userHandle.hashCode()}#$sizePx#${style.token}#${override?.token ?: ""}"

        private fun shortcutIconKey(shortcut: ShortcutInfo, sizePx: Int, style: IconStyle): String {
            val userHash = shortcut.userHandle?.hashCode() ?: 0
            return "shortcut#${shortcut.`package`}#${shortcut.id}#${userHash}#$sizePx#${style.token}"
        }

        private fun packageIconKey(packageName: String, sizePx: Int): String =
            "package#$packageName#$sizePx"
    }
}

/** Fallback byte count per pixel for an ARGB_8888 raster. */
private const val BYTES_PER_PIXEL = 4

/**
 * Allocates a cache bounded by bytes rather than by entry count.
 *
 * [android.util.LruCache]'s own `SizeOf` constructor is hidden API, so the size function is supplied
 * by overriding [LruCache.sizeOf].
 */
private fun byteBudgetedCache(budgetBytes: Long): LruCache<String, ImageBitmap> =
    object : LruCache<String, ImageBitmap>(budgetBytes.coerceIn(1L, Int.MAX_VALUE.toLong()).toInt()) {
        override fun sizeOf(key: String, value: ImageBitmap): Int = byteSizeOf(value)
    }

/**
 * Reports the real heap footprint of a raster. [Bitmap.allocationByteCount] includes row padding and
 * any density bucket overhead; the width x height x 4 fallback covers rasters that are not backed by
 * an Android bitmap and configs whose allocation size is unavailable.
 */
private fun byteSizeOf(image: ImageBitmap): Int {
    val androidBitmap = androidBitmapOrNull(image)
    if (androidBitmap != null && !androidBitmap.isRecycled) {
        val allocation = runCatching { androidBitmap.allocationByteCount }.getOrNull() ?: 0
        if (allocation > 0) return allocation
        return estimatedByteSize(androidBitmap.width, androidBitmap.height)
    }
    return estimatedByteSize(image.width, image.height)
}

private fun estimatedByteSize(width: Int, height: Int): Int =
    (width.toLong() * height.toLong() * BYTES_PER_PIXEL)
        .coerceIn(1L, Int.MAX_VALUE.toLong())
        .toInt()

/** Unwraps the backing bitmap, returning null for rasters that are not [Bitmap] backed. */
private fun androidBitmapOrNull(image: ImageBitmap): Bitmap? =
    runCatching { image.asAndroidBitmap() }.getOrNull()

/** A raster is only safe to hand to Compose while its backing bitmap is still alive. */
private fun isRenderable(image: ImageBitmap): Boolean {
    val androidBitmap = androidBitmapOrNull(image) ?: return true
    return !androidBitmap.isRecycled
}
