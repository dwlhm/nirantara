package com.velocity.launcher

import com.velocity.launcher.data.PinnedShortcuts
import com.velocity.launcher.data.ShortcutRef
import io.kotest.property.Arb
import io.kotest.property.PropTestConfig
import io.kotest.property.arbitrary.arbitrary
import io.kotest.property.arbitrary.element
import io.kotest.property.arbitrary.int
import io.kotest.property.arbitrary.list
import io.kotest.property.arbitrary.long
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PinnedShortcutsTest {

    private val config = PropTestConfig(seed = 20261213L, iterations = 500)

    // Ids and packages with the codec's own separators and other awkward characters in them.
    private val awkward = arbitrary {
        Arb.list(Arb.element("a", "b", "/", ",", "%", " ", "é", "=", "+"), 0..8).bind().joinToString("")
    }
    private val arbRef = arbitrary { ShortcutRef(awkward.bind(), awkward.bind(), Arb.long(0L..3L).bind()) }
    private val arbRefs = arbitrary { Arb.list(arbRef, 0..6).bind().distinct() }

    @Test
    fun codecRoundTripsAnyIds() = runBlocking<Unit> {
        checkAll(config, arbRefs) { refs ->
            assertEquals(refs, PinnedShortcuts.decode(PinnedShortcuts.encode(refs)))
        }
    }

    /** A second "Add to home screen" for a pinned shortcut must keep it pinned (toggle would unpin it). */
    @Test
    fun addKeepsAPinnedShortcutAndNeverDuplicates() = runBlocking<Unit> {
        checkAll(config, arbRefs, arbRef) { refs, ref ->
            val once = PinnedShortcuts.add(refs, ref)
            assertTrue(ref in once)
            assertEquals(once.distinct(), once)
            assertEquals(once, PinnedShortcuts.add(once, ref))
            assertEquals(if (ref in refs) refs else refs + ref, once)
        }
    }

    @Test
    fun toggleTwiceIsIdentityAndNeverDuplicates() = runBlocking<Unit> {
        checkAll(config, arbRefs, arbRef) { refs, ref ->
            val once = PinnedShortcuts.toggle(refs, ref)
            assertEquals(once.distinct(), once)
            assertEquals(ref in refs, ref !in once)
            assertEquals(refs.toSet(), PinnedShortcuts.toggle(once, ref).toSet())
        }
    }

    @Test
    fun syncCallsBringTheSystemInLineWithTheList() = runBlocking<Unit> {
        checkAll(config, arbRefs, arbRefs) { before, after ->
            // Simulate LauncherApps: per (package, profile) the pinned set is replaced by each call.
            val system = before.groupBy({ it.packageName to it.userSerial }, { it.shortcutId })
                .mapValues { it.value.toSet() }.toMutableMap()
            PinnedShortcuts.syncCalls(before, after).forEach { (key, ids) -> system[key] = ids.toSet() }
            val expected = after.groupBy({ it.packageName to it.userSerial }, { it.shortcutId }).mapValues { it.value.toSet() }
            assertEquals(expected, system.filterValues { it.isNotEmpty() })
        }
    }

    @Test
    fun pinnedFirstIsStable() = runBlocking<Unit> {
        checkAll(config, Arb.list(Arb.int(0..20), 0..10)) { items ->
            val ordered = PinnedShortcuts.pinnedFirst(items) { it % 2 == 0 }
            assertEquals(items.filter { it % 2 == 0 } + items.filter { it % 2 != 0 }, ordered)
            assertTrue(ordered.size == items.size)
        }
    }
}
