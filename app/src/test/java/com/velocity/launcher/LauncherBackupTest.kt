package com.velocity.launcher

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.velocity.launcher.data.AppKey
import com.velocity.launcher.data.Folder
import com.velocity.launcher.data.IconOverride
import com.velocity.launcher.data.IconShape
import com.velocity.launcher.data.ItemState
import com.velocity.launcher.data.LauncherBackup
import com.velocity.launcher.data.PreferencesManager
import com.velocity.launcher.data.Space
import com.velocity.launcher.data.Spaces
import com.velocity.launcher.data.WebSearchEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class LauncherBackupTest {

    private lateinit var prefs: PreferencesManager

    @Before
    fun setUp() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        ctx.getSharedPreferences("nirantara_launcher_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        prefs = PreferencesManager(ctx)
    }

    @Test
    fun roundTripRestoresSpacesFoldersOverridesAndSettings() {
        val focus = Space(
            id = "focus",
            name = "Fokus",
            iconKey = "bolt",
            showAlphaList = false,
            crossSpaceSearch = true,
            foreignBadges = true,
            pauseWorkProfile = true
        )
        prefs.spaces = listOf(Spaces.biasa(), focus)
        prefs.activeSpaceId = "focus"
        prefs.setItemState("focus", "com.a|Main|0", ItemState.FAVORITE)
        prefs.setItemState("focus", "com.b|Main|0", ItemState.HIDDEN)
        prefs.setFavoriteOrder("focus", listOf("com.a|Main|0"))
        prefs.folders = listOf(Folder("f1", "Kerja", listOf(AppKey("com.c", "Main", 0L))))
        prefs.replaceCustomLabels(mapOf("com.a|Main|0" to "Catatan"))
        prefs.replaceIconOverrides(mapOf("com.a|Main|0" to IconOverride("com.pack", "ic_notes")))
        prefs.iconShape = IconShape.ARCH
        prefs.themedIcons = true
        prefs.forcedMonochrome = true
        prefs.webSearchEngine = WebSearchEngine.DUCKDUCKGO
        prefs.lockHiddenApps = true
        assertTrue(prefs.toggleLockedApp("com.a|Main|0"))

        val json = LauncherBackup.exportJson(prefs)

        // Wipe prefs completely before importing.
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        ctx.getSharedPreferences("nirantara_launcher_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        val restored = PreferencesManager(ctx)

        val result = LauncherBackup.importJson(restored, json)
        assertTrue(result.isSuccess)
        assertEquals("focus", restored.activeSpaceId)
        val restoredFocus = restored.spaces.first { it.id == "focus" }
        assertEquals("Fokus", restoredFocus.name)
        assertTrue(restoredFocus.pauseWorkProfile)
        assertTrue(restoredFocus.crossSpaceSearch)
        assertEquals(ItemState.FAVORITE, restored.itemStates("focus")["com.a|Main|0"])
        assertEquals(ItemState.HIDDEN, restored.itemStates("focus")["com.b|Main|0"])
        assertEquals(listOf("com.a|Main|0"), restored.getFavoriteOrder("focus"))
        assertEquals(1, restored.folders.size)
        assertEquals("Catatan", restored.customLabels["com.a|Main|0"])
        assertEquals(IconOverride("com.pack", "ic_notes"), restored.iconOverrides["com.a|Main|0"])
        assertEquals(IconShape.ARCH, restored.iconShape)
        assertTrue(restored.forcedMonochrome)
        assertEquals(WebSearchEngine.DUCKDUCKGO, restored.webSearchEngine)
        assertTrue(restored.lockHiddenApps)
        assertEquals(setOf("com.a|Main|0"), restored.lockedApps)
        assertFalse(restored.toggleLockedApp("com.a|Main|0"))
        assertTrue(restored.lockedApps.isEmpty())
    }

    @Test
    fun malformedOrUnsupportedBackupDoesNotMutateExistingPrefs() {
        prefs.webSearchEngine = WebSearchEngine.KAGI
        assertFalse(LauncherBackup.importJson(prefs, "{not json").isSuccess)
        assertFalse(LauncherBackup.importJson(prefs, """{"version": 999}""").isSuccess)
        assertEquals(WebSearchEngine.KAGI, prefs.webSearchEngine)
    }
}
