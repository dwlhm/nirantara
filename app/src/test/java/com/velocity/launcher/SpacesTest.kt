package com.velocity.launcher

import com.velocity.launcher.data.ItemState
import com.velocity.launcher.data.PreferencesManager
import com.velocity.launcher.data.ShortcutRef
import com.velocity.launcher.data.Space
import com.velocity.launcher.data.Spaces
import io.kotest.property.Arb
import io.kotest.property.PropTestConfig
import io.kotest.property.arbitrary.arbitrary
import io.kotest.property.arbitrary.boolean
import io.kotest.property.arbitrary.element
import io.kotest.property.arbitrary.list
import io.kotest.property.arbitrary.orNull
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpacesTest {

    private val config = PropTestConfig(seed = 20261215L, iterations = 500)

    // Text with every codec separator and other awkward characters in it.
    private val awkward = arbitrary { Arb.list(Arb.element("a", "B", ",", ";", ":", "|", "%", " ", "é", "+", "0", "1"), 1..6).bind().joinToString("") }
    private val arbSpace = arbitrary {
        Space(awkward.bind(), awkward.bind(), awkward.bind(), Arb.boolean().bind(), Arb.boolean().bind(), Arb.boolean().bind())
    }
    private val keys = listOf("p|A|0", "p|B|10", "folder:f1", Spaces.shortcutKey(ShortcutRef("p", "s,1", 0L)))
    private val arbKey = Arb.element(keys)
    private val arbState = Arb.element(ItemState.FAVORITE, ItemState.HIDDEN).orNull(0.3)

    @Test
    fun `decoding what was encoded gives the spaces back, Biasa first`() = runBlocking<Unit> {
        checkAll(config, Arb.list(arbSpace, 0..4)) { list ->
            val spaces = listOf(Spaces.biasa()) + list.filter { it.id != Spaces.BIASA_ID }.distinctBy { it.id }
            assertEquals(spaces, Spaces.decode(Spaces.encode(spaces)))
        }
    }

    @Test
    fun `Biasa is always there and first, whatever is stored`() = runBlocking<Unit> {
        checkAll(config, Arb.list(arbSpace, 0..4), awkward) { list, junk ->
            for (raw in listOf(null, "", junk, Spaces.encode(list), Spaces.encode(list) + "," + junk)) {
                val decoded = Spaces.decode(raw)
                assertEquals(Spaces.BIASA_ID, decoded.first().id)
                assertEquals(decoded.size, decoded.map { it.id }.toSet().size)
            }
        }
    }

    @Test
    fun `an item is never favourite and hidden at once, whatever the order of changes`() = runBlocking<Unit> {
        checkAll(config, Arb.list(arbKey, 0..12), Arb.list(arbState, 0..12)) { ks, states ->
            var favorites = emptySet<String>()
            var hidden = emptySet<String>()
            for ((key, state) in ks.zip(states)) {
                val wasHidden = key in hidden
                val (f, h) = Spaces.withState(favorites, hidden, key, state)
                // Favouriting a hidden item changes nothing.
                if (state == ItemState.FAVORITE && wasHidden) assertEquals(favorites to hidden, f to h)
                favorites = f
                hidden = h
                assertTrue(favorites.intersect(hidden).isEmpty())
            }
        }
    }

    @Test
    fun `hiding a favourite drops the favourite`() {
        val (favorites, hidden) = Spaces.withState(setOf("k"), emptySet(), "k", ItemState.HIDDEN)
        assertEquals(emptySet<String>(), favorites)
        assertEquals(setOf("k"), hidden)
    }

    @Test
    fun `stored data holding a key in both sets reads as hidden`() {
        assertEquals(mapOf("k" to ItemState.HIDDEN, "f" to ItemState.FAVORITE), Spaces.states(setOf("k", "f"), setOf("k")))
    }

    @Test
    fun `what shows in a space follows the spec`() {
        val list = Spaces.biasa()
        val favoritesOnly = list.copy(showAlphaList = false)
        for (space in listOf(list, favoritesOnly)) {
            assertTrue(Spaces.shown(space, ItemState.FAVORITE))
            assertFalse(Spaces.shown(space, ItemState.HIDDEN))
            assertEquals(space.showAlphaList, Spaces.shown(space, null))
            // In a folder: reached through the folder, A–Z list or not.
            assertTrue(Spaces.shown(space, null, folderOpen = true))
            assertFalse(Spaces.shown(space, null, folderOpen = false))
            assertFalse(Spaces.shown(space, ItemState.HIDDEN, folderOpen = true))
            assertTrue(Spaces.shown(space, ItemState.FAVORITE, folderOpen = false))
            assertTrue(Spaces.folderOpen(space, ItemState.FAVORITE))
            assertFalse(Spaces.folderOpen(space, ItemState.HIDDEN))
            assertEquals(space.showAlphaList, Spaces.folderOpen(space, null))
        }
    }

    @Test
    fun `first run moves pinned shortcuts into Biasa's favourites and keeps everything else`() {
        val prefs = MapPrefs()
        val ref = ShortcutRef("com.example", "compose", 0L)
        prefs.data["favorite_apps"] = setOf("p|A|0", "folder:f1", "both|X|0")
        prefs.data["hidden_apps"] = setOf("h|H|0", "both|X|0")
        val pm = PreferencesManager(PrefsContext(prefs))
        pm.pinnedShortcuts = listOf(ref)

        pm.migrateToSpaces()

        assertEquals(listOf(Spaces.biasa()), pm.spaces)
        assertEquals(Spaces.BIASA_ID, pm.activeSpaceId)
        assertEquals(
            mapOf(
                "p|A|0" to ItemState.FAVORITE,
                "folder:f1" to ItemState.FAVORITE,
                Spaces.shortcutKey(ref) to ItemState.FAVORITE,
                "h|H|0" to ItemState.HIDDEN,
                "both|X|0" to ItemState.HIDDEN
            ),
            pm.itemStates(Spaces.BIASA_ID)
        )

        // Runs once: a shortcut unfavourited later is not put back.
        pm.setItemState(Spaces.BIASA_ID, Spaces.shortcutKey(ref), null)
        pm.migrateToSpaces()
        assertEquals(null, pm.itemStates(Spaces.BIASA_ID)[Spaces.shortcutKey(ref)])
    }

    @Test
    fun `each space keeps its own states, and removing a space forgets only its own`() {
        val pm = PreferencesManager(PrefsContext(MapPrefs()))
        pm.migrateToSpaces()
        val kerja = Space("k1", "Kerja", "work")
        pm.spaces = pm.spaces + kerja

        pm.setItemState(Spaces.BIASA_ID, "a", ItemState.FAVORITE)
        pm.setItemState(kerja.id, "a", ItemState.HIDDEN)
        pm.setItemState(kerja.id, "b", ItemState.FAVORITE)

        assertEquals(mapOf("a" to ItemState.FAVORITE), pm.itemStates(Spaces.BIASA_ID))
        assertEquals(mapOf("a" to ItemState.HIDDEN, "b" to ItemState.FAVORITE), pm.itemStates(kerja.id))
        // Biasa still reads through the keys from before spaces.
        assertEquals(setOf("a"), pm.getFavoriteApps())

        pm.removeSpaceItems(kerja.id)
        pm.removeSpaceItems(Spaces.BIASA_ID)
        assertEquals(emptyMap<String, ItemState>(), pm.itemStates(kerja.id))
        assertEquals(mapOf("a" to ItemState.FAVORITE), pm.itemStates(Spaces.BIASA_ID))
    }

    @Test
    fun `an active space that was deleted reads as Biasa`() {
        val pm = PreferencesManager(PrefsContext(MapPrefs()))
        pm.migrateToSpaces()
        pm.spaces = pm.spaces + Space("k1", "Kerja", "work")
        pm.activeSpaceId = "k1"
        assertEquals("k1", pm.activeSpaceId)
        pm.spaces = pm.spaces.filter { it.id != "k1" }
        assertEquals(Spaces.BIASA_ID, pm.activeSpaceId)
    }
}
