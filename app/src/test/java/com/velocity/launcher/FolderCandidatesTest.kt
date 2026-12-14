package com.velocity.launcher

import android.os.UserHandle
import com.velocity.launcher.data.AppModel
import com.velocity.launcher.ui.compose.folderCandidatesMatching
import org.junit.Assert.assertEquals
import org.junit.Test

/** Adding an app to a folder meant scrolling a 240dp list of every app; a query narrows it. */
class FolderCandidatesTest {

    private val user: UserHandle = run {
        val unsafeField = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe").apply { isAccessible = true }
        val unsafe = unsafeField.get(null)
        unsafe.javaClass.getMethod("allocateInstance", Class::class.java).invoke(unsafe, UserHandle::class.java) as UserHandle
    }

    private fun app(label: String, original: String? = null) =
        AppModel(label = label, packageName = "p.$label", className = "c", userHandle = user, originalLabel = original)

    private val apps = listOf(app("Google Maps"), app("Gmail"), app("Jam", original = "Clock"), app("YouTube Music"))

    @Test
    fun blankOffersEverything() = assertEquals(apps, folderCandidatesMatching(apps, "  "))

    @Test
    fun matchesTheStartOfAnyWordCaseInsensitively() {
        assertEquals(listOf("Google Maps"), folderCandidatesMatching(apps, "ma").map { it.label })
        assertEquals(listOf("Google Maps", "Gmail"), folderCandidatesMatching(apps, "G").map { it.label })
        assertEquals(listOf("YouTube Music"), folderCandidatesMatching(apps, "music").map { it.label })
    }

    @Test
    fun aRenamedAppIsFoundByItsOwnNameToo() {
        assertEquals(listOf("Jam"), folderCandidatesMatching(apps, "clo").map { it.label })
    }

    @Test
    fun longerQueriesAlsoMatchInsideWords() {
        assertEquals(listOf("YouTube Music"), folderCandidatesMatching(apps, "tube").map { it.label })
    }
}
