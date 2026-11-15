package com.english.app.ui.shadowing

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.english.app.R

class ShadowingLessonListAdapter(
    private val onClick: (lessonId: String) -> Unit,
) : ListAdapter<ShadowingLessonItem, ShadowingLessonListAdapter.ViewHolder>(DIFF_CALLBACK) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_shadowing_lesson, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val item = getItem(position)
        val context = holder.itemView.context
        holder.title.text = item.title
        holder.meta.text = context.getString(R.string.shadowing_lesson_meta_format, item.level)
        holder.status.text = context.getString(
            R.string.shadowing_lesson_status_format,
            item.segmentCount,
        )
        holder.itemView.setOnClickListener { onClick(item.id) }
    }

    class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val title: TextView = view.findViewById(R.id.lessonTitle)
        val meta: TextView = view.findViewById(R.id.lessonMeta)
        val status: TextView = view.findViewById(R.id.lessonStatus)
    }

    private companion object {
        val DIFF_CALLBACK = object : DiffUtil.ItemCallback<ShadowingLessonItem>() {
            override fun areItemsTheSame(
                oldItem: ShadowingLessonItem,
                newItem: ShadowingLessonItem,
            ): Boolean = oldItem.id == newItem.id

            override fun areContentsTheSame(
                oldItem: ShadowingLessonItem,
                newItem: ShadowingLessonItem,
            ): Boolean = oldItem == newItem
        }
    }
}
