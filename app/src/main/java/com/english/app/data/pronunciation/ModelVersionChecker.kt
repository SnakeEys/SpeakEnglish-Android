package com.english.app.data.pronunciation

import android.content.Context
import android.content.SharedPreferences
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.WeekFields

/**
 * 模型版本周检查：每个 ISO 周只检查一次，远端版本与本地不同时由调用方询问用户。
 *
 * 只在成功取到远端版本后 [markChecked]，失败不落标记，下次启动重试。
 */
class ModelVersionChecker(
    private val prefs: SharedPreferences,
    private val zone: ZoneId = ZoneId.systemDefault(),
    private val clock: () -> Long = System::currentTimeMillis,
) {

    fun weekKey(): String {
        val date = ZonedDateTime.ofInstant(java.time.Instant.ofEpochMilli(clock()), zone)
        val weekFields = WeekFields.ISO
        val year = date.get(weekFields.weekBasedYear())
        val week = date.get(weekFields.weekOfWeekBasedYear())
        return "%04d-W%02d".format(year, week)
    }

    fun isDue(): Boolean = prefs.getString(KEY_LAST_CHECK_WEEK, null) != weekKey()

    fun markChecked() {
        prefs.edit().putString(KEY_LAST_CHECK_WEEK, weekKey()).apply()
    }

    /** 本地已安装模型的版本；没有或不完整时返回 null。 */
    fun localVersion(filesDir: File): String? {
        val file = File(PronunciationModels.modelsDir(filesDir), ModelFiles.VERSION_FILE)
        if (!file.isFile) return null
        return try {
            file.readText().trim().ifEmpty { null }
        } catch (e: IOException) {
            null
        }
    }

    fun fetchRemoteVersion(): Result<String> = try {
        val connection = (URL(ModelRemote.versionUrl()).openConnection() as HttpURLConnection).apply {
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
        }
        try {
            val code = connection.responseCode
            if (code !in 200..299) {
                Result.failure(IOException("HTTP $code"))
            } else {
                val body = connection.inputStream.bufferedReader().use { it.readText() }.trim()
                if (body.isEmpty()) {
                    Result.failure(IOException("empty body"))
                } else {
                    Result.success(body)
                }
            }
        } finally {
            connection.disconnect()
        }
    } catch (e: IOException) {
        Result.failure(e)
    }

    companion object {
        const val PREFS_NAME = "model_version_check"
        const val KEY_LAST_CHECK_WEEK = "last_check_week"
        private const val TIMEOUT_MS = 5_000

        fun create(context: Context): ModelVersionChecker = ModelVersionChecker(
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE),
        )

        /** 本地无模型时不应发起远端检查或提示。 */
        fun shouldCheckLocalModel(localVersion: String?): Boolean = localVersion != null
    }
}
