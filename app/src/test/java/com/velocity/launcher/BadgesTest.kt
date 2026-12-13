package com.velocity.launcher

import com.velocity.launcher.data.Badges
import io.kotest.property.Arb
import io.kotest.property.PropTestConfig
import io.kotest.property.arbitrary.element
import io.kotest.property.arbitrary.set
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BadgesTest {

    private val pkg = Arb.element("a", "b", "c", "d", "e")

    @Test
    fun aMutedAppNeverShowsADotAndOthersAreUntouched() = runBlocking<Unit> {
        checkAll(PropTestConfig(seed = 20261213L, iterations = 300), Arb.set(pkg, 0..5), Arb.set(pkg, 0..5)) { notified, muted ->
            val visible = Badges.visible(notified, muted)
            assertTrue(visible.none { it in muted })
            assertEquals(notified.filter { it !in muted }.toSet(), visible)
        }
    }
}
