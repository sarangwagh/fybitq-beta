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

class AddTaskBottomSheet : BottomSheetDialogFragment() {

    private lateinit var tilTaskTitle: TextInputLayout
    private lateinit var etTaskTitle: TextInputEditText
    private lateinit var btnSaveTask: MaterialButton
    private var isSubmitted: Boolean = false

    override fun getTheme(): Int = R.style.Theme_FybitQ_BottomSheetDialog

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return inflater.inflate(R.layout.bottom_sheet_add_task, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        isSubmitted = false
        tilTaskTitle = view.findViewById(R.id.til_task_title)
        etTaskTitle = view.findViewById(R.id.et_task_title)
        btnSaveTask = view.findViewById(R.id.btn_save_task)

        val basePad = (24f * resources.displayMetrics.density).toInt()
        ViewCompat.setOnApplyWindowInsetsListener(view) { target, windowInsets ->
            val bottomInset = windowInsets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime()
            ).bottom
            target.setPadding(basePad, basePad, basePad, basePad + bottomInset)
            windowInsets
        }

        view.findViewById<ImageButton>(R.id.btn_close_add_task).setOnClickListener {
            dismissAllowingStateLoss()
        }

        etTaskTitle.doAfterTextChanged {
            if (!it.isNullOrBlank()) {
                tilTaskTitle.error = null
            }
        }

        btnSaveTask.setOnClickListener {
            submitTask()
        }

        etTaskTitle.setOnEditorActionListener { _, actionId, event ->
            when {
                actionId == EditorInfo.IME_ACTION_DONE -> {
                    submitTask()
                    true
                }
                event?.keyCode == KeyEvent.KEYCODE_ENTER -> {
                    if (event.action == KeyEvent.ACTION_UP) {
                        submitTask()
                    }
                    true
                }
                else -> false
            }
        }

        etTaskTitle.requestFocus()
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

    private fun submitTask() {
        if (isSubmitted) return
        val title = etTaskTitle.text?.toString().orEmpty().trim()
        if (title.isEmpty()) {
            tilTaskTitle.error = getString(R.string.error_empty_task_title)
            return
        }
        isSubmitted = true
        btnSaveTask.isEnabled = false
        tilTaskTitle.error = null
        val repo = (requireActivity().application as FybitQApp).container.repository
        repo.addTask(title)
        dismissAllowingStateLoss()
    }

    companion object {
        const val TAG = "AddTaskBottomSheet"
    }
}
