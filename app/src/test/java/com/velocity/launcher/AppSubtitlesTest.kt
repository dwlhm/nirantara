package com.velocity.launcher

import android.os.UserHandle
import com.velocity.launcher.data.AppModel
import com.velocity.launcher.data.AppSubtitles
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Search results and hidden apps showed each app's package name ("com.whatsapp"), which tells most
 * people nothing. The second line now appears only when it tells two apps apart.
 */
class AppSubtitlesTest {

    private val user: UserHandle = run {
        val unsafeField = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe").apply { isAccessible = true }
        val unsafe = unsafeField.get(null)
        unsafe.javaClass.getMethod("allocateInstance", Class::class.java).invoke(unsafe, UserHandle::class.java) as UserHandle
    }

    private fun app(label: String, pkg: String, work: Boolean = false) = AppModel(
        label = label, packageName = pkg, className = "Main", userHandle = user, isWorkProfile = work,
        id = "$pkg#$work"
    )

    @Test
    fun aUniqueAppHasNoSecondLine() {
        val apps = listOf(app("Camera", "com.android.camera2"), app("Clock", "com.google.android.deskclock"))
        assertEquals(mapOf<String, String?>("com.android.camera2#false" to null, "com.google.android.deskclock#false" to null), AppSubtitles.of(apps))
    }

    @Test
    fun twoAppsWithOneLabelShowTheirPackages() {
        val a = app("Authenticator", "com.google.android.apps.authenticator2")
        val b = app("Authenticator", "com.microsoft.authenticator")
        val s = AppSubtitles.of(listOf(a, b))
        assertEquals("com.google.android.apps.authenticator2", s[a.id])
        assertEquals("com.microsoft.authenticator", s[b.id])
    }

    @Test
    fun aWorkAppSaysKerjaAndAddsThePackageOnlyIfStillAmbiguous() {
        val personal = app("Chrome", "com.android.chrome")
        val work = app("Chrome", "com.android.chrome", work = true)
        val otherWork = app("Chrome", "org.chromium.chrome", work = true)
        assertEquals(mapOf(personal.id to null, work.id to "Kerja"), AppSubtitles.of(listOf(personal, work)))
        val s = AppSubtitles.of(listOf(personal, work, otherWork))
        assertEquals("Kerja · com.android.chrome", s[work.id])
        assertEquals("Kerja · org.chromium.chrome", s[otherWork.id])
    }
}
