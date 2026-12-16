package com.fybitq.beta.widget

import android.os.Bundle
import android.view.inputmethod.EditorInfo
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.doAfterTextChanged
import com.fybitq.beta.FybitQApp
import com.fybitq.beta.R
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout

class QuickAddTaskActivity : AppCompatActivity() {

    private lateinit var tilTaskTitle: TextInputLayout
    private lateinit var etTaskTitle: TextInputEditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_quick_add_task)

        tilTaskTitle = findViewById(R.id.til_quick_task_title)
        etTaskTitle = findViewById(R.id.et_quick_task_title)
        val btnCancel: MaterialButton = findViewById(R.id.btn_quick_add_cancel)
        val btnSave: MaterialButton = findViewById(R.id.btn_quick_add_save)

        etTaskTitle.doAfterTextChanged {
            if (!it.isNullOrBlank()) {
                tilTaskTitle.error = null
            }
        }

        etTaskTitle.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                saveAndFinish()
                true
            } else {
                false
            }
        }

        btnCancel.setOnClickListener {
            finish()
        }

        btnSave.setOnClickListener {
            saveAndFinish()
        }

        etTaskTitle.requestFocus()
    }

    private fun saveAndFinish() {
        val title = etTaskTitle.text?.toString()?.trim().orEmpty()
        if (title.isEmpty()) {
            tilTaskTitle.error = getString(R.string.error_empty_task_title)
            etTaskTitle.requestFocus()
            return
        }

        val app = application as FybitQApp
        app.container.repository.addTask(title)
        WidgetUpdater.updateTaskerWidgets(this)
        finish()
    }
}
