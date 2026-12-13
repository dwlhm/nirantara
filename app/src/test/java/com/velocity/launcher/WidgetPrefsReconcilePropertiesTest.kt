package com.velocity.launcher

import android.content.SharedPreferences
import com.velocity.launcher.data.PreferencesManager
import com.velocity.launcher.data.WidgetGridPlacement
import io.kotest.property.Arb
import io.kotest.property.PropTestConfig
import io.kotest.property.arbitrary.arbitrary
import io.kotest.property.arbitrary.int
import io.kotest.property.arbitrary.list
import io.kotest.property.arbitrary.set
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The resume sweep (LauncherViewModel.cleanupOrphanedWidgets -> removeInvalidWidgetIds) on random
 * stored widget state: it forgets every id the host no longer knows and nothing else.
 */
class WidgetPrefsReconcilePropertiesTest {

    private class MapPrefs : SharedPreferences {
        val data = mutableMapOf<String, Any?>()
        override fun getAll(): MutableMap<String, *> = data.toMutableMap()
        override fun getString(key: String?, defValue: String?): String? = data[key] as? String ?: defValue
        @Suppress("UNCHECKED_CAST")
        override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? =
            (data[key] as? Set<String>)?.toMutableSet() ?: defValues
        override fun getInt(key: String?, defValue: Int): Int = data[key] as? Int ?: defValue
        override fun getLong(key: String?, defValue: Long): Long = data[key] as? Long ?: defValue
        override fun getFloat(key: String?, defValue: Float): Float = data[key] as? Float ?: defValue
        override fun getBoolean(key: String?, defValue: Boolean): Boolean = data[key] as? Boolean ?: defValue
        override fun contains(key: String?): Boolean = data.containsKey(key)
        override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
        override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
        override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
            private val puts = mutableMapOf<String, Any?>()
            private val removes = mutableSetOf<String>()
            override fun putString(key: String?, value: String?) = apply { puts[key!!] = value }
            override fun putStringSet(key: String?, values: MutableSet<String>?) = apply { puts[key!!] = values?.toSet() }
            override fun putInt(key: String?, value: Int) = apply { puts[key!!] = value }
            override fun putLong(key: String?, value: Long) = apply { puts[key!!] = value }
            override fun putFloat(key: String?, value: Float) = apply { puts[key!!] = value }
            override fun putBoolean(key: String?, value: Boolean) = apply { puts[key!!] = value }
            override fun remove(key: String?) = apply { removes += key!! }
            override fun clear() = this
            override fun commit(): Boolean { apply(); return true }
            override fun apply() {
                removes.forEach { data.remove(it) }
                data.putAll(puts)
            }
        }
    }

    private class PrefsContext(private val prefs: SharedPreferences) : android.content.ContextWrapper(null) {
        override fun getSharedPreferences(name: String?, mode: Int): SharedPreferences = prefs
    }

    /** Everything the launcher remembers about one widget id. */
    private data class Snapshot(
        val inTop: Boolean,
        val topIndex: Int,
        val popupOwners: Set<String>,
        val placement: WidgetGridPlacement?,
        val cell: com.velocity.launcher.ui.widget.CellRect?,
        val span: Int?,
        val height: Int?
    )

    private fun PreferencesManager.snapshot(id: Int): Snapshot {
        val top = getTopWidgetIds()
        return Snapshot(
            inTop = id in top,
            topIndex = top.filter { it in top }.indexOf(id),
            popupOwners = getPopupWidgets().filterValues { id in it }.keys,
            placement = getWidgetGridPlacement(id),
            cell = getWidgetCell(id),
            span = getWidgetCustomSpan(id),
            height = getWidgetCustomHeight(id)
        )
    }

    private data class Stored(val top: List<Int>, val popups: List<Pair<String, Int>>, val extra: List<Int>, val valid: Set<Int>)

    private val ids = Arb.int(1..9)
    private val arbStored = arbitrary {
        Stored(
            top = Arb.set(ids, 0..4).bind().toList(),
            popups = Arb.list(arbitrary { listOf("a.pkg", "b.pkg", "c.pkg")[Arb.int(0..2).bind()] to ids.bind() }, 0..4).bind(),
            extra = Arb.list(ids, 0..4).bind(),
            valid = Arb.set(ids, 0..9).bind()
        )
    }

    private fun load(stored: Stored): PreferencesManager {
        val pm = PreferencesManager(PrefsContext(MapPrefs()))
        pm.setTopWidgetIds(stored.top)
        stored.popups.forEach { (pkg, id) -> pm.addPopupWidgetForApp(pkg, id) }
        stored.extra.forEach { id ->
            pm.setWidgetGridPlacement(id, row = id % 3, startCol = id % 4, spanX = 1 + id % 4, spanY = 1 + id % 2)
            pm.setWidgetCustomHeight(id, 70 + id)
            pm.setWidgetCells(mapOf(id to com.velocity.launcher.ui.widget.CellRect(id % 4, id, 1, 1)))
        }
        return pm
    }

    private val config = PropTestConfig(seed = 20261213L, iterations = 400)

    @Test
    fun sweepForgetsOnlyIdsTheHostNoLongerKnows() = runBlocking<Unit> {
        checkAll(config, arbStored) { stored ->
            val pm = load(stored)
            val before = pm.allStoredWidgetIds()
            val keptBefore = (before intersect stored.valid).associateWith { pm.snapshot(it) }
            val topOrderBefore = pm.getTopWidgetIds().filter { it in stored.valid }

            pm.removeInvalidWidgetIds(stored.valid)

            val after = pm.allStoredWidgetIds()
            assertTrue("stale ids survived: ${after - stored.valid} (stored=$stored)", after.all { it in stored.valid })
            assertEquals("a valid id was forgotten (stored=$stored)", before intersect stored.valid, after)
            for ((id, snap) in keptBefore) {
                val now = pm.snapshot(id)
                assertEquals("valid id $id changed (stored=$stored)", snap.copy(topIndex = 0), now.copy(topIndex = 0))
            }
            assertEquals("top widget order changed (stored=$stored)", topOrderBefore, pm.getTopWidgetIds())
        }
    }

    @Test
    fun sweepIsIdempotent() = runBlocking<Unit> {
        checkAll(config, arbStored) { stored ->
            val pm = load(stored)
            pm.removeInvalidWidgetIds(stored.valid)
            val once = pm.allStoredWidgetIds().associateWith { pm.snapshot(it) }
            pm.removeInvalidWidgetIds(stored.valid)
            assertEquals("second sweep changed state (stored=$stored)", once, pm.allStoredWidgetIds().associateWith { pm.snapshot(it) })
        }
    }
}
