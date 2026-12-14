package com.velocity.launcher

import android.os.UserHandle
import com.velocity.launcher.data.AppModel
import org.junit.Assert.assertEquals
import org.junit.Test

/** A screen reader tells the work copy of an app from the personal one, which has the same label. */
class WorkProfileLabelTest {

    private val user: UserHandle = run {
        val unsafeField = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe").apply { isAccessible = true }
        val unsafe = unsafeField.get(null)
        unsafe.javaClass.getMethod("allocateInstance", Class::class.java).invoke(unsafe, UserHandle::class.java) as UserHandle
    }

    private fun app(work: Boolean) =
        AppModel(label = "Chrome", packageName = "com.android.chrome", className = "Main", userHandle = user, isWorkProfile = work)

    @Test
    fun theWorkAppIsNamedAsSuch() {
        assertEquals("Chrome (kerja)", app(work = true).accessibilityLabel)
        assertEquals("Chrome", app(work = false).accessibilityLabel)
    }
}
