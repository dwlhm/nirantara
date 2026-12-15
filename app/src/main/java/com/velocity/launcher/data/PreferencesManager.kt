package com.velocity.launcher.data

import android.content.Context
import android.content.SharedPreferences
import com.velocity.launcher.ui.widget.CellRect
import com.velocity.launcher.ui.widget.WidgetGrid2D
import java.util.concurrent.atomic.AtomicLong

enum class ScrollbarPosition {
    RIGHT,
    LEFT,
    BOTH
}

enum class ScrollbarVerticalAlignment {
    BOTTOM,
    CENTER,
    TOP
}

enum class BackgroundType {
    WALLPAPER,
    SOLID
}

enum class ColorTone {
    ADAPTIVE,
    DARK,
    LIGHT,
    SYSTEM
}

enum class SolidColorPreset(val displayName: String, val defaultBgColor: Int, val defaultAccentColor: Int) {
    AMOLED_BLACK("AMOLED Black", 0xFF000000.toInt(), 0xFF818CF8.toInt()),
    DEEP_CHARCOAL("Deep Charcoal", 0xFF121212.toInt(), 0xFF60A5FA.toInt()),
    MIDNIGHT_SLATE("Midnight Slate", 0xFF1E1E2E.toInt(), 0xFF38BDF8.toInt()),
    CLEAN_LIGHT("Clean Light", 0xFFF8F9FA.toInt(), 0xFF4F46E5.toInt()),
    CUSTOM("Kustom", 0xFF000000.toInt(), 0xFF818CF8.toInt());

    val title: String get() = displayName
}

enum class TopSpacingMode {
    NORMAL,
    LARGE,
    COMPACT,
    NONE
}

enum class WebSearchEngine(val queryUrl: String?) {
    SYSTEM(null),
    GOOGLE("https://www.google.com/search?q=%s"),
    DUCKDUCKGO("https://duckduckgo.com/?q=%s"),
    STARTPAGE("https://www.startpage.com/sp/search?query=%s"),
    KAGI("https://kagi.com/search?q=%s")
}

const val WIDGET_ROW_HEIGHT_DP = 70

/**
 * One widget's measured cost, persisted so the expensive probe runs at most once per widget.
 *
 * The metrics are kept alongside the verdict because a widget that was judged affordable when it was
 * first hosted is not guaranteed to stay that way, and the idle upgrade monitor needs a record to
 * amend rather than a bare flag.
 */
data class WidgetPerfRecord(
    val appWidgetId: Int,
    val providerPackage: String,
    val isHog: Boolean,
    val redrawRateHz: Float,
    val avgCostMs: Float,
    val overBudgetRatio: Float,
    val sampleCount: Int,
    val refreshPeriodMs: Float,
    val probedAtMs: Long
)

/**
 * Reads and writes the persisted form of a [WidgetPerfRecord].
 *
 * The cost a record carries is a measurement, not a property of the widget, and the way it is
 * measured has changed at least once: a record written before the cost was measured inside the host
 * view reports a cost near zero for widgets that were, in truth, dropping every frame. Trusting one
 * of those records would freeze the wrong verdict for as long as the widget stayed hosted, and the
 * probe would never run again to correct it.
 *
 * So the schema version is part of the blob rather than a property of the record, and a record that
 * does not carry the current version is read back as if it were absent. "Absent" is already a state
 * the rest of the app understands: the widget is re-probed instead of trusted. The version lives in
 * the encoding only, which is why it is not a field of [WidgetPerfRecord] - an in-memory record
 * either came from this codec or from a live probe, and both are current by definition.
 */
object WidgetPerfRecordCodec {

    /**
     * Bumped whenever the meaning of the stored numbers changes.
     *
     * 1 is the unversioned layout: seven numeric fields followed by the provider package.
     */
    const val SCHEMA_VERSION = 2

    /** Separator for the record blob, shared with the key layout below. */
    private const val SEPARATOR = '|'

    /** version, hog, rate, cost, ratio, samples, refresh period, timestamp, provider package. */
    private const val FIELD_COUNT = 9

    /** The provider package is last, so a package name cannot shift the numbers around. */
    private const val PROVIDER_PACKAGE_INDEX = FIELD_COUNT - 1

    fun encode(record: WidgetPerfRecord): String = listOf(
        SCHEMA_VERSION.toString(),
        if (record.isHog) "1" else "0",
        record.redrawRateHz.toString(),
        record.avgCostMs.toString(),
        record.overBudgetRatio.toString(),
        record.sampleCount.toString(),
        record.refreshPeriodMs.toString(),
        record.probedAtMs.toString(),
        record.providerPackage
    ).joinToString(SEPARATOR.toString())

    /** Returns null for anything this codec cannot vouch for, including an older schema. */
    fun decode(widgetId: Int, raw: String): WidgetPerfRecord? {
        val parts = raw.split(SEPARATOR)
        if (parts.size < FIELD_COUNT) return null
        if (parts[0].trim().toIntOrNull() != SCHEMA_VERSION) return null
        return WidgetPerfRecord(
            appWidgetId = widgetId,
            providerPackage = parts.drop(PROVIDER_PACKAGE_INDEX).joinToString(SEPARATOR.toString()),
            isHog = parts[1].trim() == "1",
            redrawRateHz = parts[2].toFloatOrNull() ?: 0f,
            avgCostMs = parts[3].toFloatOrNull() ?: 0f,
            overBudgetRatio = parts[4].toFloatOrNull() ?: 0f,
            sampleCount = parts[5].toIntOrNull() ?: 0,
            refreshPeriodMs = parts[6].toFloatOrNull() ?: 0f,
            probedAtMs = parts[7].toLongOrNull() ?: 0L
        )
    }
}

/** Everything stored about one widget id, so that removing it can be undone exactly. */
data class WidgetPrefsSnapshot(
    val id: Int,
    /** Position in the top grid's order, or null when the widget is not there. */
    val topIndex: Int?,
    /** The app the widget is attached to in the list, and its position among that app's widgets. */
    val popupOwner: String?,
    val popupIndex: Int?,
    val cell: CellRect?,
    val span: Int?,
    /** The space whose top grid held it ([topIndex] is a position there). */
    val topSpaceId: String = Spaces.BIASA_ID,
    val height: Int?,
    val placement: WidgetGridPlacement?
)

data class WidgetGridPlacement(
    val row: Int = 0,
    val startCol: Int = 0,
    val spanX: Int = 8,
    val spanY: Int = 0
)

