package com.fybitq.beta.data

import com.fybitq.beta.domain.DashboardSnapshot
import com.fybitq.beta.domain.Habit
import com.fybitq.beta.domain.HabitSummary
import com.fybitq.beta.domain.TaskItem

interface FybitQRepository {
    fun getDashboardSnapshot(): DashboardSnapshot
    fun getHabitSummaries(): List<HabitSummary>
    fun getHabitDetail(habitId: Long): HabitSummary?
    fun addHabit(name: String): Habit
    fun markHabitDoneToday(habitId: Long): HabitSummary?
    fun toggleHabitToday(habitId: Long): HabitSummary?
    fun deleteHabit(habitId: Long): Boolean

    fun getPendingTasks(): List<TaskItem>
    fun getCompletedTasks(): List<TaskItem>
    fun addTask(title: String): TaskItem
    fun setTaskCompleted(taskId: Long, completed: Boolean): TaskItem?
    fun markTaskDone(taskId: Long): TaskItem?

    fun addChangeListener(listener: () -> Unit)
    fun removeChangeListener(listener: () -> Unit)
}
