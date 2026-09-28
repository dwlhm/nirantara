package com.velocity.launcher.ui.compose

import androidx.compose.runtime.Immutable
import com.velocity.launcher.data.AppModel
import com.velocity.launcher.data.BatteryState

private const val ACTIVE_EDITING_APP_PREFIX = "app_"
private const val WIDGET_KEY_PREFIX_FAVORITE = "widget_fav_"
private const val WIDGET_KEY_PREFIX_SECTION = "widget_"

@Immutable
sealed interface LauncherListItem {
    val key: String
    val contentType: String

    @Immutable
    data class HeaderItem(val batteryState: BatteryState) : LauncherListItem {
        override val key: String get() = "home_header"
        override val contentType: String get() = "header"
    }

    @Immutable
    data object FavoritesLabelItem : LauncherListItem {
        override val key: String get() = "home_favorites"
        override val contentType: String get() = "favorites_section"
    }

    @Immutable
    data class AppRowItem(val app: AppModel) : LauncherListItem {
        override val key: String get() = "app_${app.id}"
        override val contentType: String get() = "app_item"
    }

    @Immutable
    data class SectionHeaderItem(val letter: String) : LauncherListItem {
        override val key: String get() = "sec_header_$letter"
        override val contentType: String get() = "section_header"
    }

    @Immutable
    data class AppWidgetItem(val app: AppModel, val keyPrefix: String) : LauncherListItem {
        override val key: String get() = "$keyPrefix${app.id}"
        override val contentType: String get() = "app_widget"
    }

    @Immutable
    data object FavoritesSpacerItem : LauncherListItem {
        override val key: String get() = "home_favorites_spacer"
        override val contentType: String get() = "favorites_spacer"
    }

    @Immutable
    data object BottomShortcutsItem : LauncherListItem {
        override val key: String get() = "bottom_shortcuts"
        override val contentType: String get() = "bottom_shortcuts"
    }

    @Immutable
    data class AppInfoItem(val versionName: String) : LauncherListItem {
        override val key: String get() = "bottom_app_info"
        override val contentType: String get() = "bottom_info"
    }
}

fun buildLauncherListItems(
    batteryState: BatteryState,
    favoriteApps: List<AppModel>,
    alphabetSections: List<AppAlphabetSection>,
    activeEditingContainerKey: String?,
    versionName: String
): List<LauncherListItem> {
    val items = mutableListOf<LauncherListItem>()

    items.add(LauncherListItem.HeaderItem(batteryState))

    if (favoriteApps.isNotEmpty()) {
        items.add(LauncherListItem.FavoritesLabelItem)
        favoriteApps.forEach { app ->
            items.add(LauncherListItem.AppRowItem(app))
        }
        favoriteApps.forEach { app ->
            if (hasWidgetItem(app, activeEditingContainerKey)) {
                items.add(LauncherListItem.AppWidgetItem(app, WIDGET_KEY_PREFIX_FAVORITE))
            }
        }
        items.add(LauncherListItem.FavoritesSpacerItem)
    }

    alphabetSections.forEach { section ->
        items.add(LauncherListItem.SectionHeaderItem(section.letter))
        section.apps.forEach { app ->
            items.add(LauncherListItem.AppRowItem(app))
        }
        section.apps.forEach { app ->
            if (hasWidgetItem(app, activeEditingContainerKey)) {
                items.add(LauncherListItem.AppWidgetItem(app, WIDGET_KEY_PREFIX_SECTION))
            }
        }
    }

    items.add(LauncherListItem.BottomShortcutsItem)
    items.add(LauncherListItem.AppInfoItem(versionName))

    return items
}

private fun hasWidgetItem(app: AppModel, activeEditingContainerKey: String?): Boolean =
    app.popupWidgetIds.isNotEmpty() || activeEditingContainerKey == "$ACTIVE_EDITING_APP_PREFIX${app.packageName}"
