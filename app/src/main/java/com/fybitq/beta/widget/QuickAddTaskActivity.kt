package com.fybitq.beta.widget

import android.os.Bundle
import android.view.KeyEvent
import android.view.inputmethod.EditorInfo
import android.widget.ImageButton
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
    private lateinit var btnSave: MaterialButton
    private var isSubmitted = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_quick_add_task)

        tilTaskTitle = findViewById(R.id.til_quick_task_title)
        etTaskTitle = findViewById(R.id.et_quick_task_title)
        val btnClose: ImageButton = findViewById(R.id.btn_quick_add_close)
        val btnCancel: MaterialButton = findViewById(R.id.btn_quick_add_cancel)
        btnSave = findViewById(R.id.btn_quick_add_save)

        etTaskTitle.doAfterTextChanged {
            if (!it.isNullOrBlank()) {
                tilTaskTitle.error = null
            }
        }

        etTaskTitle.setOnEditorActionListener { _, actionId, event ->
            if (event?.keyCode == KeyEvent.KEYCODE_ENTER && event.action == KeyEvent.ACTION_DOWN) {
                return@setOnEditorActionListener true
            }
            if (actionId == EditorInfo.IME_ACTION_DONE ||
                (event?.keyCode == KeyEvent.KEYCODE_ENTER && event.action == KeyEvent.ACTION_UP)
            ) {
                saveAndFinish()
                true
            } else {
                false
            }
        }

        btnClose.setOnClickListener {
            finish()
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
        if (isSubmitted || isFinishing) return

        val title = etTaskTitle.text?.toString()?.trim().orEmpty()
        if (title.isEmpty()) {
            tilTaskTitle.error = getString(R.string.error_empty_task_title)
            etTaskTitle.requestFocus()
            return
        }

        isSubmitted = true
        btnSave.isEnabled = false

        val app = application as FybitQApp
        app.container.repository.addTask(title)
        WidgetUpdater.updateTaskerWidgets(this)
        finish()
    }
}
