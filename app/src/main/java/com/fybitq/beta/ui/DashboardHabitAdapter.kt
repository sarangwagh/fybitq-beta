package com.fybitq.beta.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.fybitq.beta.R
import com.fybitq.beta.domain.HabitSummary

class DashboardHabitAdapter : RecyclerView.Adapter<DashboardHabitAdapter.ViewHolder>() {

    private val items = mutableListOf<HabitSummary>()

    fun submitList(newItems: List<HabitSummary>) {
        items.clear()
        items.addAll(newItems)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_dashboard_habit, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(items[position])
    }

    override fun getItemCount(): Int = items.size

    class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val tvName: TextView = itemView.findViewById(R.id.tv_dashboard_habit_name)
        private val tvStreak: TextView = itemView.findViewById(R.id.tv_dashboard_habit_streak)
        private val tvStatus: TextView = itemView.findViewById(R.id.tv_dashboard_habit_status)

        fun bind(item: HabitSummary) {
            tvName.text = item.habit.name
            tvStreak.text = "${item.currentStreak}d"
            val context = itemView.context
            if (item.isDoneToday) {
                tvStatus.text = context.getString(R.string.done)
                tvStatus.setBackgroundResource(R.drawable.bg_pill_rose_light)
                tvStatus.setTextColor(ContextCompat.getColor(context, R.color.color_accent_plum))
            } else {
                tvStatus.text = context.getString(R.string.pending)
                tvStatus.setBackgroundResource(R.drawable.bg_pill_plum_outline)
                tvStatus.setTextColor(ContextCompat.getColor(context, R.color.color_accent_plum))
            }
        }
    }
}
