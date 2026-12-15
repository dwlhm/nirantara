package com.velocity.launcher

import android.os.UserHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.velocity.launcher.data.AppKey
import com.velocity.launcher.data.AppModel
import com.velocity.launcher.data.Badges
import com.velocity.launcher.data.Folder
import com.velocity.launcher.data.Folders
import com.velocity.launcher.data.ItemState
import com.velocity.launcher.data.Space
import com.velocity.launcher.data.SpaceListing
import com.velocity.launcher.data.listedApps
import com.velocity.launcher.data.Spaces
import com.velocity.launcher.ui.compose.LauncherListItem
import com.velocity.launcher.ui.compose.buildLauncherListItems
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class SpaceUiHelpersTest {

    private fun app(pkg: String, userId: Int = 0, label: String = pkg) = AppModel(
        label = label,
        packageName = pkg,
        className = "Main",
        userHandle = UserHandle.getUserHandleForUid(userId * 100_000),
        appKey = AppKey(pkg, "Main", userId.toLong()).token
    )

    @Test
    fun foreignNotificationIsFalseWhenDisabledOnSpace() {
        val space = Space("focus", "Fokus", "center_focus_strong", showAlphaList = false, foreignBadges = false)
        val a = app("a")
        val notified = setOf(Badges.key(a.packageName, a.userHandle.hashCode()))
        assertFalse(Spaces.hasForeignNotification(space, listOf(a), shownAppIds = emptySet(), notifiedApps = notified, mutedApps = emptySet()))
    }

    @Test
    fun foreignNotificationIsFalseWhenNotifiedAppIsShown() {
        val space = Space("focus", "Fokus", "center_focus_strong", showAlphaList = false, foreignBadges = true)
        val a = app("a")
        val notified = setOf(Badges.key(a.packageName, a.userHandle.hashCode()))
        assertFalse(Spaces.hasForeignNotification(space, listOf(a), shownAppIds = setOf(a.id), notifiedApps = notified, mutedApps = emptySet()))
    }

    @Test
    fun foreignNotificationIsTrueWhenUnshownAppHasUnmutedNotification() {
        val space = Space("focus", "Fokus", "center_focus_strong", showAlphaList = false, foreignBadges = true)
        val a = app("a")
        val b = app("b")
        val notified = setOf(Badges.key(b.packageName, b.userHandle.hashCode()))
        assertTrue(Spaces.hasForeignNotification(space, listOf(a, b), shownAppIds = setOf(a.id), notifiedApps = notified, mutedApps = emptySet()))
    }

    @Test
    fun foreignNotificationIsFalseWhenUnshownAppBadgeIsMuted() {
        val space = Space("focus", "Fokus", "center_focus_strong", showAlphaList = false, foreignBadges = true)
        val a = app("a")
        val b = app("b")
        val notified = setOf(Badges.key(b.packageName, b.userHandle.hashCode()))
        assertFalse(Spaces.hasForeignNotification(space, listOf(a, b), shownAppIds = setOf(a.id), notifiedApps = notified, mutedApps = setOf(b.appKey)))
    }

    @Test
    fun foreignNotificationRespectsWorkProfileSeparatelyFromPersonal() {
        val space = Space("focus", "Fokus", "center_focus_strong", showAlphaList = false, foreignBadges = true)
        val personal = app("chat", userId = 0)
        val work = app("chat", userId = 10)
        val notified = setOf(Badges.key("chat", 10))
        // Personal is shown, work is not shown and has a notification.
        assertTrue(Spaces.hasForeignNotification(space, listOf(personal, work), shownAppIds = setOf(personal.id), notifiedApps = notified, mutedApps = emptySet()))
    }

    /** How many distinct apps [space] shows with [states] applied, through SpaceListing.shownAppIds. */
    private fun shownCount(
        space: Space,
        states: Map<String, ItemState>,
        allApps: List<AppModel>,
        appKeyOf: (AppModel) -> AppKey,
        folders: List<Folder>,
        launcherPackage: String
    ): Int {
        val forSpace = allApps.map { app ->
            val state = states[app.appKey]
            app.copy(isFavorite = state == ItemState.FAVORITE, isHidden = state == ItemState.HIDDEN)
        }
        val visible = forSpace.filter { !it.isHidden }
        val home = listedApps(visible, launcherPackage)
        return SpaceListing.of(space, states, home, home.associateBy(appKeyOf), folders, visible, forSpace).shownAppIds().size
    }

    @Test
    fun shownAppIdsCountsDistinctFavoritesAlphaAndFolderApps() {
        val launcherPkg = "com.velocity.launcher"
        val a = app("a")
        val b = app("b")
        val c = app("c")
        val d = app("d")
        val launcher = app(launcherPkg)
        val all = listOf(a, b, c, d, launcher)
        val keyOf: (AppModel) -> AppKey = { AppKey(it.packageName, it.className, 0L) }
        val folder = Folder("f1", "Kerja", listOf(keyOf(a), keyOf(b)))

        val allAppsSpace = Space("biasa", "", "home", showAlphaList = true)
        val allStates = mapOf(a.appKey to ItemState.FAVORITE, d.appKey to ItemState.HIDDEN)
        // a is both favourite and in folder f1 (counted once), b is in folder f1, c is A-Z, d is hidden, launcher is excluded.
        assertEquals(3, shownCount(allAppsSpace, allStates, all, keyOf, listOf(folder), launcherPkg))

        val favOnlySpace = Space("focus", "Fokus", "center_focus_strong", showAlphaList = false)
        val favStates = mapOf(a.appKey to ItemState.FAVORITE, Folders.favoriteKey(folder.id) to ItemState.FAVORITE)
        // a is favourite + in favourite folder, b is in favourite folder; c and d are not shown.
        assertEquals(2, shownCount(favOnlySpace, favStates, all, keyOf, listOf(folder), launcherPkg))
    }

    @Test
    fun showAllAppsItemAppearsAfterFavorites() {
        val fav = app("a", label = "Alpha").copy(isFavorite = true)
        val showAll = LauncherListItem.ShowAllAppsItem(hiddenCount = 12, spaceName = "Fokus")
        val items = buildLauncherListItems(
            favoriteApps = listOf(fav),
            alphabetSections = emptyList(),
            activeEditingContainerKey = null,
            versionName = "1.0",
            showAllAppsItem = showAll
        )
        val spacerIndex = items.indexOfFirst { it is LauncherListItem.FavoritesSpacerItem }
        val showAllIndex = items.indexOfFirst { it is LauncherListItem.ShowAllAppsItem }
        assertEquals(spacerIndex + 1, showAllIndex)
        assertEquals("show_all_apps", showAll.key)
        assertEquals("show_all_apps", showAll.contentType)
    }

    @Test
    fun toggleFavoriteRefusesHiddenAppAndTogglesPlainAndFavorite() {
        val k = "pkg|Main|0"
        assertEquals(mapOf(k to ItemState.FAVORITE), Spaces.toggleFavoriteInMap(emptyMap(), k))
        assertEquals(emptyMap<String, ItemState>(), Spaces.toggleFavoriteInMap(mapOf(k to ItemState.FAVORITE), k))
        assertEquals(mapOf(k to ItemState.HIDDEN), Spaces.toggleFavoriteInMap(mapOf(k to ItemState.HIDDEN), k))
    }

    @Test
    fun toggleHiddenDropsFavoriteAndIsDisabledWhenAlphaListIsOff() {
        val k = "pkg|Main|0"
        // Hiding a favourite drops the favourite.
        assertEquals(mapOf(k to ItemState.HIDDEN), Spaces.toggleHiddenInMap(mapOf(k to ItemState.FAVORITE), k, showAlphaList = true))
        // Unhiding returns to plain.
        assertEquals(emptyMap<String, ItemState>(), Spaces.toggleHiddenInMap(mapOf(k to ItemState.HIDDEN), k, showAlphaList = true))
        // Disabled while showAlphaList is off.
        assertEquals(mapOf(k to ItemState.FAVORITE), Spaces.toggleHiddenInMap(mapOf(k to ItemState.FAVORITE), k, showAlphaList = false))
        assertEquals(emptyMap<String, ItemState>(), Spaces.toggleHiddenInMap(emptyMap(), k, showAlphaList = false))
    }
}
