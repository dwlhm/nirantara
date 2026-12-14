package com.velocity.launcher

import android.content.SharedPreferences

/** An in-memory SharedPreferences, so PreferencesManager runs in plain JVM tests. */
internal class MapPrefs : SharedPreferences {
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

internal class PrefsContext(private val prefs: SharedPreferences) : android.content.ContextWrapper(null) {
    override fun getSharedPreferences(name: String?, mode: Int): SharedPreferences = prefs
}
