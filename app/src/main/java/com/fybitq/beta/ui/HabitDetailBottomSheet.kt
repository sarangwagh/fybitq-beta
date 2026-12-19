package com.fybitq.beta.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.HorizontalScrollView
import android.widget.ImageButton
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.fybitq.beta.FybitQApp
import com.fybitq.beta.R
import com.fybitq.beta.domain.DayStatus
import com.fybitq.beta.domain.StreakCalculator
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import kotlin.math.ceil

class HabitDetailBottomSheet : BottomSheetDialogFragment() {

    private var habitId: Long = -1L

    override fun getTheme(): Int = R.style.Theme_FybitQ_BottomSheetDialog

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        habitId = arguments?.getLong(ARG_HABIT_ID, -1L) ?: -1L
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return inflater.inflate(R.layout.bottom_sheet_habit_detail, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val basePad = (24f * resources.displayMetrics.density).toInt()
        ViewCompat.setOnApplyWindowInsetsListener(view) { target, windowInsets ->
            val bottomInset = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars()).bottom
            target.setPadding(basePad, basePad, basePad, basePad + bottomInset)
            windowInsets
        }

        val tvHabitName: TextView = view.findViewById(R.id.tv_detail_habit_name)
        val tvHabitStreak: TextView = view.findViewById(R.id.tv_detail_habit_streak)
        val tvActivityLabel: TextView = view.findViewById(R.id.tv_activity_grid_label)
        val btnDeleteHabit: ImageButton = view.findViewById(R.id.btn_delete_habit)
        val btnClose: ImageButton = view.findViewById(R.id.btn_close_habit_detail)
        val hsvActivityGrid: HorizontalScrollView = view.findViewById(R.id.hsv_activity_grid)
        val activityGrid: HabitActivityGridView = view.findViewById(R.id.activity_grid)
        val tvGridSelectedDate: TextView = view.findViewById(R.id.tv_grid_selected_date)

        val container = (requireActivity().application as FybitQApp).container
        val summary = container.repository.getHabitDetail(habitId)
        if (summary == null) {
            dismissAllowingStateLoss()
            return
        }

        tvHabitName.text = summary.habit.name
        tvHabitStreak.text = "${summary.currentStreak} day streak"

        val today = container.dateProvider.today()
        val cells = StreakCalculator.buildHabitGridCells(
            habit = summary.habit,
            completedDates = summary.completedDates,
            today = today,
            minWeeks = 12
        )
        val weeks = ceil(cells.size / 7.0).toInt().coerceAtLeast(12)
        tvActivityLabel.text = "Activity (Last $weeks Weeks)"
        activityGrid.setGridCells(cells)

        val doneCount = cells.count { it.status == DayStatus.DONE }
        val missedCount = cells.count { it.status == DayStatus.MISSED }
        tvGridSelectedDate.text = "Done: $doneCount \u2022 Missed: $missedCount"

        activityGrid.onCellSelectedListener = { cell ->
            val statusText = HabitActivityGridView.statusLabel(cell.status)
            tvGridSelectedDate.text = "${cell.date} \u2022 $statusText"
        }

        hsvActivityGrid.post {
            hsvActivityGrid.fullScroll(View.FOCUS_RIGHT)
        }

        btnClose.setOnClickListener {
            dismissAllowingStateLoss()
        }

        btnDeleteHabit.setOnClickListener {
            (requireActivity().application as FybitQApp).container.repository.deleteHabit(habitId)
            dismiss()
        }
    }

    override fun onStart() {
        super.onStart()
        val sheet = dialog?.findViewById<View>(com.google.android.material.R.id.design_bottom_sheet)
        sheet?.setBackgroundResource(android.R.color.transparent)
        (dialog as? BottomSheetDialog)?.behavior?.apply {
            skipCollapsed = true
            state = BottomSheetBehavior.STATE_EXPANDED
        }
    }

    companion object {
        const val TAG = "HabitDetailBottomSheet"
        private const val ARG_HABIT_ID = "arg_habit_id"

        fun newInstance(habitId: Long): HabitDetailBottomSheet {
            return HabitDetailBottomSheet().apply {
                arguments = Bundle().apply {
                    putLong(ARG_HABIT_ID, habitId)
                }
            }
        }
    }
}
