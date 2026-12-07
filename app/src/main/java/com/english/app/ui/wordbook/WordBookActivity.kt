package com.english.app.ui.wordbook

import android.os.Bundle
import android.view.View
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.english.app.R
import com.english.app.data.pronunciation.PronunciationProvider
import com.english.app.data.wordbook.savedWordRepository
import com.english.app.domain.model.SavedWord
import com.english.app.domain.pronunciation.Accent
import com.english.app.domain.pronunciation.PronunciationAssessor
import com.english.app.ui.common.UpNavigableActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 单词本：列出收藏单词，支持删除；空态与列表二选一展示。 */
class WordBookActivity : UpNavigableActivity() {

    private val repository by lazy { savedWordRepository(applicationContext) }
    private val models by lazy { PronunciationProvider.models(applicationContext) }
    private val adapter by lazy { SavedWordAdapter { delete(it) } }

    private lateinit var list: RecyclerView
    private lateinit var empty: View

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_wordbook)
        supportActionBar?.title = getString(R.string.wordbook_title)

        list = findViewById(R.id.wordBookList)
        empty = findViewById(R.id.wordBookEmpty)
        list.layoutManager = LinearLayoutManager(this)
        list.adapter = adapter
    }

    override fun onResume() {
        super.onResume()
        reload()
    }

    private fun reload() {
        lifecycleScope.launch {
            val words = withContext(Dispatchers.IO) {
                val stored = repository.loadAll()
                val assessor = models.assessor()
                if (assessor == null) {
                    stored
                } else {
                    stored.map { it.withFreshIpa(assessor) }
                }
            }
            adapter.submit(words)
            empty.visibility = if (words.isEmpty()) View.VISIBLE else View.GONE
            list.visibility = if (words.isEmpty()) View.GONE else View.VISIBLE
        }
    }

    /** 读取口径：模型就绪时用当前 resolver 生成音标，失败回退收藏时的快照。 */
    private fun SavedWord.withFreshIpa(assessor: PronunciationAssessor): SavedWord = copy(
        ipaGb = assessor.wordIpaForms(word, Accent.EnGb).strong.joinToString("").ifBlank { ipaGb },
        ipaUs = assessor.wordIpaForms(word, Accent.EnUs).strong.joinToString("").ifBlank { ipaUs },
    )

    private fun delete(word: SavedWord) {
        lifecycleScope.launch {
            withContext(Dispatchers.IO) { repository.delete(word.word) }
            reload()
        }
    }
}