package com.velocity.launcher.ui.compose

import androidx.compose.runtime.Immutable
import com.velocity.launcher.data.AppModel
import com.velocity.launcher.data.BatteryState

private const val ACTIVE_EDITING_APP_PREFIX = "app_"
private const val WIDGET_KEY_PREFIX_FAVORITE = "widget_fav_"
private const val WIDGET_KEY_PREFIX_SECTION = "widget_"

/**
 * Every key and content type below is built once in the constructor. `key` feeds
 * `LazyList.key`, which the lazy layout calls on every measure and layout pass: a computed `get()`
 * therefore rebuilt one string per visible row per scroll frame. All key inputs are constructor
 * `val`s, so a precomputed key cannot go stale.
 */
@Immutable
/** The rows of the list's Nirantara section, in order. */
enum class NirantaraEntry { SEARCH, SETTINGS }

sealed interface LauncherListItem {
    val key: String
    val contentType: String

    @Immutable
    data class HeaderItem(val batteryState: BatteryState) : LauncherListItem {
        override val key: String = "home_header"
        override val contentType: String = "header"
    }

    @Immutable
    data object FavoritesLabelItem : LauncherListItem {
        override val key: String = "home_favorites"
        override val contentType: String = "favorites_section"
    }

    @Immutable
    data class AppRowItem(val app: AppModel) : LauncherListItem {
        override val key: String = "app_${app.id}"
        override val contentType: String = "app_item"
    }

    /** A folder, listed like an app row; tapping it opens its pop-up. */
    @Immutable
    data class FolderRowItem(val folder: FolderModel) : LauncherListItem {
        override val key: String = "folder_${folder.id}"
        override val contentType: String = "folder_item"
    }

    /** A pinned shortcut, shown like an app row with the shortcut's icon (in Favorit or A-Z). */
    data class ShortcutRowItem(val shortcut: android.content.pm.ShortcutInfo) : LauncherListItem {
        override val key: String = "shortcut_${shortcut.`package`}_${shortcut.id}_${shortcut.userHandle.hashCode()}"
        override val contentType: String = "shortcut_item"
    }

    @Immutable
    data class SectionHeaderItem(val letter: String) : LauncherListItem {
        override val key: String = "sec_header_$letter"
        override val contentType: String = "section_header"
    }

    @Immutable
    data class AppWidgetItem(val app: AppModel, val keyPrefix: String) : LauncherListItem {
        override val key: String = "$keyPrefix${app.id}"
        override val contentType: String = "app_widget"
    }

    @Immutable
    data object FavoritesSpacerItem : LauncherListItem {
        override val key: String = "home_favorites_spacer"
        override val contentType: String = "favorites_spacer"
    }

    /** Shown after favourites in a favourites-only space to temporarily reveal the rest of the list. */
    @Immutable
    data class ShowAllAppsItem(val hiddenCount: Int, val spaceName: String) : LauncherListItem {
        override val key: String = "show_all_apps"
        override val contentType: String = "show_all_apps"
    }

    /** Android 15 Private Space header row (lock/unlock toggle); absent when no Private Space exists. */
    @Immutable
    data class PrivateSpaceHeaderItem(val locked: Boolean) : LauncherListItem {
        override val key: String = "private_space_header"
        override val contentType: String = "private_space_header"
    }

    /** An app inside Android 15 Private Space, shown only while unlocked. */
    @Immutable
    data class PrivateSpaceAppItem(val app: AppModel) : LauncherListItem {
        override val key: String = "private_app_${app.id}"
        override val contentType: String = "app_item"
    }

    /** The list's last section, "Nirantara": the launcher's own entries, labelled like Favorit. */
    @Immutable
    data object NirantaraLabelItem : LauncherListItem {
        override val key: String = "nirantara_label"
        override val contentType: String = "favorites_section"
    }

    /** One of the Nirantara section's rows, laid out like an app row. */
    @Immutable
    data class NirantaraRowItem(val entry: NirantaraEntry) : LauncherListItem {
        override val key: String = "nirantara_${entry.name}"
        override val contentType: String = "nirantara_row"
    }

    @Immutable
    data class AppInfoItem(val versionName: String) : LauncherListItem {
        override val key: String = "bottom_app_info"
        override val contentType: String = "bottom_info"
    }
}

