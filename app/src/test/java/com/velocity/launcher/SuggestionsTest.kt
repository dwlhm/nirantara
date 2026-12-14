package com.velocity.launcher

import android.os.UserHandle
import com.velocity.launcher.data.AppModel
import com.velocity.launcher.data.Suggestions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * "Saran" in the empty search sheet promised suggestions but listed A-Z apps whenever nothing had
 * been opened from search yet (seen on a phone: AI Gallery, Ajaib, Alfagift...). Only apps opened
 * before are suggestions; with none, the sheet says plainly that it lists apps.
 */
class SuggestionsTest {

    private val user: UserHandle = run {
        val unsafeField = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe").apply { isAccessible = true }
        val unsafe = unsafeField.get(null)
        unsafe.javaClass.getMethod("allocateInstance", Class::class.java).invoke(unsafe, UserHandle::class.java) as UserHandle
    }

    private fun app(label: String, hidden: Boolean = false) =
        AppModel(label = label, packageName = "pkg.$label", className = "Main", userHandle = user, isHidden = hidden)

    private val apps = listOf("Ajaib", "Alfagift", "Camera", "Gmail", "Maps", "Secret").map { app(it, hidden = it == "Secret") }

    @Test
    fun withoutHistoryTheyAreAppsInLabelOrderNotSuggestions() {
        val s = Suggestions.of(apps, emptyMap())
        assertFalse(s.ranked)
        assertEquals(listOf("Ajaib", "Alfagift", "Camera", "Gmail", "Maps"), s.apps.map { it.label })
    }

    @Test
    fun withHistoryOnlyAppsOpenedBeforeAreSuggestedMostUsedFirst() {
        val s = Suggestions.of(apps, mapOf("pkg.Maps" to 5, "pkg.Camera" to 2, "pkg.Secret" to 9))
        assertTrue(s.ranked)
        assertEquals(listOf("Maps", "Camera"), s.apps.map { it.label })
    }

    @Test
    fun neverMoreThanTheLimit() {
        val many = (1..20).map { app("App$it") }
        assertEquals(8, Suggestions.of(many, many.associate { it.packageName to 1 }).apps.size)
        assertEquals(8, Suggestions.of(many, emptyMap()).apps.size)
    }
}
