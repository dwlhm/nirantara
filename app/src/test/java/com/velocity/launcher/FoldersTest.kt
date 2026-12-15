package com.velocity.launcher

import com.velocity.launcher.data.AppKey
import com.velocity.launcher.data.Folder
import com.velocity.launcher.data.Folders
import io.kotest.property.Arb
import io.kotest.property.PropTestConfig
import io.kotest.property.arbitrary.arbitrary
import io.kotest.property.arbitrary.choice
import io.kotest.property.arbitrary.element
import io.kotest.property.arbitrary.list
import io.kotest.property.arbitrary.set
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FoldersTest {

    /** The folder holding [key], if any (the invariant: at most one). */
    private fun folderOf(folders: List<Folder>, key: AppKey): Folder? = folders.firstOrNull { key in it.members }


    private val config = PropTestConfig(seed = 20261213L, iterations = 500)

    // Text with every codec separator and other awkward characters in it.
    private val awkward = arbitrary { Arb.list(Arb.element("a", "B", ",", ";", ":", "|", "%", " ", "é", "+"), 1..6).bind().joinToString("") }
    private val keys = (0..5).map { AppKey("p$it", if (it % 2 == 0) "A" else "B|;", (it % 2).toLong()) }
    private val arbKey = Arb.element(keys)
    private val arbId = Arb.element("f1", "f2", "f3")

    private sealed interface Op {
        fun apply(f: List<Folder>): List<Folder>
    }
    private data class Create(val id: String, val name: String, val key: AppKey) : Op {
        override fun apply(f: List<Folder>) = Folders.create(f, id, name, key, "Folder baru")
    }
    private data class Add(val id: String, val key: AppKey) : Op {
        override fun apply(f: List<Folder>) = Folders.add(f, id, key)
    }
    private data class Remove(val key: AppKey) : Op {
        override fun apply(f: List<Folder>) = Folders.remove(f, key)
    }
    private data class Rename(val id: String, val name: String) : Op {
        override fun apply(f: List<Folder>) = Folders.rename(f, id, name)
    }
    private data class Delete(val id: String) : Op {
        override fun apply(f: List<Folder>) = Folders.delete(f, id)
    }

    private val arbOp: Arb<Op> = Arb.choice(
        arbitrary { Create(arbId.bind(), awkward.bind(), arbKey.bind()) },
        arbitrary { Add(arbId.bind(), arbKey.bind()) },
        arbitrary { Remove(arbKey.bind()) },
        arbitrary { Rename(arbId.bind(), Arb.element("", "  ", "Kerja", "a;b").bind()) },
        arbitrary { Delete(arbId.bind()) }
    )

    private fun assertInvariants(folders: List<Folder>) {
        val members = folders.flatMap { it.members }
        assertEquals("an app is in at most one folder", members.distinct(), members)
        assertTrue("no folder is empty", folders.all { it.members.isNotEmpty() })
        assertEquals("ids are unique", folders.map { it.id }.distinct(), folders.map { it.id })
        assertTrue("names are never blank", folders.all { it.name.isNotBlank() })
    }

    @Test
    fun anySequenceOfOperationsKeepsTheInvariants() = runBlocking<Unit> {
        checkAll(config, Arb.list(arbOp, 0..25)) { ops ->
            var folders = emptyList<Folder>()
            for (op in ops) {
                val before = folders
                folders = op.apply(folders)
                assertInvariants(folders)
                when (op) {
                    is Add -> if (before.any { it.id == op.id }) assertEquals(op.id, folderOf(folders, op.key)?.id)
                    is Create -> if (before.none { it.id == op.id }) assertEquals(op.id, folderOf(folders, op.key)?.id)
                    is Remove -> assertNull(folderOf(folders, op.key))
                    is Delete -> assertTrue(folders.none { it.id == op.id })
                    is Rename -> {}
                }
                // Apps outside the touched folders never move.
                if (op is Add || op is Create || op is Remove) {
                    val touched = when (op) { is Add -> op.key; is Create -> op.key; is Remove -> op.key; else -> null }
                    for (key in keys - touched) {
                        assertEquals(folderOf(before, key!!)?.id, folderOf(folders, key)?.id)
                    }
                }
            }
        }
    }

    @Test
    fun codecRoundTripsAnyReachableState() = runBlocking<Unit> {
        checkAll(config, Arb.list(arbOp, 0..25)) { ops ->
            val folders = ops.fold(emptyList<Folder>()) { f, op -> op.apply(f) }
            assertEquals(folders, Folders.decode(Folders.encode(folders)))
        }
    }

    @Test
    fun decodeRepairsABrokenStore() {
        val raw = "f1;A;p1|A|0:p2|A|0,f1;Dup;p3|A|0,f2;B;p1|A|0,f3;Empty;,garbage"
        val folders = Folders.decode(raw)
        assertInvariants(folders)
        assertEquals(listOf("f1"), folders.map { it.id })
    }

    @Test
    fun resolveSkipsUnavailableAppsAndHidesFoldersLeftWithNone() = runBlocking<Unit> {
        checkAll(config, Arb.list(arbOp, 0..25), Arb.set(arbKey, 0..6)) { ops, installed ->
            val folders = ops.fold(emptyList<Folder>()) { f, op -> op.apply(f) }
            val available = installed.associateWith { it.packageName }
            val shown = Folders.resolve(folders, available)
            for ((folder, apps) in shown) {
                assertTrue(apps.isNotEmpty())
                assertEquals(folder.members.filter { it in installed }.map { it.packageName }, apps)
            }
            assertEquals(folders.filter { f -> f.members.any { it in installed } }.map { it.id }, shown.map { it.first.id })
        }
    }

    @Test
    fun blankNameKeepsTheOldOneAndNewFoldersGetADefault() {
        val k = keys[0]
        val created = Folders.create(emptyList(), "f1", "   ", k, "Folder baru")
        assertEquals("Folder baru", created.single().name)
        assertEquals("Folder baru", Folders.rename(created, "f1", " ").single().name)
        assertEquals("Kerja", Folders.rename(created, "f1", " Kerja ").single().name)
    }
}