/**
 * Builds the item sequence for the launcher list. The header is emitted with a placeholder battery
 * reading: it changes on every `ACTION_BATTERY_CHANGED` broadcast, so carrying the live value here
 * would force a rebuild of every row in the list to update one badge. Callers render the badge from
 * [LauncherState.batteryState] directly and this item only reserves the header's position.
 */
fun buildLauncherListItems(
    favoriteApps: List<AppModel>,
    alphabetSections: List<AppAlphabetSection>,
    activeEditingContainerKey: String?,
    versionName: String,
    pinnedShortcuts: List<android.content.pm.ShortcutInfo> = emptyList(),
    favoriteFolders: List<FolderModel> = emptyList(),
    /** False in landscape, where the header has its own pane beside the list. */
    includeHeader: Boolean = true,
    /** Non-null in a favourites-only space until the user taps "Lihat semua app". */
    showAllAppsItem: LauncherListItem.ShowAllAppsItem? = null,
    /** True on Android 15+ devices with a Private Space profile configured. */
    hasPrivateSpace: Boolean = false,
    privateSpaceLocked: Boolean = true,
    privateSpaceApps: List<AppModel> = emptyList()
): List<LauncherListItem> {
    val items = mutableListOf<LauncherListItem>()

    // Placeholder only: the caller supplies the live battery reading to NirantaraHeader.
    if (includeHeader) items.add(LauncherListItem.HeaderItem(BatteryState()))

    if (favoriteApps.isNotEmpty() || pinnedShortcuts.isNotEmpty() || favoriteFolders.isNotEmpty()) {
        items.add(LauncherListItem.FavoritesLabelItem)
        items.addAll(rowsInLabelOrder(favoriteApps, favoriteFolders))
        pinnedShortcuts.forEach { shortcut ->
            items.add(LauncherListItem.ShortcutRowItem(shortcut))
        }
        favoriteApps.forEach { app ->
            if (hasWidgetItem(app, activeEditingContainerKey)) {
                items.add(LauncherListItem.AppWidgetItem(app, WIDGET_KEY_PREFIX_FAVORITE))
            }
        }
        items.add(LauncherListItem.FavoritesSpacerItem)
    }

    if (showAllAppsItem != null) {
        items.add(showAllAppsItem)
    }

    alphabetSections.forEach { section ->
        items.add(LauncherListItem.SectionHeaderItem(section.letter))
        items.addAll(rowsInLabelOrder(section.apps, section.folders, section.shortcuts))
        section.apps.forEach { app ->
            if (hasWidgetItem(app, activeEditingContainerKey)) {
                items.add(LauncherListItem.AppWidgetItem(app, WIDGET_KEY_PREFIX_SECTION))
            }
        }
    }

    if (hasPrivateSpace) {
        items.add(LauncherListItem.PrivateSpaceHeaderItem(locked = privateSpaceLocked))
        if (!privateSpaceLocked) {
            privateSpaceApps.forEach { items.add(LauncherListItem.PrivateSpaceAppItem(it)) }
        }
    }

    items.add(LauncherListItem.NirantaraLabelItem)
    NirantaraEntry.entries.forEach { items.add(LauncherListItem.NirantaraRowItem(it)) }
    items.add(LauncherListItem.AppInfoItem(versionName))

    return items
}

/** App, folder and pinned shortcut rows merged by label, case-insensitively, as one alphabetical run. */
private fun rowsInLabelOrder(
    apps: List<AppModel>,
    folders: List<FolderModel>,
    shortcuts: List<android.content.pm.ShortcutInfo> = emptyList()
): List<LauncherListItem> {
    if (folders.isEmpty() && shortcuts.isEmpty()) return apps.map { LauncherListItem.AppRowItem(it) }
    val rows = apps.map { it.label to LauncherListItem.AppRowItem(it) } +
        folders.map { it.name to LauncherListItem.FolderRowItem(it) } +
        shortcuts.map { it.shortLabel?.toString().orEmpty() to LauncherListItem.ShortcutRowItem(it) }
    return rows.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.first }).map { it.second }
}

private fun hasWidgetItem(app: AppModel, activeEditingContainerKey: String?): Boolean =
    app.popupWidgetIds.isNotEmpty() || activeEditingContainerKey == "$ACTIVE_EDITING_APP_PREFIX${app.appKey}"
