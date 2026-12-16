package com.fybitq.beta.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.fybitq.beta.R
import com.fybitq.beta.domain.TaskItem

class DashboardTaskAdapter(
    private val onTaskChecked: (TaskItem) -> Unit
) : RecyclerView.Adapter<DashboardTaskAdapter.ViewHolder>() {

    private val items = mutableListOf<TaskItem>()

    fun submitList(newItems: List<TaskItem>) {
        items.clear()
        items.addAll(newItems)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_task, parent, false)
        return ViewHolder(view, onTaskChecked)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(items[position])
    }

    override fun getItemCount(): Int = items.size

    class ViewHolder(
        itemView: View,
        private val onTaskChecked: (TaskItem) -> Unit
    ) : RecyclerView.ViewHolder(itemView) {
        private val cbDone: CheckBox = itemView.findViewById(R.id.cb_task_done)
        private val tvTitle: TextView = itemView.findViewById(R.id.tv_task_title)

        fun bind(item: TaskItem) {
            tvTitle.text = item.title
            cbDone.setOnCheckedChangeListener(null)
            cbDone.isChecked = item.isCompleted
            cbDone.setOnCheckedChangeListener { _, isChecked ->
                if (isChecked) {
                    onTaskChecked(item)
                }
            }
        }
    }
}
