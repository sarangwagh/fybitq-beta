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
import com.fybitq.beta.domain.HabitSummary
import com.google.android.material.button.MaterialButton
import java.time.format.DateTimeFormatter
import java.util.Locale

class HabitTrackerFragment : Fragment(R.layout.fragment_habit_tracker) {

    private lateinit var habitTrackerRoot: View
    private lateinit var llContent: LinearLayout
    private lateinit var llFloatingPills: LinearLayout
    private lateinit var tvDate: TextView
    private lateinit var flLogoCircle: FrameLayout

    private lateinit var tvHeroBadge: TextView
    private lateinit var tvHeroStreakCount: TextView
    private lateinit var tvHeroDoneRatio: TextView
    private lateinit var llHeroSegments: LinearLayout
    private lateinit var tvCountBadge: TextView

    private lateinit var pillDashboard: View
    private lateinit var btnAddHabit: MaterialButton
    private lateinit var tvHabitsEmpty: TextView
    private lateinit var rvHabits: RecyclerView
    private lateinit var habitAdapter: HabitAdapter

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

        habitTrackerRoot = view.findViewById(R.id.habit_tracker_root)
        llContent = view.findViewById(R.id.ll_habit_tracker_content)
        llFloatingPills = view.findViewById(R.id.ll_habit_floating_pills)
        tvDate = view.findViewById(R.id.tv_habit_tracker_date)
        flLogoCircle = view.findViewById(R.id.fl_habit_tracker_logo_circle)

        tvHeroBadge = view.findViewById(R.id.tv_habit_hero_badge)
        tvHeroStreakCount = view.findViewById(R.id.tv_habit_hero_streak_count)
        tvHeroDoneRatio = view.findViewById(R.id.tv_habit_hero_done_ratio)
        llHeroSegments = view.findViewById(R.id.ll_habit_hero_segments)
        tvCountBadge = view.findViewById(R.id.tv_habits_count_badge)

        pillDashboard = view.findViewById(R.id.pill_habit_dashboard)
        btnAddHabit = view.findViewById(R.id.btn_add_habit)
        tvHabitsEmpty = view.findViewById(R.id.tv_habits_empty)
        rvHabits = view.findViewById(R.id.rv_habits)

        flLogoCircle.clipToOutline = true
        flLogoCircle.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(target: View, outline: Outline) {
                outline.setOval(0, 0, target.width, target.height)
            }
        }

        applySafeSystemInsets()

        pillDashboard.setOnClickListener {
            (activity as? MainActivity)?.navigateToTab(R.id.nav_dashboard)
        }

        btnAddHabit.setOnClickListener {
            if (childFragmentManager.findFragmentByTag(AddHabitBottomSheet.TAG) == null) {
                AddHabitBottomSheet().show(childFragmentManager, AddHabitBottomSheet.TAG)
            }
        }

        habitAdapter = HabitAdapter(
            onHabitClick = { summary ->
                if (childFragmentManager.findFragmentByTag(HabitDetailBottomSheet.TAG) == null) {
                    HabitDetailBottomSheet.newInstance(summary.habit.id)
                        .show(childFragmentManager, HabitDetailBottomSheet.TAG)
                }
            },
            onToggleDoneToday = { summary ->
                currentRepository().toggleHabitToday(summary.habit.id)
            }
        )

        rvHabits.layoutManager = LinearLayoutManager(requireContext())
        rvHabits.adapter = habitAdapter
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
        val snapshot = container.repository.getDashboardSnapshot()
        val summaries = snapshot.habitSummaries

        val datePart = DATE_FORMATTER.format(today).uppercase(Locale.US)
        tvDate.text = "${getString(R.string.habits_kicker_prefix)} \u00b7 $datePart"

        tvHeroStreakCount.text = snapshot.overallStreak.toString()
        tvHeroBadge.setText(
            if (snapshot.areAllActiveHabitsDoneToday) {
                R.string.dashboard_streak_locked_in
            } else {
                R.string.dashboard_streak_active
            }
        )

        val doneCount = summaries.count { it.isDoneToday }
        tvHeroDoneRatio.text = "$doneCount/${summaries.size}"
        tvCountBadge.text = "${summaries.size} active"
        renderHeroSegments(summaries)

        habitAdapter.submitList(summaries)
        if (summaries.isEmpty()) {
            tvHabitsEmpty.visibility = View.VISIBLE
            rvHabits.visibility = View.GONE
        } else {
            tvHabitsEmpty.visibility = View.GONE
            rvHabits.visibility = View.VISIBLE
        }
    }

    private fun renderHeroSegments(summaries: List<HabitSummary>) {
        llHeroSegments.removeAllViews()
        val gapPx = dp(4)
        if (summaries.isEmpty()) {
            val segment = View(requireContext())
            segment.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
            segment.setBackgroundResource(R.drawable.bg_bento_bar_hero_pending)
            llHeroSegments.addView(segment)
            return
        }

        for (index in summaries.indices) {
            val segment = View(requireContext())
            val params = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f).apply {
                if (index > 0) {
                    marginStart = gapPx
                }
            }
            segment.layoutParams = params
            val bgRes = if (summaries[index].isDoneToday) {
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

        ViewCompat.setOnApplyWindowInsetsListener(habitTrackerRoot) { _, windowInsets ->
            val bars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars())
            llContent.setPadding(
                basePadH,
                basePadTop + bars.top,
                basePadH,
                basePadBottom + bars.bottom
            )
            val lp = llFloatingPills.layoutParams as FrameLayout.LayoutParams
            lp.setMargins(basePillMarginH, 0, basePillMarginH, basePillMarginBottom + bars.bottom)
            llFloatingPills.layoutParams = lp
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
