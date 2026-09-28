package com.velocity.launcher

import android.os.UserHandle
import com.velocity.launcher.data.AppModel
import com.velocity.launcher.data.BatteryState
import com.velocity.launcher.ui.compose.AppAlphabetSection
import com.velocity.launcher.ui.compose.LauncherListItem
import com.velocity.launcher.ui.compose.buildLauncherListItems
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
        batteryState = BatteryState(),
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

        assertEquals(3, items.size)
        assertTrue(items[0] is LauncherListItem.HeaderItem)
        assertTrue(items[1] is LauncherListItem.BottomShortcutsItem)
        assertTrue(items[2] is LauncherListItem.AppInfoItem)
        assertEquals(TEST_VERSION_NAME, (items[2] as LauncherListItem.AppInfoItem).versionName)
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
            activeEditingContainerKey = "app_com.example.alpha"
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
}
