package com.velocity.launcher

import com.velocity.launcher.data.Spaces
import com.velocity.launcher.ui.compose.components.SpaceIcons
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpaceIconsTest {

    @Test
    fun catalogHasThirtyUniqueKeysWithHomeFirst() {
        val keys = SpaceIcons.catalog.map { it.key }
        assertEquals(30, keys.size)
        assertEquals(30, keys.toSet().size)
        assertEquals(Spaces.BIASA_ICON, keys.first())
    }

    @Test
    fun catalogIncludesRequiredKeys() {
        val keys = SpaceIcons.catalog.map { it.key }.toSet()
        val required = listOf(
            "home",
            "work",
            "center_focus_strong",
            "bedtime",
            "directions_car",
            "fitness_center",
            "school",
            "flight",
            "sports_esports",
            "menu_book"
        )
        required.forEach { key ->
            assertTrue("missing key: $key", key in keys)
        }
    }

    @Test
    fun unknownKeyFallsBackToHomeIcon() {
        val home = SpaceIcons.iconFor("home")
        assertEquals(home, SpaceIcons.iconFor("unknown_space_icon"))
        assertEquals(home, SpaceIcons.iconFor(""))
        assertNotEquals(home, SpaceIcons.iconFor("work"))
    }
}
