package com.fybitq.beta.ui

import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.graphics.Outline
import android.graphics.Rect
import android.os.Bundle
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.fybitq.beta.FybitQApp
import com.fybitq.beta.R
import com.fybitq.beta.data.FybitQRepository
import java.time.format.DateTimeFormatter
import java.util.Locale

class DashboardFragment : Fragment(R.layout.fragment_dashboard) {

    private lateinit var dashboardRoot: View
    private lateinit var llDashboardContent: LinearLayout
    private lateinit var llFloatingNavPills: LinearLayout
    private lateinit var tvDashboardDate: TextView
    private lateinit var flBrandLogoCircle: FrameLayout

    private lateinit var cardOverallStreak: LinearLayout
    private lateinit var tvBentoStreakBadge: TextView
    private lateinit var viewBentoPulseRing: View
    private lateinit var tvOverallStreakCount: TextView
    private lateinit var tvOverallStreakStatus: TextView
    private lateinit var btnBentoLockAll: TextView
    private lateinit var btnBentoBreak: TextView

    private lateinit var tileBentoHabits: LinearLayout
    private lateinit var tvBentoHabitsRatio: TextView
    private lateinit var llBentoHabitsSegments: LinearLayout
    private lateinit var tileBentoTasks: LinearLayout
    private lateinit var tvBentoTasksCount: TextView

    private lateinit var tvBentoAllActivity: TextView
    private lateinit var tvHabitsEmpty: TextView
    private lateinit var rvHabitStreaks: RecyclerView

    private lateinit var tvBentoTasksQueueBadge: TextView
    private lateinit var tvBentoOpenTasker: TextView
    private lateinit var tvTasksEmpty: TextView
    private lateinit var rvPendingTasks: RecyclerView

    private lateinit var pillNavTasks: View
    private lateinit var pillNavHabits: View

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

    private fun appContainer() = (requireActivity().application as FybitQApp).container

    private fun currentRepository(): FybitQRepository = appContainer().repository

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        dashboardRoot = view.findViewById(R.id.dashboard_root)
        llDashboardContent = view.findViewById(R.id.ll_dashboard_content)
        llFloatingNavPills = view.findViewById(R.id.ll_floating_nav_pills)
        tvDashboardDate = view.findViewById(R.id.tv_dashboard_date)
        flBrandLogoCircle = view.findViewById(R.id.fl_brand_logo_circle)

        cardOverallStreak = view.findViewById(R.id.card_overall_streak)
        tvBentoStreakBadge = view.findViewById(R.id.tv_bento_streak_badge)
        viewBentoPulseRing = view.findViewById(R.id.view_bento_pulse_ring)
        tvOverallStreakCount = view.findViewById(R.id.tv_overall_streak_count)
        tvOverallStreakStatus = view.findViewById(R.id.tv_overall_streak_status)
        btnBentoLockAll = view.findViewById(R.id.btn_bento_lock_all)
        btnBentoBreak = view.findViewById(R.id.btn_bento_break)

        tileBentoHabits = view.findViewById(R.id.tile_bento_habits)
        tvBentoHabitsRatio = view.findViewById(R.id.tv_bento_habits_ratio)
        llBentoHabitsSegments = view.findViewById(R.id.ll_bento_habits_segments)
        tileBentoTasks = view.findViewById(R.id.tile_bento_tasks)
        tvBentoTasksCount = view.findViewById(R.id.tv_bento_tasks_count)

        tvBentoAllActivity = view.findViewById(R.id.tv_bento_all_activity)
        tvHabitsEmpty = view.findViewById(R.id.tv_dashboard_habits_empty)
        rvHabitStreaks = view.findViewById(R.id.rv_dashboard_habit_streaks)

        tvBentoTasksQueueBadge = view.findViewById(R.id.tv_bento_tasks_queue_badge)
        tvBentoOpenTasker = view.findViewById(R.id.tv_bento_open_tasker)
        tvTasksEmpty = view.findViewById(R.id.tv_dashboard_tasks_empty)
        rvPendingTasks = view.findViewById(R.id.rv_dashboard_pending_tasks)

        pillNavTasks = view.findViewById(R.id.pill_nav_tasks)
        pillNavHabits = view.findViewById(R.id.pill_nav_habits)

