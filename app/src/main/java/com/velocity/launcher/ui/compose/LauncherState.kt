package com.velocity.launcher.ui.compose

import com.velocity.launcher.data.ShortcutRef
import com.velocity.launcher.data.Suggestions
import com.velocity.launcher.data.WidgetPrefsSnapshot
import com.velocity.launcher.ui.compose.components.SettingsPage
import com.velocity.launcher.ui.theme.Legibility

import android.content.pm.ShortcutInfo
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import com.velocity.launcher.data.AppModel
import com.velocity.launcher.data.BackgroundType
import com.velocity.launcher.data.BatteryState
import com.velocity.launcher.data.ColorTone
import com.velocity.launcher.data.ItemState
import com.velocity.launcher.data.ProfileStatus
import com.velocity.launcher.data.ScrollbarPosition
import com.velocity.launcher.data.ScrollbarVerticalAlignment
import com.velocity.launcher.data.SolidColorPreset
import com.velocity.launcher.data.Space
import com.velocity.launcher.data.Spaces
import com.velocity.launcher.data.TopSpacingMode

/**
 * A removal the snackbar still offers to undo. At most one at a time: offering the next one makes
 * this one final. [token] tells apart two offers of the same kind.
 */
sealed interface PendingUndo {
    val token: Long

    data class HiddenApp(val app: AppModel, override val token: Long) : PendingUndo

    /** A folder or pinned shortcut hidden in [spaceId]; undo puts its favourite back if it had one. */
    data class HiddenItem(
        val label: String,
        val spaceId: String,
        val key: String,
        val wasFavorite: Boolean,
        override val token: Long
    ) : PendingUndo

    /** The widget's prefs are gone but its host id is held until the undo is dismissed. */
    data class RemovedWidget(val snapshot: WidgetPrefsSnapshot, override val token: Long) : PendingUndo

    /** The wallpaper file stays on disk until the undo is dismissed. */
    data class RemovedWallpaper(val path: String, val accent: Int?, override val token: Long) : PendingUndo
}

/** How text stays legible over this state's wallpaper (docs/design: 4.5:1 over the wallpaper). */
fun LauncherState.legibility(systemDark: Boolean): Legibility.Resolved = Legibility.resolve(
    tone = colorTone,
    systemDark = systemDark,
    wallpaper = pictureWallpaperColors.ifEmpty { systemWallpaperColors },
    filter = wallpaperFilterColor,
    filterAlpha = wallpaperFilterOpacity,
    hasPicture = customWallpaperBitmap != null,
    // The picture's colours are measured pixels; the system's are centroids.
    centroids = pictureWallpaperColors.isEmpty()
)

@Immutable
data class AppAlphabetSection(
    val letter: String,
    val apps: List<AppModel>,
    /** Folders filed under [letter] by name, listed among [apps] in label order. */
    val folders: List<FolderModel> = emptyList(),
    /** Pinned shortcuts filed under [letter] by label, listed among [apps] in label order. */
    val shortcuts: List<android.content.pm.ShortcutInfo> = emptyList()
)

/** A folder as the list shows it: its apps that are available now, in folder order (never empty). */
@Immutable
data class FolderModel(
    val id: String,
    val name: String,
    val apps: List<AppModel>,
    val isFavorite: Boolean = false
)

