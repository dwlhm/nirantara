package com.velocity.launcher

import android.os.UserHandle
import com.velocity.launcher.data.AppKey
import com.velocity.launcher.data.AppModel
import com.velocity.launcher.data.Badges
import io.kotest.property.Arb
import io.kotest.property.PropTestConfig
import io.kotest.property.arbitrary.element
import io.kotest.property.arbitrary.set
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class BadgesTest {

    private val pkg = Arb.element("a", "b", "c", "d", "e")

    private val user: UserHandle = run {
        val unsafeClass = Class.forName("sun.misc.Unsafe")
        val unsafe = unsafeClass.getDeclaredField("theUnsafe").apply { isAccessible = true }.get(null)
        unsafe.javaClass.getMethod("allocateInstance", Class::class.java).invoke(unsafe, UserHandle::class.java) as UserHandle
    }

    /** The same package in the personal profile (serial 0) and a work profile (serial 10). */
    private fun app(pkg: String, serial: Long) =
        AppModel(label = pkg, packageName = pkg, className = "Main", userHandle = user, appKey = AppKey(pkg, "Main", serial).token)

    @Test
    fun aMutedAppNeverShowsADotAndOthersAreUntouched() = runBlocking<Unit> {
        checkAll(PropTestConfig(seed = 20261213L, iterations = 300), Arb.set(pkg, 0..5), Arb.set(pkg, 0..5)) { notified, mutedPkgs ->
            val muted = mutedPkgs.map { AppKey(it, "Main", 0L).token }.toSet()
            for (p in listOf("a", "b", "c", "d", "e")) {
                val personal = app(p, 0L)
                assertEquals(p in notified && p !in mutedPkgs, Badges.shows(personal, notified, muted))
                // Muting the personal app leaves the work copy's dot alone.
                assertEquals(p in notified, Badges.shows(app(p, 10L), notified, muted))
            }
        }
    }
}
