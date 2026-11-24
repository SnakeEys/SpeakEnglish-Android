package com.english.app.ui.library

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.english.app.R
import com.english.app.domain.history.PracticeTimeFormatter
import com.english.app.domain.model.ShadowingState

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
        val context = holder.itemView.context
        holder.title.text = row.displayTitle
        holder.category.text = row.subtitle
        holder.date.text = row.item.date
        holder.icon.isVisible = row.followable

        holder.itemView.setBackgroundResource(
            when (row.progressState) {
                ShadowingState.NOT_STARTED -> R.drawable.library_item_ripple_default
                ShadowingState.IN_PROGRESS -> R.drawable.library_item_ripple_in_progress
                ShadowingState.COMPLETED -> R.drawable.library_item_ripple_completed
            },
        )
        val stateIcon = when (row.progressState) {
            ShadowingState.NOT_STARTED -> null
            ShadowingState.IN_PROGRESS -> R.drawable.ic_state_in_progress
            ShadowingState.COMPLETED -> R.drawable.ic_state_completed
        }
        holder.stateIcon.isVisible = stateIcon != null
        if (stateIcon == null) {
            holder.stateIcon.setImageDrawable(null)
        } else {
            holder.stateIcon.setImageResource(stateIcon)
            holder.stateIcon.contentDescription = context.getString(
                when (row.progressState) {
                    ShadowingState.COMPLETED -> R.string.shadowing_state_completed
                    else -> R.string.shadowing_state_in_progress
                },
            )
            holder.stateIcon.imageTintList = ColorStateList.valueOf(
                ContextCompat.getColor(
                    context,
                    if (row.progressState == ShadowingState.COMPLETED) {
                        R.color.brand_secondary
                    } else {
                        R.color.brand_primary
                    },
                ),
            )
        }

        val showSegmentProgress =
            row.progressState == ShadowingState.IN_PROGRESS && row.totalSegments > 0
        holder.segmentProgress.isVisible = showSegmentProgress
        holder.segmentProgress.text = if (showSegmentProgress) {
            context.getString(
                R.string.library_segment_progress_format,
                row.completedSegments,
                row.totalSegments,
            )
        } else {
            ""
        }

        val practicedAtMs = row.practicedAtMs
        holder.practicedAt.isVisible = practicedAtMs != null
        holder.practicedAt.text = if (practicedAtMs == null) {
            ""
        } else {
            context.getString(
                R.string.history_practiced_at_format,
                PracticeTimeFormatter.format(practicedAtMs),
            )
        }

        holder.itemView.setOnClickListener { onClick(row) }
    }

    class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val title: TextView = view.findViewById(R.id.libraryTitle)
        val category: TextView = view.findViewById(R.id.libraryCategory)
        val date: TextView = view.findViewById(R.id.libraryDate)
        val icon: ImageView = view.findViewById(R.id.libraryFollowableIcon)
        val stateIcon: ImageView = view.findViewById(R.id.libraryStateIcon)
        val segmentProgress: TextView = view.findViewById(R.id.librarySegmentProgress)
        val practicedAt: TextView = view.findViewById(R.id.libraryPracticedAt)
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
