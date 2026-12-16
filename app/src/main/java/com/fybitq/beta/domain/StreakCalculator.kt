package com.fybitq.beta.domain

import java.time.LocalDate

object StreakCalculator {

    fun calculateHabitStreak(
        habit: Habit,
        completedDates: Set<LocalDate>,
        today: LocalDate
    ): Int {
        var cursor = if (today in completedDates) today else today.minusDays(1)
        var streak = 0
        while (!cursor.isBefore(habit.createdDate) && cursor in completedDates) {
            streak++
            cursor = cursor.minusDays(1)
        }
        return streak
    }

    fun calculateOverallStreak(
        habits: List<Habit>,
        completedDatesByHabitId: Map<Long, Set<LocalDate>>,
        today: LocalDate
    ): Int {
        if (habits.isEmpty()) return 0

        fun isDayOverallComplete(day: LocalDate): Boolean {
            val activeOnDay = habits.filter { !it.createdDate.isAfter(day) }
            if (activeOnDay.isEmpty()) return false
            return activeOnDay.all { habit ->
                day in completedDatesByHabitId[habit.id].orEmpty()
            }
        }

        val earliestDate = habits.minOf { it.createdDate }
        var cursor = if (isDayOverallComplete(today)) today else today.minusDays(1)
        var streak = 0
        while (!cursor.isBefore(earliestDate) && isDayOverallComplete(cursor)) {
            streak++
            cursor = cursor.minusDays(1)
        }
        return streak
    }

    fun buildHabitGridCells(
        habit: Habit,
        completedDates: Set<LocalDate>,
        today: LocalDate,
        minWeeks: Int = 16
    ): List<HabitDayCell> {
        val normalizedMinWeeks = minWeeks.coerceAtLeast(1)
        val currentWeekSunday = sundayOfWeek(today)
        val endSaturday = currentWeekSunday.plusDays(6)
        val minStartSunday = currentWeekSunday.minusWeeks((normalizedMinWeeks - 1).toLong())
        val habitStartSunday = sundayOfWeek(habit.createdDate)
        val startSunday = if (habitStartSunday.isBefore(minStartSunday)) {
            habitStartSunday
        } else {
            minStartSunday
        }

        val cells = mutableListOf<HabitDayCell>()
        var cursor = startSunday
        while (!cursor.isAfter(endSaturday)) {
            val status = when {
                cursor.isBefore(habit.createdDate) || cursor.isAfter(today) -> DayStatus.OUT_OF_RANGE
                cursor in completedDates -> DayStatus.DONE
                cursor == today -> DayStatus.TODAY_PENDING
                else -> DayStatus.MISSED
            }
            cells.add(HabitDayCell(date = cursor, status = status))
            cursor = cursor.plusDays(1)
        }
        return cells
    }

    private fun sundayOfWeek(date: LocalDate): LocalDate {
        val daysSinceSunday = (date.dayOfWeek.value % 7).toLong()
        return date.minusDays(daysSinceSunday)
    }
}
