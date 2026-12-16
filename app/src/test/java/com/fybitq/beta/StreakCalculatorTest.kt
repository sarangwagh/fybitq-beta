package com.fybitq.beta

import com.fybitq.beta.domain.DayStatus
import com.fybitq.beta.domain.Habit
import com.fybitq.beta.domain.StreakCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class StreakCalculatorTest {

    private val dec16 = LocalDate.of(2026, 12, 16)

    private fun habit(id: Long, name: String, createdDate: LocalDate): Habit {
        return Habit(
            id = id,
            name = name,
            createdDate = createdDate,
            createdAtMillis = 1_000L + id
        )
    }

    @Test
    fun brandNewHabitStartsAtZeroAndIncrementsToOneWhenDoneToday() {
        val h = habit(1L, "Meditate", dec16)

        assertEquals(0, StreakCalculator.calculateHabitStreak(h, emptySet(), dec16))
        assertEquals(1, StreakCalculator.calculateHabitStreak(h, setOf(dec16), dec16))
    }

    @Test
    fun consecutiveCalendarDaysAdvanceStreakAndTodayInProgressPreservesYesterdayStreak() {
        val created = dec16.minusDays(4) // Dec 12
        val h = habit(1L, "Read", created)
        val completedPriorDays = setOf(
            dec16.minusDays(3), // Dec 13
            dec16.minusDays(2), // Dec 14
            dec16.minusDays(1)  // Dec 15
        )

        // Today (Dec 16) not done yet: preserves yesterday's ongoing streak of 3
        assertEquals(3, StreakCalculator.calculateHabitStreak(h, completedPriorDays, dec16))

        // Completing today advances streak to 4
        assertEquals(4, StreakCalculator.calculateHabitStreak(h, completedPriorDays + dec16, dec16))
    }

    @Test
    fun missingSingleCalendarDayResetsHabitStreak() {
        val created = dec16.minusDays(5) // Dec 11
        val h = habit(1L, "Run", created)
        // Completed Dec 11, 12, 13, 14; missed Dec 15 (yesterday)
        val completed = setOf(
            dec16.minusDays(5),
            dec16.minusDays(4),
            dec16.minusDays(3),
            dec16.minusDays(2)
        )

        // Today pending after missing yesterday -> 0
        assertEquals(0, StreakCalculator.calculateHabitStreak(h, completed, dec16))

        // Today completed after missing yesterday -> 1 (fresh streak)
        assertEquals(1, StreakCalculator.calculateHabitStreak(h, completed + dec16, dec16))
    }

    @Test
    fun overallStreakRequiresAllActiveHabitsOnEachCalendarDay() {
        val dec13 = dec16.minusDays(3)
        val dec14 = dec16.minusDays(2)
        val dec15 = dec16.minusDays(1)

        val h1 = habit(1L, "Water", dec13)
        val h2 = habit(2L, "Stretch", dec13)
        val habits = listOf(h1, h2)

        // Both done on Dec 13, 14, 15 -> overall streak 3 while today is pending
        val allDonePrior = mapOf(
            1L to setOf(dec13, dec14, dec15),
            2L to setOf(dec13, dec14, dec15)
        )
        assertEquals(3, StreakCalculator.calculateOverallStreak(habits, allDonePrior, dec16))

        // Completing only h1 today still preserves prior 3, not 4
        val partialToday = mapOf(
            1L to setOf(dec13, dec14, dec15, dec16),
            2L to setOf(dec13, dec14, dec15)
        )
        assertEquals(3, StreakCalculator.calculateOverallStreak(habits, partialToday, dec16))

        // Completing both today increments overall streak to 4
        val allDoneToday = mapOf(
            1L to setOf(dec13, dec14, dec15, dec16),
            2L to setOf(dec13, dec14, dec15, dec16)
        )
        assertEquals(4, StreakCalculator.calculateOverallStreak(habits, allDoneToday, dec16))

        // Missing even 1 active habit on yesterday (Dec 15) resets overall streak to 0
        val missedOneYesterday = mapOf(
            1L to setOf(dec13, dec14, dec15),
            2L to setOf(dec13, dec14) // missed Dec 15
        )
        assertEquals(0, StreakCalculator.calculateOverallStreak(habits, missedOneYesterday, dec16))

        // Missing 1 habit yesterday and completing both today starts fresh at 1
        val missedYesterdayDoneToday = mapOf(
            1L to setOf(dec13, dec14, dec15, dec16),
            2L to setOf(dec13, dec14, dec16)
        )
        assertEquals(1, StreakCalculator.calculateOverallStreak(habits, missedYesterdayDoneToday, dec16))
    }

    @Test
    fun addingNewHabitTodayPreservesPriorOverallStreakAndDeletingHabitRecalculatesCleanly() {
        val dec14 = dec16.minusDays(2)
        val dec15 = dec16.minusDays(1)
        val h1 = habit(1L, "Walk", dec14)
        val h2AddedToday = habit(2L, "Journal", dec16)

        val logsWithNewHabit = mapOf(
            1L to setOf(dec14, dec15, dec16),
            2L to emptySet<LocalDate>()
        )
        // Yesterday & day before only had h1 active, so prior streak = 2 is preserved even though h2 isn't done today yet
        assertEquals(2, StreakCalculator.calculateOverallStreak(listOf(h1, h2AddedToday), logsWithNewHabit, dec16))

        // Completing h2 today advances overall streak to 3
        val bothDoneToday = mapOf(
            1L to setOf(dec14, dec15, dec16),
            2L to setOf(dec16)
        )
        assertEquals(3, StreakCalculator.calculateOverallStreak(listOf(h1, h2AddedToday), bothDoneToday, dec16))

        // Scenario where h2 had broken yesterday, then deleting h2 recalculates cleanly over h1
        val h2CreatedEarlier = habit(2L, "Journal", dec14)
        val brokenLogs = mapOf(
            1L to setOf(dec14, dec15, dec16),
            2L to setOf(dec14) // missed Dec 15 and Dec 16
        )
        assertEquals(0, StreakCalculator.calculateOverallStreak(listOf(h1, h2CreatedEarlier), brokenLogs, dec16))
        assertEquals(3, StreakCalculator.calculateOverallStreak(listOf(h1), brokenLogs - 2L, dec16))
        assertEquals(0, StreakCalculator.calculateOverallStreak(emptyList(), emptyMap(), dec16))
    }

    @Test
    fun buildHabitGridCellsEmitsExactDoneMissedTodayPendingAndOutOfRangeStatuses() {
        val created = dec16.minusDays(4) // 2026-12-12
        val h = habit(1L, "Code", created)
        val completed = setOf(
            created,              // Dec 12 -> DONE
            dec16.minusDays(2)    // Dec 14 -> DONE
        )

        val cells = StreakCalculator.buildHabitGridCells(
            habit = h,
            completedDates = completed,
            today = dec16,
            minWeeks = 16
        )

        assertEquals(16 * 7, cells.size)
        val byDate = cells.associateBy { it.date }

        // Before createdDate -> OUT_OF_RANGE
        assertEquals(DayStatus.OUT_OF_RANGE, byDate[created.minusDays(1)]?.status)
        // Done dates -> DONE
        assertEquals(DayStatus.DONE, byDate[created]?.status)
        assertEquals(DayStatus.DONE, byDate[dec16.minusDays(2)]?.status)
        // Active past dates without completion -> MISSED
        assertEquals(DayStatus.MISSED, byDate[dec16.minusDays(3)]?.status)
        assertEquals(DayStatus.MISSED, byDate[dec16.minusDays(1)]?.status)
        // Today without completion -> TODAY_PENDING
        assertEquals(DayStatus.TODAY_PENDING, byDate[dec16]?.status)
        // After today in the current week -> OUT_OF_RANGE (Dec 16 2026 is Wednesday; Thu-Sat are after today)
        assertTrue(byDate.containsKey(dec16.plusDays(1)))
        assertEquals(DayStatus.OUT_OF_RANGE, byDate[dec16.plusDays(1)]?.status)
    }
}
