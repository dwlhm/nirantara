package com.velocity.launcher

import android.content.SharedPreferences
import com.velocity.launcher.data.PreferencesManager
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The memoized blobs in [PreferencesManager] are shared across instances and threads (the repository
 * reads on IO while the ViewModel writes). These tests force the read/write interleaving
 * deterministically: [InterleavingPrefs.writeAfterReading] runs a write after a getter has taken its snapshot
 * of storage but before it returns, which is exactly where a concurrent writer can land.
 */
class PreferencesBlobCacheTest {

    private class InterleavingPrefs : SharedPreferences {
        val data = mutableMapOf<String, Any?>()
        private var hookKey: String? = null
        private var hook: (() -> Unit)? = null

        /** Runs [write] once, right after the next read of [key] has taken its snapshot. */
        fun writeAfterReading(key: String, write: () -> Unit) {
            hookKey = key
            hook = write
        }

        private fun <T> read(key: String?, value: T): T {
            val pending = hook
            if (pending != null && key == hookKey) {
                hook = null
                pending()
            }
            return value
        }

        override fun getAll(): MutableMap<String, *> = read(ALL_KEYS, data.toMutableMap())
        override fun getString(key: String?, defValue: String?): String? = read(key, data[key] as? String ?: defValue)
        @Suppress("UNCHECKED_CAST")
        override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? =
            read(key, (data[key] as? Set<String>)?.toMutableSet() ?: defValues)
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

    private companion object {
        const val ALL_KEYS = "<getAll>"
    }

    private class PrefsContext(private val prefs: SharedPreferences) : android.content.ContextWrapper(null) {
        override fun getSharedPreferences(name: String?, mode: Int): SharedPreferences = prefs
    }

    private val prefs = InterleavingPrefs()
    private val reader = PreferencesManager(PrefsContext(prefs))
    private val writer = PreferencesManager(PrefsContext(prefs))

    @Test
    fun popupWidgets_writeDuringReadIsNotCachedAsCurrent() {
        prefs.writeAfterReading("popup_widgets") { writer.addPopupWidgetForApp("com.p", 7) }
        reader.getPopupWidgets()
        assertEquals(mapOf("com.p" to listOf(7)), reader.getPopupWidgets())
    }

    @Test
    fun searchHistory_writeDuringReadIsNotCachedAsCurrent() {
        prefs.writeAfterReading("search_history") { writer.addSearchQuery("maps") }
        reader.getSearchHistory()
        assertEquals(listOf("maps"), reader.getSearchHistory())
    }

    @Test
    fun searchLaunchCounts_writeDuringReadIsNotCachedAsCurrent() {
        prefs.writeAfterReading("search_launch_counts") { writer.recordAppLaunchFromSearch("com.p") }
        reader.getSearchLaunchCounts()
        assertEquals(mapOf("com.p" to 1), reader.getSearchLaunchCounts())
    }

    @Test
    fun customRadialPins_writeDuringReadIsNotCachedAsCurrent() {
        prefs.writeAfterReading("custom_radial_pins") { writer.setCustomRadialPinsForLetter("A", listOf("com.p")) }
        reader.getCustomRadialPins()
        assertEquals(mapOf("A" to listOf("com.p")), reader.getCustomRadialPins())
    }

    @Test
    fun storedWidgetIds_writeDuringReadIsNotCachedAsCurrent() {
        prefs.writeAfterReading(ALL_KEYS) { writer.setWidgetGridPlacement(5, 0, 0, 4) }
        reader.allStoredWidgetIds()
        assertEquals(setOf(5), reader.allStoredWidgetIds())
    }
}
