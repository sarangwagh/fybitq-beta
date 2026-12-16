package com.fybitq.beta.ui

import android.os.Bundle
import android.os.Looper
import android.view.View
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.fybitq.beta.FybitQApp
import com.fybitq.beta.R
import com.fybitq.beta.data.FybitQRepository
import com.google.android.material.button.MaterialButton

class TaskerFragment : Fragment(R.layout.fragment_tasker) {

    private lateinit var btnAddTask: MaterialButton
    private lateinit var tvTasksEmpty: TextView
    private lateinit var rvTasks: RecyclerView
    private lateinit var taskAdapter: TaskAdapter

    private var subscribedRepository: FybitQRepository? = null

    private val changeListener: () -> Unit = {
        val currentView = view
        if (currentView != null && isAdded) {
            if (Looper.myLooper() == Looper.getMainLooper()) {
                refresh()
            } else {
                currentView.post { if (isAdded) refresh() }
            }
        }
    }

    private fun currentRepository(): FybitQRepository {
        return (requireActivity().application as FybitQApp).container.repository
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        btnAddTask = view.findViewById(R.id.btn_add_task)
        tvTasksEmpty = view.findViewById(R.id.tv_tasks_empty)
        rvTasks = view.findViewById(R.id.rv_tasks)

        btnAddTask.setOnClickListener {
            if (childFragmentManager.findFragmentByTag(AddTaskBottomSheet.TAG) == null) {
                AddTaskBottomSheet().show(childFragmentManager, AddTaskBottomSheet.TAG)
            }
        }

        taskAdapter = TaskAdapter { task, isChecked ->
            currentRepository().setTaskCompleted(task.id, isChecked)
        }
        rvTasks.layoutManager = LinearLayoutManager(requireContext())
        rvTasks.adapter = taskAdapter
    }

    override fun onStart() {
        super.onStart()
        val repo = currentRepository()
        subscribedRepository = repo
        repo.addChangeListener(changeListener)
        refresh()
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    override fun onStop() {
        subscribedRepository?.removeChangeListener(changeListener)
        subscribedRepository = null
        super.onStop()
    }

    private fun refresh() {
        if (!isAdded || view == null) return
        val repo = currentRepository()
        val pending = repo.getPendingTasks()
        val completed = repo.getCompletedTasks()

        if (pending.isEmpty() && completed.isEmpty()) {
            taskAdapter.submitRows(emptyList())
            tvTasksEmpty.visibility = View.VISIBLE
            rvTasks.visibility = View.GONE
            return
        }

        val rows = buildList {
            add(TaskListRow.SectionHeader(getString(R.string.pending)))
            pending.forEach { add(TaskListRow.TaskRow(it)) }
            add(TaskListRow.SectionHeader(getString(R.string.completed)))
            completed.forEach { add(TaskListRow.TaskRow(it)) }
        }
        taskAdapter.submitRows(rows)
        tvTasksEmpty.visibility = View.GONE
        rvTasks.visibility = View.VISIBLE
    }
}
