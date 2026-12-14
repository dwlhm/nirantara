package com.velocity.launcher

import android.os.UserHandle
import com.velocity.launcher.data.AppModel
import com.velocity.launcher.data.listedApps
import org.junit.Assert.assertEquals
import org.junit.Test

class ListedAppsTest {

    private val user: UserHandle = run {
        val unsafeField = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe").apply { isAccessible = true }
        val unsafe = unsafeField.get(null)
        unsafe.javaClass.getMethod("allocateInstance", Class::class.java).invoke(unsafe, UserHandle::class.java) as UserHandle
    }

    private fun app(label: String, pkg: String, favorite: Boolean = false) =
        AppModel(label = label, packageName = pkg, className = "Main", userHandle = user, isFavorite = favorite)

    @Test
    fun ownEntryIsLeftOutOfTheList() {
        val apps = listOf(
            app("Ajaib", "id.ajaib"),
            app("Nirantara", "com.velocity.launcher"),
            app("Nirantara fav", "com.velocity.launcher", favorite = true),
            app("Notes", "com.notes")
        )
        assertEquals(
            listOf("id.ajaib", "com.notes"),
            listedApps(apps, ownPackage = "com.velocity.launcher").map { it.packageName }
        )
    }
}
