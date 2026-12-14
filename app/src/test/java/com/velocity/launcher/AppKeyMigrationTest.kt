package com.velocity.launcher

import com.velocity.launcher.data.AppKey
import com.velocity.launcher.data.AppKeyMigration
import com.velocity.launcher.data.PendingWidgetAdd
import com.velocity.launcher.data.PreferencesManager
import io.kotest.property.Arb
import io.kotest.property.PropTestConfig
import io.kotest.property.arbitrary.arbitrary
import io.kotest.property.arbitrary.element
import io.kotest.property.arbitrary.int
import io.kotest.property.arbitrary.long
import io.kotest.property.arbitrary.set
import io.kotest.property.arbitrary.string
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Favourites, hidden apps, muted badges, inline exposure and attached widgets move from bare
 * package names to AppKey tokens (decision: same app in a work profile is a different app; old
 * data belongs to the personal profile).
 */
class AppKeyMigrationTest {

    private val personalSerial = 0L
    private val workSerial = 10L
    private val packages = listOf("com.a", "com.b", "com.c", "com.gone")

    /** Installed personal activities: com.gone is not installed now; com.b has two activities. */
    private val personal = mapOf(
        "com.a" to listOf(AppKey("com.a", "com.a.Main", personalSerial)),
        "com.b" to listOf(AppKey("com.b", "com.b.Mail", personalSerial), AppKey("com.b", "com.b.Calendar", personalSerial)),
        "com.c" to listOf(AppKey("com.c", "com.c.Main", personalSerial))
    )

    private val existingTokens = listOf(
        AppKey("com.a", "com.a.Main", workSerial).token,
        AppKey("com.c", "com.c.Main", personalSerial).token,
        "folder:f1"
    )
    private val arbEntries = Arb.set(Arb.element(packages + existingTokens), 0..7)
    private val config = PropTestConfig(seed = 20261214L, iterations = 500)

    @Test
    fun expandIsIdempotentAndKeepsEveryMeaning() = runBlocking<Unit> {
        checkAll(config, arbEntries) { entries ->
            val once = AppKeyMigration.expand(entries, personal)
            assertEquals("idempotent", once, AppKeyMigration.expand(once, personal))
            for (entry in entries) {
                val installed = personal[entry]
                when {
                    !AppKeyMigration.isBarePackage(entry) -> assertTrue("token or folder key kept", entry in once)
                    installed == null -> assertTrue("a package not installed now keeps its entry", entry in once)
                    else -> {
                        assertFalse("an installed bare package is replaced", entry in once)
                        installed.forEach { assertTrue("every personal activity of $entry", it.token in once) }
                    }
                }
            }
            val created = once - entries
            assertTrue("no work-profile entry is made up", created.all { AppKey.parse(it)?.userSerial == personalSerial })
        }
    }

    @Test
    fun widgetsMoveToOneActivityWithoutLosingOrDuplicatingAny() = runBlocking<Unit> {
        // As stored: each widget id is attached to one app only.
        val arbWidgets = arbitrary {
            val owners = Arb.set(Arb.element(packages + existingTokens.dropLast(1)), 0..5).bind().toList()
            val ids = (1..30).shuffled(java.util.Random(Arb.long(0L..Long.MAX_VALUE).bind())).iterator()
            owners.associateWith { List(Arb.int(1..3).bind()) { ids.next() } }
        }
        checkAll(config, arbWidgets) { widgets ->
            val moved = AppKeyMigration.moveWidgets(widgets, personal)
            assertEquals("idempotent", moved, AppKeyMigration.moveWidgets(moved, personal))
            assertEquals("same widget ids", widgets.values.flatten().toSet(), moved.values.flatten().toSet())
            assertEquals("no id shown twice", moved.values.flatten().size, moved.values.flatten().toSet().size)
            assertTrue("no installed bare owner left", moved.keys.none { it in personal })
            widgets["com.b"]?.let { ids ->
                // com.b has two activities: its widgets go to the first by class name, Calendar.
                assertTrue(moved.getValue(AppKey("com.b", "com.b.Calendar", personalSerial).token).containsAll(ids))
            }
        }
    }

    @Test
    fun aTokenRoundTripsWhateverTheNamesHold() = runBlocking<Unit> {
        checkAll(config, Arb.string(0..12), Arb.string(0..12), Arb.long(0L..99L)) { pkg, cls, serial ->
            val key = AppKey(pkg, cls, serial)
            assertEquals(key, AppKey.parse(key.token))
            assertFalse("a token is never mistaken for a bare package", AppKeyMigration.isBarePackage(key.token))
        }
    }

    @Test
    fun aPendingWidgetAddKeepsATokenTargetAndAnOldPackageTarget() {
        val pm = PreferencesManager(PrefsContext(MapPrefs()))
        val token = AppKey("com.b", "com.b.Mail|x", workSerial).token
        pm.pendingWidgetAdd = PendingWidgetAdd(7, token, 2, 1)
        assertEquals(PendingWidgetAdd(7, token, 2, 1), pm.pendingWidgetAdd)
        pm.pendingWidgetAdd = PendingWidgetAdd(8, "com.a", null, null)
        assertEquals(PendingWidgetAdd(8, "com.a", null, null), pm.pendingWidgetAdd)
    }
}
