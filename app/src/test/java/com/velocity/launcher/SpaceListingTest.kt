package com.velocity.launcher

import android.os.UserHandle
import com.velocity.launcher.data.AppKey
import com.velocity.launcher.data.AppModel
import com.velocity.launcher.data.Folder
import com.velocity.launcher.data.Folders
import com.velocity.launcher.data.ItemState
import com.velocity.launcher.data.Space
import com.velocity.launcher.data.SpaceListing
import com.velocity.launcher.data.Spaces
import com.velocity.launcher.data.listedApps
import io.kotest.property.Arb
import io.kotest.property.PropTestConfig
import io.kotest.property.arbitrary.arbitrary
import io.kotest.property.arbitrary.boolean
import io.kotest.property.arbitrary.element
import io.kotest.property.arbitrary.int
import io.kotest.property.arbitrary.list
import io.kotest.property.arbitrary.orNull
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpaceListingTest {

    private val user: UserHandle = run {
        val unsafeField = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe").apply { isAccessible = true }
        val unsafe = unsafeField.get(null)
        unsafe.javaClass.getMethod("allocateInstance", Class::class.java).invoke(unsafe, UserHandle::class.java) as UserHandle
    }

    private val own = "com.velocity.launcher"
    private val config = PropTestConfig(seed = 20261215L, iterations = 500)
    private val arbState = Arb.element(ItemState.FAVORITE, ItemState.HIDDEN).orNull(0.4)

    /** One generated home: every app with its state in the space, folders over them, and the space. */
    private data class Home(
        val space: Space,
        val appStates: List<ItemState?>,
        val folders: List<Folder>,
        val folderStates: Map<String, ItemState>
    )

    private val arbHome = arbitrary {
        val n = Arb.int(1..8).bind()
        val appStates = List(n) { arbState.bind() }
        val folders = List(Arb.int(0..3).bind()) { i ->
            Folder("f$i", "F$i", Arb.list(Arb.int(0 until n), 1..3).bind().distinct().map { key(it) })
        }
        val folderStates = folders.mapNotNull { f -> arbState.bind()?.let { Folders.favoriteKey(f.id) to it } }.toMap()
        val space = Space("s", "S", "work", Arb.boolean().bind(), Arb.boolean().bind(), Arb.boolean().bind())
        Home(space, appStates, Folders.decode(Folders.encode(folders)), folderStates)
    }

    private fun key(i: Int) = AppKey("p$i", "Main", 0L)

    /** Lists [home] the way LauncherViewModel does: isFavorite/isHidden carry the space's states. */
    private fun list(home: Home): Pair<SpaceListing, List<AppModel>> {
        val all = home.appStates.mapIndexed { i, state ->
            AppModel(label = "App $i", packageName = "p$i", className = "Main", userHandle = user,
                isFavorite = state == ItemState.FAVORITE, isHidden = state == ItemState.HIDDEN)
        } + AppModel(label = "Nirantara", packageName = own, className = "Main", userHandle = user)
        val visible = all.filter { !it.isHidden }
        val homeApps = listedApps(visible, own)
        val byKey = homeApps.associateBy { AppKey(it.packageName, it.className, 0L) }
        val states = home.folderStates
        return SpaceListing.of(home.space, states, homeApps, byKey, home.folders, visible, all) to all
    }

    @Test
    fun `a hidden app shows nowhere in the list, and favourites always show`() = runBlocking<Unit> {
        checkAll(config, arbHome) { home ->
            val (listing, all) = list(home)
            val listed = listing.favorites + listing.alphabetApps + listing.folders.flatMap { it.apps }
            assertTrue(listed.none { it.isHidden })
            assertEquals(all.filter { it.isFavorite && it.packageName != own }.map { it.id }, listing.favorites.map { it.id })
        }
    }

    @Test
    fun `an app in a folder is never listed A-Z by itself`() = runBlocking<Unit> {
        checkAll(config, arbHome) { home ->
            val (listing, _) = list(home)
            val members = home.folders.flatMap { it.members }.map { "${it.packageName}/Main#0" }.toSet()
            assertTrue(listing.alphabetApps.none { it.id in members })
            assertTrue(listing.alphabetApps.none { it.isFavorite })
        }
    }

    @Test
    fun `without the A-Z list only favourites and favourite folders show`() = runBlocking<Unit> {
        checkAll(config, arbHome) { home ->
            val (listing, _) = list(home.copy(space = home.space.copy(showAlphaList = false)))
            assertEquals(emptyList<AppModel>(), listing.alphabetApps)
            assertTrue(listing.folders.all { it.isFavorite })
        }
    }

    @Test
    fun `a hidden folder never shows but is listed as hidden, and a shown folder is never empty`() = runBlocking<Unit> {
        checkAll(config, arbHome) { home ->
            val (listing, _) = list(home)
            for (f in listing.folders) {
                assertTrue(home.folderStates[Folders.favoriteKey(f.folder.id)] != ItemState.HIDDEN)
                assertTrue(f.apps.isNotEmpty())
            }
            val hiddenWithApps = listing.hiddenFolders.map { it.folder.id }
            for (f in listing.hiddenFolders) assertEquals(ItemState.HIDDEN, home.folderStates[Folders.favoriteKey(f.folder.id)])
            assertTrue(listing.folders.none { it.folder.id in hiddenWithApps })
        }
    }

    @Test
    fun `search looks through what the space shows, or every app when it searches across spaces`() = runBlocking<Unit> {
        checkAll(config, arbHome) { home ->
            val (listing, all) = list(home)
            if (home.space.crossSpaceSearch) {
                assertEquals(all, listing.searchApps)
            } else {
                val shown = (listing.favorites + listing.alphabetApps + listing.folders.flatMap { it.apps }).map { it.id }.toSet()
                // Nirantara is not in the home list, and search still lists it.
                assertEquals(shown + all.first { it.packageName == own }.id, listing.searchApps.map { it.id }.toSet())
            }
        }
    }

    @Test
    fun `Biasa with its defaults searches every visible app, as before spaces`() = runBlocking<Unit> {
        checkAll(config, arbHome) { home ->
            val (listing, all) = list(home.copy(space = Spaces.biasa(), folderStates = home.folderStates.filterValues { it != ItemState.HIDDEN }))
            assertEquals(all.filter { !it.isHidden }, listing.searchApps)
        }
    }
}
