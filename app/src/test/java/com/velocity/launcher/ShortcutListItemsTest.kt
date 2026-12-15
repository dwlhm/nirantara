package com.velocity.launcher

import android.content.pm.ShortcutInfo
import android.os.Process
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.velocity.launcher.data.AppModel
import com.velocity.launcher.ui.compose.AppAlphabetSection
import com.velocity.launcher.ui.compose.FolderModel
import com.velocity.launcher.ui.compose.LauncherListItem
import com.velocity.launcher.ui.compose.buildLauncherListItems
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Pinned shortcuts are items like apps: listed A-Z by label among apps and folders. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class ShortcutListItemsTest {

    private fun app(label: String) =
        AppModel(label = label, packageName = "p.$label", className = "Main", userHandle = Process.myUserHandle())

    private fun shortcut(label: String): ShortcutInfo =
        ShortcutInfo.Builder(ApplicationProvider.getApplicationContext(), "id_$label").setShortLabel(label).build()

    private fun labels(items: List<LauncherListItem>) = items.mapNotNull {
        when (it) {
            is LauncherListItem.AppRowItem -> it.app.label
            is LauncherListItem.FolderRowItem -> it.folder.name
            is LauncherListItem.ShortcutRowItem -> "shortcut:${it.shortcut.shortLabel}"
            is LauncherListItem.SectionHeaderItem -> "#${it.letter}"
            else -> null
        }
    }

    @Test
    fun `a pinned shortcut is listed A-Z among apps and folders by its label`() {
        val section = AppAlphabetSection(
            letter = "B",
            apps = listOf(app("Bank"), app("Buku")),
            folders = listOf(FolderModel("f", "Belanja", listOf(app("Tokped")))),
            shortcuts = listOf(shortcut("Bayar"), shortcut("Browser baru"))
        )
        val items = buildLauncherListItems(emptyList(), listOf(section), null, "1.0")
        assertEquals(
            listOf("#B", "Bank", "shortcut:Bayar", "Belanja", "shortcut:Browser baru", "Buku"),
            labels(items)
        )
    }

    @Test
    fun `a favourite shortcut shows in Favorit, not A-Z`() {
        val items = buildLauncherListItems(
            favoriteApps = listOf(app("Gmail")),
            alphabetSections = emptyList(),
            activeEditingContainerKey = null,
            versionName = "1.0",
            pinnedShortcuts = listOf(shortcut("Tulis email"))
        )
        assertEquals(listOf("Gmail", "shortcut:Tulis email"), labels(items))
    }
}
