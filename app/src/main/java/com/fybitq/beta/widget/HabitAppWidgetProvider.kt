package com.fybitq.beta.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import com.fybitq.beta.FybitQApp
import com.fybitq.beta.data.BroadcastWidgetSync

class HabitAppWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        WidgetUpdater.updateHabitWidgets(context, appWidgetIds)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_WIDGET_MARK_HABIT_DONE -> {
                val habitId = intent.getLongExtra(EXTRA_HABIT_ID, -1L)
                if (habitId > 0L) {
                    val app = context.applicationContext as FybitQApp
                    app.container.repository.markHabitDoneToday(habitId)
                    WidgetUpdater.updateHabitWidgets(context)
                }
            }
            BroadcastWidgetSync.ACTION_HABITS_CHANGED -> {
                WidgetUpdater.updateHabitWidgets(context)
            }
        }
    }

    companion object {
        const val ACTION_WIDGET_MARK_HABIT_DONE = "com.fybitq.beta.ACTION_WIDGET_MARK_HABIT_DONE"
        const val EXTRA_HABIT_ID = "extra_habit_id"
    }
}
