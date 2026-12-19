package com.fybitq.beta.ui

import android.os.Bundle
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.ImageButton
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.doAfterTextChanged
import com.fybitq.beta.FybitQApp
import com.fybitq.beta.R
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout

class AddHabitBottomSheet : BottomSheetDialogFragment() {

    private lateinit var tilHabitName: TextInputLayout
    private lateinit var etHabitName: TextInputEditText
    private lateinit var btnSaveHabit: MaterialButton
    private var isSubmitted: Boolean = false

    override fun getTheme(): Int = R.style.Theme_FybitQ_BottomSheetDialog

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return inflater.inflate(R.layout.bottom_sheet_add_habit, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        isSubmitted = false
        tilHabitName = view.findViewById(R.id.til_habit_name)
        etHabitName = view.findViewById(R.id.et_habit_name)
        btnSaveHabit = view.findViewById(R.id.btn_save_habit)

        val basePad = (24f * resources.displayMetrics.density).toInt()
        ViewCompat.setOnApplyWindowInsetsListener(view) { target, windowInsets ->
            val bottomInset = windowInsets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime()
            ).bottom
            target.setPadding(basePad, basePad, basePad, basePad + bottomInset)
            windowInsets
        }

        view.findViewById<ImageButton>(R.id.btn_close_add_habit).setOnClickListener {
            dismissAllowingStateLoss()
        }

        etHabitName.doAfterTextChanged {
            if (!it.isNullOrBlank()) {
                tilHabitName.error = null
            }
        }

        btnSaveHabit.setOnClickListener {
            submitHabit()
        }

        etHabitName.setOnEditorActionListener { _, actionId, event ->
            when {
                actionId == EditorInfo.IME_ACTION_DONE -> {
                    submitHabit()
                    true
                }
                event?.keyCode == KeyEvent.KEYCODE_ENTER -> {
                    if (event.action == KeyEvent.ACTION_UP) {
                        submitHabit()
                    }
                    true
                }
                else -> false
            }
        }

        etHabitName.requestFocus()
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

    private fun submitHabit() {
        if (isSubmitted) return
        val name = etHabitName.text?.toString().orEmpty().trim()
        if (name.isEmpty()) {
            tilHabitName.error = getString(R.string.error_empty_habit_name)
            return
        }
        isSubmitted = true
        btnSaveHabit.isEnabled = false
        tilHabitName.error = null
        val repo = (requireActivity().application as FybitQApp).container.repository
        repo.addHabit(name)
        dismissAllowingStateLoss()
    }

    companion object {
        const val TAG = "AddHabitBottomSheet"
    }
}
