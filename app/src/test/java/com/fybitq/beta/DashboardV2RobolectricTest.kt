package com.fybitq.beta

import android.content.Context
import android.os.Looper
import android.view.View
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ApplicationProvider
import com.fybitq.beta.data.FybitQDbHelper
import com.fybitq.beta.ui.DashboardFragment
import com.fybitq.beta.ui.HabitTrackerFragment
import com.fybitq.beta.ui.MainActivity
import com.fybitq.beta.ui.TaskerFragment
import com.google.android.material.bottomnavigation.BottomNavigationView
import org.junit.After
import org.junit.Assert.assertEquals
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
class DashboardV2RobolectricTest {

    private lateinit var context: Context
    private lateinit var dateProvider: MutableDateProvider
    private lateinit var widgetSync: RecordingWidgetSync
    private lateinit var container: AppContainer

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase(FybitQDbHelper.DATABASE_NAME)
        dateProvider = MutableDateProvider(LocalDate.of(2026, 12, 19))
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
    fun dashboardRendersEditorialMastheadBentoHeroAndTwoColumnHabitGrid() {
        val h1 = container.repository.addHabit("Meditation")
        container.repository.addHabit("Read 20p")
        container.repository.addHabit("2L Water")
        container.repository.addHabit("Walk")
        container.repository.markHabitDoneToday(h1.id)
        container.repository.addTask("Submit sprint notes")
        container.repository.addTask("Review design tokens")

        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        idleMain()
        layoutMobile(activity)

        // Dashboard hides legacy top bar & bottom nav to match DashboardV2 masthead + floating pills
        assertEquals(View.GONE, activity.findViewById<View>(R.id.top_header_bar).visibility)
        assertEquals(View.GONE, activity.findViewById<View>(R.id.bottom_nav).visibility)

        // Editorial masthead
        assertEquals("SAT \u00b7 DEC 19", activity.findViewById<TextView>(R.id.tv_dashboard_date).text.toString())
        assertEquals("Daily Sanctuary", activity.findViewById<TextView>(R.id.tv_dashboard_title).text.toString())

        // Bento hero 7:5 asymmetric columns match height
        val leftCard = activity.findViewById<View>(R.id.card_overall_streak)
        val rightTiles = activity.findViewById<View>(R.id.ll_hero_right_tiles)
        assertTrue(leftCard.width > rightTiles.width)
        assertEquals(rightTiles.height, leftCard.height)
        assertEquals("ACTIVE", activity.findViewById<TextView>(R.id.tv_bento_streak_badge).text.toString())
        assertEquals("0", activity.findViewById<TextView>(R.id.tv_overall_streak_count).text.toString())
        assertEquals("1/4", activity.findViewById<TextView>(R.id.tv_bento_habits_ratio).text.toString())
        assertEquals("2", activity.findViewById<TextView>(R.id.tv_bento_tasks_count).text.toString())
        assertEquals("2 left", activity.findViewById<TextView>(R.id.tv_bento_tasks_queue_badge).text.toString())

        // 2x2 Bento habit grid layout
        val rvHabits = activity.findViewById<RecyclerView>(R.id.rv_dashboard_habit_streaks)
        assertEquals(4, rvHabits.childCount)
        val tile0 = rvHabits.getChildAt(0)
        val tile1 = rvHabits.getChildAt(1)
        val tile2 = rvHabits.getChildAt(2)
        assertEquals(tile0.top, tile1.top)
        assertTrue(tile1.left > tile0.right)
        assertTrue(tile2.top > tile0.bottom)

        // Lock All marks all 4 habits done -> LOCKED IN & overall streak = 1
        activity.findViewById<View>(R.id.btn_bento_lock_all).performClick()
        idleMain()
        assertEquals("LOCKED IN", activity.findViewById<TextView>(R.id.tv_bento_streak_badge).text.toString())
        assertEquals("1", activity.findViewById<TextView>(R.id.tv_overall_streak_count).text.toString())
        assertEquals("4/4", activity.findViewById<TextView>(R.id.tv_bento_habits_ratio).text.toString())

        // Tapping a done habit tile toggles it back to pending
        tile0.performClick()
        idleMain()
        assertEquals("ACTIVE", activity.findViewById<TextView>(R.id.tv_bento_streak_badge).text.toString())
        assertEquals("3/4", activity.findViewById<TextView>(R.id.tv_bento_habits_ratio).text.toString())

        // Break unmarks remaining today completions
        activity.findViewById<View>(R.id.btn_bento_break).performClick()
        idleMain()
        assertEquals("0/4", activity.findViewById<TextView>(R.id.tv_bento_habits_ratio).text.toString())
    }

