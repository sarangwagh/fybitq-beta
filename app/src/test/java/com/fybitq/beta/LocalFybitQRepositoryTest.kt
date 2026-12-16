package com.fybitq.beta

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.fybitq.beta.data.FybitQDbHelper
import com.fybitq.beta.data.LocalFybitQRepository
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = FybitQApp::class)
class LocalFybitQRepositoryTest {

    private lateinit var context: Context
    private lateinit var dateProvider: MutableDateProvider
    private lateinit var widgetSync: RecordingWidgetSync
    private lateinit var dbHelper: FybitQDbHelper
    private lateinit var repository: LocalFybitQRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase(FybitQDbHelper.DATABASE_NAME)
        dateProvider = MutableDateProvider(LocalDate.of(2026, 12, 16))
        widgetSync = RecordingWidgetSync()
        dbHelper = FybitQDbHelper(context)
        repository = LocalFybitQRepository(dbHelper, dateProvider, widgetSync)
    }

    @After
    fun tearDown() {
        dbHelper.close()
        context.deleteDatabase(FybitQDbHelper.DATABASE_NAME)
    }

    @Test
    fun persistsHabitsLogsAndTasksAcrossClosingAndReopeningDatabase() {
        val habit = repository.addHabit("Morning Walk")
        repository.markHabitDoneToday(habit.id)
        val task = repository.addTask("Pack gym bag")

        dbHelper.close()

        val reopenedHelper = FybitQDbHelper(context)
        val reopenedRepo = LocalFybitQRepository(reopenedHelper, dateProvider, widgetSync)
        try {
            val snapshot = reopenedRepo.getDashboardSnapshot()
            assertEquals(1, snapshot.overallStreak)
            assertTrue(snapshot.areAllActiveHabitsDoneToday)
            assertEquals(1, snapshot.habitSummaries.size)
            assertEquals("Morning Walk", snapshot.habitSummaries.first().habit.name)
            assertTrue(snapshot.habitSummaries.first().isDoneToday)
            assertEquals(1, snapshot.habitSummaries.first().currentStreak)

            assertEquals(1, snapshot.pendingTasks.size)
            assertEquals(task.id, snapshot.pendingTasks.first().id)
            assertEquals("Pack gym bag", snapshot.pendingTasks.first().title)
        } finally {
            reopenedHelper.close()
        }
    }

    @Test
    fun trimsWhitespaceAndRejectsBlankHabitAndTaskInputs() {
        val habitError = runCatching { repository.addHabit("   ") }.exceptionOrNull()
        assertTrue(habitError is IllegalArgumentException)

        val taskError = runCatching { repository.addTask("") }.exceptionOrNull()
        assertTrue(taskError is IllegalArgumentException)

        val blankTaskError = runCatching { repository.addTask("\t \n ") }.exceptionOrNull()
        assertTrue(blankTaskError is IllegalArgumentException)

        val trimmedHabit = repository.addHabit("  Read  ")
        val trimmedTask = repository.addTask("  Buy groceries  ")

        assertEquals("Read", trimmedHabit.name)
        assertEquals("Buy groceries", trimmedTask.title)
        assertEquals("Read", repository.getHabitDetail(trimmedHabit.id)?.habit?.name)
        assertEquals("Buy groceries", repository.getPendingTasks().single().title)
    }

    @Test
    fun toggleHabitTodayUnmarksAndLeavesNoCompletedLogRow() {
        val habit = repository.addHabit("Hydrate")

        val marked = repository.toggleHabitToday(habit.id)
        assertNotNull(marked)
        assertTrue(marked!!.isDoneToday)
        assertEquals(1, marked.currentStreak)

        val unmarked = repository.toggleHabitToday(habit.id)
        assertNotNull(unmarked)
        assertFalse(unmarked!!.isDoneToday)
        assertEquals(0, unmarked.currentStreak)

        val db = dbHelper.readableDatabase
        db.rawQuery(
            "SELECT COUNT(*) FROM ${FybitQDbHelper.TABLE_HABIT_LOGS} WHERE ${FybitQDbHelper.COL_HABIT_ID} = ? AND ${FybitQDbHelper.COL_COMPLETED} = 1",
            arrayOf(habit.id.toString())
        ).use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals(0, cursor.getInt(0))
        }
    }

    @Test
    fun deleteHabitRemovesHabitRowAndAllHabitLogsWithZeroOrphans() {
        val habitA = repository.addHabit("Read")
        val habitB = repository.addHabit("Run")

        repository.markHabitDoneToday(habitA.id)
        repository.markHabitDoneToday(habitB.id)
        dateProvider.advanceDays(1)
        repository.markHabitDoneToday(habitA.id)
        repository.markHabitDoneToday(habitB.id)

        assertTrue(repository.deleteHabit(habitA.id))
        assertNull(repository.getHabitDetail(habitA.id))

        val db = dbHelper.readableDatabase
        db.rawQuery(
            "SELECT COUNT(*) FROM ${FybitQDbHelper.TABLE_HABITS} WHERE ${FybitQDbHelper.COL_ID} = ?",
            arrayOf(habitA.id.toString())
        ).use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals(0, cursor.getInt(0))
        }

        db.rawQuery(
            "SELECT COUNT(*) FROM ${FybitQDbHelper.TABLE_HABIT_LOGS} WHERE ${FybitQDbHelper.COL_HABIT_ID} = ?",
            arrayOf(habitA.id.toString())
        ).use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals(0, cursor.getInt(0))
        }

        // Remaining habit and its logs remain intact
        val remaining = repository.getHabitSummaries()
        assertEquals(1, remaining.size)
        assertEquals(habitB.id, remaining.single().habit.id)
        assertEquals(2, remaining.single().currentStreak)
    }

    @Test
    fun setTaskCompletedMovesTasksBetweenPendingAndCompletedLists() {
        val task = repository.addTask("Write tests")
        assertEquals(listOf(task.id), repository.getPendingTasks().map { it.id })
        assertTrue(repository.getCompletedTasks().isEmpty())

        val completed = repository.setTaskCompleted(task.id, true)
        assertNotNull(completed)
        assertTrue(completed!!.isCompleted)
        assertNotNull(completed.completedAtMillis)
        assertTrue(repository.getPendingTasks().isEmpty())
        assertEquals(listOf(task.id), repository.getCompletedTasks().map { it.id })

        val reopened = repository.setTaskCompleted(task.id, false)
        assertNotNull(reopened)
        assertFalse(reopened!!.isCompleted)
        assertNull(reopened.completedAtMillis)
        assertEquals(listOf(task.id), repository.getPendingTasks().map { it.id })
        assertTrue(repository.getCompletedTasks().isEmpty())
    }
}
