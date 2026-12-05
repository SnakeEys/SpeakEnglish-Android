package com.english.app.ui.wordbook

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.english.app.R
import com.english.app.domain.model.SavedWord

/** 单词本列表：单词、英/美音标、释义（可空）与删除。 */
class SavedWordAdapter(
    private val onDelete: (SavedWord) -> Unit,
) : RecyclerView.Adapter<SavedWordAdapter.Holder>() {

    private val items = mutableListOf<SavedWord>()

    fun submit(list: List<SavedWord>) {
        items.clear()
        items.addAll(list)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_saved_word, parent, false)
        return Holder(view)
    }

    override fun onBindViewHolder(holder: Holder, position: Int) {
        holder.bind(items[position])
    }

    override fun getItemCount(): Int = items.size

    inner class Holder(view: View) : RecyclerView.ViewHolder(view) {
        private val title: TextView = view.findViewById(R.id.savedWordTitle)
        private val ipa: TextView = view.findViewById(R.id.savedWordIpa)
        private val meaning: TextView = view.findViewById(R.id.savedWordMeaning)
        private val delete: View = view.findViewById(R.id.savedWordDelete)

        fun bind(word: SavedWord) {
            val context = itemView.context
            title.text = word.word
            val parts = ArrayList<String>(2)
            word.ipaGb.takeIf { it.isNotBlank() }?.let {
                parts += context.getString(R.string.pron_accent_en_gb) + " /$it/"
            }
            word.ipaUs.takeIf { it.isNotBlank() }?.let {
                parts += context.getString(R.string.pron_accent_en_us) + " /$it/"
            }
            ipa.visibility = if (parts.isEmpty()) View.GONE else View.VISIBLE
            ipa.text = parts.joinToString("  ")
            meaning.text = word.meaning.ifBlank {
                context.getString(R.string.wordbook_meaning_unavailable)
            }
            delete.setOnClickListener { onDelete(word) }
        }
    }
}