package com.english.app.ui.mine

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.english.app.R
import com.english.app.domain.mine.PracticeHeatmapCell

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
                .inflate(R.layout.item_practice_heatmap, parent, false),
        )

    override fun onBindViewHolder(holder: Holder, position: Int) {
        holder.bind(items[position])
    }

    class Holder(view: View) : RecyclerView.ViewHolder(view) {
        fun bind(cell: PracticeHeatmapCell) {
            val date = cell.date
            if (date == null) {
                itemView.visibility = View.INVISIBLE
                itemView.backgroundTintList = null
                itemView.contentDescription = null
                return
            }
            itemView.visibility = View.VISIBLE
            val colorRes = when (cell.recordedLevel) {
                0 -> R.color.practice_heat_empty
                1 -> R.color.practice_heat_1
                2 -> R.color.practice_heat_2
                3 -> R.color.practice_heat_3
                else -> R.color.practice_heat_4
            }
            itemView.backgroundTintList = ColorStateList.valueOf(
                ContextCompat.getColor(itemView.context, colorRes),
            )
            val dateLabel = itemView.context.getString(
                R.string.mine_heatmap_date_format,
                date.monthValue,
                date.dayOfMonth,
            )
            itemView.contentDescription = if (cell.recordedCount == 0) {
                itemView.context.getString(R.string.mine_heatmap_day_empty_format, dateLabel)
            } else {
                itemView.context.getString(
                    R.string.mine_heatmap_day_format,
                    dateLabel,
                    cell.recordedCount,
                )
            }
        }
    }
}