@Immutable
data class LauncherState(
    val allApps: List<AppModel> = emptyList(),
    /** What search and its suggestions look through in the active space (SpaceListing.searchApps). */
    val searchApps: List<AppModel> = emptyList(),
    val favoriteApps: List<AppModel> = emptyList(),
    /** Pinned shortcuts that are favourites in the active space, resolved and in pin order. */
    val pinnedShortcuts: List<ShortcutInfo> = emptyList(),
    /** Refs of every pinned shortcut, for "is this shortcut pinned" checks in the sheet and popup. */
    val pinnedShortcutRefs: Set<ShortcutRef> = emptySet(),
    /** Refs of [pinnedShortcuts]. */
    val favoriteShortcutRefs: Set<ShortcutRef> = emptySet(),
    /** Pinned shortcuts and folders hidden in the active space, for the hidden items page. */
    val hiddenShortcuts: List<ShortcutInfo> = emptyList(),
    val hiddenFolders: List<FolderModel> = emptyList(),
    /** The pinned shortcut whose sheet is open (hold its row), or null. */
    val activeShortcutSheet: ShortcutInfo? = null,
    val alphabetSections: List<AppAlphabetSection> = emptyList(),
    val availableAlphabet: List<String> = emptyList(),
    val hiddenApps: List<AppModel> = emptyList(),

    // Spaces
    val spaces: List<Space> = listOf(Spaces.biasa()),
    val activeSpace: Space = Spaces.biasa(),
    val isSpaceSwitcherOpen: Boolean = false,
    val isNewSpaceOpen: Boolean = false,
    val isSpaceSettingsOpen: Boolean = false,
    /** Every listable installed app (including ones hidden in the active space), for space editors. */
    val allInstalledApps: List<AppModel> = emptyList(),
    /** Space id to its stored item states, for "Atur space". */
    val spaceItemStates: Map<String, Map<String, ItemState>> = emptyMap(),
    /** Temporary "Lihat semua app" override in a favourites-only space; resets on switch. */
    val showingAllApps: Boolean = false,
    /** An unmuted notification exists on an app not shown in [activeSpace] while foreignBadges is on. */
    val foreignNotification: Boolean = false,
    /** Listable apps not shown in [activeSpace], for the "Lihat semua app" caption. */
    val unshownAppCount: Int = 0,

    // Work Profile & Android 15 Private Space
    val profileStatus: ProfileStatus = ProfileStatus(),
    val privateSpaceApps: List<AppModel> = emptyList(),
    
    // Search
    val isSearchOpen: Boolean = false,
    val searchQuery: String = "",
    val searchResults: List<AppModel> = emptyList(),
    val recentSearches: List<String> = emptyList(),
    val suggestions: Suggestions = Suggestions(ranked = false, apps = emptyList()),

    // Header & Battery
    val batteryState: BatteryState = BatteryState(),
    val topWidgetId: Int = -1,
    val topWidgetIds: List<Int> = emptyList(),
    val activeEditingContainerKey: String? = null,
    val widgetsRevision: Long = 0L,

    // Dialogs & Screens
    val activeBottomSheetApp: AppModel? = null,
    val activeBottomSheetShortcuts: List<ShortcutInfo> = emptyList(),
    val activePopupApp: AppModel? = null,
    val activePopupShortcuts: List<ShortcutInfo> = emptyList(),
    /** [com.velocity.launcher.data.Badges.key]s of the apps with a notification. */
    val notifiedApps: Set<String> = emptySet(),
    /** Packages whose notification dot the user turned off. */
    val badgeMutedApps: Set<String> = emptySet(),
    /** Every folder shown, favourite or not. */
    val folders: List<FolderModel> = emptyList(),
    val favoriteFolders: List<FolderModel> = emptyList(),
    /** [AppModel.id] to the id of the folder holding that app. */
    val appFolderIds: Map<String, String> = emptyMap(),
    val activeFolderPopupId: String? = null,
    val activeFolderSheetId: String? = null,
    /** The folder sheet opens with its name in edit mode (a folder just created). */
    val folderSheetStartsEditing: Boolean = false,
    val hasShortcutHostPermission: Boolean = false,
    val isNotificationAccessGranted: Boolean = false,
    val gestureSwipeDownNotifications: Boolean = true,
    val gestureDoubleTapLock: Boolean = false,
    /** The opt-in gesture accessibility service is turned on in system settings. */
    val isGestureServiceEnabled: Boolean = false,
    val isWidgetPickerOpen: Boolean = false,
    val widgetPickerTargetApp: AppModel? = null,
    // The open settings page, or null when settings is closed. One value, so the hidden-apps page
    // cannot be open without settings and back always has a page to return to.
    val settingsPage: SettingsPage? = null,
    val pendingUndo: PendingUndo? = null,
    /** A gallery picture being framed before it becomes the wallpaper; null when none. */
    val wallpaperDraft: ImageBitmap? = null,
    /** Darkest, middle and brightest colours of the in-app wallpaper picture; empty without one. */
    val pictureWallpaperColors: List<Color> = emptyList(),
    /** The system wallpaper's colours (WallpaperColors); empty when the system does not tell. */
    val systemWallpaperColors: List<Color> = emptyList(),

    // Settings
    val scrollbarPosition: ScrollbarPosition = ScrollbarPosition.RIGHT,
    val scrollbarVerticalAlignment: ScrollbarVerticalAlignment = ScrollbarVerticalAlignment.BOTTOM,
    val backgroundType: BackgroundType = BackgroundType.WALLPAPER,
    val colorTone: ColorTone = ColorTone.ADAPTIVE,
    val topSpacingMode: TopSpacingMode = TopSpacingMode.NORMAL,
    val hapticFeedbackEnabled: Boolean = true,
    val iconShape: com.velocity.launcher.data.IconShape = com.velocity.launcher.data.IconShape.SYSTEM,
    val themedIcons: Boolean = false,
    val forcedMonochrome: Boolean = false,
    /** The home list shows labels without icons (Pengaturan › Tampilan). */
    val hideAppIcons: Boolean = false,
    /** Package of the selected icon pack, or null for the apps' own icons. */
    val iconPack: String? = null,
    val installedIconPacks: List<com.velocity.launcher.data.InstalledIconPack> = emptyList(),
    /** Icons picked by hand, by app key token. */
    val iconOverrides: Map<String, com.velocity.launcher.data.IconOverride> = emptyMap(),
    /** The app whose icon is being picked (sheet › Ganti ikon), or null. */
    val iconPickerApp: AppModel? = null,
    val webSearchEngine: com.velocity.launcher.data.WebSearchEngine = com.velocity.launcher.data.WebSearchEngine.SYSTEM,
    val lockHiddenApps: Boolean = false,
    val lockedApps: Set<String> = emptySet(),
    val canUseBiometricLock: Boolean = false,
    val allowWidgetResizeBelowMin: Boolean = false,
    val isLoading: Boolean = true,

    // Wallpaper & Custom Colors
    val customWallpaperBitmap: ImageBitmap? = null,
    val customWallpaperPath: String? = null,
    val wallpaperColors: List<Color> = emptyList(),
    val adaptiveAccentColor: Color? = null,
    val wallpaperFilterOpacity: Float = 0.40f,
    val wallpaperFilterColor: Color = Color.Black,
    val solidColorPreset: SolidColorPreset = SolidColorPreset.AMOLED_BLACK,
    val solidBackgroundColor: Color = Color.Black,
    val solidAccentColor: Color = Color(0xFF5CC9BC)
)
