package com.fybitq.beta.ui

import android.graphics.Paint
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.fybitq.beta.R
import com.fybitq.beta.domain.TaskItem

sealed interface TaskListRow {
    data class SectionHeader(
        val title: String,
        val badgeText: String,
        val isCompletedSection: Boolean
    ) : TaskListRow

    data class EmptyRow(val message: String) : TaskListRow
    data class TaskRow(val task: TaskItem) : TaskListRow
}

class TaskAdapter(
    private val onTaskCheckedChanged: (TaskItem, Boolean) -> Unit
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    private val rows = mutableListOf<TaskListRow>()

    fun submitRows(newRows: List<TaskListRow>) {
        rows.clear()
        rows.addAll(newRows)
        notifyDataSetChanged()
    }

    override fun getItemViewType(position: Int): Int {
        return when (rows[position]) {
            is TaskListRow.SectionHeader -> VIEW_TYPE_HEADER
            is TaskListRow.EmptyRow -> VIEW_TYPE_EMPTY
            is TaskListRow.TaskRow -> VIEW_TYPE_TASK
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return when (viewType) {
            VIEW_TYPE_HEADER -> {
                val view = inflater.inflate(R.layout.item_task_section_header, parent, false)
                HeaderViewHolder(view)
            }
            VIEW_TYPE_EMPTY -> {
                val view = inflater.inflate(R.layout.item_task_empty, parent, false)
                EmptyViewHolder(view)
            }
            VIEW_TYPE_TASK -> {
                val view = inflater.inflate(R.layout.item_task, parent, false)
                TaskViewHolder(view, onTaskCheckedChanged)
            }
            else -> throw IllegalArgumentException("Unknown viewType: $viewType")
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val row = rows[position]) {
            is TaskListRow.SectionHeader -> (holder as HeaderViewHolder).bind(row)
            is TaskListRow.EmptyRow -> (holder as EmptyViewHolder).bind(row)
            is TaskListRow.TaskRow -> (holder as TaskViewHolder).bind(row.task)
        }
    }

    override fun getItemCount(): Int = rows.size

    class HeaderViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val tvHeader: TextView = itemView.findViewById(R.id.tv_task_section_header)
        private val tvBadge: TextView = itemView.findViewById(R.id.tv_task_section_badge)

        fun bind(row: TaskListRow.SectionHeader) {
            val context = itemView.context
            val density = context.resources.displayMetrics.density
            val topPadding = if (row.isCompletedSection) (16f * density).toInt() else 0
            val bottomPadding = (12f * density).toInt()
            itemView.setPadding(0, topPadding, 0, bottomPadding)

            tvHeader.text = row.title
            tvBadge.text = row.badgeText

            if (row.isCompletedSection) {
                tvHeader.setTextColor(ContextCompat.getColor(context, R.color.sanctuary_on_surface_variant))
                tvBadge.setBackgroundResource(R.drawable.bg_bento_badge_tertiary_container)
                tvBadge.setTextColor(ContextCompat.getColor(context, R.color.sanctuary_on_tertiary_container))
            } else {
                tvHeader.setTextColor(ContextCompat.getColor(context, R.color.sanctuary_on_surface))
                tvBadge.setBackgroundResource(R.drawable.bg_bento_beta_badge)
                tvBadge.setTextColor(ContextCompat.getColor(context, R.color.sanctuary_on_secondary_container))
            }
        }
    }

    class EmptyViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val tvEmpty: TextView = itemView.findViewById(R.id.tv_task_empty_card)

        fun bind(row: TaskListRow.EmptyRow) {
            tvEmpty.text = row.message
        }
    }

    class TaskViewHolder(
        itemView: View,
        private val onTaskCheckedChanged: (TaskItem, Boolean) -> Unit
    ) : RecyclerView.ViewHolder(itemView) {
        private val flIconCircle: FrameLayout = itemView.findViewById(R.id.fl_task_icon_circle)
        private val ivIcon: ImageView = itemView.findViewById(R.id.iv_task_icon)
        private val cbDone: CheckBox = itemView.findViewById(R.id.cb_task_done)
        private val tvTitle: TextView = itemView.findViewById(R.id.tv_task_title)
        private val tvStatusPill: TextView = itemView.findViewById(R.id.tv_task_status_pill)

        fun bind(task: TaskItem) {
            val context = itemView.context
            tvTitle.text = task.title
            if (task.isCompleted) {
                itemView.setBackgroundResource(R.drawable.bg_bento_task_done_card)
                flIconCircle.setBackgroundResource(R.drawable.bg_bento_circle_tertiary)
                ivIcon.setImageResource(R.drawable.ic_bento_check_white)
                tvTitle.paintFlags = tvTitle.paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
                tvTitle.setTextColor(ContextCompat.getColor(context, R.color.sanctuary_on_surface_variant))
                tvStatusPill.setBackgroundResource(R.drawable.bg_bento_badge_tertiary_container)
                tvStatusPill.setTextColor(ContextCompat.getColor(context, R.color.sanctuary_on_tertiary_container))
                tvStatusPill.setText(R.string.done)
                itemView.contentDescription = "Mark incomplete: ${task.title}"
            } else {
                itemView.setBackgroundResource(R.drawable.bg_bento_task_card)
                flIconCircle.setBackgroundResource(R.drawable.bg_bento_circle_surface_container)
                ivIcon.setImageResource(R.drawable.ic_bento_task_circle)
                tvTitle.paintFlags = tvTitle.paintFlags and Paint.STRIKE_THRU_TEXT_FLAG.inv()
                tvTitle.setTextColor(ContextCompat.getColor(context, R.color.sanctuary_on_surface))
                tvStatusPill.setBackgroundResource(R.drawable.bg_bento_todo_pill)
                tvStatusPill.setTextColor(ContextCompat.getColor(context, R.color.sanctuary_on_surface_variant))
                tvStatusPill.setText(R.string.dashboard_todo_pill)
                itemView.contentDescription = "Complete: ${task.title}"
            }

            cbDone.setOnCheckedChangeListener(null)
            cbDone.isChecked = task.isCompleted
            cbDone.setOnCheckedChangeListener { _, isChecked ->
                onTaskCheckedChanged(task, isChecked)
            }
            itemView.setOnClickListener {
                cbDone.toggle()
            }
        }
    }

    companion object {
        private const val VIEW_TYPE_HEADER = 0
        private const val VIEW_TYPE_EMPTY = 1
        private const val VIEW_TYPE_TASK = 2
    }
}
