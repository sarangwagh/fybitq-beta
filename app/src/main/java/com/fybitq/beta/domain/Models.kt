package com.fybitq.beta.domain

import java.time.LocalDate

data class Habit(
    val id: Long,
    val name: String,
    val createdDate: LocalDate,
    val createdAtMillis: Long
)

data class HabitLog(
    val id: Long,
    val habitId: Long,
    val logDate: LocalDate,
    val completed: Boolean
)

enum class DayStatus {
    OUT_OF_RANGE,
    DONE,
    TODAY_PENDING,
    MISSED
}

data class HabitDayCell(
    val date: LocalDate,
    val status: DayStatus
)

data class HabitSummary(
    val habit: Habit,
    val currentStreak: Int,
    val isDoneToday: Boolean,
    val completedDates: Set<LocalDate>
)

data class TaskItem(
    val id: Long,
    val title: String,
    val isCompleted: Boolean,
    val createdAtMillis: Long,
    val completedAtMillis: Long?
)

data class DashboardSnapshot(
    val overallStreak: Int,
    val areAllActiveHabitsDoneToday: Boolean,
    val habitSummaries: List<HabitSummary>,
    val pendingTasks: List<TaskItem>
)
