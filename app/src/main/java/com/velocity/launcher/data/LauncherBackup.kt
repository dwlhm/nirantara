package com.velocity.launcher.data

import org.json.JSONArray
import org.json.JSONObject

/**
 * Versioned JSON backup and restore for Nirantara settings, spaces, per-space item states,
 * folders, custom labels, icon overrides, and explicit favorite orders.
 *
 * AppWidget host IDs are intentionally excluded because Android ties widget IDs to the local
 * AppWidgetHost instance on a specific device installation.
 */
object LauncherBackup {

    const val SCHEMA_VERSION = 1

    fun exportJson(prefs: PreferencesManager): String {
        val root = JSONObject()
        root.put("version", SCHEMA_VERSION)

        val spaces = prefs.spaces
        root.put("spaces", Spaces.encode(spaces))
        root.put("activeSpaceId", prefs.activeSpaceId)

        val spaceItems = JSONObject()
        val favoriteOrders = JSONObject()
        for (space in spaces) {
            val states = prefs.itemStates(space.id)
            val favs = JSONArray()
            val hidden = JSONArray()
            states.forEach { (key, state) ->
                when (state) {
                    ItemState.FAVORITE -> favs.put(key)
                    ItemState.HIDDEN -> hidden.put(key)
                }
            }
            spaceItems.put(space.id, JSONObject().put("favorites", favs).put("hidden", hidden))
            val order = prefs.getFavoriteOrder(space.id)
            if (order.isNotEmpty()) {
                favoriteOrders.put(space.id, JSONArray(order))
            }
        }
        root.put("spaceItems", spaceItems)
        root.put("favoriteOrders", favoriteOrders)

        root.put("folders", Folders.encode(prefs.folders))

        val labels = JSONObject()
        prefs.customLabels.forEach { (k, v) -> labels.put(k, v) }
        root.put("customLabels", labels)

        val overrides = JSONObject()
        prefs.iconOverrides.forEach { (k, v) -> overrides.put(k, v.token) }
        root.put("iconOverrides", overrides)
        root.put("lockedApps", JSONArray(prefs.lockedApps.toList()))

        val settings = JSONObject().apply {
            put("scrollbarPosition", prefs.scrollbarPosition.name)
            put("scrollbarVerticalAlignment", prefs.scrollbarVerticalAlignment.name)
            put("backgroundType", prefs.backgroundType.name)
            put("colorTone", prefs.colorTone.name)
            put("topSpacingMode", prefs.topSpacingMode.name)
            put("hapticFeedbackEnabled", prefs.hapticFeedbackEnabled)
            put("allowWidgetResizeBelowMin", prefs.allowWidgetResizeBelowMin)
            put("gestureSwipeDownNotifications", prefs.gestureSwipeDownNotifications)
            put("gestureDoubleTapLock", prefs.gestureDoubleTapLock)
            put("iconShape", prefs.iconShape.name)
            put("themedIcons", prefs.themedIcons)
            put("forcedMonochrome", prefs.forcedMonochrome)
            put("hideAppIcons", prefs.hideAppIcons)
            prefs.iconPack?.let { put("iconPack", it) }
            put("webSearchEngine", prefs.webSearchEngine.name)
            put("lockHiddenApps", prefs.lockHiddenApps)
            put("solidColorPreset", prefs.solidColorPreset.name)
            put("solidBackgroundColor", prefs.solidBackgroundColor)
            put("solidAccentColor", prefs.solidAccentColor)
            put("wallpaperFilterOpacity", prefs.wallpaperFilterOpacity.toDouble())
            put("wallpaperFilterColor", prefs.wallpaperFilterColor)
        }
        root.put("settings", settings)
        return root.toString(2)
    }

    fun importJson(prefs: PreferencesManager, rawJson: String): Result<Unit> = runCatching {
        val root = JSONObject(rawJson)
        val version = root.optInt("version", -1)
        require(version in 1..SCHEMA_VERSION) { "Unsupported backup version: $version" }

        // Parse everything first before mutating prefs so a malformed payload never corrupts state.
        val spaces = Spaces.decode(root.optString("spaces", ""))
        val activeSpaceId = root.optString("activeSpaceId", Spaces.BIASA_ID)
            .takeIf { id -> spaces.any { it.id == id } } ?: Spaces.BIASA_ID
        val folders = Folders.decode(root.optString("folders", ""))

        val parsedSpaceItems = LinkedHashMap<String, Pair<Set<String>, Set<String>>>()
        val spaceItemsObj = root.optJSONObject("spaceItems")
        if (spaceItemsObj != null) {
            for (space in spaces) {
                val entry = spaceItemsObj.optJSONObject(space.id) ?: continue
                val favs = jsonArrayToSet(entry.optJSONArray("favorites"))
                val hidden = jsonArrayToSet(entry.optJSONArray("hidden"))
                parsedSpaceItems[space.id] = favs to hidden
            }
        }

        val parsedOrders = LinkedHashMap<String, List<String>>()
        val ordersObj = root.optJSONObject("favoriteOrders")
        if (ordersObj != null) {
            for (space in spaces) {
                val arr = ordersObj.optJSONArray(space.id) ?: continue
                parsedOrders[space.id] = jsonArrayToList(arr)
            }
        }

        val labels = LinkedHashMap<String, String>()
        root.optJSONObject("customLabels")?.let { obj ->
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val v = obj.optString(k, "")
                if (k.isNotBlank() && v.isNotBlank()) labels[k] = v
            }
        }