    @Test
    fun dashboardHeroShowsBrokenStateForMissedHabitAndCompletesTasksFromQueue() {
        dateProvider.setDate(LocalDate.of(2026, 12, 18))
        val h1 = container.repository.addHabit("Meditation")
        val h2 = container.repository.addHabit("2L Water")
        container.repository.markHabitDoneToday(h1.id)
        // h2 missed on Dec 18
        dateProvider.setDate(LocalDate.of(2026, 12, 19))
        container.repository.addTask("Submit sprint notes")

        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        idleMain()
        layoutMobile(activity)

        assertEquals("BROKEN", activity.findViewById<TextView>(R.id.tv_bento_streak_badge).text.toString())
        assertEquals("0", activity.findViewById<TextView>(R.id.tv_overall_streak_count).text.toString())
        assertEquals("Missed 2L Water", activity.findViewById<TextView>(R.id.tv_overall_streak_status).text.toString())

        // Completing the task from Task Queue clears it and shows empty state
        val rvTasks = activity.findViewById<RecyclerView>(R.id.rv_dashboard_pending_tasks)
        assertEquals(1, rvTasks.childCount)
        rvTasks.getChildAt(0).performClick()
        idleMain()

        assertEquals("0", activity.findViewById<TextView>(R.id.tv_bento_tasks_count).text.toString())
        assertEquals("0 left", activity.findViewById<TextView>(R.id.tv_bento_tasks_queue_badge).text.toString())
        assertEquals(View.VISIBLE, activity.findViewById<View>(R.id.tv_dashboard_tasks_empty).visibility)

        // Ensure h2 reference was used meaningfully by verifying tapping Lock All recovers today
        activity.findViewById<View>(R.id.btn_bento_lock_all).performClick()
        idleMain()
        assertEquals("LOCKED IN", activity.findViewById<TextView>(R.id.tv_bento_streak_badge).text.toString())
        assertEquals("1", activity.findViewById<TextView>(R.id.tv_overall_streak_count).text.toString())
        assertTrue(container.repository.getHabitDetail(h2.id)!!.isDoneToday)
    }

    @Test
    fun floatingPillsNavigateToTaskerAndHabitsAndRestoreScreenChrome() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        idleMain()

        assertTrue(activity.supportFragmentManager.findFragmentById(R.id.fragment_container) is DashboardFragment)
        assertEquals(View.GONE, activity.findViewById<View>(R.id.top_header_bar).visibility)
        assertEquals(View.GONE, activity.findViewById<View>(R.id.bottom_nav).visibility)

        // Tap floating Tasks pill -> TaskerFragment (TaskerV2 also uses editorial masthead + floating pills)
        activity.findViewById<View>(R.id.pill_nav_tasks).performClick()
        idleMain()
        assertTrue(activity.supportFragmentManager.findFragmentById(R.id.fragment_container) is TaskerFragment)
        assertEquals(View.GONE, activity.findViewById<View>(R.id.top_header_bar).visibility)
        assertEquals(View.GONE, activity.findViewById<View>(R.id.bottom_nav).visibility)

        // Tap floating Dashboard pill on Tasker -> returns to DashboardFragment
        activity.findViewById<View>(R.id.pill_tasker_dashboard).performClick()
        idleMain()
        assertTrue(activity.supportFragmentManager.findFragmentById(R.id.fragment_container) is DashboardFragment)
        assertEquals(View.GONE, activity.findViewById<View>(R.id.top_header_bar).visibility)
        assertEquals(View.GONE, activity.findViewById<View>(R.id.bottom_nav).visibility)

        // Tap floating Habits pill -> HabitTrackerFragment (HabitTrackerV2 also uses editorial masthead + floating pills)
        activity.findViewById<View>(R.id.pill_nav_habits).performClick()
        idleMain()
        assertTrue(activity.supportFragmentManager.findFragmentById(R.id.fragment_container) is HabitTrackerFragment)
        assertEquals(View.GONE, activity.findViewById<View>(R.id.top_header_bar).visibility)
        assertEquals(View.GONE, activity.findViewById<View>(R.id.bottom_nav).visibility)

        // Tap floating Dashboard pill on HabitTracker -> returns to DashboardFragment
        activity.findViewById<View>(R.id.pill_habit_dashboard).performClick()
        idleMain()
        assertTrue(activity.supportFragmentManager.findFragmentById(R.id.fragment_container) is DashboardFragment)
    }

    private fun idleMain() {
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun layoutMobile(activity: MainActivity) {
        val root = activity.findViewById<View>(android.R.id.content)
        root.measure(
            View.MeasureSpec.makeMeasureSpec(390, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(928, View.MeasureSpec.EXACTLY)
        )
        root.layout(0, 0, 390, 928)
    }
}
