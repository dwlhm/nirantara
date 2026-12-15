package com.velocity.launcher.ui.compose

import com.velocity.launcher.data.WallpaperCrop
import com.velocity.launcher.R
import com.velocity.launcher.data.Suggestions
import com.velocity.launcher.ui.compose.components.RAIL_NIRANTARA_ENTRY
import android.os.Looper
import android.os.Handler
import android.os.Build
import android.app.WallpaperManager
import android.app.Application
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ShortcutInfo
import android.net.Uri
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.velocity.launcher.data.AppModel
import com.velocity.launcher.data.listedApps
import com.velocity.launcher.data.AppIconLoader
import com.velocity.launcher.data.AppRepository
import com.velocity.launcher.data.BackgroundType
import com.velocity.launcher.data.BatteryMonitor
import com.velocity.launcher.data.ColorTone
import com.velocity.launcher.data.ExtractedColors
import com.velocity.launcher.data.LauncherNotificationListenerService
import com.velocity.launcher.data.CustomLabels
import java.util.UUID
import android.os.UserHandle
import com.velocity.launcher.data.Folders
import com.velocity.launcher.data.ItemState
import com.velocity.launcher.data.Space
import com.velocity.launcher.data.SpaceListing
import com.velocity.launcher.data.Spaces
import com.velocity.launcher.data.Folder
import com.velocity.launcher.data.AppKey
import com.velocity.launcher.data.PendingWidgetAdd
import com.velocity.launcher.data.ShortcutRef
import com.velocity.launcher.data.PinnedShortcuts
import com.velocity.launcher.data.WIDGET_ROW_HEIGHT_DP
import com.velocity.launcher.ui.compose.components.SettingsPage
import com.velocity.launcher.ui.compose.components.backTarget
import com.velocity.launcher.ui.compose.components.defaultWidgetCells
import com.velocity.launcher.ui.compose.components.widgetCellDpForScreen
import com.velocity.launcher.ui.widget.CellRect
import com.velocity.launcher.ui.gestures.LauncherAccessibilityService
import com.velocity.launcher.ui.gestures.HomeGestures
import com.velocity.launcher.ui.widget.LegacyWidgetPlacement
import com.velocity.launcher.ui.widget.WidgetCellMigration
import com.velocity.launcher.ui.widget.WidgetGrid2D
import com.velocity.launcher.ui.widget.placeNewWidgetCell as storeNewWidgetCell
import com.velocity.launcher.data.HomeChanges
import com.velocity.launcher.data.WidgetAddLedger
import com.velocity.launcher.data.WidgetAddStore
import com.velocity.launcher.data.WidgetHostIds
import com.velocity.launcher.data.LauncherBackup
import com.velocity.launcher.data.PreferencesManager
import com.velocity.launcher.data.ProfileController
import com.velocity.launcher.data.ProfileStatus
import com.velocity.launcher.data.UserProfileType
import com.velocity.launcher.data.WebSearchEngine
import com.velocity.launcher.util.AppLockHelper
import com.velocity.launcher.data.ScrollbarPosition
import com.velocity.launcher.data.ScrollbarVerticalAlignment
import com.velocity.launcher.data.SolidColorPreset
import com.velocity.launcher.data.TopSpacingMode
import com.velocity.launcher.data.WallpaperColorExtractor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File

/** Wallpaper file revision that the cached raster and palette below belong to. */
private data class WallpaperRevision(val path: String, val lastModified: Long, val sizeBytes: Long)

private data class CachedWallpaperBitmap(val revision: WallpaperRevision, val bitmap: ImageBitmap)

private data class CachedWallpaperPalette(val revision: WallpaperRevision, val colors: ExtractedColors)

/**
 * Idle time before a search ranking pass runs. The ranking itself already happens off the main
 * thread, so this only exists to collapse a burst of keystrokes into a single pass. It is kept
 * well under the point where results read as laggy, because the same callback also serves
 * deliberate single changes (tapping a recent search, tapping clear).
 */
private const val SEARCH_DEBOUNCE_MS = 100L

/**
 * Broadcasts that invalidate the cached app list. Package data events change which activities
 * `LauncherApps` returns; locale and managed profile events change labels or the profile set.
 */
private const val PACKAGE_DATA_SCHEME = "package"

private val APP_LIST_INVALIDATION_ACTIONS = arrayOf(
    Intent.ACTION_PACKAGE_ADDED,
    Intent.ACTION_PACKAGE_REMOVED,
    Intent.ACTION_PACKAGE_CHANGED,
    Intent.ACTION_PACKAGE_REPLACED,
    Intent.ACTION_PACKAGE_FULLY_REMOVED
)

/**
 * The single top widget id the header falls back to, from the active space's own list only. The
 * stored single id from before lists (top_widget_id) is Biasa's and already read into Biasa's list,
 * so falling back to it showed Biasa's widget in every space with none of its own.
 */
internal fun headerTopWidgetId(spaceTopWidgetIds: List<Int>): Int = spaceTopWidgetIds.firstOrNull() ?: -1

/** The A-Z section a label files under; anything not starting with A-Z goes to "#". */
internal fun sectionLetter(label: String): String {
    val first = label.firstOrNull()?.uppercaseChar() ?: '#'
    return if (first in 'A'..'Z') first.toString() else "#"
}

class LauncherViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = AppRepository(application)
    private val preferencesManager = PreferencesManager(application)
    private val batteryMonitor = BatteryMonitor(application)

    /**
     * Decoded wallpaper raster, retained because two surfaces genuinely render it: the full screen
     * background and the settings thumbnail. It is rebuilt only when the wallpaper file itself
     * changes, never on every [loadApps].
     */
    private var wallpaperBitmapCache: CachedWallpaperBitmap? = null
    private var wallpaperPaletteCache: CachedWallpaperPalette? = null

    /**
     * Widget ids taken off the screen whose undo is still offered. AppWidgetService keeps them until
     * the undo is dismissed, so the sweep counts them as in use (widgetAddLedger). Memory only: after
     * a process death they are swept, which completes the removal.
     */
    private val heldWidgetIds = mutableSetOf<Int>()
    private val defaultFolderName: String get() = getApplication<Application>().getString(R.string.folder_default_name)
    private var undoTokens = 0L

    private val _state = MutableStateFlow(LauncherState())
    val state: StateFlow<LauncherState> = _state.asStateFlow()

    /**
     * Serializes app-list reloads. A request arriving while a load runs joins that load instead of
     * starting a competing full reload, which is what turned removing N widgets into N concurrent
     * `LauncherApps` queries.
     */
    private val appLoadMutex = Mutex()

    /**
     * Set when the app list must be re-read: either a local mutation or a package event. Starts
     * set because no load has run yet, so the first [loadApps] in `init` is never skipped.
     */
    @Volatile
    private var appLoadPending = true

    /** Pending debounced search ranking, cancelled when the query or the search sheet changes. */
    private var searchRankingJob: Job? = null

    /** Non-null only while [packageChangeReceiver] is registered. */
    private var packageChangeReceiver: BroadcastReceiver? = null

    /** Snapshot from the last [performAppLoad], so notification/mute changes can refresh the foreign dot immediately. */
    @Volatile
    private var lastAllApps: List<AppModel> = emptyList()

    @Volatile
    private var lastShownAppIds: Set<String> = emptySet()

    init {
        initBatteryMonitoring()
        _state.update { it.copy(badgeMutedApps = preferencesManager.badgeMutedApps) }
        initNotificationMonitoring()
        initPackageChangeMonitoring()
        initSystemWallpaperColors()
        loadApps()
        // A shortcut or widget pinned from another app (PinItemActivity): the first value is what
        // the load above already read.
        viewModelScope.launch {
            HomeChanges.revision.drop(1).collect {
                syncTopWidgets()
                reloadAppsAfterMutation()
            }
        }
    }

    private var wallpaperColorsListener: Any? = null

    /**
     * The system wallpaper's colours, for keeping text legible over it (Legibility). WallpaperColors
     * needs API 27 and no permission; below that, or when the wallpaper reports none, the list stays
     * empty and the launcher assumes anything from black to white.
     */
    private fun initSystemWallpaperColors() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1) return
        val manager = WallpaperManager.getInstance(getApplication())
        fun publish(colors: android.app.WallpaperColors?) {
            val list = listOfNotNull(colors?.primaryColor, colors?.secondaryColor, colors?.tertiaryColor)
                .map { Color(it.toArgb()) }
            _state.update { it.copy(systemWallpaperColors = list) }
        }
        runCatching { publish(manager.getWallpaperColors(WallpaperManager.FLAG_SYSTEM)) }
        val listener = WallpaperManager.OnColorsChangedListener { colors, which ->
            if (which and WallpaperManager.FLAG_SYSTEM != 0) publish(colors)
        }
        runCatching { manager.addOnColorsChangedListener(listener, Handler(Looper.getMainLooper())) }
        wallpaperColorsListener = listener
    }

    /**
     * Watches for events that change the installed app list, so resuming into an unchanged launcher
     * can skip the reload entirely. If the receiver cannot be registered the flag is left
     * permanently set, which degrades to reloading on every resume.
     */
    private fun initPackageChangeMonitoring() {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                appLoadPending = true
            }
        }
        // Package events are broadcast with a "package:" data URI, so that scheme must be part of
        // the filter. The remaining actions carry no data and are matched by a second filter.
        val packageFilter = IntentFilter().apply {
            APP_LIST_INVALIDATION_ACTIONS.forEach { addAction(it) }
            addDataScheme(PACKAGE_DATA_SCHEME)
        }
        val systemFilter = IntentFilter().apply {
            addAction(Intent.ACTION_LOCALE_CHANGED)
            addAction(Intent.ACTION_MANAGED_PROFILE_ADDED)
            addAction(Intent.ACTION_MANAGED_PROFILE_REMOVED)
            addAction(Intent.ACTION_MANAGED_PROFILE_AVAILABLE)
            addAction(Intent.ACTION_MANAGED_PROFILE_UNAVAILABLE)
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.VANILLA_ICE_CREAM) {
                addAction(Intent.ACTION_PROFILE_AVAILABLE)
                addAction(Intent.ACTION_PROFILE_UNAVAILABLE)
            }
        }
        try {
            val application = getApplication<Application>()
            ContextCompat.registerReceiver(
                application,
                receiver,
                packageFilter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            ContextCompat.registerReceiver(
                application,
                receiver,
                systemFilter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            packageChangeReceiver = receiver
        } catch (e: Exception) {
            // Registration failed, so stay permanently dirty and keep the previous reload behaviour.
            appLoadPending = true
        }
    }

    override fun onCleared() {
        super.onCleared()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            (wallpaperColorsListener as? WallpaperManager.OnColorsChangedListener)?.let {
                runCatching { WallpaperManager.getInstance(getApplication()).removeOnColorsChangedListener(it) }
            }
        }
        packageChangeReceiver?.let {
            try {
                getApplication<Application>().unregisterReceiver(it)
            } catch (e: IllegalArgumentException) {
                // Already unregistered with the context.
            }
        }
        packageChangeReceiver = null
        searchRankingJob?.cancel()
    }

    private fun initBatteryMonitoring() {
        viewModelScope.launch {
            batteryMonitor.batteryState.collectLatest { battery ->
                _state.update { it.copy(batteryState = battery) }
            }
        }
    }

    private fun initNotificationMonitoring() {
        viewModelScope.launch {
            LauncherNotificationListenerService.notifiedApps
                .collectLatest { keys ->
                    _state.update { current ->
                        current.copy(
                            notifiedApps = keys,
                            foreignNotification = Spaces.hasForeignNotification(
                                space = current.activeSpace,
                                allApps = lastAllApps,
                                shownAppIds = lastShownAppIds,
                                notifiedApps = keys,
                                mutedApps = current.badgeMutedApps
                            )
                        )
                    }
                }
        }
    }

    /**
     * Reloads the app list, unless nothing has invalidated it since the last load. Callers that
     * changed launcher state themselves must use [reloadAppsAfterMutation] instead, which always
     * schedules a load.
     *
     * Concurrent requests collapse: the first one performs the load and any request arriving while
     * it runs joins it, so N simultaneous callers cause at most one extra follow-up load instead of
     * N concurrent full reloads.
     */
    fun loadApps() {
        if (!appLoadPending) return
        viewModelScope.launch(Dispatchers.IO) {
            appLoadMutex.withLock {
                if (!appLoadPending) return@withLock
                appLoadPending = false
                // Left cleared only here, not after the load: an app event arriving while the load
                // runs must set it again so the next request picks the change up.
                performAppLoad()
            }
        }
    }

    /** Schedules a reload after [LauncherViewModel] changed preferences the app list derives from. */
    private fun reloadAppsAfterMutation() {
        appLoadPending = true
        loadApps()
    }

    private suspend fun performAppLoad() {
        if (_state.value.allApps.isEmpty()) {
            _state.update { it.copy(isLoading = true) }
        }
        val apps = repository.loadApps()

        val scrollbarPos = preferencesManager.scrollbarPosition
        val scrollbarVertAlign = preferencesManager.scrollbarVerticalAlignment
        val bgType = preferencesManager.backgroundType
        val colorTone = preferencesManager.colorTone
        val topSpacing = preferencesManager.topSpacingMode
        val haptic = preferencesManager.hapticFeedbackEnabled
        val iconShape = preferencesManager.iconShape
        val themedIcons = preferencesManager.themedIcons
        val hideAppIcons = preferencesManager.hideAppIcons
        val installedIconPacks = AppIconLoader.get(getApplication()).installedIconPacks()
        // A pack that was uninstalled reads as none.
        val iconPack = preferencesManager.iconPack?.takeIf { pack -> installedIconPacks.any { it.packageName == pack } }
        val iconOverrides = preferencesManager.iconOverrides
        val allowResizeBelowMin = preferencesManager.allowWidgetResizeBelowMin
        val topWidgetIds = preferencesManager.getTopWidgetIds(preferencesManager.activeSpaceId)
        val history = preferencesManager.getSearchHistory()
        val launchCounts = preferencesManager.getSearchLaunchCounts()
        val savedWallpaperPath = preferencesManager.customWallpaperPath
        val savedAdaptiveAccentInt = preferencesManager.adaptiveAccentColor
        val solidPreset = preferencesManager.solidColorPreset
        val solidBgInt = preferencesManager.solidBackgroundColor
        val solidAccentInt = preferencesManager.solidAccentColor
        val filterOpacity = preferencesManager.wallpaperFilterOpacity
        val filterColorInt = preferencesManager.wallpaperFilterColor

        var wallpaperBitmap: ImageBitmap? = null
        var extractedColorsList: List<Color> = emptyList()
        var pictureColors: List<Color> = emptyList()
        var adaptiveAccent: Color? = savedAdaptiveAccentInt?.let { Color(it) }

        val wallpaperFile = savedWallpaperPath?.let { File(it) }
        if (wallpaperFile == null) {
            clearWallpaperCaches()
        } else if (wallpaperFile.exists() && wallpaperFile.length() > 0) {
            val revision = wallpaperRevisionOf(wallpaperFile)

            // Palette comes from a 200 px sample instead of the full wallpaper, and is reused
            // until the wallpaper file itself changes.
            val extracted = wallpaperPaletteCache
                ?.takeIf { it.revision == revision }
                ?.colors
                ?: WallpaperColorExtractor.extractPaletteFromFile(wallpaperFile).also {
                    wallpaperPaletteCache = CachedWallpaperPalette(revision, it)
                }
            extractedColorsList = extracted.swatchColors.map { Color(it) }
            pictureColors = extracted.luminanceExtremes.map { Color(it) }
            if (adaptiveAccent == null) {
                adaptiveAccent = Color(extracted.primaryAccent)
            }

            // The display raster is only needed by the wallpaper surfaces, and is decoded once
            // per file revision instead of on every resume.
            wallpaperBitmap = wallpaperBitmapCache
                ?.takeIf { it.revision == revision }
                ?.bitmap
                ?: WallpaperColorExtractor.loadWallpaperBitmap(wallpaperFile)
                    ?.asImageBitmap()
                    ?.also { wallpaperBitmapCache = CachedWallpaperBitmap(revision, it) }
        } else {
            preferencesManager.clearCustomWallpaper()
            clearWallpaperCaches()
        }

        val profileStatus = ProfileController.inspect(getApplication())
        val (privateAppsRaw, mainApps) = apps.partition { it.profileType == UserProfileType.PRIVATE }
        val privateSpaceApps = if (profileStatus.hasPrivateSpace && !profileStatus.isPrivateSpaceLocked) {
            privateAppsRaw
        } else {
            emptyList()
        }
        val hiddenApps = mainApps.filter { it.isHidden }
        val visibleApps = mainApps.filter { !it.isHidden }
        val launcherPackage = getApplication<Application>().packageName
        // Everything the home list shows; search keeps using visibleApps, Nirantara included.
        val homeApps = listedApps(visibleApps, launcherPackage)

        // Folders show the visible apps they hold; those apps leave the A-Z list (a favourite one
        // still shows under Favourites, where the user put it). What shows follows the active space.
        val spaces = preferencesManager.spaces
        val activeSpaceId = preferencesManager.activeSpaceId
        val space = spaces.firstOrNull { it.id == activeSpaceId } ?: Spaces.biasa()
        val showingAllApps = _state.value.showingAllApps
        val effectiveSpace = if (showingAllApps && !space.showAlphaList) space.copy(showAlphaList = true) else space
        val storedFolders = preferencesManager.folders
        val serials = HashMap<UserHandle, Long>()
        val appKeyOf: (AppModel) -> AppKey = { app ->
            AppKey(app.packageName, app.className, serials.getOrPut(app.userHandle) { repository.userSerial(app.userHandle) })
        }
        val appsByKey = homeApps.associateBy(appKeyOf)
        val itemStates = preferencesManager.itemStates(activeSpaceId)
        val listing = SpaceListing.of(
            effectiveSpace, itemStates, homeApps, appsByKey, storedFolders, visibleApps, mainApps
        )
        val shownAppIds = listing.shownAppIds()
        val allSpaceStates = spaces.associate { candidate ->
            candidate.id to if (candidate.id == activeSpaceId) itemStates else preferencesManager.itemStates(candidate.id)
        }
        val allListableApps = listedApps(mainApps, launcherPackage)
        // Only read while the space lists favourites only, so shownAppIds is that space's own.
        val unshownAppCount = (allListableApps.size - shownAppIds.size).coerceAtLeast(0)
        lastAllApps = mainApps
        lastShownAppIds = shownAppIds

        val favOrder = preferencesManager.getFavoriteOrder(activeSpaceId)
        val favoriteApps = if (favOrder.isEmpty()) {
            listing.favorites
        } else {
            val rank = favOrder.withIndex().associate { (i, k) -> k to i }
            listing.favorites.sortedWith(compareBy<AppModel> { rank[it.appKey] ?: Int.MAX_VALUE }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.label })
        }
        val folders = listing.folders.map { FolderModel(it.folder.id, it.folder.name, it.apps, it.isFavorite) }
        val appFolderIds = folders.flatMap { folder -> folder.apps.map { it.id to folder.id } }.toMap()
        val nonFavoriteApps = listing.alphabetApps

        val sectionsMap = mutableMapOf<String, MutableList<AppModel>>()
        for (app in nonFavoriteApps) {
            sectionsMap.getOrPut(sectionLetter(app.label)) { mutableListOf() }.add(app)
        }
        val folderSections = folders.filterNot { it.isFavorite }.groupBy { sectionLetter(it.name) }

        // Pinned shortcuts are items like apps: favourite, listed A-Z, or hidden in this space.
        val pinnedRefs = preferencesManager.pinnedShortcuts
        val resolvedShortcuts = repository.resolveShortcuts(pinnedRefs)
        val shortcutsByState = resolvedShortcuts.groupBy { itemStates[Spaces.shortcutKey(repository.shortcutRef(it))] }
        val pinnedShortcuts = shortcutsByState[ItemState.FAVORITE].orEmpty()
        val listedShortcuts = if (effectiveSpace.showAlphaList) shortcutsByState[null].orEmpty() else emptyList()
        val shortcutSections = listedShortcuts.groupBy { sectionLetter(it.shortLabel?.toString().orEmpty()) }

        val sortedKeys = (sectionsMap.keys + folderSections.keys + shortcutSections.keys).sortedWith { a, b ->
            when {
                a == b -> 0
                a == "#" -> 1
                b == "#" -> -1
                else -> a.compareTo(b)
            }
        }

        val alphabetSections = sortedKeys.map { key ->
            AppAlphabetSection(
                letter = key,
                apps = sectionsMap[key]?.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.label }) ?: emptyList(),
                folders = folderSections[key]?.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name }) ?: emptyList(),
                shortcuts = shortcutSections[key]?.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.shortLabel?.toString().orEmpty() })
                    ?: emptyList()
            )
        }

        val availableAlphabet = buildList {
            add("★")
            for (sec in alphabetSections) {
                add(sec.letter)
            }
            add(RAIL_NIRANTARA_ENTRY)
        }

        val suggestions = Suggestions.of(listing.searchApps, launchCounts, includeHidden = space.crossSpaceSearch)

        _state.update { current ->
            val currentPopupKey = current.activePopupApp?.appKey
            val updatedPopupApp = if (currentPopupKey != null) {
                apps.firstOrNull { it.appKey == currentPopupKey } ?: current.activePopupApp
            } else null

            val currentSheetKey = current.activeBottomSheetApp?.appKey
            val updatedSheetApp = if (currentSheetKey != null) {
                apps.firstOrNull { it.appKey == currentSheetKey } ?: current.activeBottomSheetApp
            } else null

            current.copy(
                activePopupApp = updatedPopupApp,
                activeBottomSheetApp = updatedSheetApp,
                allApps = visibleApps,
                searchApps = listing.searchApps,
                favoriteApps = favoriteApps,
                pinnedShortcuts = pinnedShortcuts,
                pinnedShortcutRefs = pinnedRefs.toSet(),
                favoriteShortcutRefs = pinnedShortcuts.mapTo(HashSet()) { repository.shortcutRef(it) },
                hiddenShortcuts = shortcutsByState[ItemState.HIDDEN].orEmpty(),
                hiddenFolders = listing.hiddenFolders.map { FolderModel(it.folder.id, it.folder.name, it.apps) },
                alphabetSections = alphabetSections,
                availableAlphabet = availableAlphabet,
                folders = folders,
                favoriteFolders = folders.filter { it.isFavorite },
                appFolderIds = appFolderIds,
                // A folder that went away (its last app taken out) closes its sheet and pop-up.
                activeFolderSheetId = current.activeFolderSheetId?.takeIf { id -> folders.any { it.id == id } },
                activeFolderPopupId = current.activeFolderPopupId?.takeIf { id -> folders.any { it.id == id } },
                hiddenApps = hiddenApps,
                spaces = spaces,
                activeSpace = space,
                allInstalledApps = allListableApps,
                spaceItemStates = allSpaceStates,
                foreignNotification = Spaces.hasForeignNotification(
                    space = space,
                    allApps = mainApps,
                    shownAppIds = shownAppIds,
                    notifiedApps = current.notifiedApps,
                    mutedApps = current.badgeMutedApps
                ),
                unshownAppCount = unshownAppCount,
                profileStatus = profileStatus,
                privateSpaceApps = privateSpaceApps,
                topWidgetId = headerTopWidgetId(topWidgetIds),
                topWidgetIds = topWidgetIds,
                scrollbarPosition = scrollbarPos,
                scrollbarVerticalAlignment = scrollbarVertAlign,
                backgroundType = bgType,
                colorTone = colorTone,
                topSpacingMode = topSpacing,
                hapticFeedbackEnabled = haptic,
                iconShape = iconShape,
                themedIcons = themedIcons,
                forcedMonochrome = preferencesManager.forcedMonochrome,
                hideAppIcons = hideAppIcons,
                iconPack = iconPack,
                installedIconPacks = installedIconPacks,
                iconOverrides = iconOverrides,
                webSearchEngine = preferencesManager.webSearchEngine,
                lockHiddenApps = preferencesManager.lockHiddenApps,
                lockedApps = preferencesManager.lockedApps,
                canUseBiometricLock = AppLockHelper.canAuthenticate(getApplication()),
                allowWidgetResizeBelowMin = allowResizeBelowMin,
                recentSearches = history,
                suggestions = suggestions,
                customWallpaperBitmap = wallpaperBitmap,
                customWallpaperPath = if (wallpaperBitmap != null) savedWallpaperPath else null,
                pictureWallpaperColors = if (wallpaperBitmap != null) pictureColors else emptyList(),
                wallpaperColors = extractedColorsList,
                adaptiveAccentColor = adaptiveAccent,
                solidColorPreset = solidPreset,
                solidBackgroundColor = Color(solidBgInt),
                solidAccentColor = Color(solidAccentInt),
                wallpaperFilterOpacity = filterOpacity,
                wallpaperFilterColor = Color(filterColorInt),
                isLoading = false
            )
        }
    }

    // Custom Wallpaper & Color Management
    /** The picked picture is framed first (WallpaperFramer); it is set by [confirmWallpaperDraft]. */
    fun onWallpaperPicked(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val bitmap = WallpaperColorExtractor.decodeForFraming(getApplication(), uri) ?: return@launch
            wallpaperDraftBitmap = bitmap
            _state.update { it.copy(wallpaperDraft = bitmap.asImageBitmap()) }
        }
    }

    private var wallpaperDraftBitmap: android.graphics.Bitmap? = null

    /** Sets the [rect] part of the framed picture as the wallpaper. */
    fun confirmWallpaperDraft(rect: WallpaperCrop.Rect) {
        val bitmap = wallpaperDraftBitmap ?: return
        if (_state.value.pendingUndo is PendingUndo.RemovedWallpaper) _state.update { it.copy(pendingUndo = null) }
        viewModelScope.launch(Dispatchers.IO) {
            val file = WallpaperColorExtractor.saveCrop(getApplication(), bitmap, rect)
            wallpaperDraftBitmap = null
            _state.update { it.copy(wallpaperDraft = null) }
            if (file != null) applyWallpaperFile(file)
        }
    }

    fun cancelWallpaperDraft() {
        wallpaperDraftBitmap = null
        _state.update { it.copy(wallpaperDraft = null) }
    }

    fun setCustomWallpaper(uri: Uri) {
        // The new picture replaces the file an undo would bring back, and finishing that undo must
        // not delete the new one: the offer simply ends here.
        if (_state.value.pendingUndo is PendingUndo.RemovedWallpaper) _state.update { it.copy(pendingUndo = null) }
        viewModelScope.launch(Dispatchers.IO) {
            val file = WallpaperColorExtractor.copyUriToInternalStorage(getApplication(), uri)
            if (file != null) applyWallpaperFile(file)
        }
    }

    /** Makes [file] the in-app wallpaper: palette, accent, raster and state. Runs off the main thread. */
    private suspend fun applyWallpaperFile(file: File) {
        if (file.exists()) {
            val revision = wallpaperRevisionOf(file)
            // The palette is sampled from a 200 px copy, not from the display sized raster.
            val extracted = WallpaperColorExtractor.extractPaletteFromFile(file).also {
                wallpaperPaletteCache = CachedWallpaperPalette(revision, it)
            }
            val primaryAccent = extracted.primaryAccent
            preferencesManager.setCustomWallpaper(file.absolutePath, primaryAccent)
            preferencesManager.backgroundType = BackgroundType.WALLPAPER
            val imageBitmap = WallpaperColorExtractor.loadWallpaperBitmap(file)
                ?.asImageBitmap()
                ?.also { wallpaperBitmapCache = CachedWallpaperBitmap(revision, it) }
            val paletteColors = extracted.swatchColors.map { Color(it) }
            val accentColor = Color(primaryAccent)

            _state.update {
                it.copy(
                    backgroundType = BackgroundType.WALLPAPER,
                    customWallpaperBitmap = imageBitmap,
                    customWallpaperPath = file.absolutePath,
                    pictureWallpaperColors = extracted.luminanceExtremes.map { Color(it) },
                    wallpaperColors = paletteColors,
                    adaptiveAccentColor = accentColor
                )
            }
        }
    }

    fun removeCustomWallpaper() {
        val path = preferencesManager.customWallpaperPath ?: return
        val accent = preferencesManager.adaptiveAccentColor
        offerUndo(PendingUndo.RemovedWallpaper(path, accent, ++undoTokens), appWidgetHost = null)
        viewModelScope.launch(Dispatchers.IO) {
            // The file stays until the undo is dismissed (finishUndo).
            preferencesManager.clearCustomWallpaper()
            clearWallpaperCaches()
            _state.update {
                it.copy(
                    customWallpaperBitmap = null,
                    customWallpaperPath = null,
                    pictureWallpaperColors = emptyList(),
                    wallpaperColors = emptyList(),
                    adaptiveAccentColor = null
                )
            }
        }
    }

    /**
     * Identity of one wallpaper file revision. Path, last-modified time and length together change
     * whenever the wallpaper is replaced, so they form the cache key for both the decoded raster and
     * the extracted palette.
     */
    private fun wallpaperRevisionOf(file: File): WallpaperRevision =
        WallpaperRevision(file.absolutePath, file.lastModified(), file.length())

    private fun clearWallpaperCaches() {
        wallpaperBitmapCache = null
        wallpaperPaletteCache = null
    }

    fun setAdaptiveAccentColor(color: Color?) {
        preferencesManager.adaptiveAccentColor = color?.toArgb()
        _state.update { it.copy(adaptiveAccentColor = color) }
    }

    fun setSolidPreset(preset: SolidColorPreset) = setSolidColorPreset(preset)

    fun setSolidColorPreset(preset: SolidColorPreset) {
        preferencesManager.solidColorPreset = preset
        if (preset != SolidColorPreset.CUSTOM) {
            val bg = preset.defaultBgColor
            val accent = preset.defaultAccentColor
            preferencesManager.solidBackgroundColor = bg
            preferencesManager.solidAccentColor = accent
            _state.update {
                it.copy(
                    solidColorPreset = preset,
                    solidBackgroundColor = Color(bg),
                    solidAccentColor = Color(accent)
                )
            }
        } else {
            _state.update { it.copy(solidColorPreset = preset) }
        }
    }

    fun setSolidBackgroundColor(color: Color) {
        val colorInt = color.toArgb()
        preferencesManager.solidBackgroundColor = colorInt
        preferencesManager.solidColorPreset = SolidColorPreset.CUSTOM
        _state.update {
            it.copy(
                solidBackgroundColor = color,
                solidColorPreset = SolidColorPreset.CUSTOM
            )
        }
    }

    fun setSolidAccentColor(color: Color) {
        val colorInt = color.toArgb()
        preferencesManager.solidAccentColor = colorInt
        preferencesManager.solidColorPreset = SolidColorPreset.CUSTOM
        _state.update {
            it.copy(
                solidAccentColor = color,
                solidColorPreset = SolidColorPreset.CUSTOM
            )
        }
    }

    fun setWallpaperFilterOpacity(opacity: Float) {
        preferencesManager.wallpaperFilterOpacity = opacity
        _state.update { it.copy(wallpaperFilterOpacity = opacity) }
    }

    fun setWallpaperFilterColor(color: Color) {
        val colorInt = color.toArgb()
        preferencesManager.wallpaperFilterColor = colorInt
        _state.update { it.copy(wallpaperFilterColor = color) }
    }

    // App Pinning / Favorite
    /** Favourites [app] in the active space, or drops the favourite; a hidden app cannot become one. */
    fun toggleFavorite(app: AppModel) {
        if (app.isHidden) return
        preferencesManager.setItemState(preferencesManager.activeSpaceId, app.appKey, if (app.isFavorite) null else ItemState.FAVORITE)
        // The reload re-resolves activeBottomSheetApp against the fresh list, which already carries
        // the new isFavorite, so a second state update for it would only cost a recomposition.
        reloadAppsAfterMutation()
    }

    /**
     * Pins [shortcut] to the list (listed A-Z, like an app) or unpins it, and brings LauncherApps'
     * pinned set in line so the system never pins something the list does not show (or the
     * reverse). An unpinned shortcut leaves every space.
     */
    fun togglePinnedShortcut(shortcut: ShortcutInfo) {
        viewModelScope.launch(Dispatchers.IO) {
            val ref = repository.shortcutRef(shortcut)
            val before = preferencesManager.pinnedShortcuts
            val after = PinnedShortcuts.toggle(before, ref)
            PinnedShortcuts.syncCalls(before, after).forEach { (key, ids) ->
                repository.pinShortcuts(key.first, key.second, ids)
            }
            preferencesManager.pinnedShortcuts = after
            if (ref !in after) preferencesManager.spaces.forEach { preferencesManager.setItemState(it.id, Spaces.shortcutKey(ref), null) }
            _state.update { it.copy(pinnedShortcutRefs = after.toSet(), activeShortcutSheet = null) }
            reloadAppsAfterMutation()
        }
    }

    fun openShortcutSheet(shortcut: ShortcutInfo) = _state.update { it.copy(activeShortcutSheet = shortcut) }

    fun closeShortcutSheet() = _state.update { it.copy(activeShortcutSheet = null) }

    /** Favourites a pinned shortcut in the active space, or drops the favourite. */
    fun toggleShortcutFavorite(shortcut: ShortcutInfo) {
        val ref = repository.shortcutRef(shortcut)
        val favorite = ref in _state.value.favoriteShortcutRefs
        preferencesManager.setItemState(preferencesManager.activeSpaceId, Spaces.shortcutKey(ref), if (favorite) null else ItemState.FAVORITE)
        closeShortcutSheet()
        reloadAppsAfterMutation()
    }

    fun hideShortcut(shortcut: ShortcutInfo) {
        val ref = repository.shortcutRef(shortcut)
        closeShortcutSheet()
        hideItem(shortcut.shortLabel?.toString().orEmpty(), Spaces.shortcutKey(ref), ref in _state.value.favoriteShortcutRefs)
    }

    fun unhideShortcut(shortcut: ShortcutInfo) = unhideItem(Spaces.shortcutKey(repository.shortcutRef(shortcut)))

    fun hideFolder(folder: FolderModel) {
        closeFolderSheet()
        hideItem(folder.name, Folders.favoriteKey(folder.id), folder.isFavorite)
    }

    fun unhideFolder(folder: FolderModel) = unhideItem(Folders.favoriteKey(folder.id))

    /** Hides a folder or shortcut in the active space, dropping its favourite, with an undo. */
    private fun hideItem(label: String, key: String, wasFavorite: Boolean) {
        val spaceId = preferencesManager.activeSpaceId
        preferencesManager.setItemState(spaceId, key, ItemState.HIDDEN)
        reloadAppsAfterMutation()
        offerUndo(PendingUndo.HiddenItem(label, spaceId, key, wasFavorite, ++undoTokens), appWidgetHost = null)
    }

    private fun unhideItem(key: String) {
        preferencesManager.setItemState(preferencesManager.activeSpaceId, key, null)
        reloadAppsAfterMutation()
    }

    fun shortcutRef(shortcut: ShortcutInfo): ShortcutRef = repository.shortcutRef(shortcut)

    private fun appKey(app: AppModel): AppKey = AppKey(app.packageName, app.className, repository.userSerial(app.userHandle))

    private fun updateFolders(change: (List<Folder>) -> List<Folder>) {
        preferencesManager.folders = change(preferencesManager.folders)
        reloadAppsAfterMutation()
    }

    /** Puts [app] in a new folder and opens that folder's sheet with its name ready to edit. */
    fun createFolderWith(app: AppModel) {
        val id = UUID.randomUUID().toString()
        closeBottomSheet()
        _state.update { it.copy(activeFolderSheetId = id, folderSheetStartsEditing = true) }
        updateFolders { Folders.create(it, id, defaultFolderName, appKey(app), defaultFolderName) }
    }

    fun moveAppToFolder(app: AppModel, folderId: String) = updateFolders { Folders.add(it, folderId, appKey(app)) }

    fun removeAppFromFolder(app: AppModel) = updateFolders { Folders.remove(it, appKey(app)) }

    fun moveFolderApp(folderId: String, app: AppModel, delta: Int) =
        updateFolders { Folders.reorderApp(it, folderId, appKey(app), delta) }

    fun moveSpace(spaceId: String, delta: Int) {
        if (spaceId == Spaces.BIASA_ID) return
        val current = preferencesManager.spaces.toMutableList()
        val index = current.indexOfFirst { it.id == spaceId }
        if (index <= 0) return
        // Biasa stays pinned at index 0.
        val target = (index + delta).coerceIn(1, current.lastIndex)
        if (target == index) return
        current.add(target, current.removeAt(index))
        preferencesManager.spaces = current
        reloadAppsAfterMutation()
    }

    fun moveFavoriteApp(spaceId: String, appKey: String, delta: Int) {
        val currentFavs = _state.value.allInstalledApps
            .filter { preferencesManager.itemStates(spaceId)[it.appKey] == ItemState.FAVORITE }
        val existingOrder = preferencesManager.getFavoriteOrder(spaceId)
        val rank = existingOrder.withIndex().associate { (i, k) -> k to i }
        val orderedKeys = currentFavs
            .sortedWith(compareBy<AppModel> { rank[it.appKey] ?: Int.MAX_VALUE }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.label })
            .map { it.appKey }
            .toMutableList()
        val index = orderedKeys.indexOf(appKey)
        if (index == -1) return
        val target = (index + delta).coerceIn(0, orderedKeys.lastIndex)
        if (target == index) return
        orderedKeys.add(target, orderedKeys.removeAt(index))
        preferencesManager.setFavoriteOrder(spaceId, orderedKeys)
        reloadAppsAfterMutation()
    }

    fun renameFolder(folderId: String, name: String) = updateFolders { Folders.rename(it, folderId, name) }

    /** Deletes the folder; its apps go back to the list and its favourite entry goes with it. */
    fun deleteFolder(folderId: String) {
        // The folder is gone from every space.
        preferencesManager.spaces.forEach { preferencesManager.setItemState(it.id, Folders.favoriteKey(folderId), null) }
        _state.update { it.copy(activeFolderSheetId = null, activeFolderPopupId = null) }
        updateFolders { Folders.delete(it, folderId) }
    }

    fun toggleFolderFavorite(folderId: String) {
        val spaceId = preferencesManager.activeSpaceId
        val key = Folders.favoriteKey(folderId)
        val favorite = preferencesManager.itemStates(spaceId)[key] == ItemState.FAVORITE
        preferencesManager.setItemState(spaceId, key, if (favorite) null else ItemState.FAVORITE)
        reloadAppsAfterMutation()
    }

    fun openFolderPopup(folderId: String) = _state.update { it.copy(activeFolderPopupId = folderId) }

    fun closeFolderPopup() = _state.update { it.copy(activeFolderPopupId = null) }

    fun openFolderSheet(folderId: String) =
        _state.update { it.copy(activeFolderPopupId = null, activeFolderSheetId = folderId, folderSheetStartsEditing = false) }

    fun closeFolderSheet() = _state.update { it.copy(activeFolderSheetId = null, folderSheetStartsEditing = false) }

    /** Turns [app]'s notification dot off, or back on. */
    fun toggleBadgeMuted(app: AppModel) {
        val current = preferencesManager.badgeMutedApps
        val next = if (app.appKey in current) current - app.appKey else current + app.appKey
        preferencesManager.badgeMutedApps = next
        _state.update { state ->
            state.copy(
                badgeMutedApps = next,
                foreignNotification = Spaces.hasForeignNotification(
                    space = state.activeSpace,
                    allApps = lastAllApps,
                    shownAppIds = lastShownAppIds,
                    notifiedApps = state.notifiedApps,
                    mutedApps = next
                )
            )
        }
    }

    /** Gives [app] its own name in the launcher; a blank name or its original name restores the original. */
    fun renameApp(app: AppModel, newLabel: String) {
        val key = CustomLabels.key(app.packageName, app.className, repository.userSerial(app.userHandle))
        preferencesManager.customLabels =
            CustomLabels.rename(preferencesManager.customLabels, key, newLabel, app.originalLabel ?: app.label)
        reloadAppsAfterMutation()
    }

    // App Hiding
    fun toggleHideApp(app: AppModel) {
        val nextHidden = !app.isHidden
        // Hiding a favourite drops the favourite (Spaces.withState); undo gives it back.
        preferencesManager.setItemState(preferencesManager.activeSpaceId, app.appKey, if (nextHidden) ItemState.HIDDEN else null)
        reloadAppsAfterMutation()
        closeBottomSheet()
        if (nextHidden) offerUndo(PendingUndo.HiddenApp(app, ++undoTokens), appWidgetHost = null)
    }

    fun unhideApp(app: AppModel) {
        preferencesManager.setItemState(preferencesManager.activeSpaceId, app.appKey, null)
        reloadAppsAfterMutation()
    }

    // Pop-up Widgets
    fun addAppPopupWidget(appKey: String, widgetId: Int) {
        preferencesManager.addPopupWidgetForApp(appKey, widgetId)
        val updatedIds = preferencesManager.getPopupWidgetsForApp(appKey)
        _state.update { current ->
            val updatedPopupApp = if (current.activePopupApp?.appKey == appKey) {
                current.activePopupApp.copy(popupWidgetIds = updatedIds)
            } else {
                current.activePopupApp
            }
            val updatedBottomSheetApp = if (current.activeBottomSheetApp?.appKey == appKey) {
                current.activeBottomSheetApp.copy(popupWidgetIds = updatedIds)
            } else {
                current.activeBottomSheetApp
            }
            current.copy(
                activePopupApp = updatedPopupApp,
                activeBottomSheetApp = updatedBottomSheetApp
            )
        }
        reloadAppsAfterMutation()
    }

    fun removeAppPopupWidget(appKey: String, widgetId: Int, appWidgetHost: AppWidgetHost? = null) {
        val snapshot = preferencesManager.removeWidget(widgetId)
        heldWidgetIds += widgetId
        syncAppWidgets(appKey)
        offerUndo(PendingUndo.RemovedWidget(snapshot, ++undoTokens), appWidgetHost)
    }

    /** Copies one app's widget list from prefs into the open popup or sheet and reloads the list. */
    private fun syncAppWidgets(appKey: String) {
        val updatedIds = preferencesManager.getPopupWidgetsForApp(appKey)
        _state.update { current ->
            val updatedPopupApp = if (current.activePopupApp?.appKey == appKey) {
                current.activePopupApp.copy(popupWidgetIds = updatedIds)
            } else {
                current.activePopupApp
            }
            val updatedBottomSheetApp = if (current.activeBottomSheetApp?.appKey == appKey) {
                current.activeBottomSheetApp.copy(popupWidgetIds = updatedIds)
            } else {
                current.activeBottomSheetApp
            }
            current.copy(
                activePopupApp = updatedPopupApp,
                activeBottomSheetApp = updatedBottomSheetApp,
                widgetsRevision = current.widgetsRevision + 1
            )
        }
        reloadAppsAfterMutation()
    }



    // Top Header Widgets
    /** Adds [widgetId] to the top grid of [spaceId]; the screen follows when that space is on it. */
    fun addTopWidget(spaceId: String, widgetId: Int) {
        preferencesManager.addTopWidgetId(spaceId, widgetId)
        syncTopWidgets()
    }

    fun removeTopWidget(widgetId: Int, appWidgetHost: AppWidgetHost? = null) {
        val snapshot = preferencesManager.removeWidget(widgetId)
        heldWidgetIds += widgetId
        syncTopWidgets()
        offerUndo(PendingUndo.RemovedWidget(snapshot, ++undoTokens), appWidgetHost)
    }

    private fun syncTopWidgets() {
        val ids = preferencesManager.getTopWidgetIds(preferencesManager.activeSpaceId)
        _state.update { current ->
            current.copy(
                topWidgetIds = ids,
                topWidgetId = headerTopWidgetId(ids),
                widgetsRevision = current.widgetsRevision + 1
            )
        }
    }

    fun removeTopWidget(appWidgetHost: AppWidgetHost? = null) {
        val ids = _state.value.topWidgetIds
        if (ids.size == 1) {
            removeTopWidget(ids.first(), appWidgetHost)
        } else if (ids.size > 1) {
            for (id in ids) {
                preferencesManager.removeWidget(id)
                appWidgetHost?.deleteAppWidgetId(id)
            }
            syncTopWidgets()
        } else {
            val first = _state.value.topWidgetId
            if (first != -1) {
                removeTopWidget(first, appWidgetHost)
            } else {
                preferencesManager.setTopWidgetIds(preferencesManager.activeSpaceId, emptyList())
                _state.update { it.copy(topWidgetId = -1, topWidgetIds = emptyList(), widgetsRevision = it.widgetsRevision + 1) }
            }
        }
    }

    // Freeform 8-Column Grid Placement: row (0..), startCol (0..7), span (1..8)




    // Widget Column Span (1..8) (legacy compatibility)


    private fun widgetAddLedger(host: AppWidgetHost) = WidgetAddLedger(
        host = object : WidgetHostIds {
            override fun allocate(): Int = host.allocateAppWidgetId()
            override fun delete(id: Int) = host.deleteAppWidgetId(id)
            override fun ids(): Set<Int> = host.appWidgetIds.toSet()
        },
        store = object : WidgetAddStore {
            override var pending: PendingWidgetAdd?
                get() = preferencesManager.pendingWidgetAdd
                set(value) { preferencesManager.pendingWidgetAdd = value }
            // Held ids count as shown: their removal can still be undone.
            override fun storedWidgetIds(): Set<Int> = preferencesManager.allStoredWidgetIds() + heldWidgetIds
            override fun place(add: PendingWidgetAdd) {
                val target = add.targetAppKey
                if (target != null) addAppPopupWidget(target, add.appWidgetId) else addTopWidget(add.spaceId, add.appWidgetId)
                placeNewWidgetCell(add, if (target != null) preferencesManager.getPopupWidgetsForApp(target) else preferencesManager.getTopWidgetIds(add.spaceId))
            }
            override fun removeSpace(spaceId: String): Set<Int> = preferencesManager.removeSpaceWidgets(spaceId)
        }
    )

    /**
     * Gives a just-added widget the free cells nearest the top of its container, at the size picked
     * (in cells) or the provider's default.
     */
    private fun placeNewWidgetCell(add: PendingWidgetAdd, containerIds: List<Int>) {
        val (sx, sy) = if (add.spanX != null && add.spanY != null) add.spanX to add.spanY else {
            val cellDp = widgetCellDpForScreen(getApplication<Application>().resources.configuration.screenWidthDp)
            AppWidgetManager.getInstance(getApplication()).getAppWidgetInfo(add.appWidgetId)
                ?.let { defaultWidgetCells(it, cellDp) } ?: (WidgetGrid2D.DEFAULT_COLUMNS to 1)
        }
        storeNewWidgetCell(preferencesManager, add.appWidgetId, containerIds, sx, sy)
        _state.update { it.copy(widgetsRevision = it.widgetsRevision + 1) }
    }

    /** Allocates a widget id and records the add before any bind or configure activity starts. Main thread only. */
    fun beginWidgetAdd(host: AppWidgetHost, targetAppKey: String?, spanX: Int?, spanY: Int?): Int =
        widgetAddLedger(host).begin(targetAppKey, spanX, spanY, preferencesManager.activeSpaceId).appWidgetId

    /**
     * Deletes [spaceId] (never Biasa): its top widgets and their host ids, a top widget add still
     * pending for it, and its favourites and hidden items; the screen goes to Biasa if it was on
     * it. Main thread only, like every ledger call.
     */
    fun deleteSpace(host: AppWidgetHost, spaceId: String) {
        if (spaceId == Spaces.BIASA_ID) return
        widgetAddLedger(host).deleteSpace(spaceId)
        preferencesManager.removeSpaceItems(spaceId)
        val wasActive = preferencesManager.activeSpaceId == spaceId
        if (wasActive) {
            preferencesManager.activeSpaceId = Spaces.BIASA_ID
            _state.update { it.copy(showingAllApps = false) }
        }
        preferencesManager.spaces = preferencesManager.spaces.filter { it.id != spaceId }
        syncTopWidgets()
        if (wasActive) {
            syncWorkProfileWithSpace(preferencesManager.spaces.firstOrNull { it.id == Spaces.BIASA_ID } ?: Spaces.biasa())
        }
        reloadAppsAfterMutation()
    }

    // Spaces UI
    fun openSpaceSwitcher() = _state.update { it.copy(isSpaceSwitcherOpen = true) }

    fun closeSpaceSwitcher() = _state.update { it.copy(isSpaceSwitcherOpen = false) }

    /**
     * Switches the active space by hand: updates storage, clears any temporary "Lihat semua app"
     * expansion and open popups/sheets/undo offers, then reloads widgets and the app list.
     */
    fun switchSpace(id: String) {
        preferencesManager.activeSpaceId = id
        _state.value.pendingUndo?.let { finish(it, appWidgetHost = null) }
        _state.update {
            it.copy(
                isSpaceSwitcherOpen = false,
                showingAllApps = false,
                pendingUndo = null,
                activeFolderPopupId = null,
                activeFolderSheetId = null,
                folderSheetStartsEditing = false,
                activeBottomSheetApp = null,
                activeBottomSheetShortcuts = emptyList(),
                activePopupApp = null,
                activePopupShortcuts = emptyList(),
                activeShortcutSheet = null
            )
        }
        syncTopWidgets()
        val nextSpace = preferencesManager.spaces.firstOrNull { it.id == id } ?: Spaces.biasa()
        syncWorkProfileWithSpace(nextSpace)
        reloadAppsAfterMutation()
    }

    private fun syncWorkProfileWithSpace(space: Space) {
        val status = ProfileController.inspect(getApplication())
        if (status.hasWorkProfile && status.isWorkProfilePaused != space.pauseWorkProfile) {
            ProfileController.setWorkProfilePaused(getApplication(), space.pauseWorkProfile)
        }
    }

    /** Manually pauses or resumes the managed Work Profile via OS Quiet Mode. */
    fun toggleWorkProfilePaused() {
        val status = ProfileController.inspect(getApplication())
        if (!status.hasWorkProfile) return
        val nextPaused = !status.isWorkProfilePaused
        ProfileController.setWorkProfilePaused(getApplication(), nextPaused)
        _state.update {
            it.copy(
                isSpaceSwitcherOpen = false,
                profileStatus = status.copy(isWorkProfilePaused = nextPaused)
            )
        }
        reloadAppsAfterMutation()
    }

    /** Locks or unlocks Android 15 Private Space via OS Quiet Mode. */
    fun togglePrivateSpaceLocked() {
        val status = ProfileController.inspect(getApplication())
        if (!status.hasPrivateSpace) return
        val nextLocked = !status.isPrivateSpaceLocked
        ProfileController.setPrivateSpaceLocked(getApplication(), nextLocked)
        reloadAppsAfterMutation()
    }

    /** Temporarily shows all apps in a favourites-only space without changing stored settings. */
    fun showAllAppsInSpace() {
        if (_state.value.showingAllApps) return
        _state.update { it.copy(showingAllApps = true) }
        reloadAppsAfterMutation()
    }

    /** Opens the two-step "Space baru" flow. */
    fun openNewSpace() = _state.update { it.copy(isSpaceSwitcherOpen = false, isNewSpaceOpen = true) }

    fun closeNewSpace() = _state.update { it.copy(isNewSpaceOpen = false) }

    /** Opens "Atur space" for editing spaces and their per-app states. */
    fun openSpaceSettings() = _state.update { it.copy(isSpaceSwitcherOpen = false, isSpaceSettingsOpen = true) }

    fun closeSpaceSettings() = _state.update { it.copy(isSpaceSettingsOpen = false) }

    /** Creates a new space with its initial per-app [itemStates], switches to it, and closes the flow. */
    fun createSpace(
        name: String,
        iconKey: String,
        showAlphaList: Boolean,
        crossSpaceSearch: Boolean,
        foreignBadges: Boolean,
        itemStates: Map<String, ItemState>
    ) {
        val trimmed = name.trim().take(Spaces.NAME_MAX_LENGTH)
        if (trimmed.isEmpty()) return
        val id = UUID.randomUUID().toString()
        val space = Space(
            id = id,
            name = trimmed,
            iconKey = iconKey,
            showAlphaList = showAlphaList,
            crossSpaceSearch = crossSpaceSearch,
            foreignBadges = foreignBadges
        )
        preferencesManager.spaces = preferencesManager.spaces + space
        itemStates.forEach { (key, state) ->
            preferencesManager.setItemState(id, key, state)
        }
        _state.update { it.copy(isNewSpaceOpen = false) }
        switchSpace(id)
    }

    /** Updates an existing space's metadata/flags (name, icon, toggles) in stored order. */
    fun updateSpace(updated: Space) {
        val current = preferencesManager.spaces
        if (current.none { it.id == updated.id }) return
        preferencesManager.spaces = current.map { if (it.id == updated.id) updated else it }
        if (updated.id == preferencesManager.activeSpaceId) {
            syncWorkProfileWithSpace(updated)
        }
        reloadAppsAfterMutation()
    }

    /** Updates one app's [ItemState] (FAVORITE, HIDDEN, or null = plain) in [spaceId]. */
    fun setSpaceAppState(spaceId: String, appKey: String, state: ItemState?) {
        preferencesManager.setItemState(spaceId, appKey, state)
        reloadAppsAfterMutation()
    }

    /** The pending add's bind or configure activity returned. Main thread only. */
    fun completeWidgetAdd(host: AppWidgetHost, ok: Boolean) {
        widgetAddLedger(host).complete(ok)
    }

    val pendingWidgetAddId: Int? get() = preferencesManager.pendingWidgetAdd?.appWidgetId

    /**
     * Frees widget ids the host holds but nothing shows (spec/widget_lifecycle). Main thread only,
     * so it never runs between an allocation and the write of its pending entry.
     */
    fun sweepWidgetIds(host: AppWidgetHost, freshStart: Boolean) {
        runCatching { widgetAddLedger(host).sweep(freshStart) }
    }

    /**
     * The cells of one widget container on the 2D grid. Widgets without a stored cell are moved
     * over from the 8-column placement (or placed at their default size) once, persisted, and their
     * legacy keys dropped, so each widget has a single source for its size.
     */
    fun resolveWidgetCells(ids: List<Int>, cellDp: Float, gapDp: Float): Map<Int, CellRect> {
        val existing = ids.mapNotNull { id -> preferencesManager.getWidgetCell(id)?.let { id to it } }.toMap()
        val grid = WidgetGrid2D()
        if (existing.size == ids.size && grid.isValid(existing)) {
            return ids.associateWithTo(LinkedHashMap()) { existing.getValue(it) }
        }
        val legacy = ids.filter { it !in existing }.mapNotNull { id ->
            preferencesManager.getWidgetGridPlacement(id)?.let { p ->
                val heightDp = preferencesManager.getWidgetCustomHeight(id) ?: (p.spanY * WIDGET_ROW_HEIGHT_DP).takeIf { it > 0 }
                id to LegacyWidgetPlacement(p.row, p.startCol, p.spanX, heightDp)
            }
        }.toMap()
        val manager = AppWidgetManager.getInstance(getApplication())
        val defaultSize: (Int) -> Pair<Int, Int> = { id ->
            manager.getAppWidgetInfo(id)?.let { defaultWidgetCells(it, cellDp, gapDp) } ?: (WidgetGrid2D.DEFAULT_COLUMNS to 1)
        }
        val cells = WidgetCellMigration.complete(existing, ids, legacy, defaultSize, cellDp, gapDp, grid)
        preferencesManager.setWidgetCells(cells.filter { (id, rect) -> existing[id] != rect })
        ids.filter { it !in existing }.forEach { id ->
            preferencesManager.removeWidgetGridPlacement(id)
            preferencesManager.setWidgetCustomSpan(id, null)
            preferencesManager.setWidgetCustomHeight(id, null)
        }
        return cells
    }

    /** A widget provider changed (installed, updated, removed) or a widget was reconfigured. */
    fun onWidgetProvidersChanged() {
        _state.update { it.copy(widgetsRevision = it.widgetsRevision + 1) }
    }

    fun saveWidgetCells(cells: Map<Int, CellRect>) {
        preferencesManager.setWidgetCells(cells)
        _state.update { it.copy(widgetsRevision = it.widgetsRevision + 1) }
    }

    fun cleanupOrphanedWidgets() {
        viewModelScope.launch(Dispatchers.IO) {
            val appWidgetManager = AppWidgetManager.getInstance(getApplication())
            val stored = preferencesManager.allStoredWidgetIds()
            // Nothing is configured, so there is no stale id to find and no reason to pay for a
            // Binder round trip per id on every resume.
            if (stored.isEmpty()) return@launch
            val valid = stored.filter { id -> runCatching { appWidgetManager.getAppWidgetInfo(id) != null }.getOrDefault(false) }.toSet()
            preferencesManager.removeInvalidWidgetIds(valid)
        }
    }

    // Active In-Situ Editing Container
    fun setActiveEditingContainer(containerKey: String?) {
        _state.update { it.copy(activeEditingContainerKey = containerKey) }
    }

    // App Actions
    fun launchApp(app: AppModel, fromSearch: Boolean = false) {
        if (app.packageName == getApplication<Application>().packageName) {
            preferencesManager.recordAppLaunchFromSearch(app.appKey)
            if (fromSearch) {
                if (_state.value.searchQuery.isNotBlank()) {
                    preferencesManager.addSearchQuery(_state.value.searchQuery)
                }
                closeSearch()
            }
            openSettingsScreen()
            return
        }

        preferencesManager.recordAppLaunchFromSearch(app.appKey)
        if (fromSearch) {
            if (_state.value.searchQuery.isNotBlank()) {
                preferencesManager.addSearchQuery(_state.value.searchQuery)
            }
            closeSearch()
        }
        repository.launchApp(app)
    }

    fun launchShortcut(shortcut: ShortcutInfo) {
        closePopup()
        closeBottomSheet()
        repository.launchShortcut(shortcut)
    }

    fun openDefaultLauncherSettings() {
        com.velocity.launcher.util.DefaultLauncherHelper.openDefaultLauncherSettings(getApplication())
    }

    fun openAppInfo(app: AppModel) {
        closeBottomSheet()
        repository.openAppInfo(app)
    }

    fun uninstallApp(app: AppModel) {
        closeBottomSheet()
        repository.uninstallApp(app)
    }

    fun searchWeb(query: String) {
        preferencesManager.addSearchQuery(query)
        closeSearch()
        repository.searchWeb(query, preferencesManager.webSearchEngine)
    }

    fun openClock() {
        repository.openClock()
    }

    fun openCalendar() {
        repository.openCalendar()
    }

    fun getIcon(app: AppModel) = repository.getIcon(app)

    /**
     * Cache-only icon raster access. Performs no IPC and no rasterization, so it is safe to call
     * during composition; the actual decode happens through the async icon loader.
     */
    fun getIconBitmap(app: AppModel, sizePx: Int = AppIconLoader.APP_ICON_SIZE_PX): ImageBitmap? =
        repository.getIconBitmap(app, sizePx)

    fun getShortcutIcon(shortcut: ShortcutInfo) = repository.getShortcutIcon(shortcut)

    /** Cache-only shortcut raster access, see [getIconBitmap]. */
    fun getShortcutIconBitmap(
        shortcut: ShortcutInfo,
        sizePx: Int = AppIconLoader.SHORTCUT_ICON_SIZE_PX
    ): ImageBitmap? = repository.getShortcutIconBitmap(shortcut, sizePx)

    // Search
    fun openSearch() {
        searchRankingJob?.cancel()
        val launchCounts = preferencesManager.getSearchLaunchCounts()
        val history = preferencesManager.getSearchHistory()
        val suggestions = Suggestions.of(
            _state.value.searchApps,
            launchCounts,
            includeHidden = _state.value.activeSpace.crossSpaceSearch
        )

        _state.update {
            it.copy(
                isSearchOpen = true,
                searchQuery = "",
                searchResults = emptyList(),
                recentSearches = history,
                suggestions = suggestions
            )
        }
    }

    fun closeSearch() {
        searchRankingJob?.cancel()
        searchRankingJob = null
        _state.update { it.copy(isSearchOpen = false, searchQuery = "", searchResults = emptyList()) }
    }

    fun onSearchQueryChanged(query: String) {
        // The text field reads searchQuery straight from state, so it must stay responsive; only
        // the ranking pass is debounced and moved off the main thread.
        _state.update { it.copy(searchQuery = query) }

        searchRankingJob?.cancel()
        if (query.isBlank()) {
            searchRankingJob = null
            _state.update { it.copy(searchResults = emptyList()) }
            return
        }

        searchRankingJob = viewModelScope.launch(Dispatchers.Default) {
            delay(SEARCH_DEBOUNCE_MS)
            val launchCounts = preferencesManager.getSearchLaunchCounts()
            val results = withFolderMatches(
                repository.filterAndRankApps(
                    _state.value.searchApps,
                    query,
                    launchCounts,
                    includeHidden = _state.value.activeSpace.crossSpaceSearch
                ),
                _state.value.folders,
                query
            )
            // A newer keystroke may have landed while this pass ran; drop the stale results.
            if (_state.value.searchQuery != query) return@launch
            _state.update { it.copy(searchResults = results) }
        }
    }

    fun removeSearchHistoryItem(query: String) {
        preferencesManager.removeSearchQuery(query)
        _state.update { it.copy(recentSearches = preferencesManager.getSearchHistory()) }
    }

    fun clearSearchHistory() {
        preferencesManager.clearSearchHistory()
        _state.update { it.copy(recentSearches = emptyList()) }
    }

    // Bottom Sheet
    fun openBottomSheet(app: AppModel) {
        val hasPermission = repository.hasShortcutHostPermission()
        val shortcuts = if (hasPermission) repository.getShortcuts(app) else emptyList()
        _state.update {
            it.copy(
                activeBottomSheetApp = app,
                activeBottomSheetShortcuts = shortcuts,
                hasShortcutHostPermission = hasPermission
            )
        }
    }

    fun closeBottomSheet() {
        _state.update {
            it.copy(
                activeBottomSheetApp = null,
                activeBottomSheetShortcuts = emptyList()
            )
        }
    }

    // Pop-up Drawer (Swipe Right)
    fun openPopup(app: AppModel) {
        val hasPermission = repository.hasShortcutHostPermission()
        val shortcuts = if (hasPermission) repository.getShortcuts(app) else emptyList()
        _state.update {
            it.copy(
                activePopupApp = app,
                activePopupShortcuts = shortcuts,
                hasShortcutHostPermission = hasPermission
            )
        }
    }

    fun closePopup() {
        _state.update {
            it.copy(
                activePopupApp = null,
                activePopupShortcuts = emptyList()
            )
        }
    }

    fun openNotificationAccessSettings() {
        LauncherNotificationListenerService.openNotificationAccessSettings(getApplication())
    }

    fun refreshNotificationAccess() {
        _state.update {
            it.copy(
                isNotificationAccessGranted = LauncherNotificationListenerService.isNotificationAccessGranted(getApplication()),
                isGestureServiceEnabled = LauncherAccessibilityService.isEnabled(getApplication()),
                gestureSwipeDownNotifications = preferencesManager.gestureSwipeDownNotifications,
                gestureDoubleTapLock = preferencesManager.gestureDoubleTapLock
            )
        }
    }

    fun setGestureSwipeDownNotifications(enabled: Boolean) {
        preferencesManager.gestureSwipeDownNotifications = enabled
        _state.update { it.copy(gestureSwipeDownNotifications = enabled) }
    }

    fun setGestureDoubleTapLock(enabled: Boolean) {
        preferencesManager.gestureDoubleTapLock = enabled
        _state.update { it.copy(gestureDoubleTapLock = enabled) }
    }

    fun openNotificationShade() {
        HomeGestures.openNotifications(getApplication())
    }

    /** Locks the screen; false when the gesture service is off, so the caller can explain why. */
    fun lockScreen(): Boolean = HomeGestures.lockScreen()

    fun openAccessibilitySettings() {
        HomeGestures.openAccessibilitySettings(getApplication())
    }

    // Widget Picker
    fun openWidgetPicker(targetApp: AppModel?) {
        _state.update { it.copy(isWidgetPickerOpen = true, widgetPickerTargetApp = targetApp) }
    }

    fun closeWidgetPicker() {
        _state.update { it.copy(isWidgetPickerOpen = false, widgetPickerTargetApp = null) }
    }

    // Undo
    private fun offerUndo(next: PendingUndo, appWidgetHost: AppWidgetHost?) {
        _state.value.pendingUndo?.let { finish(it, appWidgetHost) }
        _state.update { it.copy(pendingUndo = next) }
    }

    /** The snackbar closed without "Urungkan": the removal [token] offered becomes final. */
    fun finishUndo(token: Long, appWidgetHost: AppWidgetHost?) {
        val pending = _state.value.pendingUndo?.takeIf { it.token == token } ?: return
        _state.update { it.copy(pendingUndo = null) }
        finish(pending, appWidgetHost)
    }

    private fun finish(pending: PendingUndo, appWidgetHost: AppWidgetHost?) {
        when (pending) {
            is PendingUndo.HiddenApp, is PendingUndo.HiddenItem -> Unit
            is PendingUndo.RemovedWidget -> {
                val id = pending.snapshot.id
                heldWidgetIds -= id
                // Without a host the next sweep releases the id, as it is no longer held.
                appWidgetHost?.deleteAppWidgetId(id)
            }
            is PendingUndo.RemovedWallpaper -> viewModelScope.launch(Dispatchers.IO) {
                if (preferencesManager.customWallpaperPath == null) {
                    WallpaperColorExtractor.deleteCustomWallpaper(getApplication())
                }
            }
        }
    }

    /** "Urungkan": puts back what [token] removed. */
    fun undo(token: Long) {
        val pending = _state.value.pendingUndo?.takeIf { it.token == token } ?: return
        _state.update { it.copy(pendingUndo = null) }
        when (pending) {
            is PendingUndo.HiddenApp -> {
                preferencesManager.setItemState(
                    preferencesManager.activeSpaceId, pending.app.appKey, if (pending.app.isFavorite) ItemState.FAVORITE else null
                )
                reloadAppsAfterMutation()
            }
            is PendingUndo.HiddenItem -> {
                preferencesManager.setItemState(pending.spaceId, pending.key, if (pending.wasFavorite) ItemState.FAVORITE else null)
                reloadAppsAfterMutation()
            }
            is PendingUndo.RemovedWidget -> {
                val snapshot = pending.snapshot
                preferencesManager.restoreWidget(snapshot)
                heldWidgetIds -= snapshot.id
                if (snapshot.popupOwner != null) syncAppWidgets(snapshot.popupOwner) else syncTopWidgets()
            }
            is PendingUndo.RemovedWallpaper -> viewModelScope.launch(Dispatchers.IO) {
                applyWallpaperFile(File(pending.path))
                pending.accent?.let { accent ->
                    preferencesManager.adaptiveAccentColor = accent
                    _state.update { it.copy(adaptiveAccentColor = Color(accent)) }
                }
            }
        }
    }

    // Settings Screen
    fun openSettingsScreen() {
        _state.update { it.copy(settingsPage = it.settingsPage ?: SettingsPage.MAIN_HUB) }
    }

    fun navigateSettings(page: SettingsPage) {
        _state.update { it.copy(settingsPage = page) }
    }

    /** Back inside settings: to the parent page, closing settings from the hub. */
    fun settingsBack() {
        _state.update { it.copy(settingsPage = it.settingsPage?.backTarget()) }
    }

    fun closeSettingsScreen() {
        _state.update { it.copy(settingsPage = null) }
    }

    fun setScrollbarPosition(pos: ScrollbarPosition) {
        preferencesManager.scrollbarPosition = pos
        _state.update { it.copy(scrollbarPosition = pos) }
    }

    fun setScrollbarVerticalAlignment(alignment: ScrollbarVerticalAlignment) {
        preferencesManager.scrollbarVerticalAlignment = alignment
        _state.update { it.copy(scrollbarVerticalAlignment = alignment) }
    }

    fun setBackgroundType(type: BackgroundType) {
        preferencesManager.backgroundType = type
        _state.update {
            it.copy(backgroundType = type)
        }
    }

    fun setColorTone(tone: ColorTone) {
        preferencesManager.colorTone = tone
        _state.update {
            it.copy(colorTone = tone)
        }
    }

    fun setTopSpacingMode(mode: TopSpacingMode) {
        preferencesManager.topSpacingMode = mode
        _state.update { it.copy(topSpacingMode = mode) }
    }

    fun setHapticFeedbackEnabled(enabled: Boolean) {
        preferencesManager.hapticFeedbackEnabled = enabled
        _state.update { it.copy(hapticFeedbackEnabled = enabled) }
    }

    fun setIconShape(shape: com.velocity.launcher.data.IconShape) {
        preferencesManager.iconShape = shape
        _state.update { it.copy(iconShape = shape) }
    }

    fun setThemedIcons(enabled: Boolean) {
        preferencesManager.themedIcons = enabled
        _state.update { it.copy(themedIcons = enabled) }
    }

    fun setForcedMonochrome(enabled: Boolean) {
        preferencesManager.forcedMonochrome = enabled
        _state.update { it.copy(forcedMonochrome = enabled) }
    }

    fun setWebSearchEngine(engine: WebSearchEngine) {
        preferencesManager.webSearchEngine = engine
        _state.update { it.copy(webSearchEngine = engine) }
    }

    fun setLockHiddenApps(enabled: Boolean) {
        preferencesManager.lockHiddenApps = enabled
        _state.update { it.copy(lockHiddenApps = enabled) }
    }

    fun toggleAppLock(app: AppModel) {
        preferencesManager.toggleLockedApp(app.appKey)
        _state.update { it.copy(lockedApps = preferencesManager.lockedApps) }
    }

    fun exportBackupJson(): String = LauncherBackup.exportJson(preferencesManager)

    fun importBackupJson(rawJson: String): Boolean {
        val result = LauncherBackup.importJson(preferencesManager, rawJson)
        if (result.isSuccess) {
            syncTopWidgets()
            reloadAppsAfterMutation()
        }
        return result.isSuccess
    }

    fun setIconPack(pack: String?) {
        preferencesManager.iconPack = pack
        _state.update { it.copy(iconPack = pack) }
    }

    fun openIconPicker(app: AppModel) = _state.update { it.copy(iconPickerApp = app, activeBottomSheetApp = null) }

    fun closeIconPicker() = _state.update { it.copy(iconPickerApp = null) }

    /** Gives [app] the icon [icon] (null: back to its own or the pack's). */
    fun setIconOverride(app: AppModel, icon: com.velocity.launcher.data.IconOverride?) {
        val next = preferencesManager.iconOverrides.let { if (icon == null) it - app.appKey else it + (app.appKey to icon) }
        preferencesManager.iconOverrides = next
        _state.update { it.copy(iconOverrides = next, iconPickerApp = null) }
    }

    fun setHideAppIcons(enabled: Boolean) {
        preferencesManager.hideAppIcons = enabled
        _state.update { it.copy(hideAppIcons = enabled) }
    }

    fun setAllowWidgetResizeBelowMin(enabled: Boolean) {
        preferencesManager.allowWidgetResizeBelowMin = enabled
        _state.update { it.copy(allowWidgetResizeBelowMin = enabled) }
    }
}
