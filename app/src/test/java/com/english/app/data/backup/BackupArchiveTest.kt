package com.english.app.data.backup

import com.english.app.domain.model.ArticleProgress
import com.english.app.domain.model.CompletionMode
import com.english.app.domain.model.PracticeEvent
import com.english.app.domain.model.PracticeEventType
import com.english.app.domain.model.SegmentCompletion
import com.english.app.domain.model.SegmentScore
import com.english.app.domain.pronunciation.ScoreBand
import com.english.app.domain.pronunciation.WordScoreView
import com.google.gson.JsonParser
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupArchiveTest {

    private val articleId =
        "2025-03-18-[Health-and-Lifestyle]-Wilbur-and-Orville-Wright_-The-First-Airplane"

    private fun sections() = BackupSections(
        progress = listOf(
            ArticleProgress(
                articleId = articleId,
                lastSegmentIndex = 3,
                lastPositionMs = 41_200,
                completed = false,
                lastPracticedAtMs = 1_764_500_000_000,
                completedAtMs = null,
                totalSegments = 12,
            ),
        ),
        scores = listOf(
            SegmentScore(
                articleId = articleId,
                segmentIndex = 3,
                sentenceScore = 82,
                band = ScoreBand.GOOD,
                words = listOf(
                    WordScoreView("hello", 88, ScoreBand.GOOD),
                    WordScoreView("world", 72, ScoreBand.FAIR),
                ),
                scoredAtMs = 1_764_500_000_000,
            ),
        ),
        completions = listOf(
            SegmentCompletion(articleId, 3, CompletionMode.SCORE, 1_764_500_000_000),
        ),
        events = listOf(
            PracticeEvent(articleId, PracticeEventType.SEGMENT_RECORDED, 3, 1_764_500_000_000),
            PracticeEvent(articleId, PracticeEventType.ARTICLE_COMPLETED, null, 1_764_500_100_000),
        ),
    )

    private fun writeSample(sections: BackupSections = sections()): String {
        val out = ByteArrayOutputStream()
        BackupArchive.write(
            out = out,
            appVersionName = "2.7.0",
            appVersionCode = 20_700,
            exportedAtMs = 1_764_547_200_000,
            sections = sections,
            onProgress = { _, _ -> },
        )
        return out.toString("UTF-8")
    }

    private fun readJson(text: String, includeEvents: Boolean = true): Pair<BackupReadOutcome, List<Any>> {
        val collected = mutableListOf<Any>()
        val visitor = object : BackupVisitor {
            override fun onProgressRecord(record: ArticleProgress) {
                collected += record
            }

            override fun onScoreRecord(record: SegmentScore) {
                collected += record
            }

            override fun onCompletionRecord(record: SegmentCompletion) {
                collected += record
            }

            override fun onEventRecord(record: PracticeEvent) {
                collected += record
            }
        }
        val outcome = BackupArchive.read(
            input = ByteArrayInputStream(text.toByteArray(Charsets.UTF_8)),
            visitor = visitor,
            includeEvents = includeEvents,
        )
        return outcome to collected
    }

    @Test
    fun `writer emits protocol envelope with consistent counts`() {
        val root = JsonParser.parseString(writeSample()).asJsonObject

        assertEquals(BackupProtocol.FORMAT, root.get("format").asString)
        assertEquals(1, root.get("schema_version").asInt)
        assertEquals(20_700, root.get("app_version_code").asInt)
        assertEquals(1_764_547_200_000, root.get("exported_at_ms").asLong)
        assertTrue(root.get("integrity").asString.length == 64)

        val data = root.getAsJsonObject("data")
        val counts = root.getAsJsonObject("counts")
        assertEquals(counts.get("progress").asInt, data.getAsJsonArray("progress").size())
        assertEquals(counts.get("scores").asInt, data.getAsJsonArray("scores").size())
        assertEquals(counts.get("completions").asInt, data.getAsJsonArray("completions").size())
        assertEquals(counts.get("events").asInt, data.getAsJsonArray("events").size())
    }

    @Test
    fun `events carry no surrogate id and words are nested arrays`() {
        val root = JsonParser.parseString(writeSample()).asJsonObject
        val data = root.getAsJsonObject("data")
        val event = data.getAsJsonArray("events")[0].asJsonObject
        val score = data.getAsJsonArray("scores")[0].asJsonObject

        assertFalse(event.has("id"))
        assertTrue(score.get("words").isJsonArray)
        assertEquals("hello", score.getAsJsonArray("words")[0].asJsonObject.get("w").asString)
        assertEquals(88, score.getAsJsonArray("words")[0].asJsonObject.get("s").asInt)
    }

    @Test
    fun `round trip restores every record`() {
        val (outcome, collected) = readJson(writeSample())

        assertTrue(outcome is BackupReadOutcome.Ok)
        assertEquals(5, (outcome as BackupReadOutcome.Ok).header.totalRecords)
        assertEquals(0, outcome.unsupported)
        assertEquals(sections().progress.single(), collected.filterIsInstance<ArticleProgress>().single())
        assertEquals(sections().scores.single(), collected.filterIsInstance<SegmentScore>().single())
        assertEquals(
            sections().completions.single(),
            collected.filterIsInstance<SegmentCompletion>().single(),
        )
        assertEquals(
            sections().events.toSet(),
            collected.filterIsInstance<PracticeEvent>().toSet(),
        )
    }

    @Test
    fun `band is derived from score and ignored on import`() {
        val tampered = writeSample().replace("\"band\":\"GOOD\"", "\"band\":\"POOR\"")
        val (outcome, collected) = readJson(tampered)

        assertTrue(outcome is BackupReadOutcome.Ok)
        val score = collected.filterIsInstance<SegmentScore>().single()
        assertEquals(ScoreBand.GOOD, score.band)
    }

    @Test
    fun `excluding events keeps integrity and counts valid but skips records`() {
        val (outcome, collected) = readJson(writeSample(), includeEvents = false)

        assertTrue(outcome is BackupReadOutcome.Ok)
        assertTrue(collected.filterIsInstance<PracticeEvent>().isEmpty())
        assertEquals(5, (outcome as BackupReadOutcome.Ok).header.totalRecords)
    }

    @Test
    fun `wrong format is rejected before anything else`() {
        val text = writeSample().replace(BackupProtocol.FORMAT, "other.backup")

        assertEquals(
            BackupReadOutcome.Failed(BackupProblem.NOT_BACKUP),
            readJson(text).first,
        )
    }

    @Test
    fun `newer schema version is rejected`() {
        val text = writeSample().replace("\"schema_version\":1", "\"schema_version\":2")

        assertEquals(
            BackupReadOutcome.Failed(BackupProblem.VERSION_TOO_NEW),
            readJson(text).first,
        )
    }

    @Test
    fun `tampered payload fails integrity`() {
        val text = writeSample().replace("\"total_segments\":12", "\"total_segments\":13")

        assertEquals(
            BackupReadOutcome.Failed(BackupProblem.INTEGRITY_MISMATCH),
            readJson(text).first,
        )
    }

    @Test
    fun `declared counts mismatch is rejected`() {
        val text = writeSample().replace("\"progress\":1", "\"progress\":9")

        assertEquals(
            BackupReadOutcome.Failed(BackupProblem.COUNT_MISMATCH),
            readJson(text).first,
        )
    }

    @Test
    fun `truncated file is rejected as malformed`() {
        val text = writeSample()
        val truncated = text.substring(0, text.length - 20)

        assertEquals(
            BackupReadOutcome.Failed(BackupProblem.MALFORMED),
            readJson(truncated).first,
        )
    }

    @Test
    fun `empty input is rejected as malformed`() {
        assertEquals(
            BackupReadOutcome.Failed(BackupProblem.MALFORMED),
            readJson("").first,
        )
    }
}