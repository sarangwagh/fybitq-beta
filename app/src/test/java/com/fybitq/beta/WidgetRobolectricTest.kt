package com.fybitq.beta

import android.app.Application
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.view.View
import android.widget.Button
import android.widget.ImageButton
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import com.fybitq.beta.data.FybitQDbHelper
import com.fybitq.beta.ui.MainActivity
import com.fybitq.beta.widget.HabitAppWidgetProvider
import com.fybitq.beta.widget.QuickAddTaskActivity
import com.fybitq.beta.widget.TaskerAppWidgetProvider
import com.fybitq.beta.widget.WidgetUpdater
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = FybitQApp::class)
class WidgetRobolectricTest {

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

    @Test
    fun habitWidgetMarkDoneBroadcastPersistsCompletionAndUpdatesStreaks() {
        val h1 = container.repository.addHabit("Meditate")
        val h2 = container.repository.addHabit("Hydrate")

        val appWidgetManager = AppWidgetManager.getInstance(app)
        val shadowWidgetManager = shadowOf(appWidgetManager)
        val widgetId = shadowWidgetManager.createWidget(HabitAppWidgetProvider::class.java, R.layout.widget_habits)

        val provider = HabitAppWidgetProvider()
        provider.onReceive(
            app,
            Intent(HabitAppWidgetProvider.ACTION_WIDGET_MARK_HABIT_DONE).apply {
                putExtra(HabitAppWidgetProvider.EXTRA_HABIT_ID, h1.id)
            }
        )

        var detail1 = container.repository.getHabitDetail(h1.id)!!
        assertTrue(detail1.isDoneToday)
        assertEquals(1, detail1.currentStreak)
        assertEquals(0, container.repository.getDashboardSnapshot().overallStreak)

        provider.onReceive(
            app,
            Intent(HabitAppWidgetProvider.ACTION_WIDGET_MARK_HABIT_DONE).apply {
                putExtra(HabitAppWidgetProvider.EXTRA_HABIT_ID, h2.id)
            }
        )

        val snapshot = container.repository.getDashboardSnapshot()
        assertEquals(1, snapshot.overallStreak)
        assertTrue(snapshot.areAllActiveHabitsDoneToday)

        val widgetView = shadowWidgetManager.getViewFor(widgetId)
        assertEquals("1d", widgetView.findViewById<TextView>(R.id.tv_widget_overall_streak).text.toString())
    }

    @Test
    fun taskerWidgetMarkDoneBroadcastCompletesTaskInSqlite() {
        val task = container.repository.addTask("Call dentist")

        val provider = TaskerAppWidgetProvider()
        provider.onReceive(
            app,
            Intent(TaskerAppWidgetProvider.ACTION_WIDGET_MARK_TASK_DONE).apply {
                putExtra(TaskerAppWidgetProvider.EXTRA_TASK_ID, task.id)
            }
        )

        assertTrue(container.repository.getPendingTasks().isEmpty())
        val completed = container.repository.getCompletedTasks()
        assertEquals(1, completed.size)
        assertEquals(task.id, completed.single().id)
        assertTrue(completed.single().isCompleted)
    }

    @Test
    fun taskerWidgetAddButtonTargetsQuickAddTaskActivityWithNewAndMultipleTaskFlags() {
        val appWidgetManager = AppWidgetManager.getInstance(app)
        val shadowWidgetManager = shadowOf(appWidgetManager)
        val widgetId = shadowWidgetManager.createWidget(TaskerAppWidgetProvider::class.java, R.layout.widget_tasks)

        WidgetUpdater.updateTaskerWidgets(app, intArrayOf(widgetId))

        val widgetView = shadowWidgetManager.getViewFor(widgetId)
        val addBtn = widgetView.findViewById<Button>(R.id.btn_widget_add_task)
        assertNotNull(addBtn)

        addBtn.performClick()

        val launchedIntent = shadowOf(app as Application).nextStartedActivity
        assertNotNull(launchedIntent)
        assertEquals(QuickAddTaskActivity::class.java.name, launchedIntent.component?.className)
        assertFalse(MainActivity::class.java.name == launchedIntent.component?.className)
        val expectedFlags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK
        assertEquals(expectedFlags, launchedIntent.flags and expectedFlags)
    }

    @Test
    fun quickAddTaskActivityValidatesBlankSavesImmediatelyAndFinishesWithoutMainActivity() {
        val controller = Robolectric.buildActivity(QuickAddTaskActivity::class.java).setup()
        val activity = controller.get()

        val tilTitle = activity.findViewById<TextInputLayout>(R.id.til_quick_task_title)
        val etTitle = activity.findViewById<TextInputEditText>(R.id.et_quick_task_title)
        val btnSave = activity.findViewById<MaterialButton>(R.id.btn_quick_add_save)

        // Blank input rejected inline, stays open
        etTitle.setText("   ")
        btnSave.performClick()
        assertNotNull(tilTitle.error)
        assertFalse(activity.isFinishing)
        assertTrue(container.repository.getPendingTasks().isEmpty())

        // Valid input persists trimmed title, finishes, and never opens MainActivity
        etTitle.setText("  Pay electricity bill  ")
        btnSave.performClick()

        assertTrue(activity.isFinishing)
        val pending = container.repository.getPendingTasks()
        assertEquals(1, pending.size)
        assertEquals("Pay electricity bill", pending.single().title)
        assertNull(shadowOf(app as Application).nextStartedActivity)
    }

    @Test
    fun taskerWidgetQuickAddInputBoxAndCountBadgeAndCloseButtonWork() {
        container.repository.addTask("Review tokens")

        val appWidgetManager = AppWidgetManager.getInstance(app)
        val shadowWidgetManager = shadowOf(appWidgetManager)
        val widgetId = shadowWidgetManager.createWidget(TaskerAppWidgetProvider::class.java, R.layout.widget_tasks)

        WidgetUpdater.updateTaskerWidgets(app, intArrayOf(widgetId))

        val widgetView = shadowWidgetManager.getViewFor(widgetId)
        assertEquals("1 left", widgetView.findViewById<TextView>(R.id.tv_widget_tasks_count).text.toString())

        val inputBox = widgetView.findViewById<View>(R.id.ll_widget_quick_add_box)
        assertNotNull(inputBox)
        inputBox.performClick()

        val launchedIntent = shadowOf(app as Application).nextStartedActivity
        assertNotNull(launchedIntent)
        assertEquals(QuickAddTaskActivity::class.java.name, launchedIntent.component?.className)

        // Close button in QuickAddTaskActivity finishes cleanly without saving
        val controller = Robolectric.buildActivity(QuickAddTaskActivity::class.java).setup()
        val activity = controller.get()
        activity.findViewById<ImageButton>(R.id.btn_quick_add_close).performClick()
        assertTrue(activity.isFinishing)
        assertEquals(1, container.repository.getPendingTasks().size)
    }
}
