package com.fybitq.beta.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import com.fybitq.beta.FybitQApp
import com.fybitq.beta.R
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout

class AddHabitBottomSheet : BottomSheetDialogFragment() {

    private lateinit var tilHabitName: TextInputLayout
    private lateinit var etHabitName: TextInputEditText
    private lateinit var btnSaveHabit: MaterialButton

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return inflater.inflate(R.layout.bottom_sheet_add_habit, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        tilHabitName = view.findViewById(R.id.til_habit_name)
        etHabitName = view.findViewById(R.id.et_habit_name)
        btnSaveHabit = view.findViewById(R.id.btn_save_habit)

        btnSaveHabit.setOnClickListener {
            submitHabit()
        }

        etHabitName.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                submitHabit()
                true
            } else {
                false
            }
        }
    }

    private fun submitHabit() {
        val name = etHabitName.text?.toString().orEmpty().trim()
        if (name.isEmpty()) {
            tilHabitName.error = getString(R.string.error_empty_habit_name)
            return
        }
        tilHabitName.error = null
        val repo = (requireActivity().application as FybitQApp).container.repository
        repo.addHabit(name)
        dismiss()
    }

    companion object {
        const val TAG = "AddHabitBottomSheet"
    }
}
