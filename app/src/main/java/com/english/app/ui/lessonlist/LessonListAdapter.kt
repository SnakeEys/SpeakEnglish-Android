package com.english.app.ui.lessonlist

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.english.app.R

class LessonListAdapter(
    private val onClick: (lessonId: String) -> Unit,
) : ListAdapter<LessonListItem, LessonListAdapter.ViewHolder>(DIFF_CALLBACK) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_lesson, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val item = getItem(position)
        val context = holder.itemView.context
        holder.title.text = item.title

        val durationText = if (item.durationSeconds >= SECONDS_PER_MINUTE) {
            context.getString(
                R.string.lesson_duration_min_sec,
                item.durationSeconds / SECONDS_PER_MINUTE,
                item.durationSeconds % SECONDS_PER_MINUTE,
            )
        } else {
            context.getString(R.string.lesson_duration_sec, item.durationSeconds)
        }
        holder.meta.text = context.getString(R.string.lesson_meta_format, item.level, durationText)

        holder.status.text = item.progress?.let { progress ->
            context.getString(R.string.lesson_status_completed, progress.lastScorePercent)
        } ?: context.getString(R.string.lesson_status_not_started)

        holder.itemView.setOnClickListener { onClick(item.id) }
    }

    class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val title: TextView = view.findViewById(R.id.lessonTitle)
        val meta: TextView = view.findViewById(R.id.lessonMeta)
        val status: TextView = view.findViewById(R.id.lessonStatus)
    }

    private companion object {
        const val SECONDS_PER_MINUTE = 60

        val DIFF_CALLBACK = object : DiffUtil.ItemCallback<LessonListItem>() {
            override fun areItemsTheSame(oldItem: LessonListItem, newItem: LessonListItem): Boolean =
                oldItem.id == newItem.id

            override fun areContentsTheSame(
                oldItem: LessonListItem,
                newItem: LessonListItem,
            ): Boolean = oldItem == newItem
        }
    }
}
