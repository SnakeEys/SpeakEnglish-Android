package com.english.app.ui.history

import android.content.res.ColorStateList
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.english.app.R
import com.english.app.domain.history.HistoryCalendarCell
import java.text.NumberFormat
import java.time.LocalDate

/** 42 格月历：有历史日期着色，选中日期高亮，无历史日期仍可点选。 */
class HistoryCalendarAdapter(
    private val onClick: (LocalDate) -> Unit,
) : ListAdapter<HistoryCalendarCell, HistoryCalendarAdapter.ViewHolder>(DIFF_CALLBACK) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = android.view.LayoutInflater.from(parent.context)
            .inflate(R.layout.item_history_calendar_day, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val cell = getItem(position)
        val date = cell.date
        if (date == null) {
            holder.day.text = ""
            holder.day.visibility = View.INVISIBLE
            holder.day.isClickable = false
            holder.day.background = null
            holder.day.contentDescription = null
            holder.day.setOnClickListener(null)
            holder.day.setTextColor(holder.defaultTextColors)
            return
        }

        val context = holder.itemView.context
        holder.day.visibility = View.VISIBLE
        holder.day.isClickable = true
        holder.day.text = NumberFormat.getIntegerInstance().format(date.dayOfMonth)
        holder.day.contentDescription = context.getString(
            if (cell.hasHistory) {
                R.string.history_filter_day_has_history_format
            } else {
                R.string.history_filter_day_no_history_format
            },
            date.monthValue,
            date.dayOfMonth,
        )
        when {
            cell.selected -> {
                holder.day.setBackgroundResource(R.drawable.bg_history_day_selected)
                holder.day.setTextColor(ContextCompat.getColor(context, R.color.white))
            }
            cell.hasHistory -> {
                holder.day.setBackgroundResource(R.drawable.bg_history_day_has_history)
                holder.day.setTextColor(holder.defaultTextColors)
            }
            else -> {
                holder.day.background = null
                holder.day.setTextColor(holder.defaultTextColors)
            }
        }
        holder.day.setOnClickListener { onClick(date) }
    }

    class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val day: TextView = view.findViewById(R.id.calendarDay)
        val defaultTextColors: ColorStateList = day.textColors
    }

    private companion object {
        val DIFF_CALLBACK = object : DiffUtil.ItemCallback<HistoryCalendarCell>() {
            override fun areItemsTheSame(
                oldItem: HistoryCalendarCell,
                newItem: HistoryCalendarCell,
            ): Boolean = oldItem.position == newItem.position

            override fun areContentsTheSame(
                oldItem: HistoryCalendarCell,
                newItem: HistoryCalendarCell,
            ): Boolean = oldItem == newItem
        }
    }
}