        flBrandLogoCircle.clipToOutline = true
        flBrandLogoCircle.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(target: View, outline: Outline) {
                outline.setOval(0, 0, target.width, target.height)
            }
        }

        applySafeSystemInsets()

        habitAdapter = DashboardHabitAdapter { summary ->
            val wasDone = summary.isDoneToday
            val updated = currentRepository().toggleHabitToday(summary.habit.id)
            if (!wasDone && updated?.isDoneToday == true && currentRepository().getDashboardSnapshot().areAllActiveHabitsDoneToday) {
                playCelebrateAnimation()
            }
        }
        rvHabitStreaks.layoutManager = GridLayoutManager(requireContext(), 2)
        rvHabitStreaks.addItemDecoration(GridSpacingItemDecoration(spanCount = 2, spacingPx = dp(12)))
        rvHabitStreaks.adapter = habitAdapter

        taskAdapter = DashboardTaskAdapter { task ->
            currentRepository().setTaskCompleted(task.id, true)
        }
        rvPendingTasks.layoutManager = LinearLayoutManager(requireContext())
        rvPendingTasks.adapter = taskAdapter

        btnBentoLockAll.setOnClickListener {
            val repo = currentRepository()
            val habits = repo.getHabitSummaries()
            if (habits.isNotEmpty()) {
                for (summary in habits) {
                    if (!summary.isDoneToday) {
                        repo.markHabitDoneToday(summary.habit.id)
                    }
                }
                playCelebrateAnimation()
            }
        }

        btnBentoBreak.setOnClickListener {
            val repo = currentRepository()
            val habits = repo.getHabitSummaries()
            var changed = false
            for (summary in habits) {
                if (summary.isDoneToday) {
                    repo.toggleHabitToday(summary.habit.id)
                    changed = true
                }
            }
            if (changed || habits.isNotEmpty()) {
                playBreakShakeAnimation()
            }
        }

        val openHabits = View.OnClickListener { navigateToTab(R.id.nav_habits) }
        val openTasks = View.OnClickListener { navigateToTab(R.id.nav_tasks) }

        tileBentoHabits.setOnClickListener(openHabits)
        tvBentoAllActivity.setOnClickListener(openHabits)
        pillNavHabits.setOnClickListener(openHabits)

        tileBentoTasks.setOnClickListener(openTasks)
        tvBentoOpenTasker.setOnClickListener(openTasks)
        pillNavTasks.setOnClickListener(openTasks)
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

    private fun navigateToTab(navItemId: Int) {
        (activity as? MainActivity)?.navigateToTab(navItemId)
    }

    private fun refresh() {
        if (!isAdded || view == null) return
        val container = appContainer()
        val today = container.dateProvider.today()
        val snapshot = container.repository.getDashboardSnapshot()

        tvDashboardDate.text = DATE_HEADER_FORMATTER.format(today).uppercase(Locale.US)

        val yesterday = today.minusDays(1)
        val missedHabit = snapshot.habitSummaries.firstOrNull { summary ->
            !summary.isDoneToday &&
                !summary.habit.createdDate.isAfter(yesterday) &&
                yesterday !in summary.completedDates
        }
        val isBroken = snapshot.habitSummaries.isNotEmpty() &&
            snapshot.overallStreak == 0 &&
            missedHabit != null

        val context = requireContext()
        if (isBroken) {
            cardOverallStreak.setBackgroundResource(R.drawable.bg_bento_hero_error)
            tvBentoStreakBadge.setBackgroundResource(R.drawable.bg_bento_badge_error_container)
            tvBentoStreakBadge.setTextColor(ContextCompat.getColor(context, R.color.sanctuary_on_error_container))
            tvBentoStreakBadge.setText(R.string.dashboard_streak_broken)
            tvOverallStreakCount.text = "0"
            tvOverallStreakStatus.setTextColor(ContextCompat.getColor(context, R.color.sanctuary_on_error))
            tvOverallStreakStatus.text = "Missed ${missedHabit!!.habit.name}"
        } else {
            cardOverallStreak.setBackgroundResource(R.drawable.bg_bento_hero_primary)
            tvBentoStreakBadge.setBackgroundResource(R.drawable.bg_bento_badge_primary_container)
            tvBentoStreakBadge.setTextColor(ContextCompat.getColor(context, R.color.sanctuary_on_primary_container))
            tvBentoStreakBadge.setText(
                if (snapshot.areAllActiveHabitsDoneToday) {
                    R.string.dashboard_streak_locked_in
                } else {
                    R.string.dashboard_streak_active
                }
            )
            tvOverallStreakCount.text = snapshot.overallStreak.toString()
            tvOverallStreakStatus.setTextColor(ContextCompat.getColor(context, R.color.sanctuary_on_primary_container))
            tvOverallStreakStatus.setText(R.string.dashboard_streak_unit)
        }

        val doneCount = snapshot.habitSummaries.count { it.isDoneToday }
        val totalCount = snapshot.habitSummaries.size
        tvBentoHabitsRatio.text = "$doneCount/$totalCount"
        renderHeroHabitSegments(snapshot.habitSummaries, yesterday)

        val pendingCount = snapshot.pendingTasks.size
        tvBentoTasksCount.text = pendingCount.toString()
        tvBentoTasksQueueBadge.text = "$pendingCount left"

        habitAdapter.submitList(snapshot.habitSummaries, today)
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

    private fun renderHeroHabitSegments(
        summaries: List<com.fybitq.beta.domain.HabitSummary>,
        yesterday: java.time.LocalDate
    ) {
        llBentoHabitsSegments.removeAllViews()
        val gapPx = dp(4)
        val segmentCount = if (summaries.isEmpty()) 4 else summaries.size
        for (index in 0 until segmentCount) {
            val segment = View(requireContext())
            val params = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f).apply {
                if (index > 0) {
                    marginStart = gapPx
                }
            }
            segment.layoutParams = params
            val bgRes = if (summaries.isEmpty()) {
                R.drawable.bg_bento_bar_hero_pending
            } else {
                val summary = summaries[index]
                val isMissed = !summary.isDoneToday &&
                    !summary.habit.createdDate.isAfter(yesterday) &&
                    yesterday !in summary.completedDates
                when {
                    summary.isDoneToday -> R.drawable.bg_bento_bar_hero_done
                    isMissed -> R.drawable.bg_bento_bar_hero_missed
                    else -> R.drawable.bg_bento_bar_hero_pending
                }
            }
            segment.setBackgroundResource(bgRes)
            llBentoHabitsSegments.addView(segment)
        }
    }

    private fun applySafeSystemInsets() {
        val basePadH = dp(16)
        val basePadTop = dp(24)
        val basePadBottom = dp(112)
        val basePillMarginH = dp(16)
        val basePillMarginBottom = dp(16)

        ViewCompat.setOnApplyWindowInsetsListener(dashboardRoot) { _, windowInsets ->
            val bars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars())
            llDashboardContent.setPadding(
                basePadH,
                basePadTop + bars.top,
                basePadH,
                basePadBottom + bars.bottom
            )
            val lp = llFloatingNavPills.layoutParams as FrameLayout.LayoutParams
            lp.setMargins(basePillMarginH, 0, basePillMarginH, basePillMarginBottom + bars.bottom)
            llFloatingNavPills.layoutParams = lp
            windowInsets
        }
    }

    private fun playCelebrateAnimation() {
        val scaleX = ObjectAnimator.ofFloat(cardOverallStreak, View.SCALE_X, 1f, 1.04f, 0.99f, 1f)
        val scaleY = ObjectAnimator.ofFloat(cardOverallStreak, View.SCALE_Y, 1f, 1.04f, 0.99f, 1f)
        AnimatorSet().apply {
            playTogether(scaleX, scaleY)
            duration = 380L
            interpolator = DecelerateInterpolator()
            start()
        }

        viewBentoPulseRing.scaleX = 0.85f
        viewBentoPulseRing.scaleY = 0.85f
        viewBentoPulseRing.alpha = 0.9f
        AnimatorSet().apply {
            playTogether(
                ObjectAnimator.ofFloat(viewBentoPulseRing, View.SCALE_X, 0.85f, 1.55f),
                ObjectAnimator.ofFloat(viewBentoPulseRing, View.SCALE_Y, 0.85f, 1.55f),
                ObjectAnimator.ofFloat(viewBentoPulseRing, View.ALPHA, 0.9f, 0f)
            )
            duration = 600L
            interpolator = DecelerateInterpolator()
            start()
        }
    }

    private fun playBreakShakeAnimation() {
        val offset = dp(6).toFloat()
        ObjectAnimator.ofFloat(
            cardOverallStreak,
            View.TRANSLATION_X,
            0f,
            -offset,
            offset * 0.85f,
            -offset * 0.7f,
            offset * 0.5f,
            -offset * 0.25f,
            0f
        ).apply {
            duration = 440L
            start()
        }
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }

    private class GridSpacingItemDecoration(
        private val spanCount: Int,
        private val spacingPx: Int
    ) : RecyclerView.ItemDecoration() {
        override fun getItemOffsets(
            outRect: Rect,
            view: View,
            parent: RecyclerView,
            state: RecyclerView.State
        ) {
            val position = parent.getChildAdapterPosition(view)
            if (position == RecyclerView.NO_POSITION) return
            val column = position % spanCount
            outRect.left = column * spacingPx / spanCount
            outRect.right = spacingPx - (column + 1) * spacingPx / spanCount
            if (position >= spanCount) {
                outRect.top = spacingPx
            }
        }
    }

    companion object {
        private val DATE_HEADER_FORMATTER = DateTimeFormatter.ofPattern("EEE '·' MMM d", Locale.US)
    }
}
