package com.fybitq.beta.widget

import android.content.Context
import android.content.Intent
import android.os.Binder
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import androidx.core.content.ContextCompat
import com.fybitq.beta.FybitQApp
import com.fybitq.beta.R
import com.fybitq.beta.domain.HabitSummary

class HabitWidgetService : RemoteViewsService() {

    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory {
        return HabitRemoteViewsFactory(applicationContext)
    }
}

private class HabitRemoteViewsFactory(
    private val context: Context
) : RemoteViewsService.RemoteViewsFactory {

    private var items: List<HabitSummary> = emptyList()

    override fun onCreate() {
        loadItems()
    }

    override fun onDataSetChanged() {
        loadItems()
    }

    override fun onDestroy() {
        items = emptyList()
    }

    override fun getCount(): Int = items.size

    override fun getViewAt(position: Int): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_habit_item)
        val summary = items.getOrNull(position) ?: return views

        views.setTextViewText(R.id.tv_widget_habit_name, summary.habit.name)
        views.setTextViewText(R.id.tv_widget_habit_streak, "${summary.currentStreak}d")

        if (summary.isDoneToday) {
            views.setInt(
                R.id.widget_habit_item_root,
                "setBackgroundResource",
                R.drawable.bg_widget_habit_done
            )
            views.setTextViewText(R.id.tv_widget_habit_status, context.getString(R.string.done))
            views.setInt(
                R.id.tv_widget_habit_status,
                "setBackgroundResource",
                R.drawable.bg_bento_badge_tertiary_container
            )
            views.setTextColor(
                R.id.tv_widget_habit_status,
                ContextCompat.getColor(context, R.color.sanctuary_on_tertiary_container)
            )
        } else {
            views.setInt(
                R.id.widget_habit_item_root,
                "setBackgroundResource",
                R.drawable.bg_widget_habit_pending
            )
            views.setTextViewText(R.id.tv_widget_habit_status, context.getString(R.string.mark_done))
            views.setInt(
                R.id.tv_widget_habit_status,
                "setBackgroundResource",
                R.drawable.bg_bento_pill_mark
            )
            views.setTextColor(
                R.id.tv_widget_habit_status,
                ContextCompat.getColor(context, R.color.sanctuary_on_surface)
            )
        }

        val fillInIntent = Intent().apply {
            putExtra(HabitAppWidgetProvider.EXTRA_HABIT_ID, summary.habit.id)
        }
        views.setOnClickFillInIntent(R.id.widget_habit_item_root, fillInIntent)

        return views
    }

    override fun getLoadingView(): RemoteViews? = null

    override fun getViewTypeCount(): Int = 1

    override fun getItemId(position: Int): Long {
        return items.getOrNull(position)?.habit?.id ?: position.toLong()
    }

    override fun hasStableIds(): Boolean = true

    private fun loadItems() {
        val identityToken = Binder.clearCallingIdentity()
        try {
            val app = context.applicationContext as FybitQApp
            items = app.container.repository.getHabitSummaries()
        } finally {
            Binder.restoreCallingIdentity(identityToken)
        }
    }
}
