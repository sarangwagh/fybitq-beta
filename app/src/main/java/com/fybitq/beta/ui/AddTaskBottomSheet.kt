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

class AddTaskBottomSheet : BottomSheetDialogFragment() {

    private lateinit var tilTaskTitle: TextInputLayout
    private lateinit var etTaskTitle: TextInputEditText
    private lateinit var btnSaveTask: MaterialButton

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return inflater.inflate(R.layout.bottom_sheet_add_task, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        tilTaskTitle = view.findViewById(R.id.til_task_title)
        etTaskTitle = view.findViewById(R.id.et_task_title)
        btnSaveTask = view.findViewById(R.id.btn_save_task)

        btnSaveTask.setOnClickListener {
            submitTask()
        }

        etTaskTitle.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                submitTask()
                true
            } else {
                false
            }
        }
    }

    private fun submitTask() {
        val title = etTaskTitle.text?.toString().orEmpty().trim()
        if (title.isEmpty()) {
            tilTaskTitle.error = getString(R.string.error_empty_task_title)
            return
        }
        tilTaskTitle.error = null
        val repo = (requireActivity().application as FybitQApp).container.repository
        repo.addTask(title)
        dismiss()
    }

    companion object {
        const val TAG = "AddTaskBottomSheet"
    }
}
