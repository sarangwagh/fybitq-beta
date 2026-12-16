package com.fybitq.beta

import com.fybitq.beta.data.WidgetSync
import com.fybitq.beta.domain.DateProvider
import java.time.LocalDate

class MutableDateProvider(
    private var currentDate: LocalDate = LocalDate.of(2026, 12, 16),
    private var currentMillis: Long = 1_797_400_000_000L
) : DateProvider {

    override fun today(): LocalDate = currentDate

    override fun nowMillis(): Long = currentMillis

    fun setDate(date: LocalDate, millis: Long = currentMillis + 86_400_000L) {
        currentDate = date
        currentMillis = millis
    }

    fun advanceDays(days: Long) {
        currentDate = currentDate.plusDays(days)
        currentMillis += days * 86_400_000L
    }
}

class RecordingWidgetSync : WidgetSync {
    var habitsChangedCount: Int = 0
        private set
    var tasksChangedCount: Int = 0
        private set

    override fun onHabitsChanged() {
        habitsChangedCount++
    }

    override fun onTasksChanged() {
        tasksChangedCount++
    }
}
