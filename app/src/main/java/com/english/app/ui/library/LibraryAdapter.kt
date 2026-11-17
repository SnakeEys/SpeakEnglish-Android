package com.english.app.ui.library

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.english.app.R

class LibraryAdapter(
    private val onClick: (LibraryRow) -> Unit,
) : ListAdapter<LibraryRow, LibraryAdapter.ViewHolder>(DIFF_CALLBACK) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_library, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val row = getItem(position)
        holder.title.text = row.displayTitle
        holder.meta.text = holder.itemView.context.getString(
            R.string.library_item_subtitle_format,
            row.subtitle,
            row.item.date,
        )
        holder.icon.isVisible = row.followable
        holder.itemView.setOnClickListener { onClick(row) }
    }

    class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val title: TextView = view.findViewById(R.id.libraryTitle)
        val meta: TextView = view.findViewById(R.id.libraryMeta)
        val icon: ImageView = view.findViewById(R.id.libraryFollowableIcon)
    }

    private companion object {
        val DIFF_CALLBACK = object : DiffUtil.ItemCallback<LibraryRow>() {
            override fun areItemsTheSame(oldItem: LibraryRow, newItem: LibraryRow): Boolean =
                oldItem.item.id == newItem.item.id

            override fun areContentsTheSame(oldItem: LibraryRow, newItem: LibraryRow): Boolean =
                oldItem == newItem
        }
    }
}
