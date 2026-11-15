package com.english.app.ui.library

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.english.app.R
import com.english.app.domain.model.LibraryItem

class LibraryAdapter(
    private val onClick: (LibraryItem) -> Unit,
) : ListAdapter<LibraryItem, LibraryAdapter.ViewHolder>(DIFF_CALLBACK) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_library, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val item = getItem(position)
        val context = holder.itemView.context
        holder.title.text = item.title
        holder.meta.text = context.getString(
            R.string.library_item_meta_format,
            item.categoryCn,
            item.date,
        )
        holder.status.text = context.getString(
            if (item.lrcUrl != null) {
                R.string.library_item_followable
            } else {
                R.string.library_item_no_lrc
            },
        )
        holder.itemView.setOnClickListener { onClick(item) }
    }

    class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val title: TextView = view.findViewById(R.id.libraryTitle)
        val meta: TextView = view.findViewById(R.id.libraryMeta)
        val status: TextView = view.findViewById(R.id.libraryStatus)
    }

    private companion object {
        val DIFF_CALLBACK = object : DiffUtil.ItemCallback<LibraryItem>() {
            override fun areItemsTheSame(oldItem: LibraryItem, newItem: LibraryItem): Boolean =
                oldItem.id == newItem.id

            override fun areContentsTheSame(oldItem: LibraryItem, newItem: LibraryItem): Boolean =
                oldItem == newItem
        }
    }
}
