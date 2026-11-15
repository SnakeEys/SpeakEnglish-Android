package com.english.app.data.progress

import android.content.SharedPreferences

class FakeSharedPreferences(
    initialValues: Map<String, Any> = emptyMap(),
) : SharedPreferences {

    private val values = initialValues.toMutableMap()

    override fun getAll(): MutableMap<String, *> = values.toMutableMap()

    override fun getString(key: String?, defValue: String?): String? =
        if (values.containsKey(key)) values.getValue(key as String) as String else defValue

    override fun getStringSet(
        key: String?,
        defValues: MutableSet<String>?,
    ): MutableSet<String>? = if (values.containsKey(key)) {
        @Suppress("UNCHECKED_CAST")
        values.getValue(key as String) as MutableSet<String>
    } else {
        defValues
    }

    override fun getInt(key: String?, defValue: Int): Int =
        if (values.containsKey(key)) values.getValue(key as String) as Int else defValue

    override fun getLong(key: String?, defValue: Long): Long =
        if (values.containsKey(key)) values.getValue(key as String) as Long else defValue

    override fun getFloat(key: String?, defValue: Float): Float =
        if (values.containsKey(key)) values.getValue(key as String) as Float else defValue

    override fun getBoolean(key: String?, defValue: Boolean): Boolean =
        if (values.containsKey(key)) values.getValue(key as String) as Boolean else defValue

    override fun contains(key: String?): Boolean = values.containsKey(key)

    override fun edit(): SharedPreferences.Editor = FakeEditor()

    override fun registerOnSharedPreferenceChangeListener(
        listener: SharedPreferences.OnSharedPreferenceChangeListener?,
    ) = Unit

    override fun unregisterOnSharedPreferenceChangeListener(
        listener: SharedPreferences.OnSharedPreferenceChangeListener?,
    ) = Unit

    private inner class FakeEditor : SharedPreferences.Editor {
        private val pending = mutableMapOf<String, Any>()
        private val removals = mutableSetOf<String>()
        private var clearRequested = false

        override fun putString(key: String?, value: String?): SharedPreferences.Editor =
            applyValue(key, value)

        override fun putStringSet(
            key: String?,
            values: MutableSet<String>?,
        ): SharedPreferences.Editor = applyValue(key, values)

        override fun putInt(key: String?, value: Int): SharedPreferences.Editor =
            applyValue(key, value)

        override fun putLong(key: String?, value: Long): SharedPreferences.Editor =
            applyValue(key, value)

        override fun putFloat(key: String?, value: Float): SharedPreferences.Editor =
            applyValue(key, value)

        override fun putBoolean(key: String?, value: Boolean): SharedPreferences.Editor =
            applyValue(key, value)

        override fun remove(key: String?): SharedPreferences.Editor {
            removals.add(key as String)
            return this
        }

        override fun clear(): SharedPreferences.Editor {
            clearRequested = true
            return this
        }

        override fun commit(): Boolean {
            if (clearRequested) {
                this@FakeSharedPreferences.values.clear()
            }
            removals.forEach { this@FakeSharedPreferences.values.remove(it) }
            pending.forEach { (key, value) -> this@FakeSharedPreferences.values[key] = value }
            return true
        }

        override fun apply() {
            commit()
        }

        private fun applyValue(key: String?, value: Any?): SharedPreferences.Editor {
            val nonNullKey = key as String
            if (value == null) {
                pending.remove(nonNullKey)
                removals.add(nonNullKey)
            } else {
                pending[nonNullKey] = value
            }
            return this
        }
    }
}
