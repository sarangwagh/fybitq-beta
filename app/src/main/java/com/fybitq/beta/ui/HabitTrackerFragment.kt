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

class HabitTrackerFragment : Fragment(R.layout.fragment_habit_tracker) {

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

    private fun currentRepository(): FybitQRepository {
        return (requireActivity().application as FybitQApp).container.repository
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        btnAddHabit = view.findViewById(R.id.btn_add_habit)
        tvHabitsEmpty = view.findViewById(R.id.tv_habits_empty)
        rvHabits = view.findViewById(R.id.rv_habits)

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
        val summaries = currentRepository().getHabitSummaries()
        habitAdapter.submitList(summaries)
        if (summaries.isEmpty()) {
            tvHabitsEmpty.visibility = View.VISIBLE
            rvHabits.visibility = View.GONE
        } else {
            tvHabitsEmpty.visibility = View.GONE
            rvHabits.visibility = View.VISIBLE
        }
    }
}
