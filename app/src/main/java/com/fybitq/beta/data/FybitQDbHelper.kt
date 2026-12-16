package com.fybitq.beta.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class FybitQDbHelper(context: Context) : SQLiteOpenHelper(
    context.applicationContext,
    DATABASE_NAME,
    null,
    DATABASE_VERSION
) {
    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $TABLE_HABITS (
                $COL_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COL_HABIT_NAME TEXT NOT NULL,
                $COL_CREATED_DATE TEXT NOT NULL,
                $COL_CREATED_AT_MILLIS INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE $TABLE_HABIT_LOGS (
                $COL_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COL_HABIT_ID INTEGER NOT NULL,
                $COL_LOG_DATE TEXT NOT NULL,
                $COL_COMPLETED INTEGER NOT NULL DEFAULT 1,
                FOREIGN KEY ($COL_HABIT_ID) REFERENCES $TABLE_HABITS($COL_ID) ON DELETE CASCADE,
                UNIQUE ($COL_HABIT_ID, $COL_LOG_DATE)
            )
            """.trimIndent()
        )
        db.execSQL(
            "CREATE INDEX $INDEX_HABIT_LOGS_HABIT_DATE ON $TABLE_HABIT_LOGS($COL_HABIT_ID, $COL_LOG_DATE)"
        )
        db.execSQL(
            """
            CREATE TABLE $TABLE_TASKS (
                $COL_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COL_TASK_TITLE TEXT NOT NULL,
                $COL_IS_COMPLETED INTEGER NOT NULL DEFAULT 0,
                $COL_CREATED_AT_MILLIS INTEGER NOT NULL,
                $COL_COMPLETED_AT_MILLIS INTEGER
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Version 1 initial schema; future migrations handled incrementally.
    }

    companion object {
        const val DATABASE_NAME = "fybitq.db"
        const val DATABASE_VERSION = 1

        const val TABLE_HABITS = "habits"
        const val TABLE_HABIT_LOGS = "habit_logs"
        const val TABLE_TASKS = "tasks"
        const val INDEX_HABIT_LOGS_HABIT_DATE = "idx_habit_logs_habit_date"

        const val COL_ID = "id"
        const val COL_HABIT_NAME = "name"
        const val COL_CREATED_DATE = "created_date"
        const val COL_CREATED_AT_MILLIS = "created_at_millis"

        const val COL_HABIT_ID = "habit_id"
        const val COL_LOG_DATE = "log_date"
        const val COL_COMPLETED = "completed"

        const val COL_TASK_TITLE = "title"
        const val COL_IS_COMPLETED = "is_completed"
        const val COL_COMPLETED_AT_MILLIS = "completed_at_millis"
    }
}
