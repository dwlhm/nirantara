package com.velocity.launcher

import android.os.UserHandle
import com.velocity.launcher.data.AppModel
import com.velocity.launcher.ui.compose.AppAlphabetSection
import com.velocity.launcher.ui.compose.FolderModel
import com.velocity.launcher.ui.compose.LauncherListItem
import com.velocity.launcher.ui.compose.buildLauncherListItems
import com.velocity.launcher.ui.compose.withFolderMatches
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LauncherListItemsTest {

    private fun createAppModel(
        label: String,
        packageName: String,
        isFavorite: Boolean = false,
        popupWidgetIds: List<Int> = emptyList()
    ): AppModel {
        val unsafeField = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe").apply { isAccessible = true }
        val unsafe = unsafeField.get(null)
        val allocateMethod = unsafe.javaClass.getMethod("allocateInstance", Class::class.java)
        val userHandle = allocateMethod.invoke(unsafe, UserHandle::class.java) as UserHandle

        return AppModel(
            label = label,
            packageName = packageName,
            className = "MainActivity",
            userHandle = userHandle,
            isFavorite = isFavorite,
            popupWidgetIds = popupWidgetIds,
            normalizedLabel = label.lowercase()
        )
    }

    private fun build(
        favorites: List<AppModel> = emptyList(),
        sections: List<AppAlphabetSection> = emptyList(),
        activeEditingContainerKey: String? = null
    ): List<LauncherListItem> = buildLauncherListItems(
        favoriteApps = favorites,
        alphabetSections = sections,
        activeEditingContainerKey = activeEditingContainerKey,
        versionName = TEST_VERSION_NAME
    )

    private fun sectionOf(letter: String, vararg apps: AppModel) =
        AppAlphabetSection(letter = letter, apps = apps.toList())

    @Test
    fun emptyInputProducesOnlyChromeItems() {
        val items = build()

        // The Nirantara section ends every list, labelled and with app-like rows, like other sections.
        assertEquals(5, items.size)
        assertTrue(items[0] is LauncherListItem.HeaderItem)
        assertTrue(items[1] is LauncherListItem.NirantaraLabelItem)
        assertEquals(
            listOf(com.velocity.launcher.ui.compose.NirantaraEntry.SEARCH, com.velocity.launcher.ui.compose.NirantaraEntry.SETTINGS),
            items.subList(2, 4).map { (it as LauncherListItem.NirantaraRowItem).entry }
        )
        assertEquals(TEST_VERSION_NAME, (items[4] as LauncherListItem.AppInfoItem).versionName)
    }

    @Test
    fun favoritesShiftSectionHeaderIndex() {
        val favorites = listOf(
            createAppModel("Alpha", "com.example.fav1", isFavorite = true),
            createAppModel("Bravo", "com.example.fav2", isFavorite = true),
            createAppModel("Charlie", "com.example.fav3", isFavorite = true)
        )
        val items = build(
            favorites = favorites,
            sections = listOf(sectionOf("D", createAppModel("Delta", "com.example.delta")))
        )

        assertTrue(items[0] is LauncherListItem.HeaderItem)
        assertTrue(items[1] is LauncherListItem.FavoritesLabelItem)
        assertTrue(items[5] is LauncherListItem.FavoritesSpacerItem)
        assertEquals(6, items.indexOfFirst { it is LauncherListItem.SectionHeaderItem && it.letter == "D" })
    }

    @Test
    fun favoriteWidgetAddsAnotherIndex() {
        val favorites = listOf(
            createAppModel(
                label = "Alpha",
                packageName = "com.example.wfav",
                isFavorite = true,
                popupWidgetIds = listOf(11)
            )
        )
        val withWidget = build(
            favorites = favorites,
            sections = listOf(sectionOf("B", createAppModel("Bravo", "com.example.bravo")))
        )
        val withoutWidget = build(
            favorites = listOf(createAppModel("Alpha", "com.example.wfav", isFavorite = true)),
            sections = listOf(sectionOf("B", createAppModel("Bravo", "com.example.bravo")))
        )

        assertEquals("widget_fav_${favorites[0].id}", withWidget[3].key)
        assertTrue(withWidget[3] is LauncherListItem.AppWidgetItem)
        assertEquals(5, withWidget.indexOfFirst { it is LauncherListItem.SectionHeaderItem && it.letter == "B" })
        assertEquals(4, withoutWidget.indexOfFirst { it is LauncherListItem.SectionHeaderItem && it.letter == "B" })
    }

    @Test
    fun editingContainerForcesWidgetItemWithoutPopupWidgets() {
        val app = createAppModel("Alpha", "com.example.alpha")
        val items = build(
            sections = listOf(sectionOf("A", app)),
            activeEditingContainerKey = "app_${app.appKey}"
        )

        val widgetIndex = items.indexOfFirst { it is LauncherListItem.AppWidgetItem }
        assertTrue(widgetIndex != -1)
        assertTrue(app.popupWidgetIds.isEmpty())
        assertEquals(app.id, (items[widgetIndex] as LauncherListItem.AppWidgetItem).app.id)
    }

    @Test
    fun everyLetterMapsToItsSectionHeaderIndex() {
        val items = build(
            favorites = listOf(
                createAppModel("Zeta", "com.example.zeta", isFavorite = true, popupWidgetIds = listOf(3))
            ),
            sections = listOf(
                sectionOf("A", createAppModel("A1", "com.example.a1"), createAppModel("A2", "com.example.a2")),
                sectionOf("B", createAppModel("B1", "com.example.b1", popupWidgetIds = listOf(4))),
                sectionOf("#", createAppModel("N1", "com.example.n1"))
            )
        )

        listOf("A", "B", "#").forEach { letter ->
            val walkedPosition = items.withIndex()
                .filter { (_, item) -> item is LauncherListItem.SectionHeaderItem && item.letter == letter }
                .map { (index, _) -> index }
                .single()
            assertEquals(
                walkedPosition,
                items.indexOfFirst { it is LauncherListItem.SectionHeaderItem && it.letter == letter }
            )
        }

        val headerPositions = items.withIndex()
            .filter { (_, item) -> item is LauncherListItem.SectionHeaderItem }
            .map { (index, _) -> index }
        assertEquals(listOf(5, 8, 11), headerPositions)
    }

    @Test
    fun allKeysAreUnique() {
        val items = build(
            favorites = listOf(
                createAppModel("Zeta", "com.example.zeta", isFavorite = true, popupWidgetIds = listOf(3))
            ),
            sections = listOf(
                sectionOf("A", createAppModel("A1", "com.example.a1"), createAppModel("A2", "com.example.a2")),
                sectionOf("B", createAppModel("B1", "com.example.b1", popupWidgetIds = listOf(4))),
                sectionOf("#", createAppModel("N1", "com.example.n1"))
            )
        )

        assertEquals(items.size, items.map { it.key }.toSet().size)
    }

    private companion object {
        const val TEST_VERSION_NAME = "9.9.9"
    }

    private fun labelsOf(items: List<LauncherListItem>) = items.mapNotNull {
        when (it) {
            is LauncherListItem.AppRowItem -> it.app.label
            is LauncherListItem.FolderRowItem -> "[${it.folder.name}]"
            else -> null
        }
    }

    @Test
    fun foldersSitAmongAppsInLabelOrderInSectionsAndFavourites() {
        val work = FolderModel("f1", "kerja", listOf(createAppModel("Slack", "com.slack")))
        val chat = FolderModel("f2", "Chat", listOf(createAppModel("Signal", "org.signal")), isFavorite = true)
        val items = buildLauncherListItems(
            favoriteApps = listOf(createAppModel("Camera", "cam", isFavorite = true), createAppModel("Docs", "docs", isFavorite = true)),
            alphabetSections = listOf(
                AppAlphabetSection("K", listOf(createAppModel("Keep", "keep"), createAppModel("Kotlin", "kt")), listOf(work))
            ),
            activeEditingContainerKey = null,
            versionName = TEST_VERSION_NAME,
            favoriteFolders = listOf(chat)
        )
        assertEquals(listOf("Camera", "[Chat]", "Docs", "Keep", "[kerja]", "Kotlin"), labelsOf(items))
        assertTrue(items[1] is LauncherListItem.FavoritesLabelItem)
    }

    @Test
    fun aFavouriteFolderAloneStillOpensTheFavourites() {
        val chat = FolderModel("f2", "Chat", listOf(createAppModel("Signal", "org.signal")), isFavorite = true)
        val items = buildLauncherListItems(emptyList(), emptyList(), null, TEST_VERSION_NAME, favoriteFolders = listOf(chat))
        assertTrue(items[1] is LauncherListItem.FavoritesLabelItem)
        assertEquals(listOf("[Chat]"), labelsOf(items))
    }


    @Test
    fun searchingAFolderNameListsItsAppsAfterDirectMatchesEachOnce() {
        val slack = createAppModel("Slack", "com.slack")
        val sheets = createAppModel("Sheets", "sheets")
        val kanban = createAppModel("Kanban", "kanban")
        val folder = FolderModel("f1", "Kantor pusat", listOf(slack, kanban, sheets))
        val other = FolderModel("f2", "Main", listOf(createAppModel("Chess", "chess")))

        assertEquals(listOf("Kanban", "Slack", "Sheets"), withFolderMatches(listOf(kanban), listOf(folder, other), "kan").map { it.label })
        assertEquals("by a later word", listOf("Slack", "Kanban", "Sheets"), withFolderMatches(emptyList(), listOf(folder, other), " Pus").map { it.label })
        assertEquals("not mid-word", emptyList<String>(), withFolderMatches(emptyList(), listOf(folder, other), "ntor").map { it.label })
    }


    @Test
    fun inLandscapeTheHeaderLeavesTheListForItsOwnPane() {
        val portrait = buildLauncherListItems(emptyList(), emptyList(), null, TEST_VERSION_NAME)
        val landscape = buildLauncherListItems(emptyList(), emptyList(), null, TEST_VERSION_NAME, includeHeader = false)
        assertTrue(portrait.first() is LauncherListItem.HeaderItem)
        assertTrue(landscape.none { it is LauncherListItem.HeaderItem })
        assertEquals(portrait.drop(1), landscape)
    }
}
