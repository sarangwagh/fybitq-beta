package com.fybitq.beta.data

import android.content.ContentValues
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import com.fybitq.beta.domain.DashboardSnapshot
import com.fybitq.beta.domain.DateProvider
import com.fybitq.beta.domain.Habit
import com.fybitq.beta.domain.HabitSummary
import com.fybitq.beta.domain.StreakCalculator
import com.fybitq.beta.domain.TaskItem
import java.time.LocalDate
import java.util.concurrent.CopyOnWriteArraySet

class LocalFybitQRepository(
    private val dbHelper: FybitQDbHelper,
    private val dateProvider: DateProvider,
    private val widgetSync: WidgetSync
) : FybitQRepository {

    private val dbLock = Any()
    private val listeners = CopyOnWriteArraySet<() -> Unit>()

    override fun getDashboardSnapshot(): DashboardSnapshot {
        return synchronized(dbLock) {
            val today = dateProvider.today()
            val db = dbHelper.readableDatabase
            val habits = queryAllHabitsLocked(db)
            val completedByHabitId = queryCompletedDatesByHabitIdLocked(db)
            val summaries = buildSummaries(habits, completedByHabitId, today)
            val overallStreak = StreakCalculator.calculateOverallStreak(
                habits = habits,
                completedDatesByHabitId = completedByHabitId,
                today = today
            )
            val activeToday = habits.filter { !it.createdDate.isAfter(today) }
            val allActiveDoneToday = activeToday.isNotEmpty() && activeToday.all { habit ->
                today in completedByHabitId[habit.id].orEmpty()
            }
            val pendingTasks = queryTasksLocked(db, isCompleted = false)
            DashboardSnapshot(
                overallStreak = overallStreak,
                areAllActiveHabitsDoneToday = allActiveDoneToday,
                habitSummaries = summaries,
                pendingTasks = pendingTasks
            )
        }
    }

    override fun getHabitSummaries(): List<HabitSummary> {
        return synchronized(dbLock) {
            val today = dateProvider.today()
            val db = dbHelper.readableDatabase
            val habits = queryAllHabitsLocked(db)
            val completedByHabitId = queryCompletedDatesByHabitIdLocked(db)
            buildSummaries(habits, completedByHabitId, today)
        }
    }

    override fun getHabitDetail(habitId: Long): HabitSummary? {
        return synchronized(dbLock) {
            val today = dateProvider.today()
            val db = dbHelper.readableDatabase
            val habit = queryHabitByIdLocked(db, habitId) ?: return@synchronized null
            val completedDates = queryCompletedDatesForHabitLocked(db, habitId)
            buildSummary(habit, completedDates, today)
        }
    }

    override fun addHabit(name: String): Habit {
        val trimmed = name.trim()
        require(trimmed.isNotEmpty()) { "Habit name cannot be blank" }

        val habit = synchronized(dbLock) {
            val today = dateProvider.today()
            val nowMillis = dateProvider.nowMillis()
            val db = dbHelper.writableDatabase
            val values = ContentValues().apply {
                put(FybitQDbHelper.COL_HABIT_NAME, trimmed)
                put(FybitQDbHelper.COL_CREATED_DATE, today.toString())
                put(FybitQDbHelper.COL_CREATED_AT_MILLIS, nowMillis)
            }
            val id = db.insertOrThrow(FybitQDbHelper.TABLE_HABITS, null, values)
            Habit(
                id = id,
                name = trimmed,
                createdDate = today,
                createdAtMillis = nowMillis
            )
        }
        notifyHabitsChanged()
        return habit
    }

    override fun markHabitDoneToday(habitId: Long): HabitSummary? {
        var changed = false
        val summary = synchronized(dbLock) {
            val today = dateProvider.today()
            val db = dbHelper.writableDatabase
            val habit = queryHabitByIdLocked(db, habitId) ?: return@synchronized null
            val alreadyDone = isHabitCompletedOnDateLocked(db, habitId, today)
            if (!alreadyDone) {
                upsertHabitCompletedLocked(db, habitId, today)
                changed = true
            }
            val completedDates = queryCompletedDatesForHabitLocked(db, habitId)
            buildSummary(habit, completedDates, today)
        }
        if (changed) {
            notifyHabitsChanged()
        }
        return summary
    }

    override fun toggleHabitToday(habitId: Long): HabitSummary? {
        val summary = synchronized(dbLock) {
            val today = dateProvider.today()
            val db = dbHelper.writableDatabase
            val habit = queryHabitByIdLocked(db, habitId) ?: return@synchronized null
            val alreadyDone = isHabitCompletedOnDateLocked(db, habitId, today)
            if (alreadyDone) {
                db.delete(
                    FybitQDbHelper.TABLE_HABIT_LOGS,
                    "${FybitQDbHelper.COL_HABIT_ID} = ? AND ${FybitQDbHelper.COL_LOG_DATE} = ?",
                    arrayOf(habitId.toString(), today.toString())
                )
            } else {
                upsertHabitCompletedLocked(db, habitId, today)
            }
            val completedDates = queryCompletedDatesForHabitLocked(db, habitId)
            buildSummary(habit, completedDates, today)
        }
        if (summary != null) {
            notifyHabitsChanged()
        }
        return summary
    }

    override fun deleteHabit(habitId: Long): Boolean {
        val deleted = synchronized(dbLock) {
            val db = dbHelper.writableDatabase
            db.beginTransaction()
            try {
                db.delete(
                    FybitQDbHelper.TABLE_HABIT_LOGS,
                    "${FybitQDbHelper.COL_HABIT_ID} = ?",
                    arrayOf(habitId.toString())
                )
                val count = db.delete(
                    FybitQDbHelper.TABLE_HABITS,
                    "${FybitQDbHelper.COL_ID} = ?",
                    arrayOf(habitId.toString())
                )
                db.setTransactionSuccessful()
                count > 0
            } finally {
                db.endTransaction()
            }
        }
        if (deleted) {
            notifyHabitsChanged()
        }
        return deleted
    }

    override fun getPendingTasks(): List<TaskItem> {
        return synchronized(dbLock) {
            queryTasksLocked(dbHelper.readableDatabase, isCompleted = false)
        }
    }

    override fun getCompletedTasks(): List<TaskItem> {
        return synchronized(dbLock) {
            queryTasksLocked(dbHelper.readableDatabase, isCompleted = true)
        }
    }

    override fun addTask(title: String): TaskItem {
        val trimmed = title.trim()
        require(trimmed.isNotEmpty()) { "Task title cannot be blank" }

        val task = synchronized(dbLock) {
            val nowMillis = dateProvider.nowMillis()
            val db = dbHelper.writableDatabase
            val values = ContentValues().apply {
                put(FybitQDbHelper.COL_TASK_TITLE, trimmed)
                put(FybitQDbHelper.COL_IS_COMPLETED, 0)
                put(FybitQDbHelper.COL_CREATED_AT_MILLIS, nowMillis)
                putNull(FybitQDbHelper.COL_COMPLETED_AT_MILLIS)
            }
            val id = db.insertOrThrow(FybitQDbHelper.TABLE_TASKS, null, values)
            TaskItem(
                id = id,
                title = trimmed,
                isCompleted = false,
                createdAtMillis = nowMillis,
                completedAtMillis = null
            )
        }
        notifyTasksChanged()
        return task
    }

    override fun setTaskCompleted(taskId: Long, completed: Boolean): TaskItem? {
        var changed = false
        val updated = synchronized(dbLock) {
            val db = dbHelper.writableDatabase
            val existing = queryTaskByIdLocked(db, taskId) ?: return@synchronized null
            if (existing.isCompleted == completed) {
                return@synchronized existing
            }
            val completedAt = if (completed) dateProvider.nowMillis() else null
            val values = ContentValues().apply {
                put(FybitQDbHelper.COL_IS_COMPLETED, if (completed) 1 else 0)
                if (completedAt != null) {
                    put(FybitQDbHelper.COL_COMPLETED_AT_MILLIS, completedAt)
                } else {
                    putNull(FybitQDbHelper.COL_COMPLETED_AT_MILLIS)
                }
            }
            db.update(
                FybitQDbHelper.TABLE_TASKS,
                values,
                "${FybitQDbHelper.COL_ID} = ?",
                arrayOf(taskId.toString())
            )
            changed = true
            existing.copy(
                isCompleted = completed,
                completedAtMillis = completedAt
            )
        }
        if (changed) {
            notifyTasksChanged()
        }
        return updated
    }

    override fun markTaskDone(taskId: Long): TaskItem? {
        return setTaskCompleted(taskId, completed = true)
    }

    override fun addChangeListener(listener: () -> Unit) {
        listeners.add(listener)
    }

    override fun removeChangeListener(listener: () -> Unit) {
        listeners.remove(listener)
    }

    private fun notifyHabitsChanged() {
        notifyListeners()
        widgetSync.onHabitsChanged()
    }

    private fun notifyTasksChanged() {
        notifyListeners()
        widgetSync.onTasksChanged()
    }

    private fun notifyListeners() {
        for (listener in listeners) {
            listener.invoke()
        }
    }

    private fun buildSummaries(
        habits: List<Habit>,
        completedByHabitId: Map<Long, Set<LocalDate>>,
        today: LocalDate
    ): List<HabitSummary> {
        return habits.map { habit ->
            val completedDates = completedByHabitId[habit.id].orEmpty()
            buildSummary(habit, completedDates, today)
        }
    }

    private fun buildSummary(
        habit: Habit,
        completedDates: Set<LocalDate>,
        today: LocalDate
    ): HabitSummary {
        return HabitSummary(
            habit = habit,
            currentStreak = StreakCalculator.calculateHabitStreak(habit, completedDates, today),
            isDoneToday = today in completedDates,
            completedDates = completedDates
        )
    }

    private fun upsertHabitCompletedLocked(
        db: SQLiteDatabase,
        habitId: Long,
        date: LocalDate
    ) {
        val values = ContentValues().apply {
            put(FybitQDbHelper.COL_HABIT_ID, habitId)
            put(FybitQDbHelper.COL_LOG_DATE, date.toString())
            put(FybitQDbHelper.COL_COMPLETED, 1)
        }
        db.insertWithOnConflict(
            FybitQDbHelper.TABLE_HABIT_LOGS,
            null,
            values,
            SQLiteDatabase.CONFLICT_REPLACE
        )
    }

    private fun isHabitCompletedOnDateLocked(
        db: SQLiteDatabase,
        habitId: Long,
        date: LocalDate
    ): Boolean {
        db.rawQuery(
            """
            SELECT 1 FROM ${FybitQDbHelper.TABLE_HABIT_LOGS}
            WHERE ${FybitQDbHelper.COL_HABIT_ID} = ?
              AND ${FybitQDbHelper.COL_LOG_DATE} = ?
              AND ${FybitQDbHelper.COL_COMPLETED} = 1
            LIMIT 1
            """.trimIndent(),
            arrayOf(habitId.toString(), date.toString())
        ).use { cursor ->
            return cursor.moveToFirst()
        }
    }

    private fun queryAllHabitsLocked(db: SQLiteDatabase): List<Habit> {
        val habits = mutableListOf<Habit>()
        db.rawQuery(
            """
            SELECT ${FybitQDbHelper.COL_ID},
                   ${FybitQDbHelper.COL_HABIT_NAME},
                   ${FybitQDbHelper.COL_CREATED_DATE},
                   ${FybitQDbHelper.COL_CREATED_AT_MILLIS}
            FROM ${FybitQDbHelper.TABLE_HABITS}
            ORDER BY ${FybitQDbHelper.COL_CREATED_AT_MILLIS} ASC, ${FybitQDbHelper.COL_ID} ASC
            """.trimIndent(),
            null
        ).use { cursor ->
            while (cursor.moveToNext()) {
                habits.add(cursor.toHabit())
            }
        }
        return habits
    }

    private fun queryHabitByIdLocked(db: SQLiteDatabase, habitId: Long): Habit? {
        db.rawQuery(
            """
            SELECT ${FybitQDbHelper.COL_ID},
                   ${FybitQDbHelper.COL_HABIT_NAME},
                   ${FybitQDbHelper.COL_CREATED_DATE},
                   ${FybitQDbHelper.COL_CREATED_AT_MILLIS}
            FROM ${FybitQDbHelper.TABLE_HABITS}
            WHERE ${FybitQDbHelper.COL_ID} = ?
            LIMIT 1
            """.trimIndent(),
            arrayOf(habitId.toString())
        ).use { cursor ->
            return if (cursor.moveToFirst()) cursor.toHabit() else null
        }
    }

    private fun queryCompletedDatesByHabitIdLocked(db: SQLiteDatabase): Map<Long, Set<LocalDate>> {
        val map = mutableMapOf<Long, MutableSet<LocalDate>>()
        db.rawQuery(
            """
            SELECT ${FybitQDbHelper.COL_HABIT_ID}, ${FybitQDbHelper.COL_LOG_DATE}
            FROM ${FybitQDbHelper.TABLE_HABIT_LOGS}
            WHERE ${FybitQDbHelper.COL_COMPLETED} = 1
            """.trimIndent(),
            null
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val habitId = cursor.getLong(0)
                val logDate = LocalDate.parse(cursor.getString(1))
                map.getOrPut(habitId) { mutableSetOf() }.add(logDate)
            }
        }
        return map
    }

    private fun queryCompletedDatesForHabitLocked(
        db: SQLiteDatabase,
        habitId: Long
    ): Set<LocalDate> {
        val dates = mutableSetOf<LocalDate>()
        db.rawQuery(
            """
            SELECT ${FybitQDbHelper.COL_LOG_DATE}
            FROM ${FybitQDbHelper.TABLE_HABIT_LOGS}
            WHERE ${FybitQDbHelper.COL_HABIT_ID} = ?
              AND ${FybitQDbHelper.COL_COMPLETED} = 1
            """.trimIndent(),
            arrayOf(habitId.toString())
        ).use { cursor ->
            while (cursor.moveToNext()) {
                dates.add(LocalDate.parse(cursor.getString(0)))
            }
        }
        return dates
    }

    private fun queryTasksLocked(db: SQLiteDatabase, isCompleted: Boolean): List<TaskItem> {
        val tasks = mutableListOf<TaskItem>()
        val completedFlag = if (isCompleted) "1" else "0"
        val orderBy = if (isCompleted) {
            "COALESCE(${FybitQDbHelper.COL_COMPLETED_AT_MILLIS}, ${FybitQDbHelper.COL_CREATED_AT_MILLIS}) DESC, ${FybitQDbHelper.COL_ID} DESC"
        } else {
            "${FybitQDbHelper.COL_CREATED_AT_MILLIS} ASC, ${FybitQDbHelper.COL_ID} ASC"
        }
        db.rawQuery(
            """
            SELECT ${FybitQDbHelper.COL_ID},
                   ${FybitQDbHelper.COL_TASK_TITLE},
                   ${FybitQDbHelper.COL_IS_COMPLETED},
                   ${FybitQDbHelper.COL_CREATED_AT_MILLIS},
                   ${FybitQDbHelper.COL_COMPLETED_AT_MILLIS}
            FROM ${FybitQDbHelper.TABLE_TASKS}
            WHERE ${FybitQDbHelper.COL_IS_COMPLETED} = ?
            ORDER BY $orderBy
            """.trimIndent(),
            arrayOf(completedFlag)
        ).use { cursor ->
            while (cursor.moveToNext()) {
                tasks.add(cursor.toTaskItem())
            }
        }
        return tasks
    }

    private fun queryTaskByIdLocked(db: SQLiteDatabase, taskId: Long): TaskItem? {
        db.rawQuery(
            """
            SELECT ${FybitQDbHelper.COL_ID},
                   ${FybitQDbHelper.COL_TASK_TITLE},
                   ${FybitQDbHelper.COL_IS_COMPLETED},
                   ${FybitQDbHelper.COL_CREATED_AT_MILLIS},
                   ${FybitQDbHelper.COL_COMPLETED_AT_MILLIS}
            FROM ${FybitQDbHelper.TABLE_TASKS}
            WHERE ${FybitQDbHelper.COL_ID} = ?
            LIMIT 1
            """.trimIndent(),
            arrayOf(taskId.toString())
        ).use { cursor ->
            return if (cursor.moveToFirst()) cursor.toTaskItem() else null
        }
    }

    private fun Cursor.toHabit(): Habit {
        return Habit(
            id = getLong(0),
            name = getString(1),
            createdDate = LocalDate.parse(getString(2)),
            createdAtMillis = getLong(3)
        )
    }

    private fun Cursor.toTaskItem(): TaskItem {
        val completedAt = if (isNull(4)) null else getLong(4)
        return TaskItem(
            id = getLong(0),
            title = getString(1),
            isCompleted = getInt(2) == 1,
            createdAtMillis = getLong(3),
            completedAtMillis = completedAt
        )
    }
}
