package com.fybitq.beta.widget

import android.content.Context
import android.content.Intent
import android.os.Binder
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import com.fybitq.beta.FybitQApp
import com.fybitq.beta.R
import com.fybitq.beta.domain.TaskItem

class TaskerWidgetService : RemoteViewsService() {

    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory {
        return TaskerRemoteViewsFactory(applicationContext)
    }
}

private class TaskerRemoteViewsFactory(
    private val context: Context
) : RemoteViewsService.RemoteViewsFactory {

    private var items: List<TaskItem> = emptyList()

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
        val views = RemoteViews(context.packageName, R.layout.widget_task_item)
        val task = items.getOrNull(position) ?: return views

        views.setTextViewText(R.id.tv_widget_task_title, task.title)
        views.setImageViewResource(R.id.iv_widget_task_checkbox, R.drawable.bg_checkbox_unchecked)

        val fillInIntent = Intent().apply {
            putExtra(TaskerAppWidgetProvider.EXTRA_TASK_ID, task.id)
        }
        views.setOnClickFillInIntent(R.id.widget_task_item_root, fillInIntent)

        return views
    }

    override fun getLoadingView(): RemoteViews? = null

    override fun getViewTypeCount(): Int = 1

    override fun getItemId(position: Int): Long {
        return items.getOrNull(position)?.id ?: position.toLong()
    }

    override fun hasStableIds(): Boolean = true

    private fun loadItems() {
        val identityToken = Binder.clearCallingIdentity()
        try {
            val app = context.applicationContext as FybitQApp
            items = app.container.repository.getPendingTasks()
        } finally {
            Binder.restoreCallingIdentity(identityToken)
        }
    }
}
