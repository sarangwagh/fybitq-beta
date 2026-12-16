package com.fybitq.beta.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.fybitq.beta.R
import com.fybitq.beta.domain.HabitSummary

class HabitAdapter(
    private val onHabitClick: (HabitSummary) -> Unit,
    private val onToggleDoneToday: (HabitSummary) -> Unit
) : RecyclerView.Adapter<HabitAdapter.ViewHolder>() {

    private val items = mutableListOf<HabitSummary>()

    fun submitList(newItems: List<HabitSummary>) {
        items.clear()
        items.addAll(newItems)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_habit, parent, false)
        return ViewHolder(view, onHabitClick, onToggleDoneToday)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(items[position])
    }

    override fun getItemCount(): Int = items.size

    class ViewHolder(
        itemView: View,
        private val onHabitClick: (HabitSummary) -> Unit,
        private val onToggleDoneToday: (HabitSummary) -> Unit
    ) : RecyclerView.ViewHolder(itemView) {
        private val tvName: TextView = itemView.findViewById(R.id.tv_habit_name)
        private val tvStreak: TextView = itemView.findViewById(R.id.tv_habit_streak)
        private val cbDoneToday: CheckBox = itemView.findViewById(R.id.cb_habit_done_today)

        fun bind(item: HabitSummary) {
            tvName.text = item.habit.name
            tvStreak.text = "${item.currentStreak} day streak"

            cbDoneToday.setOnCheckedChangeListener(null)
            cbDoneToday.isChecked = item.isDoneToday
            cbDoneToday.setOnCheckedChangeListener { _, _ ->
                onToggleDoneToday(item)
            }

            itemView.setOnClickListener {
                onHabitClick(item)
            }
        }
    }
}