        val overrides = LinkedHashMap<String, IconOverride>()
        root.optJSONObject("iconOverrides")?.let { obj ->
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val parsed = IconOverride.parse(obj.optString(k, ""))
                if (k.isNotBlank() && parsed != null) overrides[k] = parsed
            }
        }

        // Apply atomically after validation succeeds.
        for (old in prefs.spaces) {
            if (old.id != Spaces.BIASA_ID) prefs.removeSpaceItems(old.id)
        }
        prefs.spaces = spaces
        prefs.activeSpaceId = activeSpaceId
        for (space in spaces) {
            val (favs, hidden) = parsedSpaceItems[space.id] ?: (emptySet<String>() to emptySet())
            prefs.replaceSpaceItems(space.id, favs, hidden)
            prefs.setFavoriteOrder(space.id, parsedOrders[space.id].orEmpty())
        }
        prefs.folders = folders
        prefs.replaceCustomLabels(labels)
        prefs.replaceIconOverrides(overrides)
        if (root.has("lockedApps")) {
            prefs.lockedApps = jsonArrayToSet(root.optJSONArray("lockedApps"))
        }

        root.optJSONObject("settings")?.let { s ->
            enumOrNull<ScrollbarPosition>(s.optString("scrollbarPosition"))?.let { prefs.scrollbarPosition = it }
            enumOrNull<ScrollbarVerticalAlignment>(s.optString("scrollbarVerticalAlignment"))?.let { prefs.scrollbarVerticalAlignment = it }
            enumOrNull<BackgroundType>(s.optString("backgroundType"))?.let { prefs.backgroundType = it }
            enumOrNull<ColorTone>(s.optString("colorTone"))?.let { prefs.colorTone = it }
            enumOrNull<TopSpacingMode>(s.optString("topSpacingMode"))?.let { prefs.topSpacingMode = it }
            if (s.has("hapticFeedbackEnabled")) prefs.hapticFeedbackEnabled = s.optBoolean("hapticFeedbackEnabled", true)
            if (s.has("allowWidgetResizeBelowMin")) prefs.allowWidgetResizeBelowMin = s.optBoolean("allowWidgetResizeBelowMin", false)
            if (s.has("gestureSwipeDownNotifications")) prefs.gestureSwipeDownNotifications = s.optBoolean("gestureSwipeDownNotifications", true)
            if (s.has("gestureDoubleTapLock")) prefs.gestureDoubleTapLock = s.optBoolean("gestureDoubleTapLock", false)
            enumOrNull<IconShape>(s.optString("iconShape"))?.let { prefs.iconShape = it }
            if (s.has("themedIcons")) prefs.themedIcons = s.optBoolean("themedIcons", false)
            if (s.has("forcedMonochrome")) prefs.forcedMonochrome = s.optBoolean("forcedMonochrome", false)
            if (s.has("hideAppIcons")) prefs.hideAppIcons = s.optBoolean("hideAppIcons", false)
            prefs.iconPack = s.optString("iconPack", "").takeIf { it.isNotBlank() }
            enumOrNull<WebSearchEngine>(s.optString("webSearchEngine"))?.let { prefs.webSearchEngine = it }
            if (s.has("lockHiddenApps")) prefs.lockHiddenApps = s.optBoolean("lockHiddenApps", false)
            enumOrNull<SolidColorPreset>(s.optString("solidColorPreset"))?.let { prefs.solidColorPreset = it }
            if (s.has("solidBackgroundColor")) prefs.solidBackgroundColor = s.optInt("solidBackgroundColor", prefs.solidBackgroundColor)
            if (s.has("solidAccentColor")) prefs.solidAccentColor = s.optInt("solidAccentColor", prefs.solidAccentColor)
            if (s.has("wallpaperFilterOpacity")) prefs.wallpaperFilterOpacity = s.optDouble("wallpaperFilterOpacity", 0.4).toFloat().coerceIn(0f, 1f)
            if (s.has("wallpaperFilterColor")) prefs.wallpaperFilterColor = s.optInt("wallpaperFilterColor", prefs.wallpaperFilterColor)
        }
    }

    private fun jsonArrayToList(array: JSONArray?): List<String> {
        if (array == null) return emptyList()
        val out = ArrayList<String>(array.length())
        for (i in 0 until array.length()) {
            val item = array.optString(i, "")
            if (item.isNotBlank()) out.add(item)
        }
        return out
    }

    private fun jsonArrayToSet(array: JSONArray?): Set<String> = jsonArrayToList(array).toSet()

    private inline fun <reified T : Enum<T>> enumOrNull(name: String): T? =
        if (name.isBlank()) null else runCatching { enumValueOf<T>(name) }.getOrNull()
}