class PreferencesManager(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    // ---------------------------------------------------------------------------
    // Parsed views of the composite blobs.
    //
    // Every lookup below used to re-parse a whole blob just to read one key, and those lookups run
    // on the main thread from UI callbacks. Each blob is therefore parsed once and kept until a
    // writer bumps the generation.
    //
    // The caches are per instance because each instance may wrap a different SharedPreferences
    // (tests do exactly that), while the generation is process wide: this app runs in a single
    // process and every write goes through this class, so a write from one instance must not be
    // served from another instance's cache. `apply()` updates the in-memory map before it returns,
    // so bumping the generation right after it is enough.
    // ---------------------------------------------------------------------------
    @Volatile
    private var cachedPopupWidgets: Pair<Long, Map<String, List<Int>>>? = null

    @Volatile
    private var cachedSearchHistory: Pair<Long, List<String>>? = null

    @Volatile
    private var cachedSearchLaunchCounts: Pair<Long, Map<String, Int>>? = null

    /**
     * `SharedPreferences.getAll()` copies the entire preferences map, so the set of stored widget
     * ids is memoized for the same reason as the blobs above.
     */
    @Volatile
    private var cachedStoredWidgetIds: Pair<Long, Set<Int>>? = null

    companion object {
        private const val PREFS_NAME = "nirantara_launcher_prefs"
        private const val KEY_FAVORITE_APPS = "favorite_apps"
        private const val KEY_HIDDEN_APPS = "hidden_apps"
        private const val KEY_BACKGROUND_TYPE = "background_type"
        private const val KEY_COLOR_TONE = "color_tone"
        /** Read only, as a fallback: installs from before background type and colour tone stored their theme here. */
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_SCROLLBAR_POSITION = "scrollbar_position"
        private const val KEY_SCROLLBAR_VERTICAL_ALIGNMENT = "scrollbar_vertical_alignment"
        private const val KEY_HAPTIC_FEEDBACK = "haptic_feedback"
        private const val KEY_TOP_SPACING_MODE = "top_spacing_mode"
        private const val KEY_TOP_WIDGET_ID = "top_widget_id"
        private const val KEY_TOP_WIDGET_IDS = "top_widget_ids"
        private const val KEY_WIDGET_CUSTOM_SPAN_PREFIX = "widget_span_"
        private const val KEY_POPUP_WIDGETS = "popup_widgets"
        private const val KEY_PENDING_WIDGET_ADD = "pending_widget_add"
        private const val KEY_PINNED_SHORTCUTS = "pinned_shortcuts"
        private const val KEY_CUSTOM_LABELS = "custom_labels"
        private const val KEY_BADGE_MUTED_APPS = "badge_muted_apps"
        private const val KEY_FOLDERS = "folders"
        private const val KEY_SPACES = "spaces"
        private const val KEY_ICON_SHAPE = "icon_shape"
        private const val KEY_THEMED_ICONS = "themed_icons"
        private const val KEY_HIDE_APP_ICONS = "hide_app_icons"
        private const val KEY_ICON_PACK = "icon_pack"
        private const val KEY_ICON_OVERRIDES = "icon_overrides"
        private const val KEY_ACTIVE_SPACE = "active_space"
        /** Favourites and hidden items of a space other than Biasa, which keeps the keys from before spaces. */
        private const val KEY_SPACE_FAVORITES_PREFIX = "space_favorites_"
        private const val KEY_SPACE_HIDDEN_PREFIX = "space_hidden_"
        private const val KEY_SPACE_TOP_WIDGET_IDS_PREFIX = "space_top_widget_ids_"
        private const val KEY_GESTURE_SWIPE_DOWN = "gesture_swipe_down_notifications"
        private const val KEY_GESTURE_DOUBLE_TAP_LOCK = "gesture_double_tap_lock"
        private const val KEY_SEARCH_HISTORY = "search_history"
        private const val KEY_SEARCH_LAUNCH_COUNTS = "search_launch_counts"
        private const val KEY_CUSTOM_WALLPAPER_PATH = "custom_wallpaper_path"
        private const val KEY_ADAPTIVE_ACCENT_COLOR = "adaptive_accent_color"
        private const val KEY_SOLID_COLOR_PRESET = "solid_color_preset"
        private const val KEY_SOLID_BACKGROUND_COLOR = "solid_background_color"
        private const val KEY_SOLID_ACCENT_COLOR = "solid_accent_color"
        private const val KEY_WALLPAPER_FILTER_OPACITY = "wallpaper_filter_opacity"
        private const val KEY_WALLPAPER_FILTER_COLOR = "wallpaper_filter_color"
        private const val KEY_WIDGET_CUSTOM_HEIGHT_PREFIX = "widget_height_"
        private const val KEY_WIDGET_GRID_PREFIX = "widget_grid_"
        private const val KEY_WIDGET_CELL_PREFIX = "widget_cell_"

        /**
         * A verdict is one key per widget id rather than one key per field, so a sweep can drop a
         * stale widget with a single remove. The value is a [WidgetPerfRecordCodec] blob.
         */
        private const val KEY_WIDGET_PERF_PREFIX = "widget_perf_"

        private const val KEY_ALLOW_WIDGET_RESIZE_BELOW_MIN = "allow_widget_resize_below_min"

        /** How many recent queries are retained in the search history blob. */
        private const val SEARCH_HISTORY_LIMIT = 15

        /** Bumped by every writer that can change one of the composite blobs above. */
        private val blobWriteGeneration = AtomicLong(0L)
        private const val KEY_FORCED_MONOCHROME = "forced_monochrome"
        private const val KEY_WEB_SEARCH_ENGINE = "web_search_engine"
        private const val KEY_FAVORITE_ORDER_PREFIX = "favorite_order_"
        private const val KEY_LOCK_HIDDEN_APPS = "lock_hidden_apps"
        private const val KEY_LOCKED_APPS = "locked_apps"
    }

    /** Marks every memoized blob as stale. Must be called after any write that changes one. */
    private fun onBlobWrite() {
        blobWriteGeneration.incrementAndGet()
    }

    /** Returns [cached] when it was parsed after the most recent write, otherwise null. */
    private fun <T> ifCurrent(cached: Pair<Long, T>?): T? =
        cached?.takeIf { it.first == blobWriteGeneration.get() }?.second

    /**
     * Memoizes [value] against [generation], which the caller must read before it reads storage.
     * Reading it afterwards would let a write that lands in between stamp the old value as current.
     */
    private fun <T> rememberBlob(generation: Long, value: T): Pair<Long, T> =
        generation to value

    // Scrollbar Position
    var scrollbarPosition: ScrollbarPosition
        get() {
            val name = prefs.getString(KEY_SCROLLBAR_POSITION, ScrollbarPosition.RIGHT.name)
            return try {
                ScrollbarPosition.valueOf(name ?: ScrollbarPosition.RIGHT.name)
            } catch (e: Exception) {
                ScrollbarPosition.RIGHT
            }
        }
        set(value) {
            prefs.edit().putString(KEY_SCROLLBAR_POSITION, value.name).apply()
        }

    // Scrollbar Vertical Alignment
    var scrollbarVerticalAlignment: ScrollbarVerticalAlignment
        get() {
            val name = prefs.getString(KEY_SCROLLBAR_VERTICAL_ALIGNMENT, ScrollbarVerticalAlignment.BOTTOM.name)
            return try {
                ScrollbarVerticalAlignment.valueOf(name ?: ScrollbarVerticalAlignment.BOTTOM.name)
            } catch (e: Exception) {
                ScrollbarVerticalAlignment.BOTTOM
            }
        }
        set(value) {
            prefs.edit().putString(KEY_SCROLLBAR_VERTICAL_ALIGNMENT, value.name).apply()
        }

    // Background Type
    var backgroundType: BackgroundType
        get() {
            if (prefs.contains(KEY_BACKGROUND_TYPE)) {
                val name = prefs.getString(KEY_BACKGROUND_TYPE, BackgroundType.WALLPAPER.name)
                return try {
                    BackgroundType.valueOf(name ?: BackgroundType.WALLPAPER.name)
                } catch (e: Exception) {
                    BackgroundType.WALLPAPER
                }
            }
            // Compatibility fallback from legacy KEY_THEME_MODE
            val legacyTheme = prefs.getString(KEY_THEME_MODE, null)
            return if (legacyTheme == "SOLID_COLOR" || legacyTheme == "AMOLED_BLACK") {
                BackgroundType.SOLID
            } else {
                BackgroundType.WALLPAPER
            }
        }
        set(value) {
            prefs.edit().putString(KEY_BACKGROUND_TYPE, value.name).apply()
        }

    // Color Tone
    var colorTone: ColorTone
        get() {
            if (prefs.contains(KEY_COLOR_TONE)) {
                val name = prefs.getString(KEY_COLOR_TONE, ColorTone.ADAPTIVE.name)
                return try {
                    ColorTone.valueOf(name ?: ColorTone.ADAPTIVE.name)
                } catch (e: Exception) {
                    ColorTone.ADAPTIVE
                }
            }
            // Compatibility fallback from legacy KEY_THEME_MODE
            val legacyTheme = prefs.getString(KEY_THEME_MODE, null)
            return when (legacyTheme) {
                "DARK" -> ColorTone.DARK
                "LIGHT" -> ColorTone.LIGHT
                "SYSTEM" -> ColorTone.SYSTEM
                else -> ColorTone.ADAPTIVE
            }
        }
        set(value) {
            prefs.edit().putString(KEY_COLOR_TONE, value.name).apply()
        }

    // Custom Wallpaper Path
    var customWallpaperPath: String?
        get() = prefs.getString(KEY_CUSTOM_WALLPAPER_PATH, null)
        set(value) {
            if (value != null) {
                prefs.edit().putString(KEY_CUSTOM_WALLPAPER_PATH, value).apply()
            } else {
                prefs.edit().remove(KEY_CUSTOM_WALLPAPER_PATH).apply()
            }
        }

    // Adaptive Accent Color
    var adaptiveAccentColor: Int?
        get() = if (prefs.contains(KEY_ADAPTIVE_ACCENT_COLOR)) prefs.getInt(KEY_ADAPTIVE_ACCENT_COLOR, 0) else null
        set(value) {
            if (value != null) {
                prefs.edit().putInt(KEY_ADAPTIVE_ACCENT_COLOR, value).apply()
            } else {
                prefs.edit().remove(KEY_ADAPTIVE_ACCENT_COLOR).apply()
            }
        }

    // Solid Color Preset
    var solidColorPreset: SolidColorPreset
        get() {
            val name = prefs.getString(KEY_SOLID_COLOR_PRESET, SolidColorPreset.AMOLED_BLACK.name)
            return try {
                SolidColorPreset.valueOf(name ?: SolidColorPreset.AMOLED_BLACK.name)
            } catch (e: Exception) {
                SolidColorPreset.AMOLED_BLACK
            }
        }
        set(value) {
            prefs.edit().putString(KEY_SOLID_COLOR_PRESET, value.name).apply()
        }

    // Solid Background Color
    var solidBackgroundColor: Int
        get() = prefs.getInt(KEY_SOLID_BACKGROUND_COLOR, 0xFF000000.toInt())
        set(value) {
            prefs.edit().putInt(KEY_SOLID_BACKGROUND_COLOR, value).apply()
        }

    // Solid Accent Color
    var solidAccentColor: Int
        get() = prefs.getInt(KEY_SOLID_ACCENT_COLOR, 0xFF5CC9BC.toInt()) // Arus accent until one is chosen
        set(value) {
            prefs.edit().putInt(KEY_SOLID_ACCENT_COLOR, value).apply()
        }

    // Wallpaper Filter Layer
    var wallpaperFilterOpacity: Float
        get() = prefs.getFloat(KEY_WALLPAPER_FILTER_OPACITY, 0.40f)
        set(value) {
            prefs.edit().putFloat(KEY_WALLPAPER_FILTER_OPACITY, value.coerceIn(0f, 1f)).apply()
        }

    var wallpaperFilterColor: Int
        get() = prefs.getInt(KEY_WALLPAPER_FILTER_COLOR, 0xFF000000.toInt())
        set(value) {
            prefs.edit().putInt(KEY_WALLPAPER_FILTER_COLOR, value).apply()
        }

    // Helper methods for Wallpaper & Colors
    fun setCustomWallpaper(path: String, accentColor: Int? = null) {
        val editor = prefs.edit().putString(KEY_CUSTOM_WALLPAPER_PATH, path)
        if (accentColor != null) {
            editor.putInt(KEY_ADAPTIVE_ACCENT_COLOR, accentColor)
        }
        editor.apply()
    }

    fun clearCustomWallpaper() {
        prefs.edit()
            .remove(KEY_CUSTOM_WALLPAPER_PATH)
            .remove(KEY_ADAPTIVE_ACCENT_COLOR)
            .apply()
    }

    // Haptic Feedback
    var hapticFeedbackEnabled: Boolean
        get() = prefs.getBoolean(KEY_HAPTIC_FEEDBACK, true)
        set(value) {
            prefs.edit().putBoolean(KEY_HAPTIC_FEEDBACK, value).apply()
        }

    /** The shape app icons are cut to; an unknown stored name reads as the system's own. */
    var iconShape: IconShape
        get() = prefs.getString(KEY_ICON_SHAPE, null)?.let { name -> IconShape.entries.firstOrNull { it.name == name } } ?: IconShape.SYSTEM
        set(value) {
            prefs.edit().putString(KEY_ICON_SHAPE, value.name).apply()
        }

    /** Icons drawn from their monochrome layer in the accent colour (Pixel's themed icons). */
    var themedIcons: Boolean
        get() = prefs.getBoolean(KEY_THEMED_ICONS, false)
        set(value) {
            prefs.edit().putBoolean(KEY_THEMED_ICONS, value).apply()
        }

    /** Package of the ADW icon pack app icons come from; null for the apps' own icons. */
    var iconPack: String?
        get() = prefs.getString(KEY_ICON_PACK, null)
        set(value) {
            if (value == null) prefs.edit().remove(KEY_ICON_PACK).apply() else prefs.edit().putString(KEY_ICON_PACK, value).apply()
        }

    /** Icons picked by hand, by app key token. Stored as `<app key>=<pack>|<drawable>`. */
    var iconOverrides: Map<String, IconOverride>
        get() = stringSet(KEY_ICON_OVERRIDES).mapNotNull { entry ->
            val key = entry.substringBeforeLast("=", "")
            IconOverride.parse(entry.substringAfterLast("=")).takeIf { key.isNotEmpty() }?.let { key to it }
        }.toMap()
        set(value) {
            prefs.edit().putStringSet(KEY_ICON_OVERRIDES, value.map { (key, icon) -> "$key=${icon.token}" }.toSet()).apply()
        }

    /** The home list shows labels only; search and sheets keep their icons. */
    var hideAppIcons: Boolean
        get() = prefs.getBoolean(KEY_HIDE_APP_ICONS, false)
        set(value) {
            prefs.edit().putBoolean(KEY_HIDE_APP_ICONS, value).apply()
        }

    /** Monochrome-tint apps that ship no adaptive monochrome layer when themed icons are on. */
    var forcedMonochrome: Boolean
        get() = prefs.getBoolean(KEY_FORCED_MONOCHROME, false)
        set(value) {
            prefs.edit().putBoolean(KEY_FORCED_MONOCHROME, value).apply()
        }

    var webSearchEngine: WebSearchEngine
        get() {
            val name = prefs.getString(KEY_WEB_SEARCH_ENGINE, WebSearchEngine.SYSTEM.name)
            return runCatching { WebSearchEngine.valueOf(name ?: WebSearchEngine.SYSTEM.name) }
                .getOrDefault(WebSearchEngine.SYSTEM)
        }
        set(value) {
            prefs.edit().putString(KEY_WEB_SEARCH_ENGINE, value.name).apply()
        }

    var lockHiddenApps: Boolean
        get() = prefs.getBoolean(KEY_LOCK_HIDDEN_APPS, false)
        set(value) {
            prefs.edit().putBoolean(KEY_LOCK_HIDDEN_APPS, value).apply()
        }

    var lockedApps: Set<String>
        get() = stringSet(KEY_LOCKED_APPS)
        set(value) {
            prefs.edit().putStringSet(KEY_LOCKED_APPS, value).apply()
        }

    fun toggleLockedApp(appKey: String): Boolean {
        val current = lockedApps.toMutableSet()
        val nowLocked = if (current.contains(appKey)) {
            current.remove(appKey)
            false
        } else {
            current.add(appKey)
            true
        }
        lockedApps = current
        return nowLocked
    }

    fun replaceIconOverrides(overrides: Map<String, IconOverride>) {
        iconOverrides = overrides
    }

    fun replaceCustomLabels(labels: Map<String, String>) {
        customLabels = labels
    }

    var allowWidgetResizeBelowMin: Boolean
        get() = prefs.getBoolean(KEY_ALLOW_WIDGET_RESIZE_BELOW_MIN, false)
        set(value) { prefs.edit().putBoolean(KEY_ALLOW_WIDGET_RESIZE_BELOW_MIN, value).apply() }

    // Top Reachability Spacing Mode
    var topSpacingMode: TopSpacingMode
        get() {
            val name = prefs.getString(KEY_TOP_SPACING_MODE, TopSpacingMode.NORMAL.name)
            return try {
                TopSpacingMode.valueOf(name ?: TopSpacingMode.NORMAL.name)
            } catch (e: Exception) {
                TopSpacingMode.NORMAL
            }
        }
        set(value) {
            prefs.edit().putString(KEY_TOP_SPACING_MODE, value.name).apply()
        }

    // Favorites
    fun getFavoriteApps(): Set<String> {
        return prefs.getStringSet(KEY_FAVORITE_APPS, emptySet()) ?: emptySet()
    }

    fun setFavoriteApps(apps: Set<String>) {
        prefs.edit().putStringSet(KEY_FAVORITE_APPS, apps).apply()
    }

    fun removeFavoriteApp(packageName: String) {
        val current = getFavoriteApps().toMutableSet()
        current.remove(packageName)
        setFavoriteApps(current)
    }

    fun toggleFavoriteApp(packageName: String): Boolean {
        val current = getFavoriteApps().toMutableSet()
        val isFav = if (current.contains(packageName)) {
            current.remove(packageName)
            false
        } else {
            current.add(packageName)
            true
        }
        setFavoriteApps(current)
        return isFav
    }

    // Hidden Apps
    fun getHiddenApps(): Set<String> {
        return prefs.getStringSet(KEY_HIDDEN_APPS, emptySet()) ?: emptySet()
    }

    fun setHiddenApps(apps: Set<String>) {
        prefs.edit().putStringSet(KEY_HIDDEN_APPS, apps).apply()
    }

    fun setAppHidden(packageName: String, hidden: Boolean) {
        val current = getHiddenApps().toMutableSet()
        if (hidden) {
            current.add(packageName)
        } else {
            current.remove(packageName)
        }
        setHiddenApps(current)
    }

    // Top Header Widgets
    var topWidgetId: Int
        get() = prefs.getInt(KEY_TOP_WIDGET_ID, -1)
        set(value) {
            prefs.edit().putInt(KEY_TOP_WIDGET_ID, value).apply()
            onBlobWrite()
        }

    /**
     * The top widgets of [spaceId], in order. Each space has its own (the Spaces spec): Biasa keeps
     * the keys from before spaces, every other space stores its list under its id.
     */
    fun getTopWidgetIds(spaceId: String): List<Int> {
        val raw = prefs.getString(topWidgetIdsKey(spaceId), null)
        if (!raw.isNullOrBlank()) {
            val ids = raw.split(",").mapNotNull { it.trim().toIntOrNull() }
            if (ids.isNotEmpty()) return ids
        }
        if (spaceId != Spaces.BIASA_ID) return emptyList()
        val legacy = topWidgetId
        return if (legacy != -1) listOf(legacy) else emptyList()
    }

    private fun topWidgetIdsKey(spaceId: String) =
        if (spaceId == Spaces.BIASA_ID) KEY_TOP_WIDGET_IDS else KEY_SPACE_TOP_WIDGET_IDS_PREFIX + spaceId

    fun setTopWidgetIds(spaceId: String, ids: List<Int>) {
        if (ids.isEmpty()) {
            prefs.edit().remove(topWidgetIdsKey(spaceId)).apply()
            if (spaceId == Spaces.BIASA_ID) topWidgetId = -1
        } else {
            prefs.edit().putString(topWidgetIdsKey(spaceId), ids.joinToString(",")).apply()
            if (spaceId == Spaces.BIASA_ID) topWidgetId = ids.first()
        }
        onBlobWrite()
    }

    fun addTopWidgetId(spaceId: String, id: Int) {
        val current = getTopWidgetIds(spaceId).toMutableList()
        if (!current.contains(id)) {
            current.add(id)
            setTopWidgetIds(spaceId, current)
        }
    }

    fun removeTopWidgetId(spaceId: String, id: Int) {
        val current = getTopWidgetIds(spaceId).toMutableList()
        current.remove(id)
        setTopWidgetIds(spaceId, current)
    }

    /** The space whose top grid holds [widgetId], or null when none does. */
    fun topWidgetSpace(widgetId: Int): String? = spaces.firstOrNull { widgetId in getTopWidgetIds(it.id) }?.id

    /**
     * Forgets every top widget of [spaceId] (its list, cells and sizes) and returns their ids, whose
     * host ids are the caller's to free. Biasa's are never dropped.
     */
    fun removeSpaceWidgets(spaceId: String): Set<Int> {
        if (spaceId == Spaces.BIASA_ID) return emptySet()
        val ids = getTopWidgetIds(spaceId).toSet()
        ids.forEach { removeWidget(it) }
        prefs.edit().remove(topWidgetIdsKey(spaceId)).apply()
        onBlobWrite()
        return ids
    }

    // Pop-up Widgets (stored as packageName=id1,id2,id3 entries)
    fun getPopupWidgets(): Map<String, List<Int>> {
        ifCurrent(cachedPopupWidgets)?.let { return it }
        val generation = blobWriteGeneration.get()
        val raw = prefs.getStringSet(KEY_POPUP_WIDGETS, emptySet()) ?: emptySet()
        val result = mutableMapOf<String, List<Int>>()
        for (item in raw) {
            val parts = item.split("=", limit = 2)
            if (parts.size == 2) {
                val ids = parts[1].split(",")
                    .mapNotNull { it.trim().toIntOrNull() }
                if (ids.isNotEmpty()) {
                    result[parts[0]] = ids
                }
            }
        }
        cachedPopupWidgets = rememberBlob(generation, result)
        return result
    }

    fun getPopupWidgetsForApp(packageName: String): List<Int> {
        return getPopupWidgets()[packageName] ?: emptyList()
    }

    /** Single writer for the pop-up widget blob: serializes, persists, then invalidates the cache. */
    private fun writePopupWidgets(map: Map<String, List<Int>>) {
        val rawSet = map.map { "${it.key}=${it.value.joinToString(",")}" }.toSet()
        prefs.edit().putStringSet(KEY_POPUP_WIDGETS, rawSet).apply()
        onBlobWrite()
    }

    fun addPopupWidgetForApp(packageName: String, widgetId: Int) {
        val map = getPopupWidgets().toMutableMap()
        val list = (map[packageName] ?: emptyList()).toMutableList()
        if (!list.contains(widgetId)) {
            list.add(widgetId)
        }
        map[packageName] = list
        writePopupWidgets(map)
    }

    fun removePopupWidgetForApp(packageName: String, widgetId: Int) {
        val map = getPopupWidgets().toMutableMap()
        val list = (map[packageName] ?: emptyList()).toMutableList()
        list.remove(widgetId)
        if (list.isEmpty()) {
            map.remove(packageName)
        } else {
            map[packageName] = list
        }
        writePopupWidgets(map)
    }

    /**
     * Moves favourites, hidden apps, muted badges and attached widgets from bare
     * package names to app key tokens ([AppKeyMigration]); [personal] is every launcher activity of
     * the personal profile by package. Writes only what changed.
     */
    fun migrateToAppKeys(personal: Map<String, List<AppKey>>) {
        fun migrateSet(key: String) {
            val old = prefs.getStringSet(key, emptySet()) ?: emptySet()
            val new = AppKeyMigration.expand(old, personal)
            if (new != old) prefs.edit().putStringSet(key, new).apply()
        }
        migrateSet(KEY_FAVORITE_APPS)
        migrateSet(KEY_HIDDEN_APPS)
        migrateSet(KEY_BADGE_MUTED_APPS)
        val widgets = getPopupWidgets()
        val moved = AppKeyMigration.moveWidgets(widgets, personal)
        if (moved != widgets) writePopupWidgets(moved)
    }

    // Search History Queries
    fun getSearchHistory(): List<String> {
        ifCurrent(cachedSearchHistory)?.let { return it }
        val generation = blobWriteGeneration.get()
        val raw = prefs.getString(KEY_SEARCH_HISTORY, "") ?: ""
        val result = if (raw.isBlank()) emptyList() else raw.split("\n").filter { it.isNotBlank() }
        cachedSearchHistory = rememberBlob(generation, result)
        return result
    }

    /** Single writer for the search history blob: persists, then invalidates the cache. */
    private fun writeSearchHistory(entries: List<String>) {
        prefs.edit().putString(KEY_SEARCH_HISTORY, entries.joinToString("\n")).apply()
        onBlobWrite()
    }

    fun addSearchQuery(query: String) {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return
        val current = getSearchHistory().filter { it.lowercase() != trimmed.lowercase() }.toMutableList()
        current.add(0, trimmed)
        writeSearchHistory(current.take(SEARCH_HISTORY_LIMIT))
    }

    fun removeSearchQuery(query: String) {
        writeSearchHistory(getSearchHistory().filter { it != query })
    }

    fun clearSearchHistory() {
        prefs.edit().remove(KEY_SEARCH_HISTORY).apply()
        onBlobWrite()
    }

    // Search Launch Counts (for learning frequency boost)
    fun getSearchLaunchCounts(): Map<String, Int> {
        ifCurrent(cachedSearchLaunchCounts)?.let { return it }
        val generation = blobWriteGeneration.get()
        val raw = prefs.getStringSet(KEY_SEARCH_LAUNCH_COUNTS, emptySet()) ?: emptySet()
        val result = mutableMapOf<String, Int>()
        for (item in raw) {
            val parts = item.split("=", limit = 2)
            if (parts.size == 2) {
                parts[1].toIntOrNull()?.let { count ->
                    result[parts[0]] = count
                }
            }
        }
        cachedSearchLaunchCounts = rememberBlob(generation, result)
        return result
    }

    fun recordAppLaunchFromSearch(packageName: String) {
        val map = getSearchLaunchCounts().toMutableMap()
        map[packageName] = (map[packageName] ?: 0) + 1
        val rawSet = map.map { "${it.key}=${it.value}" }.toSet()
        prefs.edit().putStringSet(KEY_SEARCH_LAUNCH_COUNTS, rawSet).apply()
        onBlobWrite()
    }

    fun getLaunchCount(packageName: String): Int {
        return getSearchLaunchCounts()[packageName] ?: 0
    }

    // Widget Custom Height
    fun getWidgetCustomHeight(widgetId: Int): Int? {
        val key = "${KEY_WIDGET_CUSTOM_HEIGHT_PREFIX}$widgetId"
        return if (prefs.contains(key)) prefs.getInt(key, -1).takeIf { it > 0 } else null
    }

    fun setWidgetCustomHeight(widgetId: Int, heightDp: Int?) {
        val key = "${KEY_WIDGET_CUSTOM_HEIGHT_PREFIX}$widgetId"
        if (heightDp != null && heightDp > 0) {
            prefs.edit().putInt(key, heightDp).apply()
        } else {
            prefs.edit().remove(key).apply()
        }
        onBlobWrite()
    }

    // Widget Custom Column Span (1..8)
    fun getWidgetCustomSpan(widgetId: Int): Int? {
        val key = "${KEY_WIDGET_CUSTOM_SPAN_PREFIX}$widgetId"
        return if (prefs.contains(key)) prefs.getInt(key, -1).takeIf { it in 1..8 } else null
    }

    fun setWidgetCustomSpan(widgetId: Int, span: Int?) {
        val key = "${KEY_WIDGET_CUSTOM_SPAN_PREFIX}$widgetId"
        if (span != null && span in 1..8) {
            prefs.edit().putInt(key, span).apply()
        } else {
            prefs.edit().remove(key).apply()
        }
        onBlobWrite()
    }

    // Freeform 8-Column Grid Placement: row (0..), startCol (0..7), spanX (1..8), spanY (0..16)
    fun getWidgetGridPlacement(widgetId: Int): WidgetGridPlacement? {
        val key = "${KEY_WIDGET_GRID_PREFIX}$widgetId"
        val raw = prefs.getString(key, null)
        if (!raw.isNullOrBlank()) {
            val parts = raw.split("_")
            if (parts.size == 4) {
                val row = parts[0].toIntOrNull()
                val startCol = parts[1].toIntOrNull()
                val spanX = parts[2].toIntOrNull()
                val spanY = parts[3].toIntOrNull()
                if (row != null && startCol != null && spanX != null && spanY != null) {
                    val validRow = row.coerceAtLeast(0)
                    val validStart = startCol.coerceIn(0, 7)
                    val validSpanX = spanX.coerceIn(1, 8 - validStart)
                    val validSpanY = spanY.coerceIn(0, 16)
                    return WidgetGridPlacement(row = validRow, startCol = validStart, spanX = validSpanX, spanY = validSpanY)
                }
            } else if (parts.size == 3) {
                val row = parts[0].toIntOrNull()
                val startCol = parts[1].toIntOrNull()
                val span = parts[2].toIntOrNull()
                if (row != null && startCol != null && span != null) {
                    val validRow = row.coerceAtLeast(0)
                    val validStart = startCol.coerceIn(0, 7)
                    val validSpan = span.coerceIn(1, 8 - validStart)
                    return WidgetGridPlacement(row = validRow, startCol = validStart, spanX = validSpan, spanY = 0)
                }
            } else if (parts.size == 2) {
                val startCol = parts[0].toIntOrNull()
                val span = parts[1].toIntOrNull()
                if (startCol != null && span != null) {
                    val validStart = startCol.coerceIn(0, 7)
                    val validSpan = span.coerceIn(1, 8 - validStart)
                    return WidgetGridPlacement(row = 0, startCol = validStart, spanX = validSpan, spanY = 0)
                }
            }
        }
        // Compatibility fallback from legacy span if present
        val legacySpan = getWidgetCustomSpan(widgetId)
        if (legacySpan != null) {
            val resolvedSpan = if (legacySpan in 1..4) (legacySpan * 2).coerceIn(1, 8) else legacySpan.coerceIn(1, 8)
            return WidgetGridPlacement(row = 0, startCol = 0, spanX = resolvedSpan, spanY = 0)
        }
        return null
    }

    fun setWidgetGridPlacement(widgetId: Int, row: Int, startCol: Int, spanX: Int, spanY: Int = 0) {
        val key = "${KEY_WIDGET_GRID_PREFIX}$widgetId"
        val validRow = row.coerceAtLeast(0)
        val validStart = startCol.coerceIn(0, 7)
        val validSpanX = spanX.coerceIn(1, 8 - validStart)
        val validSpanY = spanY.coerceIn(0, 16)
        prefs.edit().putString(key, "${validRow}_${validStart}_${validSpanX}_${validSpanY}").apply()
        onBlobWrite()
    }

    fun removeWidgetGridPlacement(widgetId: Int) {
        val key = "${KEY_WIDGET_GRID_PREFIX}$widgetId"
        prefs.edit().remove(key).apply()
        onBlobWrite()
    }

    // Widget runtime performance verdict
    fun getWidgetPerfRecord(widgetId: Int): WidgetPerfRecord? {
        val raw = prefs.getString("${KEY_WIDGET_PERF_PREFIX}$widgetId", null) ?: return null
        return WidgetPerfRecordCodec.decode(widgetId, raw)
    }

    fun saveWidgetPerfRecord(record: WidgetPerfRecord) {
        val encoded = WidgetPerfRecordCodec.encode(record)
        prefs.edit().putString("${KEY_WIDGET_PERF_PREFIX}${record.appWidgetId}", encoded).apply()
        // Perf keys count towards allStoredWidgetIds, so the sweep can drop a verdict whose widget
        // is gone even when no other key still names that id.
        onBlobWrite()
    }

    fun allStoredWidgetIds(): Set<Int> {
        ifCurrent(cachedStoredWidgetIds)?.let { return it }
        val generation = blobWriteGeneration.get()
        val ids = mutableSetOf<Int>()
        spaces.forEach { space -> getTopWidgetIds(space.id).forEach { ids += it } }
        getPopupWidgets().values.flatten().forEach { ids += it }
        prefs.all.keys.forEach { key ->
            key.removePrefix(KEY_WIDGET_GRID_PREFIX).toIntOrNull()?.let { ids += it }
            key.removePrefix(KEY_WIDGET_CELL_PREFIX).toIntOrNull()?.let { ids += it }
            key.removePrefix(KEY_WIDGET_CUSTOM_SPAN_PREFIX).toIntOrNull()?.let { ids += it }
            key.removePrefix(KEY_WIDGET_CUSTOM_HEIGHT_PREFIX).toIntOrNull()?.let { ids += it }
            key.removePrefix(KEY_WIDGET_PERF_PREFIX).toIntOrNull()?.let { ids += it }
        }
        cachedStoredWidgetIds = rememberBlob(generation, ids)
        return ids
    }

    fun removeInvalidWidgetIds(validIds: Set<Int>) {
        val stale = allStoredWidgetIds() - validIds
        if (stale.isEmpty()) return
        spaces.forEach { space ->
            val ids = getTopWidgetIds(space.id)
            if (ids.any { it in stale }) setTopWidgetIds(space.id, ids.filterNot { it in stale })
        }
        val popupWidgets = getPopupWidgets()
        val newPopup = popupWidgets
            .mapValues { (_, ids) -> ids.filterNot { it in stale } }
            .filterValues { it.isNotEmpty() }
        // Only rewrite the blob when a pop-up entry actually referenced a stale id; rewriting it
        // unconditionally churns every app's popup state on each sweep.
        if (newPopup != popupWidgets) {
            writePopupWidgets(newPopup)
        }
        val editor = prefs.edit()
        stale.forEach { id ->
            editor.remove("$KEY_WIDGET_GRID_PREFIX$id")
            editor.remove("$KEY_WIDGET_CELL_PREFIX$id")
            editor.remove("$KEY_WIDGET_CUSTOM_SPAN_PREFIX$id")
            editor.remove("$KEY_WIDGET_CUSTOM_HEIGHT_PREFIX$id")
            editor.remove("$KEY_WIDGET_PERF_PREFIX$id")
        }
        editor.apply()
        onBlobWrite()
    }

    /**
     * The widget add waiting for a bind or configure activity, persisted so the result is honoured
     * even when the process was killed meanwhile. Encoded as `id|target|spanX|spanY|pin`, empty
     * fields for nulls and `pin` as 1 or 0 (absent before pins, read as 0); the target is an app
     * key token, URL-encoded as it holds `|` itself.
     */
    var pendingWidgetAdd: PendingWidgetAdd?
        get() {
            val parts = prefs.getString(KEY_PENDING_WIDGET_ADD, null)?.split("|") ?: return null
            if (parts.size !in 4..6) return null
            val id = parts[0].toIntOrNull() ?: return null
            val target = parts[1].ifEmpty { null }?.let(AppKey::dec)
            // An entry from before spaces has no space: it was Biasa's.
            val spaceId = parts.getOrNull(5)?.ifEmpty { null }?.let(AppKey::dec) ?: Spaces.BIASA_ID
            return PendingWidgetAdd(id, target, parts[2].toIntOrNull(), parts[3].toIntOrNull(), parts.getOrNull(4) == "1", spaceId)
        }
        set(value) {
            val editor = prefs.edit()
            if (value == null) {
                editor.remove(KEY_PENDING_WIDGET_ADD)
            } else {
                editor.putString(
                    KEY_PENDING_WIDGET_ADD,
                    listOf(
                        value.appWidgetId,
                        value.targetAppKey?.let(AppKey::enc) ?: "",
                        value.spanX ?: "",
                        value.spanY ?: "",
                        if (value.fromPin) 1 else 0,
                        AppKey.enc(value.spaceId)
                    ).joinToString("|")
                )
            }
            // commit, not apply: the entry must be on disk before another app's activity comes to
            // the front and the system is free to kill this process.
            editor.commit()
        }


    /** The widget's rectangle on the 2D grid (docs/design/components/WidgetFrame.md), `x_y_spanX_spanY`. */
    fun getWidgetCell(widgetId: Int): CellRect? {
        val parts = prefs.getString("$KEY_WIDGET_CELL_PREFIX$widgetId", null)?.split("_") ?: return null
        if (parts.size != 4) return null
        val (x, y, w, h) = parts.map { it.toIntOrNull() ?: return null }
        return CellRect(x, y, w, h).takeIf { x >= 0 && y >= 0 && w >= 1 && h >= 1 }
    }

    fun setWidgetCells(cells: Map<Int, CellRect>) {
        val editor = prefs.edit()
        cells.forEach { (id, r) -> editor.putString("$KEY_WIDGET_CELL_PREFIX$id", "${r.x}_${r.y}_${r.spanX}_${r.spanY}") }
        editor.apply()
        onBlobWrite()
    }

    /**
     * Forgets [widgetId] from its container and its size keys, and returns what was stored so
     * [restoreWidget] can put it back. The host id itself is the caller's to release.
     */
    fun removeWidget(widgetId: Int): WidgetPrefsSnapshot {
        val owner = getPopupWidgets().entries.firstOrNull { widgetId in it.value }
        val topSpaceId = topWidgetSpace(widgetId) ?: Spaces.BIASA_ID
        val snapshot = WidgetPrefsSnapshot(
            id = widgetId,
            topIndex = getTopWidgetIds(topSpaceId).indexOf(widgetId).takeIf { it >= 0 },
            topSpaceId = topSpaceId,
            popupOwner = owner?.key,
            popupIndex = owner?.value?.indexOf(widgetId),
            cell = getWidgetCell(widgetId),
            span = getWidgetCustomSpan(widgetId),
            height = getWidgetCustomHeight(widgetId),
            placement = getWidgetGridPlacement(widgetId)
        )
        if (snapshot.topIndex != null) removeTopWidgetId(topSpaceId, widgetId)
        if (owner != null) removePopupWidgetForApp(owner.key, widgetId)
        setWidgetCustomSpan(widgetId, null)
        setWidgetCustomHeight(widgetId, null)
        removeWidgetGridPlacement(widgetId)
        removeWidgetCell(widgetId)
        return snapshot
    }

    /**
     * Puts a [removeWidget] snapshot back at its old position. When another widget took its cells in
     * the meantime, the cell is left out so placement finds it a free one: two widgets never share a cell.
     */
    fun restoreWidget(snapshot: WidgetPrefsSnapshot) {
        val id = snapshot.id
        val siblings: List<Int>
        when {
            snapshot.topIndex != null -> {
                // Back in its space; a space deleted since puts it in Biasa, so it is never stored
                // under a space that no longer exists.
                val spaceId = snapshot.topSpaceId.takeIf { s -> spaces.any { it.id == s } } ?: Spaces.BIASA_ID
                val ids = getTopWidgetIds(spaceId).filter { it != id }.toMutableList()
                ids.add(snapshot.topIndex.coerceAtMost(ids.size), id)
                setTopWidgetIds(spaceId, ids)
                siblings = ids
            }
            snapshot.popupOwner != null -> {
                val map = getPopupWidgets().toMutableMap()
                val ids = map[snapshot.popupOwner].orEmpty().filter { it != id }.toMutableList()
                ids.add((snapshot.popupIndex ?: ids.size).coerceAtMost(ids.size), id)
                map[snapshot.popupOwner] = ids
                writePopupWidgets(map)
                siblings = ids
            }
            else -> siblings = listOf(id)
        }
        setWidgetCustomSpan(id, snapshot.span)
        setWidgetCustomHeight(id, snapshot.height)
        snapshot.placement?.let { setWidgetGridPlacement(id, it.row, it.startCol, it.spanX, it.spanY) }
        val cell = snapshot.cell ?: return
        val others = siblings.filter { it != id }.mapNotNull { other -> getWidgetCell(other)?.let { other to it } }.toMap()
        if (WidgetGrid2D().isValid(others + (id to cell))) setWidgetCells(mapOf(id to cell))
    }

    fun removeWidgetCell(widgetId: Int) {
        prefs.edit().remove("$KEY_WIDGET_CELL_PREFIX$widgetId").apply()
        onBlobWrite()
    }


    /** Shortcuts pinned to the favourites, in display order (see [PinnedShortcuts]). */
    var pinnedShortcuts: List<ShortcutRef>
        get() = PinnedShortcuts.decode(prefs.getString(KEY_PINNED_SHORTCUTS, null))
        set(value) {
            prefs.edit().putString(KEY_PINNED_SHORTCUTS, PinnedShortcuts.encode(value)).apply()
        }


    /** Names the user gave apps (see [CustomLabels]). */
    var customLabels: Map<String, String>
        get() = CustomLabels.decode(prefs.getString(KEY_CUSTOM_LABELS, null))
        set(value) {
            prefs.edit().putString(KEY_CUSTOM_LABELS, CustomLabels.encode(value)).apply()
        }


    /** Apps (AppKey tokens) whose notification dot is turned off. */
    var badgeMutedApps: Set<String>
        get() = prefs.getStringSet(KEY_BADGE_MUTED_APPS, emptySet())?.toSet() ?: emptySet()
        set(value) {
            prefs.edit().putStringSet(KEY_BADGE_MUTED_APPS, value).apply()
        }


    /** Swipe down on home (list at its top) opens the notification shade. On by default. */
    var gestureSwipeDownNotifications: Boolean
        get() = prefs.getBoolean(KEY_GESTURE_SWIPE_DOWN, true)
        set(value) { prefs.edit().putBoolean(KEY_GESTURE_SWIPE_DOWN, value).apply() }

    /** Double-tap an empty spot on home to lock the screen. Off until the user turns it on. */
    var gestureDoubleTapLock: Boolean
        get() = prefs.getBoolean(KEY_GESTURE_DOUBLE_TAP_LOCK, false)
        set(value) { prefs.edit().putBoolean(KEY_GESTURE_DOUBLE_TAP_LOCK, value).apply() }


    /** The user's folders (see [Folders]). */
    var folders: List<Folder>
        get() = Folders.decode(prefs.getString(KEY_FOLDERS, null))
        set(value) {
            prefs.edit().putString(KEY_FOLDERS, Folders.encode(value)).apply()
        }

    // Spaces (data/Spaces.kt). Biasa keeps the favourites and hidden sets from before spaces, so
    // its data needs no move; every other space stores its own pair under its id.

    /** Every space in switcher order, Biasa first. */
    var spaces: List<Space>
        get() = Spaces.decode(prefs.getString(KEY_SPACES, null))
        set(value) {
            prefs.edit().putString(KEY_SPACES, Spaces.encode(value)).apply()
            // Which spaces exist decides which top widget lists count as stored.
            onBlobWrite()
        }

    /** The space on screen; a space that no longer exists reads as Biasa. */
    var activeSpaceId: String
        get() = prefs.getString(KEY_ACTIVE_SPACE, null)?.takeIf { id -> spaces.any { it.id == id } } ?: Spaces.BIASA_ID
        set(value) {
            prefs.edit().putString(KEY_ACTIVE_SPACE, value).apply()
        }

    private fun favoritesKey(spaceId: String) =
        if (spaceId == Spaces.BIASA_ID) KEY_FAVORITE_APPS else KEY_SPACE_FAVORITES_PREFIX + spaceId

    private fun hiddenKey(spaceId: String) =
        if (spaceId == Spaces.BIASA_ID) KEY_HIDDEN_APPS else KEY_SPACE_HIDDEN_PREFIX + spaceId

    private fun stringSet(key: String): Set<String> = prefs.getStringSet(key, emptySet()) ?: emptySet()

    /** Item key (app token, folder key, shortcut key) to its state in [spaceId]; plain items are absent. */
    fun itemStates(spaceId: String): Map<String, ItemState> =
        Spaces.states(stringSet(favoritesKey(spaceId)), stringSet(hiddenKey(spaceId)))

    /** Sets [key] to [state] in [spaceId] (null = plain), under the rules of [Spaces.withState]. */
    fun setItemState(spaceId: String, key: String, state: ItemState?) {
        val (favorites, hidden) = Spaces.withState(stringSet(favoritesKey(spaceId)), stringSet(hiddenKey(spaceId)), key, state)
        prefs.edit()
            .putStringSet(favoritesKey(spaceId), favorites)
            .putStringSet(hiddenKey(spaceId), hidden)
            .apply()
    }

    /** Replaces the stored favourite and hidden sets for [spaceId] (used by backup restore). */
    fun replaceSpaceItems(spaceId: String, favorites: Set<String>, hidden: Set<String>) {
        prefs.edit()
            .putStringSet(favoritesKey(spaceId), favorites - hidden)
            .putStringSet(hiddenKey(spaceId), hidden)
            .apply()
    }

    /** Explicit favourite order for [spaceId]; empty means alphabetical. */
    fun getFavoriteOrder(spaceId: String): List<String> =
        prefs.getString(KEY_FAVORITE_ORDER_PREFIX + spaceId, null)
            ?.split(",")
            ?.filter { it.isNotEmpty() }
            ?: emptyList()

    fun setFavoriteOrder(spaceId: String, order: List<String>) {
        val key = KEY_FAVORITE_ORDER_PREFIX + spaceId
        if (order.isEmpty()) {
            prefs.edit().remove(key).apply()
        } else {
            prefs.edit().putString(key, order.distinct().joinToString(",")).apply()
        }
    }

    /** Forgets the favourites and hidden items of [spaceId]; Biasa's are never dropped. */
    fun removeSpaceItems(spaceId: String) {
        if (spaceId == Spaces.BIASA_ID) return
        prefs.edit()
            .remove(favoritesKey(spaceId))
            .remove(hiddenKey(spaceId))
            .remove(KEY_FAVORITE_ORDER_PREFIX + spaceId)
            .apply()
    }

    /**
     * First run with spaces: Biasa is stored, and shortcuts pinned to the favourites before (they
     * were always favourites) become favourite items of Biasa, so the list looks as it did. Runs
     * once; later runs find the spaces key and do nothing.
     */
    fun migrateToSpaces() {
        if (prefs.contains(KEY_SPACES)) return
        val shortcuts = pinnedShortcuts.map(Spaces::shortcutKey)
        prefs.edit()
            .putStringSet(KEY_FAVORITE_APPS, getFavoriteApps() + shortcuts)
            .putString(KEY_SPACES, Spaces.encode(listOf(Spaces.biasa())))
            .apply()
    }

}
