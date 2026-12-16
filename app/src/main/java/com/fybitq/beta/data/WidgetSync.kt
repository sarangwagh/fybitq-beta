package com.fybitq.beta.data

import android.content.Context
import android.content.Intent

interface WidgetSync {
    fun onHabitsChanged()
    fun onTasksChanged()
}

class BroadcastWidgetSync(context: Context) : WidgetSync {
    private val appContext = context.applicationContext

    override fun onHabitsChanged() {
        val intent = Intent(ACTION_HABITS_CHANGED).apply {
            setPackage(appContext.packageName)
        }
        appContext.sendBroadcast(intent)
    }

    override fun onTasksChanged() {
        val intent = Intent(ACTION_TASKS_CHANGED).apply {
            setPackage(appContext.packageName)
        }
        appContext.sendBroadcast(intent)
    }

    companion object {
        const val ACTION_HABITS_CHANGED = "com.fybitq.beta.ACTION_HABITS_CHANGED"
        const val ACTION_TASKS_CHANGED = "com.fybitq.beta.ACTION_TASKS_CHANGED"
    }
}
