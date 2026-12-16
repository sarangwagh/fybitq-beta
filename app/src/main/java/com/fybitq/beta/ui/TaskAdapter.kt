package com.fybitq.beta.ui

import android.graphics.Paint
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.fybitq.beta.R
import com.fybitq.beta.domain.TaskItem

sealed interface TaskListRow {
    data class SectionHeader(val title: String) : TaskListRow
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
            is TaskListRow.TaskRow -> (holder as TaskViewHolder).bind(row.task)
        }
    }

    override fun getItemCount(): Int = rows.size

    class HeaderViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val tvHeader: TextView = itemView.findViewById(R.id.tv_task_section_header)

        fun bind(row: TaskListRow.SectionHeader) {
            tvHeader.text = row.title
        }
    }

    class TaskViewHolder(
        itemView: View,
        private val onTaskCheckedChanged: (TaskItem, Boolean) -> Unit
    ) : RecyclerView.ViewHolder(itemView) {
        private val cbDone: CheckBox = itemView.findViewById(R.id.cb_task_done)
        private val tvTitle: TextView = itemView.findViewById(R.id.tv_task_title)

        fun bind(task: TaskItem) {
            val context = itemView.context
            tvTitle.text = task.title
            if (task.isCompleted) {
                tvTitle.paintFlags = tvTitle.paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
                tvTitle.setTextColor(ContextCompat.getColor(context, R.color.color_text_secondary))
            } else {
                tvTitle.paintFlags = tvTitle.paintFlags and Paint.STRIKE_THRU_TEXT_FLAG.inv()
                tvTitle.setTextColor(ContextCompat.getColor(context, R.color.color_text_primary))
            }

            cbDone.setOnCheckedChangeListener(null)
            cbDone.isChecked = task.isCompleted
            cbDone.setOnCheckedChangeListener { _, isChecked ->
                onTaskCheckedChanged(task, isChecked)
            }
        }
    }

    companion object {
        private const val VIEW_TYPE_HEADER = 0
        private const val VIEW_TYPE_TASK = 1
    }
}
