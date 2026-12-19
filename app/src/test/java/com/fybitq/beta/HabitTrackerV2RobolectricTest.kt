package com.fybitq.beta

import android.content.Context
import android.os.Looper
import android.view.View
import android.widget.CheckBox
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ApplicationProvider
import com.fybitq.beta.data.FybitQDbHelper
import com.fybitq.beta.ui.AddHabitBottomSheet
import com.fybitq.beta.ui.DashboardFragment
import com.fybitq.beta.ui.HabitDetailBottomSheet
import com.fybitq.beta.ui.HabitTrackerFragment
import com.fybitq.beta.ui.MainActivity
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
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
class HabitTrackerV2RobolectricTest {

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
    fun habitTrackerRendersEditorialMastheadBentoHeroHabitRowsAndTogglePills() {
        val h1 = container.repository.addHabit("Morning Meditation")
        container.repository.addHabit("Drink 2L Water")
        container.repository.markHabitDoneToday(h1.id)

        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        idleMain()
        activity.findViewById<View>(R.id.pill_nav_habits).performClick()
        idleMain()
        layoutMobile(activity)

        val fragment = activity.supportFragmentManager.findFragmentById(R.id.fragment_container) as HabitTrackerFragment
        val root = fragment.requireView()

        assertEquals(View.GONE, activity.findViewById<View>(R.id.top_header_bar).visibility)
        assertEquals(View.GONE, activity.findViewById<View>(R.id.bottom_nav).visibility)

        // Editorial Masthead
        assertEquals("HABITS \u00b7 DEC 19", root.findViewById<TextView>(R.id.tv_habit_tracker_date).text.toString())
        assertEquals("Habit Tracker", root.findViewById<TextView>(R.id.tv_habit_tracker_title).text.toString())

        // 7:5 Bento Hero
        val leftCard = root.findViewById<View>(R.id.card_habit_hero_streak)
        val rightTile = root.findViewById<View>(R.id.tile_habit_hero_today)
        assertTrue(leftCard.width > rightTile.width)
        assertEquals(leftCard.height, rightTile.height)
        assertEquals("ACTIVE", root.findViewById<TextView>(R.id.tv_habit_hero_badge).text.toString())
        assertEquals("0", root.findViewById<TextView>(R.id.tv_habit_hero_streak_count).text.toString())
        assertEquals("1/2", root.findViewById<TextView>(R.id.tv_habit_hero_done_ratio).text.toString())
        assertEquals(2, root.findViewById<LinearLayout>(R.id.ll_habit_hero_segments).childCount)
        assertEquals("2 active", root.findViewById<TextView>(R.id.tv_habits_count_badge).text.toString())

        // Habit row toggle pill shows Done / Mark and updates Hero to LOCKED IN when all done
        val rvHabits = root.findViewById<RecyclerView>(R.id.rv_habits)
        assertEquals(2, rvHabits.childCount)
        val row0 = rvHabits.getChildAt(0)
        val row1 = rvHabits.getChildAt(1)
        assertEquals("Done", row0.findViewById<TextView>(R.id.tv_habit_toggle_label).text.toString())
        assertEquals("Mark", row1.findViewById<TextView>(R.id.tv_habit_toggle_label).text.toString())

        row1.findViewById<CheckBox>(R.id.cb_habit_done_today).performClick()
        idleMain()
        assertEquals("LOCKED IN", root.findViewById<TextView>(R.id.tv_habit_hero_badge).text.toString())
        assertEquals("1", root.findViewById<TextView>(R.id.tv_habit_hero_streak_count).text.toString())
        assertEquals("2/2", root.findViewById<TextView>(R.id.tv_habit_hero_done_ratio).text.toString())
    }

    @Test
    fun addAndDetailSheetsSupportCloseButtonsAndDashboardPillNavigatesBack() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        idleMain()
        activity.findViewById<View>(R.id.pill_nav_habits).performClick()
        idleMain()

        val fragment = activity.supportFragmentManager.findFragmentById(R.id.fragment_container) as HabitTrackerFragment
        val root = fragment.requireView()
        assertEquals(
            "No habits tracked yet. Tap Add Habit to begin.",
            root.findViewById<TextView>(R.id.tv_habits_empty).text.toString()
        )

        // Open AddHabitBottomSheet, test close button, then re-open and add
        root.findViewById<MaterialButton>(R.id.btn_add_habit).performClick()
        idleMain()
        val addSheet = fragment.childFragmentManager.findFragmentByTag(AddHabitBottomSheet.TAG) as? AddHabitBottomSheet
        assertNotNull(addSheet)
        assertEquals("New Habit", addSheet!!.requireView().findViewById<TextView>(R.id.tv_add_habit_title).text.toString())
        addSheet.requireView().findViewById<ImageButton>(R.id.btn_close_add_habit).performClick()
        idleMain()
        assertNull(fragment.childFragmentManager.findFragmentByTag(AddHabitBottomSheet.TAG))
        assertTrue(container.repository.getHabitSummaries().isEmpty())

        root.findViewById<MaterialButton>(R.id.btn_add_habit).performClick()
        idleMain()
        val addSheet2 = fragment.childFragmentManager.findFragmentByTag(AddHabitBottomSheet.TAG) as AddHabitBottomSheet
        addSheet2.requireView().findViewById<TextInputEditText>(R.id.et_habit_name).setText("Evening Walk")
        addSheet2.requireView().findViewById<MaterialButton>(R.id.btn_save_habit).performClick()
        idleMain()
        layoutMobile(activity)

        // Tap row to open HabitDetailBottomSheet, verify streak + activity label + close button
        val rvHabits = root.findViewById<RecyclerView>(R.id.rv_habits)
        rvHabits.getChildAt(0).performClick()
        idleMain()
        val detailSheet = fragment.childFragmentManager.findFragmentByTag(HabitDetailBottomSheet.TAG) as? HabitDetailBottomSheet
        assertNotNull(detailSheet)
        assertEquals("0 day streak", detailSheet!!.requireView().findViewById<TextView>(R.id.tv_detail_habit_streak).text.toString())
        assertEquals("Activity (Last 12 Weeks)", detailSheet.requireView().findViewById<TextView>(R.id.tv_activity_grid_label).text.toString())
        detailSheet.requireView().findViewById<ImageButton>(R.id.btn_close_habit_detail).performClick()
        idleMain()
        assertNull(fragment.childFragmentManager.findFragmentByTag(HabitDetailBottomSheet.TAG))

        // Floating Dashboard pill navigates back to DashboardFragment
        root.findViewById<View>(R.id.pill_habit_dashboard).performClick()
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
