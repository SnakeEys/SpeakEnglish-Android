package com.english.app.ui.shadowing

import android.annotation.SuppressLint
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.english.app.R

/** 选段弹窗列表：只展示序号、文本与完成状态，不展示历史分数。 */
@SuppressLint("NotifyDataSetChanged")
class SegmentSelectAdapter(
    private val onSelected: (Int) -> Unit,
) : RecyclerView.Adapter<SegmentSelectAdapter.ViewHolder>() {

    private var items: List<SegmentUi> = emptyList()

    var selectedIndex: Int = 0
        private set

    fun submit(items: List<SegmentUi>, selectedIndex: Int) {
        this.items = items.toList()
        this.selectedIndex = selectedIndex
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_segment_select, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(items[position], position == selectedIndex)
    }

    override fun getItemCount(): Int = items.size

    inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        private val indexText: TextView = view.findViewById(R.id.segmentIndexText)
        private val statusText: TextView = view.findViewById(R.id.segmentStatusText)
        private val contentText: TextView = view.findViewById(R.id.segmentContentText)

        fun bind(item: SegmentUi, selected: Boolean) {
            val context = itemView.context
            indexText.text = context.getString(
                R.string.shadowing_segment_index_format,
                item.index + 1,
            )
            contentText.text = item.text
            statusText.setText(
                when (item.status) {
                    SegmentStatus.COMPLETED -> R.string.shadowing_segment_completed
                    SegmentStatus.SCORE_FAILED -> R.string.shadowing_segment_score_failed
                    SegmentStatus.INCOMPLETE -> R.string.shadowing_segment_incomplete
                },
            )
            statusText.setTextColor(
                ContextCompat.getColor(
                    context,
                    when (item.status) {
                        SegmentStatus.COMPLETED -> R.color.brand_secondary
                        SegmentStatus.SCORE_FAILED -> R.color.pron_band_weak
                        SegmentStatus.INCOMPLETE -> R.color.answer_wrong
                    },
                ),
            )
            itemView.setBackgroundResource(
                if (selected) {
                    R.drawable.segment_selected_background
                } else {
                    R.drawable.segment_default_background
                },
            )
            itemView.setOnClickListener {
                if (selectedIndex == item.index) return@setOnClickListener
                selectedIndex = item.index
                notifyDataSetChanged()
                onSelected(item.index)
            }
        }
    }
}
