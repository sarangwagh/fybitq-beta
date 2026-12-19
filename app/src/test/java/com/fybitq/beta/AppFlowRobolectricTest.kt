package com.fybitq.beta

import android.content.Context
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ApplicationProvider
import com.fybitq.beta.data.FybitQDbHelper
import com.fybitq.beta.domain.DayStatus
import com.fybitq.beta.ui.AddHabitBottomSheet
import com.fybitq.beta.ui.AddTaskBottomSheet
import com.fybitq.beta.ui.DashboardFragment
import com.fybitq.beta.ui.HabitActivityGridView
import com.fybitq.beta.ui.HabitDetailBottomSheet
import com.fybitq.beta.ui.HabitTrackerFragment
import com.fybitq.beta.ui.MainActivity
import com.fybitq.beta.ui.TaskerFragment
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import org.junit.After
import org.junit.Assert.assertEquals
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
class AppFlowRobolectricTest {

    private lateinit var context: Context
    private lateinit var dateProvider: MutableDateProvider
    private lateinit var widgetSync: RecordingWidgetSync
    private lateinit var container: AppContainer

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase(FybitQDbHelper.DATABASE_NAME)
        dateProvider = MutableDateProvider(LocalDate.of(2026, 12, 14))
        widgetSync = RecordingWidgetSync()
        container = AppContainer(context, dateProvider, widgetSync)
        FybitQApp.setContainerForTest(container)
    }

    @After
    fun tearDown() {
        FybitQApp.resetContainerForTest()
        container.dbHelper.close()
        context.deleteDatabase(FybitQDbHelper.DATABASE_NAME)
    }

    @Test
    fun dashboardDisplaysOverallStreakHabitStreaksAndPendingTasksStrictlyBelowStreaks() {
        val h1 = container.repository.addHabit("Meditate")
        container.repository.markHabitDoneToday(h1.id)
        container.repository.addTask("Review PR")

        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        idleMain()
        layoutRoot(activity)

        val fragment = activity.supportFragmentManager.findFragmentById(R.id.fragment_container)
        assertTrue(fragment is DashboardFragment)

        val tvOverall = activity.findViewById<TextView>(R.id.tv_overall_streak_count)
        val tvHabitHeader = activity.findViewById<TextView>(R.id.tv_habit_streaks_header)
        val rvHabits = activity.findViewById<RecyclerView>(R.id.rv_dashboard_habit_streaks)
        val tvTasksHeader = activity.findViewById<TextView>(R.id.tv_pending_tasks_header)
        val rvTasks = activity.findViewById<RecyclerView>(R.id.rv_dashboard_pending_tasks)

        assertEquals("1", tvOverall.text.toString())
        assertEquals(1, rvHabits.adapter?.itemCount)
        assertEquals(1, rvTasks.adapter?.itemCount)

        // Verify strict top-to-bottom ordering in the vertical LinearLayout container
        val linearParent = tvHabitHeader.parent as LinearLayout
        assertEquals(LinearLayout.VERTICAL, linearParent.orientation)
        val idxHabitsHeader = linearParent.indexOfChild(tvHabitHeader)
        val idxHabitsList = linearParent.indexOfChild(rvHabits)
        val idxTasksHeader = linearParent.indexOfChild(tvTasksHeader)
        val idxTasksList = linearParent.indexOfChild(rvTasks)
        assertTrue(idxHabitsHeader < idxHabitsList)
        assertTrue(idxHabitsList < idxTasksHeader)
        assertTrue(idxTasksHeader < idxTasksList)

        // Also assert measured vertical coordinates place Pending Tasks strictly below Habit Streaks
        assertTrue(tvTasksHeader.top >= rvHabits.bottom)
        assertTrue(rvTasks.top >= tvTasksHeader.bottom)

        // Verify visible row texts
        val habitRow = rvHabits.getChildAt(0)
        assertEquals("Meditate", habitRow.findViewById<TextView>(R.id.tv_dashboard_habit_name).text.toString())
        assertEquals("1d", habitRow.findViewById<TextView>(R.id.tv_dashboard_habit_streak).text.toString())

        val taskRow = rvTasks.getChildAt(0)
        assertEquals("Review PR", taskRow.findViewById<TextView>(R.id.tv_task_title).text.toString())
    }

    @Test
    fun habitTrackerAddSheetHasOnlyOneInputUpdatesStreakAndResetsAfterMissedDay() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        idleMain()

        // Navigate to Habits tab
        activity.findViewById<BottomNavigationView>(R.id.bottom_nav).selectedItemId = R.id.nav_habits
        idleMain()

        val habitsFragment = currentFragment(activity) as HabitTrackerFragment
        habitsFragment.requireView().findViewById<MaterialButton>(R.id.btn_add_habit).performClick()
        idleMain()

        val addSheet = habitsFragment.childFragmentManager
            .findFragmentByTag(AddHabitBottomSheet.TAG) as? AddHabitBottomSheet
        assertNotNull(addSheet)
        val sheetRoot = addSheet!!.requireView()

        // Assert ONLY 1 EditText input exists inside AddHabitBottomSheet
        val inputs = collectEditTexts(sheetRoot)
        assertEquals(1, inputs.size)
        assertEquals(R.id.et_habit_name, inputs.single().id)

        // Blank input keeps sheet open and shows inline error
        sheetRoot.findViewById<MaterialButton>(R.id.btn_save_habit).performClick()
        idleMain()
        assertNotNull(sheetRoot.findViewById<TextInputLayout>(R.id.til_habit_name).error)
        assertNotNull(habitsFragment.childFragmentManager.findFragmentByTag(AddHabitBottomSheet.TAG))

        // Save habit
        sheetRoot.findViewById<TextInputEditText>(R.id.et_habit_name).setText("Read 20 pages")
        sheetRoot.findViewById<MaterialButton>(R.id.btn_save_habit).performClick()
        idleMain()
        layoutRoot(activity)

        val rvHabits = habitsFragment.requireView().findViewById<RecyclerView>(R.id.rv_habits)
        assertEquals(1, rvHabits.adapter?.itemCount)

        // Mark done on Day 1 (Dec 14)
        rvHabits.getChildAt(0).findViewById<CheckBox>(R.id.cb_habit_done_today).performClick()
        idleMain()
        layoutRoot(activity)
        assertEquals("1 day streak", rvHabits.getChildAt(0).findViewById<TextView>(R.id.tv_habit_streak).text.toString())

        // Advance to Day 2 (Dec 15) and mark done -> streak 2
        dateProvider.advanceDays(1)
        habitsFragment.onResume()
        idleMain()
        layoutRoot(activity)
        rvHabits.getChildAt(0).findViewById<CheckBox>(R.id.cb_habit_done_today).performClick()
        idleMain()
        layoutRoot(activity)
        assertEquals("2 day streak", rvHabits.getChildAt(0).findViewById<TextView>(R.id.tv_habit_streak).text.toString())

        // Skip Dec 16 and advance to Dec 17 -> streak resets to 0
        dateProvider.advanceDays(2)
        habitsFragment.onResume()
        idleMain()
        layoutRoot(activity)
        assertEquals("0 day streak", rvHabits.getChildAt(0).findViewById<TextView>(R.id.tv_habit_streak).text.toString())
    }

    @Test
    fun habitDetailSheetRendersExactActivityGridAndDeletesHabitAndAllSqliteReferences() {
        val habit = container.repository.addHabit("Stretch")
        // Day 1 (Dec 14): DONE
        container.repository.markHabitDoneToday(habit.id)
        // Day 2 (Dec 15): MISSED
        // Day 3 (Dec 16): DONE
        dateProvider.setDate(LocalDate.of(2026, 12, 16))
        container.repository.markHabitDoneToday(habit.id)

        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        activity.findViewById<BottomNavigationView>(R.id.bottom_nav).selectedItemId = R.id.nav_habits
        idleMain()
        layoutRoot(activity)

        val habitsFragment = currentFragment(activity) as HabitTrackerFragment
        val rvHabits = habitsFragment.requireView().findViewById<RecyclerView>(R.id.rv_habits)
        rvHabits.getChildAt(0).performClick()
        idleMain()

        val detailSheet = habitsFragment.childFragmentManager
            .findFragmentByTag(HabitDetailBottomSheet.TAG) as? HabitDetailBottomSheet
        assertNotNull(detailSheet)

        val detailRoot = detailSheet!!.requireView()
        val grid = detailRoot.findViewById<HabitActivityGridView>(R.id.activity_grid)
        val tvSelected = detailRoot.findViewById<TextView>(R.id.tv_grid_selected_date)

        val cellByDate = grid.cells.associateBy { it.date }
        assertEquals(DayStatus.OUT_OF_RANGE, cellByDate[LocalDate.of(2026, 12, 13)]?.status)
        assertEquals(DayStatus.DONE, cellByDate[LocalDate.of(2026, 12, 14)]?.status)
        assertEquals(DayStatus.MISSED, cellByDate[LocalDate.of(2026, 12, 15)]?.status)
        assertEquals(DayStatus.DONE, cellByDate[LocalDate.of(2026, 12, 16)]?.status)
        assertEquals(DayStatus.OUT_OF_RANGE, cellByDate[LocalDate.of(2026, 12, 17)]?.status)
        assertEquals("Done: 2 \u2022 Missed: 1", tvSelected.text.toString())

        val selectedMissed = grid.selectDate(LocalDate.of(2026, 12, 15))
        assertNotNull(selectedMissed)
        assertEquals("2026-12-15 \u2022 Missed", tvSelected.text.toString())

        val selectedDone = grid.selectDate(LocalDate.of(2026, 12, 16))
        assertNotNull(selectedDone)
        assertEquals("2026-12-16 \u2022 Done", tvSelected.text.toString())

        // Delete habit via trash icon
        detailRoot.findViewById<ImageButton>(R.id.btn_delete_habit).performClick()
        idleMain()
        layoutRoot(activity)

        assertNull(container.repository.getHabitDetail(habit.id))
        assertEquals(0, rvHabits.adapter?.itemCount)
        assertEquals(View.VISIBLE, habitsFragment.requireView().findViewById<TextView>(R.id.tv_habits_empty).visibility)

        val db = container.dbHelper.readableDatabase
        db.rawQuery("SELECT COUNT(*) FROM ${FybitQDbHelper.TABLE_HABITS}", null).use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(0, c.getInt(0))
        }
        db.rawQuery("SELECT COUNT(*) FROM ${FybitQDbHelper.TABLE_HABIT_LOGS}", null).use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(0, c.getInt(0))
        }
    }

    @Test
    fun taskerAddSheetHasOnlyOneInputMovesCompletedTaskAndUpdatesDashboard() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        idleMain()

        val bottomNav = activity.findViewById<BottomNavigationView>(R.id.bottom_nav)
        bottomNav.selectedItemId = R.id.nav_tasks
        idleMain()

        val taskerFragment = currentFragment(activity) as TaskerFragment
        taskerFragment.requireView().findViewById<MaterialButton>(R.id.btn_add_task).performClick()
        idleMain()

        val addTaskSheet = taskerFragment.childFragmentManager
            .findFragmentByTag(AddTaskBottomSheet.TAG) as? AddTaskBottomSheet
        assertNotNull(addTaskSheet)
        val sheetRoot = addTaskSheet!!.requireView()

        // Assert ONLY 1 EditText input exists inside AddTaskBottomSheet
        val inputs = collectEditTexts(sheetRoot)
        assertEquals(1, inputs.size)
        assertEquals(R.id.et_task_title, inputs.single().id)

        // Blank input keeps sheet open and shows inline error
        sheetRoot.findViewById<MaterialButton>(R.id.btn_save_task).performClick()
        idleMain()
        assertNotNull(sheetRoot.findViewById<TextInputLayout>(R.id.til_task_title).error)
        assertNotNull(taskerFragment.childFragmentManager.findFragmentByTag(AddTaskBottomSheet.TAG))

        sheetRoot.findViewById<TextInputEditText>(R.id.et_task_title).setText("Send beta build")
        sheetRoot.findViewById<MaterialButton>(R.id.btn_save_task).performClick()
        idleMain()
        layoutRoot(activity)

        val rvTasks = taskerFragment.requireView().findViewById<RecyclerView>(R.id.rv_tasks)
        // Rows: [To Do header, "Send beta build", Completed header]
        assertEquals(3, rvTasks.adapter?.itemCount)
        assertEquals("To Do", rvTasks.getChildAt(0).findViewById<TextView>(R.id.tv_task_section_header).text.toString())
        assertEquals("Send beta build", rvTasks.getChildAt(1).findViewById<TextView>(R.id.tv_task_title).text.toString())
        assertEquals("Completed", rvTasks.getChildAt(2).findViewById<TextView>(R.id.tv_task_section_header).text.toString())

        // Switch to Dashboard and confirm pending task appears there
        bottomNav.selectedItemId = R.id.nav_dashboard
        idleMain()
        layoutRoot(activity)
        val rvDashboardTasks = activity.findViewById<RecyclerView>(R.id.rv_dashboard_pending_tasks)
        assertEquals(1, rvDashboardTasks.adapter?.itemCount)

        // Return to Tasker and check the task checkbox
        bottomNav.selectedItemId = R.id.nav_tasks
        idleMain()
        layoutRoot(activity)
        val taskerFragmentReloaded = currentFragment(activity) as TaskerFragment
        val rvTasksReloaded = taskerFragmentReloaded.requireView().findViewById<RecyclerView>(R.id.rv_tasks)
        rvTasksReloaded.getChildAt(1).findViewById<CheckBox>(R.id.cb_task_done).performClick()
        idleMain()
        layoutRoot(activity)

        // Now rows: [To Do header, empty To Do card, Completed header, "Send beta build"]
        assertEquals(4, rvTasksReloaded.adapter?.itemCount)
        assertEquals("To Do", rvTasksReloaded.getChildAt(0).findViewById<TextView>(R.id.tv_task_section_header).text.toString())
        assertEquals("All tasks completed for today.", rvTasksReloaded.getChildAt(1).findViewById<TextView>(R.id.tv_task_empty_card).text.toString())
        assertEquals("Completed", rvTasksReloaded.getChildAt(2).findViewById<TextView>(R.id.tv_task_section_header).text.toString())
        assertEquals("Send beta build", rvTasksReloaded.getChildAt(3).findViewById<TextView>(R.id.tv_task_title).text.toString())

        // Return to Dashboard and verify Pending Tasks is now empty
        bottomNav.selectedItemId = R.id.nav_dashboard
        idleMain()
        layoutRoot(activity)
        assertEquals(0, activity.findViewById<RecyclerView>(R.id.rv_dashboard_pending_tasks).adapter?.itemCount)
        assertEquals(View.VISIBLE, activity.findViewById<TextView>(R.id.tv_dashboard_tasks_empty).visibility)
    }

    private fun currentFragment(activity: MainActivity): Fragment? {
        return activity.supportFragmentManager.findFragmentById(R.id.fragment_container)
    }

    private fun idleMain() {
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun layoutRoot(activity: MainActivity) {
        val root = activity.findViewById<View>(android.R.id.content)
        val widthSpec = View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY)
        val heightSpec = View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY)
        root.measure(widthSpec, heightSpec)
        root.layout(0, 0, 1080, 1920)
    }

    private fun collectEditTexts(root: View): List<EditText> {
        val result = mutableListOf<EditText>()
        fun walk(view: View) {
            if (view is EditText && view.visibility == View.VISIBLE) {
                result.add(view)
            }
            if (view is ViewGroup) {
                for (i in 0 until view.childCount) {
                    walk(view.getChildAt(i))
                }
            }
        }
        walk(root)
        return result
    }
}
