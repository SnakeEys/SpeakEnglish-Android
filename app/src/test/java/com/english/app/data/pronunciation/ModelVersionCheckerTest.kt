package com.english.app.data.pronunciation

import android.content.SharedPreferences
import java.io.File
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ModelVersionCheckerTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private val zone = ZoneId.of("Asia/Shanghai")

    /** 2026-11-26 12:00 +08:00（ISO 2026-W48）。 */
    private val week48 = 1795665600000L

    private val week49 = week48 + 7 * 24 * 3600 * 1000L

    private fun checker(prefs: SharedPreferences, now: Long): ModelVersionChecker =
        ModelVersionChecker(prefs, zone) { now }

    @Test
    fun weekKey_isIsoWeek() {
        assertEquals("2026-W48", checker(FakePrefs(), week48).weekKey())
        assertEquals("2026-W49", checker(FakePrefs(), week49).weekKey())
    }

    @Test
    fun isDue_firstTrueThenFalseAfterMark() {
        val prefs = FakePrefs()
        val first = checker(prefs, week48)
        assertTrue(first.isDue())

        first.markChecked()

        assertFalse(checker(prefs, week48).isDue())
    }

    @Test
    fun isDue_trueAgainNextWeek() {
        val prefs = FakePrefs()
        checker(prefs, week48).markChecked()

        assertTrue(checker(prefs, week49).isDue())
    }

    @Test
    fun localVersion_missingFileReturnsNull() {
        val filesDir = tmp.newFolder("filesDir")

        assertNull(checker(FakePrefs(), week48).localVersion(filesDir))
    }

    @Test
    fun localVersion_readsVersionFile() {
        val filesDir = tmp.newFolder("filesDir")
        val models = PronunciationModels.modelsDir(filesDir).apply { mkdirs() }
        File(models, ModelFiles.VERSION_FILE).writeText("w2v2-espeak-cv-ft-v1\n")

        assertEquals(
            "w2v2-espeak-cv-ft-v1",
            checker(FakePrefs(), week48).localVersion(filesDir),
        )
    }

    /** 只用字符串键值的极简 SharedPreferences；测试不关心监听器与提交语义。 */
    private class FakePrefs : SharedPreferences {
        private val values = mutableMapOf<String, Any?>()

        override fun getAll(): Map<String, *> = values.toMap()

        override fun getString(key: String?, defValue: String?): String? =
            values[key] as? String ?: defValue

        @Suppress("UNCHECKED_CAST")
        override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? =
            values[key] as? MutableSet<String> ?: defValues

        override fun getInt(key: String?, defValue: Int): Int = values[key] as? Int ?: defValue

        override fun getLong(key: String?, defValue: Long): Long = values[key] as? Long ?: defValue

        override fun getFloat(key: String?, defValue: Float): Float = values[key] as? Float ?: defValue

        override fun getBoolean(key: String?, defValue: Boolean): Boolean =
            values[key] as? Boolean ?: defValue

        override fun contains(key: String?): Boolean = values.containsKey(key)

        override fun edit(): SharedPreferences.Editor = Editor()

        override fun registerOnSharedPreferenceChangeListener(
            listener: SharedPreferences.OnSharedPreferenceChangeListener?,
        ) = Unit

        override fun unregisterOnSharedPreferenceChangeListener(
            listener: SharedPreferences.OnSharedPreferenceChangeListener?,
        ) = Unit

        private inner class Editor : SharedPreferences.Editor {
            private val pending = mutableMapOf<String, Any?>()
            private val removals = mutableSetOf<String>()
            private var clear = false

            override fun putString(key: String?, value: String?): SharedPreferences.Editor =
                apply { key?.let { pending[it] = value } }

            override fun putStringSet(
                key: String?,
                values: MutableSet<String>?,
            ): SharedPreferences.Editor = apply { key?.let { pending[it] = values } }

            override fun putInt(key: String?, value: Int): SharedPreferences.Editor =
                apply { key?.let { pending[it] = value } }

            override fun putLong(key: String?, value: Long): SharedPreferences.Editor =
                apply { key?.let { pending[it] = value } }

            override fun putFloat(key: String?, value: Float): SharedPreferences.Editor =
                apply { key?.let { pending[it] = value } }

            override fun putBoolean(key: String?, value: Boolean): SharedPreferences.Editor =
                apply { key?.let { pending[it] = value } }

            override fun remove(key: String?): SharedPreferences.Editor = apply {
                key?.let { removals.add(it) }
            }

            override fun clear(): SharedPreferences.Editor = apply { clear = true }

            override fun commit(): Boolean {
                apply()
                return true
            }

            override fun apply() {
                if (clear) values.clear()
                values.keys.removeAll(removals)
                removals.clear()
                values.putAll(pending)
                pending.clear()
            }
        }
    }
}
