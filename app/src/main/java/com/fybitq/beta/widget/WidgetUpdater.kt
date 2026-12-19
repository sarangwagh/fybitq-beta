package com.fybitq.beta.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import com.fybitq.beta.FybitQApp
import com.fybitq.beta.R

object WidgetUpdater {

    private const val MAIN_ACTIVITY_CLASS = "com.fybitq.beta.ui.MainActivity"
    private const val REQUEST_CODE_OPEN_APP_HABITS = 1001
    private const val REQUEST_CODE_OPEN_APP_TASKS = 1002
    private const val REQUEST_CODE_QUICK_ADD = 1003

    fun updateAllWidgets(context: Context) {
        updateHabitWidgets(context)
        updateTaskerWidgets(context)
    }

    fun updateHabitWidgets(context: Context, targetWidgetIds: IntArray? = null) {
        val appWidgetManager = AppWidgetManager.getInstance(context)
        val widgetIds = targetWidgetIds ?: appWidgetManager.getAppWidgetIds(
            ComponentName(context, HabitAppWidgetProvider::class.java)
        )
        if (widgetIds.isEmpty()) return

        val app = context.applicationContext as FybitQApp
        val snapshot = app.container.repository.getDashboardSnapshot()

        for (appWidgetId in widgetIds) {
            val views = RemoteViews(context.packageName, R.layout.widget_habits)
            views.setTextViewText(R.id.tv_widget_overall_streak, "${snapshot.overallStreak}d")
            if (snapshot.areAllActiveHabitsDoneToday) {
                views.setInt(
                    R.id.tv_widget_overall_streak,
                    "setBackgroundResource",
                    R.drawable.bg_bento_badge_tertiary_container
                )
                views.setTextColor(
                    R.id.tv_widget_overall_streak,
                    ContextCompat.getColor(context, R.color.sanctuary_on_tertiary_container)
                )
            } else {
                views.setInt(
                    R.id.tv_widget_overall_streak,
                    "setBackgroundResource",
                    R.drawable.bg_bento_beta_badge
                )
                views.setTextColor(
                    R.id.tv_widget_overall_streak,
                    ContextCompat.getColor(context, R.color.sanctuary_on_secondary_container)
                )
            }

            val serviceIntent = Intent(context, HabitWidgetService::class.java).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                data = Uri.parse(toUri(Intent.URI_INTENT_SCHEME))
            }
            @Suppress("DEPRECATION")
            views.setRemoteAdapter(R.id.widget_habit_list, serviceIntent)
            views.setEmptyView(R.id.widget_habit_list, R.id.tv_widget_habits_empty)

            val itemTemplateIntent = Intent(context, HabitAppWidgetProvider::class.java).apply {
                action = HabitAppWidgetProvider.ACTION_WIDGET_MARK_HABIT_DONE
                setPackage(context.packageName)
            }
            val itemTemplatePendingIntent = PendingIntent.getBroadcast(
                context,
                appWidgetId,
                itemTemplateIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            )
            views.setPendingIntentTemplate(R.id.widget_habit_list, itemTemplatePendingIntent)

            val openAppIntent = Intent().apply {
                setClassName(context.packageName, MAIN_ACTIVITY_CLASS)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openAppPendingIntent = PendingIntent.getActivity(
                context,
                REQUEST_CODE_OPEN_APP_HABITS,
                openAppIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_habits_header, openAppPendingIntent)

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }

        @Suppress("DEPRECATION")
        appWidgetManager.notifyAppWidgetViewDataChanged(widgetIds, R.id.widget_habit_list)
    }

    fun updateTaskerWidgets(context: Context, targetWidgetIds: IntArray? = null) {
        val appWidgetManager = AppWidgetManager.getInstance(context)
        val widgetIds = targetWidgetIds ?: appWidgetManager.getAppWidgetIds(
            ComponentName(context, TaskerAppWidgetProvider::class.java)
        )
        if (widgetIds.isEmpty()) return

        val app = context.applicationContext as FybitQApp
        val pendingCount = app.container.repository.getPendingTasks().size

        for (appWidgetId in widgetIds) {
            val views = RemoteViews(context.packageName, R.layout.widget_tasks)
            views.setTextViewText(R.id.tv_widget_tasks_count, "$pendingCount left")

            val serviceIntent = Intent(context, TaskerWidgetService::class.java).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                data = Uri.parse(toUri(Intent.URI_INTENT_SCHEME))
            }
            @Suppress("DEPRECATION")
            views.setRemoteAdapter(R.id.widget_task_list, serviceIntent)
            views.setEmptyView(R.id.widget_task_list, R.id.tv_widget_tasks_empty)

            val itemTemplateIntent = Intent(context, TaskerAppWidgetProvider::class.java).apply {
                action = TaskerAppWidgetProvider.ACTION_WIDGET_MARK_TASK_DONE
                setPackage(context.packageName)
            }
            val itemTemplatePendingIntent = PendingIntent.getBroadcast(
                context,
                appWidgetId,
                itemTemplateIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            )
            views.setPendingIntentTemplate(R.id.widget_task_list, itemTemplatePendingIntent)

            val quickAddIntent = Intent(context, QuickAddTaskActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK
            }
            val quickAddPendingIntent = PendingIntent.getActivity(
                context,
                REQUEST_CODE_QUICK_ADD,
                quickAddIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.btn_widget_add_task, quickAddPendingIntent)
            views.setOnClickPendingIntent(R.id.ll_widget_quick_add_box, quickAddPendingIntent)

            val openAppIntent = Intent().apply {
                setClassName(context.packageName, MAIN_ACTIVITY_CLASS)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openAppPendingIntent = PendingIntent.getActivity(
                context,
                REQUEST_CODE_OPEN_APP_TASKS,
                openAppIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.tv_widget_tasks_title, openAppPendingIntent)

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }

        @Suppress("DEPRECATION")
        appWidgetManager.notifyAppWidgetViewDataChanged(widgetIds, R.id.widget_task_list)
    }
}
