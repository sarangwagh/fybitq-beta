package com.fybitq.beta.ui

import android.graphics.Outline
import android.os.Bundle
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.fybitq.beta.FybitQApp
import com.fybitq.beta.R
import com.fybitq.beta.data.FybitQRepository
import com.google.android.material.button.MaterialButton
import java.time.format.DateTimeFormatter
import java.util.Locale

class TaskerFragment : Fragment(R.layout.fragment_tasker) {

    private lateinit var taskerRoot: View
    private lateinit var llTaskerContent: LinearLayout
    private lateinit var llTaskerFloatingPills: LinearLayout
    private lateinit var tvTaskerDate: TextView
    private lateinit var flTaskerLogoCircle: FrameLayout

    private lateinit var tvHeroOpenCount: TextView
    private lateinit var tvHeroDoneRatio: TextView
    private lateinit var llHeroSegments: LinearLayout

    private lateinit var pillDashboard: View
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

    private fun appContainer() = (requireActivity().application as FybitQApp).container

    private fun currentRepository(): FybitQRepository = appContainer().repository

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        taskerRoot = view.findViewById(R.id.tasker_root)
        llTaskerContent = view.findViewById(R.id.ll_tasker_content)
        llTaskerFloatingPills = view.findViewById(R.id.ll_tasker_floating_pills)
        tvTaskerDate = view.findViewById(R.id.tv_tasker_date)
        flTaskerLogoCircle = view.findViewById(R.id.fl_tasker_logo_circle)

        tvHeroOpenCount = view.findViewById(R.id.tv_tasker_hero_open_count)
        tvHeroDoneRatio = view.findViewById(R.id.tv_tasker_hero_done_ratio)
        llHeroSegments = view.findViewById(R.id.ll_tasker_hero_segments)

        pillDashboard = view.findViewById(R.id.pill_tasker_dashboard)
        btnAddTask = view.findViewById(R.id.btn_add_task)
        tvTasksEmpty = view.findViewById(R.id.tv_tasks_empty)
        rvTasks = view.findViewById(R.id.rv_tasks)

        flTaskerLogoCircle.clipToOutline = true
        flTaskerLogoCircle.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(target: View, outline: Outline) {
                outline.setOval(0, 0, target.width, target.height)
            }
        }

        applySafeSystemInsets()

        pillDashboard.setOnClickListener {
            (activity as? MainActivity)?.navigateToTab(R.id.nav_dashboard)
        }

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
        val container = appContainer()
        val today = container.dateProvider.today()
        val repo = container.repository
        val pending = repo.getPendingTasks()
        val completed = repo.getCompletedTasks()
        val totalCount = pending.size + completed.size

        val datePart = DATE_FORMATTER.format(today).uppercase(Locale.US)
        tvTaskerDate.text = "${getString(R.string.tasker_kicker_prefix)} \u00b7 $datePart"

        tvHeroOpenCount.text = pending.size.toString()
        tvHeroDoneRatio.text = "${completed.size}/$totalCount"
        renderHeroSegments(pendingCount = pending.size, completedCount = completed.size)

        val rows = buildList {
            add(
                TaskListRow.SectionHeader(
                    title = getString(R.string.tasker_section_todo),
                    badgeText = "${pending.size} left",
                    isCompletedSection = false
                )
            )
            if (pending.isEmpty()) {
                add(TaskListRow.EmptyRow(getString(R.string.tasker_all_completed)))
            } else {
                pending.forEach { add(TaskListRow.TaskRow(it)) }
            }
            add(
                TaskListRow.SectionHeader(
                    title = getString(R.string.completed),
                    badgeText = "${completed.size} done",
                    isCompletedSection = true
                )
            )
            completed.forEach { add(TaskListRow.TaskRow(it)) }
        }
        taskAdapter.submitRows(rows)
        tvTasksEmpty.visibility = View.GONE
        rvTasks.visibility = View.VISIBLE
    }

    private fun renderHeroSegments(pendingCount: Int, completedCount: Int) {
        llHeroSegments.removeAllViews()
        val totalCount = pendingCount + completedCount
        val gapPx = dp(4)

        if (totalCount == 0) {
            val segment = View(requireContext())
            segment.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
            segment.setBackgroundResource(R.drawable.bg_bento_bar_hero_pending)
            llHeroSegments.addView(segment)
            return
        }

        for (index in 0 until totalCount) {
            val segment = View(requireContext())
            val params = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f).apply {
                if (index > 0) {
                    marginStart = gapPx
                }
            }
            segment.layoutParams = params
            val bgRes = if (index < completedCount) {
                R.drawable.bg_bento_bar_hero_done
            } else {
                R.drawable.bg_bento_bar_hero_pending
            }
            segment.setBackgroundResource(bgRes)
            llHeroSegments.addView(segment)
        }
    }

    private fun applySafeSystemInsets() {
        val basePadH = dp(16)
        val basePadTop = dp(24)
        val basePadBottom = dp(112)
        val basePillMarginH = dp(16)
        val basePillMarginBottom = dp(16)

        ViewCompat.setOnApplyWindowInsetsListener(taskerRoot) { _, windowInsets ->
            val bars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars())
            llTaskerContent.setPadding(
                basePadH,
                basePadTop + bars.top,
                basePadH,
                basePadBottom + bars.bottom
            )
            val lp = llTaskerFloatingPills.layoutParams as FrameLayout.LayoutParams
            lp.setMargins(basePillMarginH, 0, basePillMarginH, basePillMarginBottom + bars.bottom)
            llTaskerFloatingPills.layoutParams = lp
            windowInsets
        }
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }

    companion object {
        private val DATE_FORMATTER = DateTimeFormatter.ofPattern("MMM d", Locale.US)
    }
}
