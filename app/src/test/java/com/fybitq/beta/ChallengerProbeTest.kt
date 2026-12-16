package com.fybitq.beta

import android.app.Activity
import android.app.Application
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.RemoteViewsService
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ApplicationProvider
import com.fybitq.beta.data.FybitQDbHelper
import com.fybitq.beta.domain.DayStatus
import com.fybitq.beta.domain.Habit
import com.fybitq.beta.domain.StreakCalculator
import com.fybitq.beta.ui.AddHabitBottomSheet
import com.fybitq.beta.ui.AddTaskBottomSheet
import com.fybitq.beta.ui.HabitActivityGridView
import com.fybitq.beta.ui.HabitDetailBottomSheet
import com.fybitq.beta.ui.HabitTrackerFragment
import com.fybitq.beta.ui.MainActivity
import com.fybitq.beta.ui.TaskerFragment
import com.fybitq.beta.widget.HabitAppWidgetProvider
import com.fybitq.beta.widget.HabitWidgetService
import com.fybitq.beta.widget.QuickAddTaskActivity
import com.fybitq.beta.widget.TaskerAppWidgetProvider
import com.fybitq.beta.widget.TaskerWidgetService
import com.fybitq.beta.widget.WidgetUpdater
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = FybitQApp::class)
class ChallengerProbeTest {

