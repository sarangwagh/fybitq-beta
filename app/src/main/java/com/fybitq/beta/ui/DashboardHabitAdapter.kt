package com.fybitq.beta.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.widget.ImageViewCompat
import androidx.recyclerview.widget.RecyclerView
import com.fybitq.beta.R
import com.fybitq.beta.domain.HabitSummary
import java.time.LocalDate
import java.util.Locale

class DashboardHabitAdapter(
    private val onHabitClick: (HabitSummary) -> Unit
) : RecyclerView.Adapter<DashboardHabitAdapter.ViewHolder>() {

    private val items = mutableListOf<HabitSummary>()
    private var todayDate: LocalDate = LocalDate.now()

    fun submitList(newItems: List<HabitSummary>, today: LocalDate) {
        items.clear()
        items.addAll(newItems)
        todayDate = today
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_dashboard_habit, parent, false)
        return ViewHolder(view, onHabitClick)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(items[position], position, todayDate)
    }

    override fun getItemCount(): Int = items.size

    class ViewHolder(
        itemView: View,
        private val onHabitClick: (HabitSummary) -> Unit
    ) : RecyclerView.ViewHolder(itemView) {
        private val flIconContainer: FrameLayout = itemView.findViewById(R.id.fl_dashboard_habit_icon)
        private val ivIcon: ImageView = itemView.findViewById(R.id.iv_dashboard_habit_icon)
        private val tvStreak: TextView = itemView.findViewById(R.id.tv_dashboard_habit_streak)
        private val tvName: TextView = itemView.findViewById(R.id.tv_dashboard_habit_name)
        private val barViews: List<View> = listOf(
            itemView.findViewById(R.id.bar_day_0),
            itemView.findViewById(R.id.bar_day_1),
            itemView.findViewById(R.id.bar_day_2),
            itemView.findViewById(R.id.bar_day_3),
            itemView.findViewById(R.id.bar_day_4)
        )

        fun bind(item: HabitSummary, position: Int, today: LocalDate) {
            val context = itemView.context
            val yesterday = today.minusDays(1)
            val isMissed = !item.isDoneToday &&
                !item.habit.createdDate.isAfter(yesterday) &&
                yesterday !in item.completedDates

            when {
                isMissed -> {
                    itemView.setBackgroundResource(R.drawable.bg_bento_habit_missed)
                    flIconContainer.setBackgroundResource(R.drawable.bg_bento_circle_error)
                    ImageViewCompat.setImageTintList(
                        ivIcon,
                        ContextCompat.getColorStateList(context, R.color.sanctuary_on_error)
                    )
                    tvStreak.setTextColor(ContextCompat.getColor(context, R.color.sanctuary_on_error_container))
                    tvName.setTextColor(ContextCompat.getColor(context, R.color.sanctuary_on_error_container))
                }
                item.isDoneToday -> {
                    itemView.setBackgroundResource(R.drawable.bg_bento_habit_done)
                    flIconContainer.setBackgroundResource(R.drawable.bg_bento_circle_tertiary)
                    ImageViewCompat.setImageTintList(
                        ivIcon,
                        ContextCompat.getColorStateList(context, R.color.sanctuary_on_tertiary)
                    )
                    tvStreak.setTextColor(ContextCompat.getColor(context, R.color.sanctuary_on_surface_variant))
                    tvName.setTextColor(ContextCompat.getColor(context, R.color.sanctuary_on_surface))
                }
                else -> {
                    itemView.setBackgroundResource(R.drawable.bg_bento_habit_pending)
                    flIconContainer.setBackgroundResource(R.drawable.bg_bento_circle_surface_container)
                    ImageViewCompat.setImageTintList(
                        ivIcon,
                        ContextCompat.getColorStateList(context, R.color.sanctuary_on_surface_variant)
                    )
                    tvStreak.setTextColor(ContextCompat.getColor(context, R.color.sanctuary_on_surface_variant))
                    tvName.setTextColor(ContextCompat.getColor(context, R.color.sanctuary_on_surface))
                }
            }

            ivIcon.setImageResource(resolveHabitIconRes(item.habit.name, position))
            tvName.text = item.habit.name
            tvStreak.text = if (isMissed) "0d" else "${item.currentStreak}d"

            for (offset in 0..4) {
                val day = today.minusDays((4 - offset).toLong())
                val barRes = when {
                    day.isBefore(item.habit.createdDate) -> R.drawable.bg_bento_bar_pending
                    day in item.completedDates -> R.drawable.bg_bento_bar_done
                    day == today -> R.drawable.bg_bento_bar_pending
                    else -> R.drawable.bg_bento_bar_missed
                }
                barViews[offset].setBackgroundResource(barRes)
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
