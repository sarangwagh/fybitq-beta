package com.fybitq.beta.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.widget.ImageViewCompat
import androidx.recyclerview.widget.RecyclerView
import com.fybitq.beta.R
import com.fybitq.beta.domain.HabitSummary
import java.util.Locale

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
        holder.bind(items[position], position)
    }

    override fun getItemCount(): Int = items.size

    class ViewHolder(
        itemView: View,
        private val onHabitClick: (HabitSummary) -> Unit,
        private val onToggleDoneToday: (HabitSummary) -> Unit
    ) : RecyclerView.ViewHolder(itemView) {
        private val flIconCircle: FrameLayout = itemView.findViewById(R.id.fl_habit_icon_circle)
        private val ivIcon: ImageView = itemView.findViewById(R.id.iv_habit_icon)
        private val tvName: TextView = itemView.findViewById(R.id.tv_habit_name)
        private val tvStreak: TextView = itemView.findViewById(R.id.tv_habit_streak)
        private val llTogglePill: LinearLayout = itemView.findViewById(R.id.ll_habit_toggle_pill)
        private val ivToggleCheck: ImageView = itemView.findViewById(R.id.iv_habit_toggle_check)
        private val tvToggleLabel: TextView = itemView.findViewById(R.id.tv_habit_toggle_label)
        private val cbDoneToday: CheckBox = itemView.findViewById(R.id.cb_habit_done_today)

        fun bind(item: HabitSummary, position: Int) {
            val context = itemView.context
            tvName.text = item.habit.name
            tvStreak.text = "${item.currentStreak} day streak"
            ivIcon.setImageResource(resolveHabitIconRes(item.habit.name, position))

            if (item.isDoneToday) {
                itemView.setBackgroundResource(R.drawable.bg_bento_habit_done)
                flIconCircle.setBackgroundResource(R.drawable.bg_bento_circle_tertiary)
                ImageViewCompat.setImageTintList(
                    ivIcon,
                    ContextCompat.getColorStateList(context, R.color.sanctuary_on_tertiary)
                )
                llTogglePill.setBackgroundResource(R.drawable.bg_bento_badge_tertiary_container)
                ivToggleCheck.visibility = View.VISIBLE
                tvToggleLabel.setText(R.string.done)
                tvToggleLabel.setTextColor(ContextCompat.getColor(context, R.color.sanctuary_on_tertiary_container))
            } else {
                itemView.setBackgroundResource(R.drawable.bg_bento_habit_pending)
                flIconCircle.setBackgroundResource(R.drawable.bg_bento_circle_surface_container)
                ImageViewCompat.setImageTintList(
                    ivIcon,
                    ContextCompat.getColorStateList(context, R.color.sanctuary_on_surface_variant)
                )
                llTogglePill.setBackgroundResource(R.drawable.bg_bento_pill_mark)
                ivToggleCheck.visibility = View.GONE
                tvToggleLabel.setText(R.string.habits_mark)
                tvToggleLabel.setTextColor(ContextCompat.getColor(context, R.color.sanctuary_on_surface))
            }

            cbDoneToday.contentDescription = "Mark ${item.habit.name} completed"
            cbDoneToday.setOnCheckedChangeListener(null)
            cbDoneToday.isChecked = item.isDoneToday
            cbDoneToday.setOnCheckedChangeListener { _, _ ->
                onToggleDoneToday(item)
            }

            itemView.setOnClickListener {
                onHabitClick(item)
            }
        }

        private fun resolveHabitIconRes(name: String, position: Int): Int {
            val lower = name.lowercase(Locale.US)
            return when {
                lower.contains("medit") || lower.contains("sun") || lower.contains("morning") || lower.contains("wake") ->
                    R.drawable.ic_bento_habit_sun
                lower.contains("read") || lower.contains("book") || lower.contains("study") || lower.contains("journal") || lower.contains("page") ->
                    R.drawable.ic_bento_habit_book
                lower.contains("water") || lower.contains("hydrat") || lower.contains("drink") ->
                    R.drawable.ic_bento_habit_drop
                lower.contains("walk") || lower.contains("run") || lower.contains("stretch") || lower.contains("wind") || lower.contains("breath") ->
                    R.drawable.ic_bento_habit_wind
                else -> when (position % 4) {
                    0 -> R.drawable.ic_bento_habit_sun
                    1 -> R.drawable.ic_bento_habit_book
                    2 -> R.drawable.ic_bento_habit_drop
                    else -> R.drawable.ic_bento_habit_wind
                }
            }
        }
    }
}