    private lateinit var app: FybitQApp
    private lateinit var dateProvider: MutableDateProvider
    private lateinit var widgetSync: RecordingWidgetSync
    private lateinit var container: AppContainer

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        app.deleteDatabase(FybitQDbHelper.DATABASE_NAME)
        dateProvider = MutableDateProvider(LocalDate.of(2026, 12, 16))
        widgetSync = RecordingWidgetSync()
        container = AppContainer(app, dateProvider, widgetSync)
        FybitQApp.setContainerForTest(container)
    }

    @After
    fun tearDown() {
        FybitQApp.resetContainerForTest()
        container.dbHelper.close()
        app.deleteDatabase(FybitQDbHelper.DATABASE_NAME)
    }

    // -------------------------------------------------------------------------
    // 1. Streak & Calendar Edge Cases
    // -------------------------------------------------------------------------

    @Test
    fun streakCalculatorHandlesLeapYearAndYearBoundariesAndStaggeredHabits() {
        // Leap year: 2024-02-28 -> 2024-02-29 -> 2024-03-01
        val leapHabit = Habit(1L, "Stretch", LocalDate.of(2024, 2, 28), 100L)
        val leapDates = setOf(
            LocalDate.of(2024, 2, 28),
            LocalDate.of(2024, 2, 29),
            LocalDate.of(2024, 3, 1)
        )
        assertEquals(3, StreakCalculator.calculateHabitStreak(leapHabit, leapDates, LocalDate.of(2024, 3, 1)))

        // Year boundary: 2025-12-30 -> 2025-12-31 -> 2026-01-01
        val yearHabit1 = Habit(1L, "Read", LocalDate.of(2025, 12, 30), 100L)
        val yearHabit2 = Habit(2L, "Walk", LocalDate.of(2026, 1, 1), 200L)
        val logs = mapOf(
            1L to setOf(LocalDate.of(2025, 12, 30), LocalDate.of(2025, 12, 31), LocalDate.of(2026, 1, 1)),
            2L to emptySet<LocalDate>()
        )
        // Staggered creation: habit2 created on 2026-01-01 not yet done -> prior 2-day streak preserved
        assertEquals(2, StreakCalculator.calculateOverallStreak(listOf(yearHabit1, yearHabit2), logs, LocalDate.of(2026, 1, 1)))

        // Completing habit2 on 2026-01-01 advances overall streak to 3
        val logsAllDone = logs + (2L to setOf(LocalDate.of(2026, 1, 1)))
        assertEquals(3, StreakCalculator.calculateOverallStreak(listOf(yearHabit1, yearHabit2), logsAllDone, LocalDate.of(2026, 1, 1)))
    }

    @Test
    fun deletingOnlyMissedHabitYesterdayRecalculatesOverallStreakInRepository() {
        // Day 1: Dec 14
        dateProvider.setDate(LocalDate.of(2026, 12, 14))
        val h1 = container.repository.addHabit("Meditate")
        val h2 = container.repository.addHabit("Journal")
        container.repository.markHabitDoneToday(h1.id)
        container.repository.markHabitDoneToday(h2.id)

        // Day 2: Dec 15 - only h1 done; h2 missed!
        dateProvider.setDate(LocalDate.of(2026, 12, 15))
        container.repository.markHabitDoneToday(h1.id)

        // Day 3: Dec 16 - h1 done
        dateProvider.setDate(LocalDate.of(2026, 12, 16))
        container.repository.markHabitDoneToday(h1.id)
        assertEquals(0, container.repository.getDashboardSnapshot().overallStreak)

        // Delete h2 (the only missed habit yesterday) -> overall streak should jump to 3
        assertTrue(container.repository.deleteHabit(h2.id))
        val snapshot = container.repository.getDashboardSnapshot()
        assertEquals(3, snapshot.overallStreak)
        assertTrue(snapshot.areAllActiveHabitsDoneToday)
    }

    @Test
    fun gridExpandsCleanlyForHabitCreatedOver16WeeksAgoAndHandlesFutureCreatedDate() {
        val today = LocalDate.of(2026, 12, 16)
        val oldHabit = Habit(1L, "Old Habit", today.minusDays(220), 100L)
        val cells = StreakCalculator.buildHabitGridCells(oldHabit, setOf(today.minusDays(220), today), today, minWeeks = 16)
        assertTrue("Expected > 16 weeks of cells, got ${cells.size / 7}", cells.size > 16 * 7)
        assertEquals(0, cells.size % 7)

        val gridView = HabitActivityGridView(app)
        gridView.setGridCells(cells)
        val widthSpec = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        val heightSpec = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        gridView.measure(widthSpec, heightSpec)
        assertTrue(gridView.measuredWidth > 500)
        assertTrue(gridView.measuredHeight > 0)
        gridView.layout(0, 0, gridView.measuredWidth, gridView.measuredHeight)
        val bitmap = Bitmap.createBitmap(gridView.measuredWidth, gridView.measuredHeight, Bitmap.Config.ARGB_8888)
        gridView.draw(Canvas(bitmap))

        // Clock rollback: createdDate in future relative to today
        val futureHabit = Habit(2L, "Future", today.plusDays(5), 200L)
        assertEquals(0, StreakCalculator.calculateHabitStreak(futureHabit, setOf(today), today))
        val futureCells = StreakCalculator.buildHabitGridCells(futureHabit, emptySet(), today)
        assertTrue(futureCells.all { it.status == DayStatus.OUT_OF_RANGE })
    }

    // -------------------------------------------------------------------------
    // 2. UI & BottomSheet Edge Cases
    // -------------------------------------------------------------------------

    @Test
    fun addHabitBottomSheetDoubleTapSaveDoesNotCreateDuplicateHabits() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        idleMain()
        activity.findViewById<BottomNavigationView>(R.id.bottom_nav).selectedItemId = R.id.nav_habits
        idleMain()

        val habitsFragment = activity.supportFragmentManager.findFragmentById(R.id.fragment_container) as HabitTrackerFragment
        habitsFragment.requireView().findViewById<MaterialButton>(R.id.btn_add_habit).performClick()
        idleMain()

        val sheet = habitsFragment.childFragmentManager.findFragmentByTag(AddHabitBottomSheet.TAG) as AddHabitBottomSheet
        val root = sheet.requireView()
        root.findViewById<TextInputEditText>(R.id.et_habit_name).setText("Hydrate")
        val saveBtn = root.findViewById<MaterialButton>(R.id.btn_save_habit)

        // Rapid double-tap before Looper processes dismiss()
        saveBtn.performClick()
        saveBtn.performClick()
        idleMain()

        assertEquals(
            "Double-tapping Add Habit save should create only 1 habit",
            1,
            container.repository.getHabitSummaries().size
        )
    }

    @Test
    fun addTaskBottomSheetDoubleTapSaveDoesNotCreateDuplicateTasks() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        idleMain()
        activity.findViewById<BottomNavigationView>(R.id.bottom_nav).selectedItemId = R.id.nav_tasks
        idleMain()

        val taskerFragment = activity.supportFragmentManager.findFragmentById(R.id.fragment_container) as TaskerFragment
        taskerFragment.requireView().findViewById<MaterialButton>(R.id.btn_add_task).performClick()
        idleMain()

        val sheet = taskerFragment.childFragmentManager.findFragmentByTag(AddTaskBottomSheet.TAG) as AddTaskBottomSheet
        val root = sheet.requireView()
        root.findViewById<TextInputEditText>(R.id.et_task_title).setText("Buy milk")
        val saveBtn = root.findViewById<MaterialButton>(R.id.btn_save_task)

        // Rapid double-tap before Looper processes dismiss()
        saveBtn.performClick()
        saveBtn.performClick()
        idleMain()

        assertEquals(
            "Double-tapping Add Task save should create only 1 task",
            1,
            container.repository.getPendingTasks().size
        )
    }

    @Test
    fun quickAddTaskActivityDoubleTapSaveDoesNotCreateDuplicateTasks() {
        val controller = Robolectric.buildActivity(QuickAddTaskActivity::class.java).setup()
        val activity = controller.get()
        activity.findViewById<TextInputEditText>(R.id.et_quick_task_title).setText("Quick task")
        val btnSave = activity.findViewById<MaterialButton>(R.id.btn_quick_add_save)

        btnSave.performClick()
        btnSave.performClick()

        assertEquals(
            "Double-tapping QuickAdd save should create only 1 task",
            1,
            container.repository.getPendingTasks().size
        )
    }

    @Test
    fun addSheetsAndQuickAddSubmitOnImeDoneAndHardwareEnterKey() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        idleMain()
        activity.findViewById<BottomNavigationView>(R.id.bottom_nav).selectedItemId = R.id.nav_habits
        idleMain()

        val habitsFragment = activity.supportFragmentManager.findFragmentById(R.id.fragment_container) as HabitTrackerFragment
        habitsFragment.requireView().findViewById<MaterialButton>(R.id.btn_add_habit).performClick()
        idleMain()

        val habitSheet = habitsFragment.childFragmentManager.findFragmentByTag(AddHabitBottomSheet.TAG) as AddHabitBottomSheet
        val etHabit = habitSheet.requireView().findViewById<TextInputEditText>(R.id.et_habit_name)
        etHabit.setText("IME Done Habit")
        etHabit.onEditorAction(EditorInfo.IME_ACTION_DONE)
        idleMain()
        assertEquals(1, container.repository.getHabitSummaries().size)

        // Now test hardware Enter key (IME_NULL + KEYCODE_ENTER) on AddTaskBottomSheet
        activity.findViewById<BottomNavigationView>(R.id.bottom_nav).selectedItemId = R.id.nav_tasks
        idleMain()
        val taskerFragment = activity.supportFragmentManager.findFragmentById(R.id.fragment_container) as TaskerFragment
        taskerFragment.requireView().findViewById<MaterialButton>(R.id.btn_add_task).performClick()
        idleMain()

        val taskSheet = taskerFragment.childFragmentManager.findFragmentByTag(AddTaskBottomSheet.TAG) as AddTaskBottomSheet
        val etTask = taskSheet.requireView().findViewById<TextInputEditText>(R.id.et_task_title)
        etTask.setText("Enter Key Task")
        etTask.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER))
        etTask.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ENTER))
        idleMain()
        assertEquals(
            "Pressing hardware Enter key should submit task",
            1,
            container.repository.getPendingTasks().size
        )
    }

    @Test
    fun habitDetailBottomSheetHandlesMissingHabitRotationAndOutOfBoundsTouches() {
        val h1 = container.repository.addHabit("Meditate")

        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        activity.findViewById<BottomNavigationView>(R.id.bottom_nav).selectedItemId = R.id.nav_habits
        idleMain()

        val habitsFragment = activity.supportFragmentManager.findFragmentById(R.id.fragment_container) as HabitTrackerFragment
        // Open detail sheet on non-existent habitId -> should dismiss safely without crash
        HabitDetailBottomSheet.newInstance(99999L).show(habitsFragment.childFragmentManager, HabitDetailBottomSheet.TAG)
        idleMain()
        assertNull(habitsFragment.childFragmentManager.findFragmentByTag(HabitDetailBottomSheet.TAG))

        // Open on valid habit, test out-of-bounds touches + OUT_OF_RANGE tap
        HabitDetailBottomSheet.newInstance(h1.id).show(habitsFragment.childFragmentManager, HabitDetailBottomSheet.TAG)
        idleMain()
        val detailSheet = habitsFragment.childFragmentManager.findFragmentByTag(HabitDetailBottomSheet.TAG) as HabitDetailBottomSheet
        val grid = detailSheet.requireView().findViewById<HabitActivityGridView>(R.id.activity_grid)
        grid.measure(
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        )
        grid.layout(0, 0, grid.measuredWidth, grid.measuredHeight)

        // Negative & far out-of-bounds touches should not crash or select anything
        grid.onTouchEvent(MotionEvent.obtain(0, 0, MotionEvent.ACTION_DOWN, -20f, -20f, 0))
        grid.onTouchEvent(MotionEvent.obtain(0, 10, MotionEvent.ACTION_UP, -20f, -20f, 0))
        grid.onTouchEvent(MotionEvent.obtain(0, 20, MotionEvent.ACTION_DOWN, 50_000f, 50_000f, 0))
        grid.onTouchEvent(MotionEvent.obtain(0, 30, MotionEvent.ACTION_UP, 50_000f, 50_000f, 0))
        assertNull(grid.selectedDate)

        // Tap first cell (OUT_OF_RANGE)
        val firstOutOfRange = grid.cells.first()
        assertEquals(DayStatus.OUT_OF_RANGE, firstOutOfRange.status)
        val density = app.resources.displayMetrics.density
        val centerFirstPx = 4f * density + 7f * density
        grid.onTouchEvent(MotionEvent.obtain(0, 40, MotionEvent.ACTION_DOWN, centerFirstPx, centerFirstPx, 0))
        grid.onTouchEvent(MotionEvent.obtain(0, 50, MotionEvent.ACTION_UP, centerFirstPx, centerFirstPx, 0))
        assertEquals(firstOutOfRange.date, grid.selectedDate)

        // Rotate MainActivity while HabitDetailBottomSheet is open
        controller.recreate()
        idleMain()
        val recreated = controller.get()
        val recreatedHabits = recreated.supportFragmentManager.findFragmentById(R.id.fragment_container) as HabitTrackerFragment
        assertNotNull(recreatedHabits.childFragmentManager.findFragmentByTag(HabitDetailBottomSheet.TAG))
    }

    @Test
    fun dashboardUpdatesLiveWhenWidgetMutatesRepositoryWhileVisible() {
        val h1 = container.repository.addHabit("Read")
        val t1 = container.repository.addTask("Write docs")

        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        idleMain()

        assertEquals("0", activity.findViewById<TextView>(R.id.tv_overall_streak_count).text.toString())
        assertEquals(1, activity.findViewById<RecyclerView>(R.id.rv_dashboard_pending_tasks).adapter?.itemCount)

        // Widget marks habit done while MainActivity Dashboard is visible
        HabitAppWidgetProvider().onReceive(
            app,
            Intent(HabitAppWidgetProvider.ACTION_WIDGET_MARK_HABIT_DONE).apply {
                putExtra(HabitAppWidgetProvider.EXTRA_HABIT_ID, h1.id)
            }
        )
        idleMain()
        assertEquals("1", activity.findViewById<TextView>(R.id.tv_overall_streak_count).text.toString())

        // Widget marks task done while MainActivity Dashboard is visible
        TaskerAppWidgetProvider().onReceive(
            app,
            Intent(TaskerAppWidgetProvider.ACTION_WIDGET_MARK_TASK_DONE).apply {
                putExtra(TaskerAppWidgetProvider.EXTRA_TASK_ID, t1.id)
            }
        )
        idleMain()
        assertEquals(0, activity.findViewById<RecyclerView>(R.id.rv_dashboard_pending_tasks).adapter?.itemCount)
    }

    // -------------------------------------------------------------------------
    // 3. Widget & QuickAdd Edge Cases
    // -------------------------------------------------------------------------

    @Test
    fun widgetServicesInflateRemoteViewsCleanlyAndExposeValidFactoryContracts() {
        val h1 = container.repository.addHabit("Meditate")
        val h2 = container.repository.addHabit("Run")
        container.repository.markHabitDoneToday(h1.id)
        val t1 = container.repository.addTask("Ship beta")

        // Verify HabitWidgetService factory + RemoteViews inflation
        val habitService = Robolectric.setupService(HabitWidgetService::class.java)
        val habitFactory: RemoteViewsService.RemoteViewsFactory = habitService.onGetViewFactory(Intent())
        habitFactory.onCreate()
        assertEquals(2, habitFactory.count)
        assertEquals(1, habitFactory.viewTypeCount)
        assertTrue(habitFactory.hasStableIds())
        assertEquals(h1.id, habitFactory.getItemId(0))
        assertEquals(h2.id, habitFactory.getItemId(1))

        val parent = FrameLayout(app)
        val habitRow0 = habitFactory.getViewAt(0).apply(app, parent)
        assertEquals("Meditate", habitRow0.findViewById<TextView>(R.id.tv_widget_habit_name).text.toString())
        assertEquals("Done", habitRow0.findViewById<TextView>(R.id.tv_widget_habit_status).text.toString())

        val habitRow1 = habitFactory.getViewAt(1).apply(app, parent)
        assertEquals("Run", habitRow1.findViewById<TextView>(R.id.tv_widget_habit_name).text.toString())
        assertEquals("Mark Done", habitRow1.findViewById<TextView>(R.id.tv_widget_habit_status).text.toString())

        // Out of bounds getViewAt should not crash
        assertNotNull(habitFactory.getViewAt(99))

        // Verify TaskerWidgetService factory + RemoteViews inflation
        val taskerService = Robolectric.setupService(TaskerWidgetService::class.java)
        val taskerFactory: RemoteViewsService.RemoteViewsFactory = taskerService.onGetViewFactory(Intent())
        taskerFactory.onCreate()
        assertEquals(1, taskerFactory.count)
        assertEquals(1, taskerFactory.viewTypeCount)
        assertTrue(taskerFactory.hasStableIds())
        assertEquals(t1.id, taskerFactory.getItemId(0))

        val taskRow0 = taskerFactory.getViewAt(0).apply(app, parent)
        assertEquals("Ship beta", taskRow0.findViewById<TextView>(R.id.tv_widget_task_title).text.toString())
        assertNotNull(taskerFactory.getViewAt(99))

        // Verify main widget layouts apply cleanly for multiple widget IDs
        val appWidgetManager = AppWidgetManager.getInstance(app)
        val shadowWidgetManager = shadowOf(appWidgetManager)
        val hw1 = shadowWidgetManager.createWidget(HabitAppWidgetProvider::class.java, R.layout.widget_habits)
        val hw2 = shadowWidgetManager.createWidget(HabitAppWidgetProvider::class.java, R.layout.widget_habits)
        val tw1 = shadowWidgetManager.createWidget(TaskerAppWidgetProvider::class.java, R.layout.widget_tasks)
        assertNotEquals(hw1, hw2)

        WidgetUpdater.updateHabitWidgets(app, intArrayOf(hw1, hw2))
        WidgetUpdater.updateTaskerWidgets(app, intArrayOf(tw1))

        assertEquals("0d", shadowWidgetManager.getViewFor(hw1).findViewById<TextView>(R.id.tv_widget_overall_streak).text.toString())
        assertEquals("0d", shadowWidgetManager.getViewFor(hw2).findViewById<TextView>(R.id.tv_widget_overall_streak).text.toString())

        // Invalid/non-existent IDs on providers should be safe no-ops
        HabitAppWidgetProvider().onReceive(app, Intent(HabitAppWidgetProvider.ACTION_WIDGET_MARK_HABIT_DONE))
        HabitAppWidgetProvider().onReceive(
            app,
            Intent(HabitAppWidgetProvider.ACTION_WIDGET_MARK_HABIT_DONE).putExtra(HabitAppWidgetProvider.EXTRA_HABIT_ID, 88888L)
        )
        TaskerAppWidgetProvider().onReceive(app, Intent(TaskerAppWidgetProvider.ACTION_WIDGET_MARK_TASK_DONE))
        TaskerAppWidgetProvider().onReceive(
            app,
            Intent(TaskerAppWidgetProvider.ACTION_WIDGET_MARK_TASK_DONE).putExtra(TaskerAppWidgetProvider.EXTRA_TASK_ID, 88888L)
        )
    }

    // -------------------------------------------------------------------------
    // 4. Concurrency / SQLite Stress Probe
    // -------------------------------------------------------------------------

    @Test
    fun concurrentMultiThreadReadsAndWritesPreserveSqliteConsistencyWithZeroOrphans() {
        val threadCount = 8
        val opsPerThread = 25
        val executor = Executors.newFixedThreadPool(threadCount)
        val startLatch = CountDownLatch(1)
        val doneLatch = CountDownLatch(threadCount)
        val errors = Collections.synchronizedList(mutableListOf<Throwable>())

        for (t in 0 until threadCount) {
            executor.submit {
                try {
                    startLatch.await()
                    for (i in 0 until opsPerThread) {
                        val habit = container.repository.addHabit("Habit-$t-$i")
                        container.repository.markHabitDoneToday(habit.id)
                        container.repository.toggleHabitToday(habit.id)
                        container.repository.markHabitDoneToday(habit.id)
                        if (i % 3 == 0) {
                            container.repository.deleteHabit(habit.id)
                        }
                        val task = container.repository.addTask("Task-$t-$i")
                        if (i % 2 == 0) {
                            container.repository.markTaskDone(task.id)
                        }
                        container.repository.getDashboardSnapshot()
                    }
                } catch (e: Throwable) {
                    errors.add(e)
                } finally {
                    doneLatch.countDown()
                }
            }
        }

        startLatch.countDown()
        assertTrue("Concurrency test timed out", doneLatch.await(30, TimeUnit.SECONDS))
        executor.shutdownNow()

        assertTrue("Concurrent repository errors: $errors", errors.isEmpty())

        // Verify zero orphan habit_logs rows exist
        val db = container.dbHelper.readableDatabase
        db.rawQuery(
            """
            SELECT COUNT(*) FROM ${FybitQDbHelper.TABLE_HABIT_LOGS}
            WHERE ${FybitQDbHelper.COL_HABIT_ID} NOT IN (SELECT ${FybitQDbHelper.COL_ID} FROM ${FybitQDbHelper.TABLE_HABITS})
            """.trimIndent(),
            null
        ).use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals(0, cursor.getInt(0))
        }
    }

    private fun idleMain() {
        shadowOf(Looper.getMainLooper()).idle()
    }
}
