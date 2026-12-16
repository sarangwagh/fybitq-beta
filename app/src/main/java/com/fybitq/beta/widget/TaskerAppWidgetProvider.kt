package com.fybitq.beta.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import com.fybitq.beta.FybitQApp
import com.fybitq.beta.data.BroadcastWidgetSync

class TaskerAppWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        WidgetUpdater.updateTaskerWidgets(context, appWidgetIds)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_WIDGET_MARK_TASK_DONE -> {
                val taskId = intent.getLongExtra(EXTRA_TASK_ID, -1L)
                if (taskId > 0L) {
                    val app = context.applicationContext as FybitQApp
                    app.container.repository.markTaskDone(taskId)
                    WidgetUpdater.updateTaskerWidgets(context)
                }
            }
            BroadcastWidgetSync.ACTION_TASKS_CHANGED -> {
                WidgetUpdater.updateTaskerWidgets(context)
            }
        }
    }

    companion object {
        const val ACTION_WIDGET_MARK_TASK_DONE = "com.fybitq.beta.ACTION_WIDGET_MARK_TASK_DONE"
        const val EXTRA_TASK_ID = "extra_task_id"
    }
}
