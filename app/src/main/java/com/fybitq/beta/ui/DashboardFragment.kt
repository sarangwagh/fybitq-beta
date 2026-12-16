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

class DashboardFragment : Fragment(R.layout.fragment_dashboard) {

    private lateinit var tvOverallStreakCount: TextView
    private lateinit var tvOverallStreakStatus: TextView
    private lateinit var tvHabitsEmpty: TextView
    private lateinit var rvHabitStreaks: RecyclerView
    private lateinit var tvTasksEmpty: TextView
    private lateinit var rvPendingTasks: RecyclerView

    private lateinit var habitAdapter: DashboardHabitAdapter
    private lateinit var taskAdapter: DashboardTaskAdapter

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
        tvOverallStreakCount = view.findViewById(R.id.tv_overall_streak_count)
        tvOverallStreakStatus = view.findViewById(R.id.tv_overall_streak_status)
        tvHabitsEmpty = view.findViewById(R.id.tv_dashboard_habits_empty)
        rvHabitStreaks = view.findViewById(R.id.rv_dashboard_habit_streaks)
        tvTasksEmpty = view.findViewById(R.id.tv_dashboard_tasks_empty)
        rvPendingTasks = view.findViewById(R.id.rv_dashboard_pending_tasks)

        habitAdapter = DashboardHabitAdapter()
        rvHabitStreaks.layoutManager = LinearLayoutManager(requireContext())
        rvHabitStreaks.adapter = habitAdapter

        taskAdapter = DashboardTaskAdapter { task ->
            currentRepository().setTaskCompleted(task.id, true)
        }
        rvPendingTasks.layoutManager = LinearLayoutManager(requireContext())
        rvPendingTasks.adapter = taskAdapter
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
        val snapshot = currentRepository().getDashboardSnapshot()
        tvOverallStreakCount.text = snapshot.overallStreak.toString()
        tvOverallStreakStatus.text = when {
            snapshot.habitSummaries.isEmpty() -> "Add a habit to start"
            snapshot.areAllActiveHabitsDoneToday -> {
                val unit = if (snapshot.overallStreak == 1) "day" else "days"
                "${snapshot.overallStreak} $unit \u2022 All habits done today"
            }
            else -> "Complete remaining habits to extend"
        }

        habitAdapter.submitList(snapshot.habitSummaries)
        if (snapshot.habitSummaries.isEmpty()) {
            tvHabitsEmpty.visibility = View.VISIBLE
            rvHabitStreaks.visibility = View.GONE
        } else {
            tvHabitsEmpty.visibility = View.GONE
            rvHabitStreaks.visibility = View.VISIBLE
        }

        taskAdapter.submitList(snapshot.pendingTasks)
        if (snapshot.pendingTasks.isEmpty()) {
            tvTasksEmpty.visibility = View.VISIBLE
            rvPendingTasks.visibility = View.GONE
        } else {
            tvTasksEmpty.visibility = View.GONE
            rvPendingTasks.visibility = View.VISIBLE
        }
    }
}
