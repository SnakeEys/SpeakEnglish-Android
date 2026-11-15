package com.english.app.data.lesson

import android.content.res.AssetManager
import com.english.app.data.shadowing.LrcLine
import com.english.app.data.shadowing.LrcParser
import com.english.app.data.shadowing.ShadowingLoadResult
import com.english.app.data.shadowing.ShadowingSegmentResolver
import com.english.app.domain.model.Lesson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

class AssetLessonRepository(private val assets: AssetManager) : LessonRepository {

    override suspend fun loadLessons(): LessonCatalogResult = withContext(Dispatchers.IO) {
        val fileNames = assets.list(LESSONS_DIR)
            ?: return@withContext LessonCatalogResult.Failure(
                LessonError.SourceMissing(LESSONS_DIR),
            )
        val lessonFiles = fileNames.filter { it.endsWith(JSON_SUFFIX) }.sorted()
        val lessons = mutableListOf<Lesson>()

        for (fileName in lessonFiles) {
            val sourceId = "$LESSONS_DIR/$fileName"
            val text = try {
                assets.open(sourceId).bufferedReader().use { it.readText() }
            } catch (e: IOException) {
                return@withContext LessonCatalogResult.Failure(
                    LessonError.SourceMissing(sourceId),
                )
            }
            when (val parsed = LessonJsonParser.parse(sourceId, text)) {
                is LessonParseResult.Success -> lessons.add(parsed.lesson)
                is LessonParseResult.Failure -> {
                    return@withContext LessonCatalogResult.Failure(parsed.error)
                }
            }
        }

        LessonCatalogResult.Success(lessons)
    }

    /** 读取课程的跟读分段；LRC 缺失或为空时回退到课程声明的 sentences。 */
    suspend fun loadShadowing(lesson: Lesson): ShadowingLoadResult = withContext(Dispatchers.IO) {
        val block = lesson.shadowing ?: return@withContext ShadowingLoadResult.Empty
        val lrcAssetPath = block.lrcAssetPath
        val lrcLines = if (lrcAssetPath == null) emptyList() else readLrc(lrcAssetPath)
        ShadowingSegmentResolver.resolve(block, lrcLines)
    }

    private fun readLrc(assetPath: String): List<LrcLine> {
        val raw = try {
            assets.open(assetPath).bufferedReader().use { it.readText() }
        } catch (e: IOException) {
            return emptyList()
        }
        return LrcParser.parse(raw)
    }

    private companion object {
        const val LESSONS_DIR = "lessons"
        const val JSON_SUFFIX = ".json"
    }
}
