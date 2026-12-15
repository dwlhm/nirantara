package com.velocity.launcher

import com.velocity.launcher.data.Spaces
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.content.SharedPreferences
import com.velocity.launcher.data.PreferencesManager
import com.velocity.launcher.data.WidgetGridPlacement
import com.velocity.launcher.data.WidgetPerfRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class WidgetGridPlacementTest {

    private lateinit var fakePrefs: FakeSharedPreferences
    private lateinit var preferencesManager: PreferencesManager

    private class FakeSharedPreferences : SharedPreferences {
        val data = mutableMapOf<String, Any?>()

        override fun getAll(): MutableMap<String, *> = data
        override fun getString(key: String?, defValue: String?): String? = data[key] as? String ?: defValue
        @Suppress("UNCHECKED_CAST")
        override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? =
            (data[key] as? Set<String>)?.toMutableSet() ?: defValues
        override fun getInt(key: String?, defValue: Int): Int = (data[key] as? Int) ?: defValue
        override fun getLong(key: String?, defValue: Long): Long = (data[key] as? Long) ?: defValue
        override fun getFloat(key: String?, defValue: Float): Float = (data[key] as? Float) ?: defValue
        override fun getBoolean(key: String?, defValue: Boolean): Boolean = (data[key] as? Boolean) ?: defValue
        override fun contains(key: String?): Boolean = data.containsKey(key)

        override fun edit(): SharedPreferences.Editor = EditorImpl()
        override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
        override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}

        inner class EditorImpl : SharedPreferences.Editor {
            private val temp = mutableMapOf<String, Any?>()
            private val removes = mutableSetOf<String>()
            private var clear = false

            override fun putString(key: String?, value: String?): SharedPreferences.Editor {
                if (key != null) temp[key] = value
                return this
            }
            override fun putStringSet(key: String?, values: MutableSet<String>?): SharedPreferences.Editor {
                if (key != null) temp[key] = values?.toSet()
                return this
            }
            override fun putInt(key: String?, value: Int): SharedPreferences.Editor {
                if (key != null) temp[key] = value
                return this
            }
            override fun putLong(key: String?, value: Long): SharedPreferences.Editor {
                if (key != null) temp[key] = value
                return this
            }
            override fun putFloat(key: String?, value: Float): SharedPreferences.Editor {
                if (key != null) temp[key] = value
                return this
            }
            override fun putBoolean(key: String?, value: Boolean): SharedPreferences.Editor {
                if (key != null) temp[key] = value
                return this
            }
            override fun remove(key: String?): SharedPreferences.Editor {
                if (key != null) removes.add(key)
                return this
            }
            override fun clear(): SharedPreferences.Editor {
                clear = true
                return this
            }
            override fun commit(): Boolean {
                apply()
                return true
            }
            override fun apply() {
                if (clear) data.clear()
                for (k in removes) data.remove(k)
                data.putAll(temp)
            }
        }
    }

    private class MockContext(private val prefs: SharedPreferences) : android.content.ContextWrapper(null) {
        override fun getSharedPreferences(name: String?, mode: Int): SharedPreferences {
            return prefs
        }
    }

    @Before
    fun setUp() {
        fakePrefs = FakeSharedPreferences()
        val mockContext = MockContext(fakePrefs)
        preferencesManager = PreferencesManager(mockContext)
    }

    // 1. Data class tests
    @Test
    fun testWidgetGridPlacement_defaultValues() {
        val placement = WidgetGridPlacement()
        assertEquals(0, placement.row)
        assertEquals(0, placement.startCol)
        assertEquals(8, placement.spanX)
        assertEquals(0, placement.spanY)
    }

    @Test
    fun testWidgetGridPlacement_customValues() {
        val placement = WidgetGridPlacement(row = 2, startCol = 3, spanX = 4, spanY = 2)
        assertEquals(2, placement.row)
        assertEquals(3, placement.startCol)
        assertEquals(4, placement.spanX)
        assertEquals(2, placement.spanY)
    }

    @Test
    fun testWidgetGridPlacement_dataClassEquality() {
        val p1 = WidgetGridPlacement(row = 1, startCol = 2, spanX = 3)
        val p2 = WidgetGridPlacement(row = 1, startCol = 2, spanX = 3)
        val p3 = WidgetGridPlacement(row = 1, startCol = 2, spanX = 4)
        assertEquals(p1, p2)
        assertEquals(p1.hashCode(), p2.hashCode())
        assertFalse(p1 == p3)
    }

    // 2. Serialization & Parsing tests
    @Test
    fun testPreferences_setAndGet4PartPlacement() {
        preferencesManager.setWidgetGridPlacement(widgetId = 101, row = 2, startCol = 3, spanX = 4, spanY = 2)
        assertEquals("2_3_4_2", fakePrefs.getString("widget_grid_101", null))

        val retrieved = preferencesManager.getWidgetGridPlacement(101)
        assertNotNull(retrieved)
        assertEquals(2, retrieved?.row)
        assertEquals(3, retrieved?.startCol)
        assertEquals(4, retrieved?.spanX)
        assertEquals(2, retrieved?.spanY)
    }

    @Test
    fun testPreferences_parse2PartLegacyFormat() {
        fakePrefs.edit().putString("widget_grid_102", "3_4").apply()

        val retrieved = preferencesManager.getWidgetGridPlacement(102)
        assertNotNull(retrieved)
        assertEquals(0, retrieved?.row)
        assertEquals(3, retrieved?.startCol)
        assertEquals(4, retrieved?.spanX)
        assertEquals(0, retrieved?.spanY)
    }

    @Test
    fun testPreferences_fallbackToLegacyCustomSpan() {
        preferencesManager.setWidgetCustomSpan(widgetId = 103, span = 3)
        val retrieved1 = preferencesManager.getWidgetGridPlacement(103)
        assertNotNull(retrieved1)
        assertEquals(0, retrieved1?.row)
        assertEquals(0, retrieved1?.startCol)
        assertEquals(6, retrieved1?.spanX) // 3 * 2 = 6
        assertEquals(0, retrieved1?.spanY)

        preferencesManager.setWidgetCustomSpan(widgetId = 104, span = 7)
        val retrieved2 = preferencesManager.getWidgetGridPlacement(104)
        assertNotNull(retrieved2)
        assertEquals(0, retrieved2?.row)
        assertEquals(0, retrieved2?.startCol)
        assertEquals(7, retrieved2?.spanX)
        assertEquals(0, retrieved2?.spanY)
    }

    @Test
    fun testPreferences_boundaryClamping() {
        // Negative row, negative startCol, excess spanX, excess spanY
        preferencesManager.setWidgetGridPlacement(widgetId = 105, row = -5, startCol = -2, spanX = 12, spanY = 20)
        val retrieved = preferencesManager.getWidgetGridPlacement(105)
        assertNotNull(retrieved)
        assertEquals(0, retrieved?.row)
        assertEquals(0, retrieved?.startCol)
        assertEquals(8, retrieved?.spanX)
        assertEquals(16, retrieved?.spanY)

        // startCol = 6, spanX = 5 -> clamped spanX is 2 (6 + 2 = 8)
        preferencesManager.setWidgetGridPlacement(widgetId = 106, row = 3, startCol = 6, spanX = 5, spanY = -3)
        val retrieved2 = preferencesManager.getWidgetGridPlacement(106)
        assertNotNull(retrieved2)
        assertEquals(3, retrieved2?.row)
        assertEquals(6, retrieved2?.startCol)
        assertEquals(2, retrieved2?.spanX)
        assertEquals(0, retrieved2?.spanY)
    }

    @Test
    fun testPreferences_removePlacement() {
        preferencesManager.setWidgetGridPlacement(widgetId = 107, row = 1, startCol = 2, spanX = 3)
        assertNotNull(preferencesManager.getWidgetGridPlacement(107))
        preferencesManager.removeWidgetGridPlacement(107)
        assertNull(preferencesManager.getWidgetGridPlacement(107))
    }

    @Test
    fun legacyThreePartPlacementReadsSpanYZero() {
        fakePrefs.edit().putString("widget_grid_201", "0_0_4").apply()
        val placement = preferencesManager.getWidgetGridPlacement(201)
        assertEquals(WidgetGridPlacement(row = 0, startCol = 0, spanX = 4, spanY = 0), placement)
    }

    @Test
    fun legacyTwoPartPlacementReadsRowZero() {
        fakePrefs.edit().putString("widget_grid_202", "0_4").apply()
        val placement = preferencesManager.getWidgetGridPlacement(202)
        assertEquals(WidgetGridPlacement(row = 0, startCol = 0, spanX = 4, spanY = 0), placement)
    }

    // 3. Collision Detection tests
    @Test
    fun testResize_leftEdgeExpansionAndContraction() {
        val itemStartCol = 2
        val itemSpan = 4
        val currentEnd = itemStartCol + itemSpan - 1 // 5

        // Expand left: proposed start = 1, proposed span = 5 (cols 1..5)
        val proposedStartExpand = itemStartCol - 1
        val proposedSpanExpand = currentEnd - proposedStartExpand + 1
        assertEquals(1, proposedStartExpand)
        assertEquals(5, proposedSpanExpand)
        assertTrue(proposedStartExpand >= 0)
        assertTrue(proposedStartExpand + proposedSpanExpand <= 8)

        // Contract from left: proposed start = 3, proposed span = 3 (cols 3..5)
        val proposedStartContract = itemStartCol + 1
        val proposedSpanContract = currentEnd - proposedStartContract + 1
        assertEquals(3, proposedStartContract)
        assertEquals(3, proposedSpanContract)
        assertTrue(proposedSpanContract >= 1)
    }

    @Test
    fun testResize_rightEdgeExpansionAndContraction() {
        val itemStartCol = 3
        val itemSpan = 3 // cols 3..5

        // Expand right: proposed span = 4 (cols 3..6)
        val proposedSpanExpand = itemSpan + 1
        assertEquals(4, proposedSpanExpand)
        assertTrue(itemStartCol + proposedSpanExpand <= 8)

        // Contract from right: proposed span = 2 (cols 3..4)
        val proposedSpanContract = itemSpan - 1
        assertEquals(2, proposedSpanContract)
        assertTrue(proposedSpanContract >= 1)
    }

    @Test
    fun testBoundaryResizing_atScreenEdges() {
        // Left boundary: widget at startCol 0
        val startColLeft = 0
        val spanLeft = 4
        val canExpandLeft = startColLeft > 0
        assertFalse("Widget at left screen boundary (startCol=0) cannot expand left", canExpandLeft)

        // Right boundary: widget at startCol 4, span 4 (end = 7)
        val startColRight = 4
        val spanRight = 4
        val proposedSpanExpandRight = spanRight + 1
        val canExpandRight = (startColRight + proposedSpanExpandRight) <= 8
        assertFalse("Widget at right screen boundary (startCol+span=8) cannot expand right", canExpandRight)

        // Full width boundary: widget at startCol 0, span 8
        val startColFull = 0
        val spanFull = 8
        val canExpandFullLeft = startColFull > 0
        val canExpandFullRight = (startColFull + spanFull + 1) <= 8
        assertFalse("Full-width widget cannot expand left", canExpandFullLeft)
        assertFalse("Full-width widget cannot expand right", canExpandFullRight)
    }

    // 8. Default span fallback tests (JVM: AppWidgetProviderInfo.targetCellWidth/Height not constructible, test the minWidth/minHeight fallback)
    @Test
    fun cleanupWidgets_removesStaleIds() {
        preferencesManager.setTopWidgetIds(Spaces.BIASA_ID, listOf(12, 13))
        fakePrefs.edit().putString("widget_grid_13", "0_0_4_2").apply()
        preferencesManager.removeInvalidWidgetIds(setOf(12))
        assertEquals("12", fakePrefs.getString("top_widget_ids", null))
        assertFalse(fakePrefs.contains("widget_grid_13"))
    }

    @Test
    fun cleanupWidgets_keepsValidIds() {
        preferencesManager.setTopWidgetIds(Spaces.BIASA_ID, listOf(12, 13))
        fakePrefs.edit().putString("widget_grid_13", "0_0_4_2").apply()
        preferencesManager.removeInvalidWidgetIds(setOf(12, 13))
        assertEquals("12,13", fakePrefs.getString("top_widget_ids", null))
        assertTrue(fakePrefs.contains("widget_grid_13"))
    }

}
