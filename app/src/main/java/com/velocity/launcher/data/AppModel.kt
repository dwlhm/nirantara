package com.velocity.launcher.data

import android.os.UserHandle
import androidx.compose.runtime.Immutable

@Immutable
data class AppModel(
    val label: String,
    val packageName: String,
    val className: String,
    val userHandle: UserHandle,
    val isWorkProfile: Boolean = false,
    val isFavorite: Boolean = false,
    val isHidden: Boolean = false,
    val isWidgetExposedInline: Boolean = false,
    val popupWidgetIds: List<Int> = emptyList(),
    val id: String = "${packageName}/${className}#${userHandle.hashCode()}",
    /** [AppKey.token]: what favourites, hidden apps, muted badges and attached widgets are stored under. */
    val appKey: String = AppKey(packageName, className, 0L).token,
    val normalizedLabel: String = "",
    // Precomputed next to normalizedLabel: search ranking normalizes the package name once per
    // ranking pass otherwise, which meant one lowercase copy per app per keystroke.
    val normalizedPackageName: String = packageName.lowercase(),
    val wordPrefixes: List<String> = emptyList(),
    val initialisms: List<String> = emptyList(),
    /** The app's own name when the user renamed it ([label] is then the custom name); search uses both. */
    val originalLabel: String? = null,
    val originalWordPrefixes: List<String> = emptyList(),
    val originalInitialisms: List<String> = emptyList()
) {
    val popupWidgetId: Int? get() = popupWidgetIds.firstOrNull()

    /** What a screen reader says: a work app is named as such, since its label equals the personal one. */
    val accessibilityLabel: String get() = if (isWorkProfile) "$label (kerja)" else label
}



