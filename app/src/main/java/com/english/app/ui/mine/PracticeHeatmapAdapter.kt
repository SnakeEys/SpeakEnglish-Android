package com.english.app.ui.mine

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.english.app.R
import com.english.app.domain.mine.PracticeHeatmapCell
import com.english.app.domain.mine.PracticeHeatmapMode

class PracticeHeatmapAdapter : RecyclerView.Adapter<PracticeHeatmapAdapter.Holder>() {

    private var items: List<PracticeHeatmapCell> = emptyList()

    fun submitList(newItems: List<PracticeHeatmapCell>) {
        items = newItems
        notifyDataSetChanged()
    }

    override fun getItemCount(): Int = items.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder =
        Holder(
            LayoutInflater.from(parent.context)
                .inflate(R.layout.item_practice_heatmap, parent, false) as HeatCellView,
        )

    override fun onBindViewHolder(holder: Holder, position: Int) {
        holder.bind(items[position])
    }

    class Holder(view: HeatCellView) : RecyclerView.ViewHolder(view) {
        private val heatCell: HeatCellView = view

        fun bind(cell: PracticeHeatmapCell) {
            val date = cell.date
            if (date == null) {
                itemView.visibility = View.INVISIBLE
                heatCell.text = null
                heatCell.bind(null, null)
                heatCell.contentDescription = null
                return
            }
            itemView.visibility = View.VISIBLE
            heatCell.text = itemView.context.getString(
                R.string.mine_heatmap_cell_day_format,
                date.dayOfMonth,
            )
            heatCell.bind(
                heatColor = if (cell.recordedCount > 0) recordedColor(cell.recordedLevel) else null,
                completedColor = if (cell.completedCount > 0) {
                    completedColor(cell.completedLevel)
                } else {
                    null
                },
            )
            val dateLabel = itemView.context.getString(
                R.string.mine_heatmap_date_format,
                date.monthValue,
                date.dayOfMonth,
            )
            heatCell.contentDescription = when (cell.mode) {
                PracticeHeatmapMode.NONE -> itemView.context.getString(
                    R.string.mine_heatmap_day_empty_format,
                    dateLabel,
                )
                PracticeHeatmapMode.RECORDED_ONLY -> itemView.context.getString(
                    R.string.mine_heatmap_day_recorded_format,
                    dateLabel,
                    cell.recordedCount,
                )
                PracticeHeatmapMode.COMPLETED_ONLY -> itemView.context.getString(
                    R.string.mine_heatmap_day_completed_format,
                    dateLabel,
                    cell.completedCount,
                )
                PracticeHeatmapMode.MIXED -> itemView.context.getString(
                    R.string.mine_heatmap_day_both_format,
                    dateLabel,
                    cell.recordedCount,
                    cell.completedCount,
                )
            }
        }

        private fun recordedColor(level: Int): Int {
            val colorRes = when (level) {
                1 -> R.color.practice_heat_1
                2 -> R.color.practice_heat_2
                3 -> R.color.practice_heat_3
                else -> R.color.practice_heat_4
            }
            return ContextCompat.getColor(itemView.context, colorRes)
        }

        private fun completedColor(level: Int): Int {
            val colorRes = when (level) {
                1 -> R.color.practice_completed_1
                2 -> R.color.practice_completed_2
                3 -> R.color.practice_completed_3
                else -> R.color.practice_completed_4
            }
            return ContextCompat.getColor(itemView.context, colorRes)
        }
    }
}
