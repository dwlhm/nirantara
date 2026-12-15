package com.velocity.launcher

import android.os.Process
import com.velocity.launcher.data.AppKey
import com.velocity.launcher.data.AppModel
import com.velocity.launcher.data.Folder
import com.velocity.launcher.data.Folders
import com.velocity.launcher.data.IconShape
import com.velocity.launcher.data.IconStyle
import com.velocity.launcher.data.Space
import com.velocity.launcher.data.Spaces
import com.velocity.launcher.data.Suggestions
import com.velocity.launcher.data.UserProfileType
import com.velocity.launcher.ui.compose.LauncherListItem
import com.velocity.launcher.ui.compose.buildLauncherListItems
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PhaseFixesAndFeaturesTest {

    private fun app(
        label: String,
        pkg: String,
        hidden: Boolean = false,
        serial: Long = 0L,
        profileType: UserProfileType = UserProfileType.PERSONAL
    ) = AppModel(
        label = label,
        packageName = pkg,
        className = "$pkg.Main",
        userHandle = Process.myUserHandle(),
        isWorkProfile = profileType == UserProfileType.WORK,
        profileType = profileType,
        isHidden = hidden,
        appKey = AppKey(pkg, "$pkg.Main", serial).token,
        normalizedLabel = label.lowercase()
    )

    @Test
    fun spacesEncodeDecodePreservesPauseWorkProfileAndLegacyThreeBitFlags() {
        val workOff = Space("home", "Santai", "home", showAlphaList = true, crossSpaceSearch = false, foreignBadges = true, pauseWorkProfile = true)
        val encoded = Spaces.encode(listOf(Spaces.biasa(), workOff))
        val decoded = Spaces.decode(encoded)
        assertEquals(2, decoded.size)
        assertFalse(decoded[0].pauseWorkProfile)
        assertTrue(decoded[1].pauseWorkProfile)

        // Legacy 3-bit format decodes with pauseWorkProfile = false.
        val legacyDecoded = Spaces.decode("biasa;;home;100,work;Kerja;work;011")
        assertEquals(2, legacyDecoded.size)
        assertFalse(legacyDecoded[1].pauseWorkProfile)
        assertTrue(legacyDecoded[1].crossSpaceSearch)
    }

    @Test
    fun foldersReorderAppMovesAndClampsBounds() {
        val a = AppKey("com.a", "Main", 0L)
        val b = AppKey("com.b", "Main", 0L)
        val c = AppKey("com.c", "Main", 0L)
        val folders = listOf(Folder("f1", "Media", listOf(a, b, c)))

        val movedUp = Folders.reorderApp(folders, "f1", c, -1)
        assertEquals(listOf(a, c, b), movedUp.first().members)

        val clampedTop = Folders.reorderApp(movedUp, "f1", a, -1)
        assertEquals(listOf(a, c, b), clampedTop.first().members)

        val movedDown = Folders.reorderApp(clampedTop, "f1", a, 1)
        assertEquals(listOf(c, a, b), movedDown.first().members)
    }

    @Test
    fun suggestionsRespectIncludeHiddenAndAppKeyCounts() {
        val visible = app("Alpha", "com.alpha", hidden = false, serial = 0L)
        val hidden = app("Beta", "com.beta", hidden = true, serial = 0L)

        val counts = mapOf(hidden.appKey to 5, visible.packageName to 2)

        val withoutHidden = Suggestions.of(listOf(visible, hidden), counts, includeHidden = false)
        assertTrue(withoutHidden.ranked)
        assertEquals(listOf(visible), withoutHidden.apps)

        val withHidden = Suggestions.of(listOf(visible, hidden), counts, includeHidden = true)
        assertTrue(withHidden.ranked)
        assertEquals(listOf(hidden, visible), withHidden.apps)
    }

    @Test
    fun forcedMonochromeProducesDistinctIconStyleToken() {
        val plain = IconStyle(shape = IconShape.CIRCLE, themed = true, themedBackground = 1, themedForeground = 2, forcedMonochrome = false)
        val forced = plain.copy(forcedMonochrome = true)
        assertNotEquals(plain.token, forced.token)
    }

    @Test
    fun privateSpaceSectionIsZeroPixelWhenAbsentAndGatedWhenLocked() {
        val privateApp = app("Secret", "com.secret", profileType = UserProfileType.PRIVATE)

        val absent = buildLauncherListItems(
            favoriteApps = emptyList(),
            alphabetSections = emptyList(),
            activeEditingContainerKey = null,
            versionName = "1.0",
            hasPrivateSpace = false,
            privateSpaceLocked = false,
            privateSpaceApps = listOf(privateApp)
        )
        assertTrue(absent.none { it is LauncherListItem.PrivateSpaceHeaderItem || it is LauncherListItem.PrivateSpaceAppItem })

        val locked = buildLauncherListItems(
            favoriteApps = emptyList(),
            alphabetSections = emptyList(),
            activeEditingContainerKey = null,
            versionName = "1.0",
            hasPrivateSpace = true,
            privateSpaceLocked = true,
            privateSpaceApps = listOf(privateApp)
        )
        assertTrue(locked.any { it is LauncherListItem.PrivateSpaceHeaderItem && it.locked })
        assertTrue(locked.none { it is LauncherListItem.PrivateSpaceAppItem })

        val unlocked = buildLauncherListItems(
            favoriteApps = emptyList(),
            alphabetSections = emptyList(),
            activeEditingContainerKey = null,
            versionName = "1.0",
            hasPrivateSpace = true,
            privateSpaceLocked = false,
            privateSpaceApps = listOf(privateApp)
        )
        assertTrue(unlocked.any { it is LauncherListItem.PrivateSpaceHeaderItem && !it.locked })
        assertTrue(unlocked.any { it is LauncherListItem.PrivateSpaceAppItem && it.app.id == privateApp.id })
    }
}
