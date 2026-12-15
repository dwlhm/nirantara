package com.velocity.launcher.data

import android.app.ActivityOptions
import android.app.SearchManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.os.Process
import android.os.UserHandle
import android.util.Log
import android.os.UserManager
import android.util.DisplayMetrics
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.Settings
import androidx.compose.ui.graphics.ImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.URLEncoder

private const val TAG = "AppRepository"

class AppRepository(
    private val context: Context,
    private val preferencesManager: PreferencesManager = PreferencesManager(context)
) {
    /**
     * Icon rasters are owned by the process-wide [AppIconLoader]; this repository only forwards the
     * accessors so existing call sites keep working.
     */
    private val iconLoader: AppIconLoader
        get() = AppIconLoader.get(context)

    private var cachedApps: List<AppModel> = emptyList()

    companion object {
        /**
         * Separates the words of an app label. Compiled once instead of once per app per
         * [loadApps], which used to run `Pattern.compile` on every resume.
         */
        private val NON_ALPHANUMERIC = Regex("[^a-zA-Z0-9]+")

        /** Search terms that must resolve to the launcher settings screen. */
        private val LAUNCHER_KEYWORDS = listOf(
            "settings", "setting", "pengaturan",
            "preferences", "preference", "launcher",
            "nirantara"
        )

        /** Score added per recorded launch from search, so frequently used apps rank higher. */
        private const val LAUNCH_COUNT_BOOST_SCORE = 40
    }

    /** One match with its ranking score, so ranking needs no temporary `Pair` per app. */
    private class ScoredApp(val app: AppModel, val score: Int)

    suspend fun loadApps(): List<AppModel> = withContext(Dispatchers.IO) {
        val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps
            ?: return@withContext emptyList()
        val userManager = context.getSystemService(Context.USER_SERVICE) as? UserManager
        val myUserHandle = Process.myUserHandle()

        val profiles: List<UserHandle> = try {
            launcherApps.profiles
        } catch (e: Exception) {
            listOf(myUserHandle)
        }

        class Profile(
            val handle: UserHandle,
            val profileType: UserProfileType,
            val serial: Long,
            val activities: List<LauncherActivityInfo>
        )
        val loaded = profiles.map { handle ->
            val activities: List<LauncherActivityInfo> = try {
                launcherApps.getActivityList(null, handle)
            } catch (e: Exception) {
                emptyList()
            }
            Profile(
                handle,
                classifyProfile(handle, myUserHandle, launcherApps, userManager),
                userManager?.getSerialNumberForUser(handle) ?: 0L,
                activities
            )
        }

        // Prefs stored under bare package names before app keys belong to the personal profile.
        loaded.firstOrNull { it.handle == myUserHandle }?.let { mine ->
            preferencesManager.migrateToAppKeys(
                mine.activities.map { AppKey(it.applicationInfo.packageName, it.name, mine.serial) }.groupBy { it.packageName }
            )
        }
        preferencesManager.migrateToSpaces()

        // isFavorite and isHidden are the active space's states.
        val itemStates = preferencesManager.itemStates(preferencesManager.activeSpaceId)
        val favoriteAppsSet = itemStates.filterValues { it == ItemState.FAVORITE }.keys
        val hiddenAppsSet = itemStates.filterValues { it == ItemState.HIDDEN }.keys
        val popupWidgetsMap = preferencesManager.getPopupWidgets()
        val customLabels = preferencesManager.customLabels

        val appList = mutableListOf<AppModel>()

        for (profile in loaded) {
            val handle = profile.handle
            val profileType = profile.profileType
            val isWork = profileType == UserProfileType.WORK
            val serial = profile.serial
            for (info in profile.activities) {
                val ownLabel = info.label.toString()
                val packageName = info.applicationInfo.packageName
                val className = info.name
                val flags = info.applicationInfo.flags
                val isUninstallable = (flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM) == 0 ||
                    (flags and android.content.pm.ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
                val appKey = AppKey(packageName, className, serial).token
                val customLabel = customLabels[CustomLabels.key(packageName, className, serial)]
                val label = customLabel ?: ownLabel

                val isFavorite = favoriteAppsSet.contains(appKey)
                val isHidden = hiddenAppsSet.contains(appKey)
                val popupWidgetIds = popupWidgetsMap[appKey] ?: emptyList()

                val normalizedLabel = label.lowercase()
                val wordPrefixes = computeWordPrefixes(normalizedLabel)
                val initialisms = computeInitialisms(label, wordPrefixes)

                val app = AppModel(
                    label = label,
                    packageName = packageName,
                    className = className,
                    userHandle = handle,
                    appKey = appKey,
                    isWorkProfile = isWork,
                    profileType = profileType,
                    isUninstallable = isUninstallable,
                    isFavorite = isFavorite,
                    isHidden = isHidden,
                    popupWidgetIds = popupWidgetIds,
                    normalizedLabel = normalizedLabel,
                    wordPrefixes = wordPrefixes,
                    initialisms = initialisms,
                    originalLabel = if (customLabel != null) ownLabel else null,
                    originalWordPrefixes = if (customLabel != null) computeWordPrefixes(ownLabel.lowercase()) else emptyList(),
                    originalInitialisms = if (customLabel != null) {
                        computeInitialisms(ownLabel, computeWordPrefixes(ownLabel.lowercase()))
                    } else emptyList()
                )
                appList.add(app)
            }
        }

        val sorted = appList.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.label })
        cachedApps = sorted
        sorted
    }

    /** Splits an already lowercased label into its searchable words. */
    private fun computeWordPrefixes(normalizedLabel: String): List<String> {
        return normalizedLabel
            .split(NON_ALPHANUMERIC)
            .filter { it.isNotEmpty() }
    }

    private fun computeInitialisms(label: String, words: List<String>): List<String> {
        val result = mutableListOf<String>()

        if (words.size > 1) {
            val wordInitials = StringBuilder()
            for (word in words) {
                if (word.isNotEmpty()) {
                    wordInitials.append(word[0])
                }
            }
            result.add(wordInitials.toString())
        }

        val camelInitials = StringBuilder()
        var prevIsLower = false
        for (char in label) {
            if (char.isLetterOrDigit()) {
                if (camelInitials.isEmpty() || (char.isUpperCase() && prevIsLower)) {
                    camelInitials.append(char.lowercaseChar())
                }
                prevIsLower = char.isLowerCase()
            } else {
                prevIsLower = false
            }
        }
        val camelStr = camelInitials.toString()
        if (camelStr.isNotEmpty() && !result.contains(camelStr)) {
            result.add(camelStr)
        }

        return result
    }

    fun classifyProfile(
        handle: UserHandle,
        myUserHandle: UserHandle,
        launcherApps: LauncherApps?,
        userManager: UserManager?
    ): UserProfileType {
        if (handle == myUserHandle) return UserProfileType.PERSONAL
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.VANILLA_ICE_CREAM && launcherApps != null) {
            try {
                val userType = launcherApps.getLauncherUserInfo(handle)?.userType
                if (userType != null) {
                    return when (userType) {
                        UserManager.USER_TYPE_PROFILE_PRIVATE -> UserProfileType.PRIVATE
                        UserManager.USER_TYPE_PROFILE_MANAGED -> UserProfileType.WORK
                        UserManager.USER_TYPE_PROFILE_CLONE -> UserProfileType.OTHER
                        else -> UserProfileType.OTHER
                    }
                }
            } catch (_: Exception) {
                // Fall through to legacy detection
            }
        }
        return UserProfileType.WORK
    }

    /**
     * Resolves the launcher icon drawable for [app]. Performs a LauncherApps Binder call, so callers
     * must not invoke it on the main thread.
     */
    fun getIcon(app: AppModel): Drawable? = iconLoader.getAppIconDrawable(app)

    /**
     * Returns the cached icon raster for [app], or null when it has not been rasterized yet.
     *
     * This accessor is deliberately cache-only: it never performs IPC or rasterization, which makes
     * it safe to call during composition as the initial value of an async load. Use
     * [AppIconLoader.loadAppIcon] to actually load.
     */
    fun getIconBitmap(app: AppModel, sizePx: Int = AppIconLoader.APP_ICON_SIZE_PX): ImageBitmap? =
        iconLoader.peekAppIcon(app, sizePx)

    fun filterAndRankApps(
        apps: List<AppModel>,
        query: String,
        launchCounts: Map<String, Int>,
        includeHidden: Boolean = false
    ): List<AppModel> {
        fun countFor(app: AppModel): Int = launchCounts[app.appKey] ?: launchCounts[app.packageName] ?: 0
        if (query.isBlank()) {
            // When query is empty, sort by launch frequency
            return (if (includeHidden) apps else apps.filter { !it.isHidden })
                .sortedByDescending { countFor(it) }
        }

        val q = query.trim().lowercase()

        // Hoisted out of the scoring loop: the launcher's own package name is constant for the
        // whole pass, and the keyword list is a constant.
        val launcherPackage = try { context?.packageName } catch (e: Exception) { null }

        val scored = ArrayList<ScoredApp>(apps.size)
        for (app in apps) {
            if (!includeHidden && app.isHidden) continue
            val score = calculateMatchScore(app, q, launcherPackage)
            if (score > 0) {
                val boost = countFor(app) * LAUNCH_COUNT_BOOST_SCORE
                scored.add(ScoredApp(app, score + boost))
            }
        }
        // Stable sort on an unchanged input order, so ties keep their previous ranking.
        scored.sortByDescending { it.score }
        return scored.map { it.app }
    }

    private fun calculateMatchScore(
        app: AppModel,
        query: String,
        launcherPackage: String?
    ): Int {
        val labelLower = app.normalizedLabel
        val pkgLower = app.normalizedPackageName

        // Launcher settings search keywords support
        if (launcherPackage != null && app.packageName == launcherPackage) {
            for (keyword in LAUNCHER_KEYWORDS) {
                if (keyword == query) {
                    return 2000
                }
                if (keyword.startsWith(query)) {
                    return 1500 - (keyword.length - query.length)
                }
                if (keyword.contains(query)) {
                    return 600
                }
            }
        }

        // A renamed app is found by its new name and by its own name, whichever matches better.
        val byLabel = labelScore(labelLower, app.wordPrefixes, app.initialisms, query)
        val byOriginal = app.originalLabel?.let {
            labelScore(it.lowercase(), app.originalWordPrefixes, app.originalInitialisms, query)
        } ?: 0
        val best = maxOf(byLabel, byOriginal)
        if (best > 0) return best

        // 7. Match in package name
        if (pkgLower.contains(query)) {
            return 100
        }

        return 0
    }

    /** Steps 1-6 of [calculateMatchScore] against one name: its lowercase form, words and initialisms. */
    private fun labelScore(labelLower: String, words: List<String>, initialisms: List<String>, query: String): Int {
        // 1. Exact match on label
        if (labelLower == query) return 2000

        // 2. Exact prefix match on label
        if (labelLower.startsWith(query)) return 1500 - labelLower.length

        // 3. Word start matches (e.g. "Google Maps" matching "maps" or "google")
        for (index in words.indices) {
            if (words[index].startsWith(query)) {
                return 1000 - (index * 50)
            }
        }

        // 4. Initialisms matches (e.g. "ps" for "Play Store", "yt" for "YouTube")
        for (i in initialisms.indices) {
            val init = initialisms[i]
            if (init == query) return 800
            if (init.startsWith(query)) return 700
        }

        // 5. Substring match in label
        val subIndex = labelLower.indexOf(query)
        if (subIndex >= 0) {
            return 500 - subIndex
        }

        // 6. Subsequence match in label
        if (isFuzzySubsequence(labelLower, query)) {
            return 300
        }

        return 0
    }

    private fun isFuzzySubsequence(text: String, query: String): Boolean {
        var textIndex = 0
        var queryIndex = 0
        while (textIndex < text.length && queryIndex < query.length) {
            if (text[textIndex] == query[queryIndex]) {
                queryIndex++
            }
            textIndex++
        }
        return queryIndex == query.length
    }

    fun getLaunchCount(packageName: String): Int {
        return preferencesManager.getLaunchCount(packageName)
    }

    fun launchApp(app: AppModel) {
        val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps
        val componentName = ComponentName(app.packageName, app.className)
        try {
            launcherApps?.startMainActivity(componentName, app.userHandle, null, null)
        } catch (e: Exception) {
            try {
                val launchIntent = context.packageManager.getLaunchIntentForPackage(app.packageName)
                launchIntent?.let {
                    it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(it)
                }
            } catch (ex: Exception) {
                // Ignore launch failures
            }
        }
    }

    fun hasShortcutHostPermission(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N_MR1) return false
        val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps ?: return false
        return try {
            launcherApps.hasShortcutHostPermission()
        } catch (e: Exception) {
            false
        }
    }

    fun userSerial(user: UserHandle): Long =
        (context.getSystemService(Context.USER_SERVICE) as? UserManager)?.getSerialNumberForUser(user) ?: 0L

    private fun userForSerial(serial: Long): UserHandle? =
        (context.getSystemService(Context.USER_SERVICE) as? UserManager)?.getUserForSerialNumber(serial)

    fun shortcutRef(shortcut: ShortcutInfo): ShortcutRef =
        ShortcutRef(shortcut.`package`, shortcut.id, userSerial(shortcut.userHandle))

    /**
     * Replaces the set of shortcuts this launcher pins for one app (an empty list unpins all), so
     * they stay launchable after the app stops publishing them. Needs the default-launcher role.
     */
    fun pinShortcuts(packageName: String, userSerial: Long, shortcutIds: List<String>): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N_MR1) return false
        val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps ?: return false
        val user = userForSerial(userSerial) ?: return false
        return try {
            launcherApps.pinShortcuts(packageName, shortcutIds, user)
            true
        } catch (e: RuntimeException) {
            Log.w(TAG, "pinShortcuts failed for $packageName", e)
            false
        }
    }

    /** The shortcuts behind [refs], in that order; refs whose shortcut is gone or disabled are dropped. */
    fun resolveShortcuts(refs: List<ShortcutRef>): List<ShortcutInfo> {
        if (refs.isEmpty() || Build.VERSION.SDK_INT < Build.VERSION_CODES.N_MR1 || !hasShortcutHostPermission()) return emptyList()
        val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps ?: return emptyList()
        val found = HashMap<ShortcutRef, ShortcutInfo>()
        for ((key, group) in refs.groupBy { it.packageName to it.userSerial }) {
            val user = userForSerial(key.second) ?: continue
            try {
                val query = LauncherApps.ShortcutQuery().apply {
                    setPackage(key.first)
                    setShortcutIds(group.map { it.shortcutId })
                    setQueryFlags(
                        LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED or
                            LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
                            LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST
                    )
                }
                launcherApps.getShortcuts(query, user)?.filter { it.isEnabled }?.forEach { info ->
                    found[ShortcutRef(info.`package`, info.id, key.second)] = info
                }
            } catch (e: RuntimeException) {
                Log.w(TAG, "Could not resolve pinned shortcuts of ${key.first}", e)
            }
        }
        return refs.mapNotNull { found[it] }
    }

    fun getShortcuts(app: AppModel): List<ShortcutInfo> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N_MR1) return emptyList()
        if (!hasShortcutHostPermission()) return emptyList()
        val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps ?: return emptyList()
        return try {
            var flags = LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
                    LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or
                    LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                flags = flags or LauncherApps.ShortcutQuery.FLAG_MATCH_CACHED
            }
            val query = LauncherApps.ShortcutQuery().apply {
                setPackage(app.packageName)
                setQueryFlags(flags)
            }
            val rawList = launcherApps.getShortcuts(query, app.userHandle) ?: emptyList()
            rawList.filter { it.isEnabled }.sortedBy { it.rank }
        } catch (e: SecurityException) {
            emptyList()
        } catch (e: Exception) {
            emptyList()
        }
    }

    /**
     * Resolves the badged shortcut icon drawable. Performs a LauncherApps Binder call, so callers
     * must not invoke it on the main thread.
     */
    fun getShortcutIcon(shortcut: ShortcutInfo): Drawable? = iconLoader.getShortcutIconDrawable(shortcut)

    /**
     * Returns the cached shortcut icon raster, or null when it has not been rasterized yet. Like
     * [getIconBitmap] this accessor is cache-only.
     */
    fun getShortcutIconBitmap(
        shortcut: ShortcutInfo,
        sizePx: Int = AppIconLoader.SHORTCUT_ICON_SIZE_PX
    ): ImageBitmap? = iconLoader.peekShortcutIcon(shortcut, sizePx)

    fun launchShortcut(shortcut: ShortcutInfo) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N_MR1) return
        val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps ?: return
        try {
            launcherApps.startShortcut(shortcut, null, null)
        } catch (e: SecurityException) {
            // Graceful handling
        } catch (e: Exception) {
            try {
                launcherApps.startShortcut(shortcut.`package`, shortcut.id, null, null, shortcut.userHandle)
            } catch (ex: Exception) {
                // Graceful handling
            }
        }
    }

    fun openAppInfo(app: AppModel) {
        try {
            val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps
            if (launcherApps != null) {
                launcherApps.startAppDetailsActivity(
                    ComponentName(app.packageName, app.className),
                    app.userHandle,
                    null,
                    null
                )
                return
            }
        } catch (_: Exception) {
            // Fallback to raw settings intent
        }
        try {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", app.packageName, null)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
            // Fallback
        }
    }

    fun uninstallApp(app: AppModel) {
        try {
            val intent = Intent(Intent.ACTION_DELETE).apply {
                data = Uri.fromParts("package", app.packageName, null)
                putExtra(Intent.EXTRA_USER, app.userHandle)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
            // Fallback
        }
    }

    fun searchWeb(query: String, engine: WebSearchEngine = WebSearchEngine.SYSTEM) {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return
        val urlTemplate = engine.queryUrl
        if (urlTemplate != null) {
            try {
                val url = urlTemplate.replace("%s", Uri.encode(trimmed))
                val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(browserIntent)
                return
            } catch (_: Exception) {
                // Fall back to system web search below
            }
        }
        try {
            val intent = Intent(Intent.ACTION_WEB_SEARCH).apply {
                putExtra(SearchManager.QUERY, trimmed)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            try {
                val url = "https://www.google.com/search?q=" + URLEncoder.encode(trimmed, "UTF-8")
                val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(webIntent)
            } catch (ex: Exception) {
                // Fallback
            }
        }
    }

    fun openClock() {
        try {
            val intent = Intent(AlarmClock.ACTION_SHOW_ALARMS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            try {
                val intent = Intent(Intent.ACTION_MAIN).apply {
                    addCategory("android.intent.category.APP_CLOCK")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            } catch (ex: Exception) {
                // Fallback
            }
        }
    }

    fun openCalendar() {
        try {
            val builder = CalendarContract.CONTENT_URI.buildUpon().appendPath("time")
            val intent = Intent(Intent.ACTION_VIEW).apply {
                data = builder.build()
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            try {
                val intent = Intent(Intent.ACTION_MAIN).apply {
                    addCategory(Intent.CATEGORY_APP_CALENDAR)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            } catch (ex: Exception) {
                // Fallback
            }
        }
    }
}

