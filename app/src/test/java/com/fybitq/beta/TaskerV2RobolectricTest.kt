package com.fybitq.beta

import android.content.Context
import android.graphics.Paint
import android.os.Looper
import android.view.View
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ApplicationProvider
import com.fybitq.beta.data.FybitQDbHelper
import com.fybitq.beta.ui.AddTaskBottomSheet
import com.fybitq.beta.ui.DashboardFragment
import com.fybitq.beta.ui.MainActivity
import com.fybitq.beta.ui.TaskerFragment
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
class TaskerV2RobolectricTest {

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
    fun taskerRendersEditorialMastheadBentoHeroTodoAndCompletedSectionsAndTogglesBothWays() {
        container.repository.addTask("Submit sprint notes")
        container.repository.addTask("Pick up prescription")
        val doneTask = container.repository.addTask("Buy coffee beans")
        container.repository.setTaskCompleted(doneTask.id, true)

        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        idleMain()
        activity.findViewById<View>(R.id.pill_nav_tasks).performClick()
        idleMain()
        layoutMobile(activity)

        val taskerFragment = activity.supportFragmentManager.findFragmentById(R.id.fragment_container) as TaskerFragment
        assertEquals(View.GONE, activity.findViewById<View>(R.id.top_header_bar).visibility)
        assertEquals(View.GONE, activity.findViewById<View>(R.id.bottom_nav).visibility)

        // Editorial masthead
        assertEquals("TASKER \u00b7 DEC 19", taskerFragment.requireView().findViewById<TextView>(R.id.tv_tasker_date).text.toString())
        assertEquals("Today's Tasks", taskerFragment.requireView().findViewById<TextView>(R.id.tv_tasker_title).text.toString())

        // 7:5 Bento Hero summary
        val queueCard = taskerFragment.requireView().findViewById<View>(R.id.card_tasker_hero_queue)
        val doneTile = taskerFragment.requireView().findViewById<View>(R.id.tile_tasker_hero_done)
        assertTrue(queueCard.width > doneTile.width)
        assertEquals(queueCard.height, doneTile.height)
        assertEquals("2", taskerFragment.requireView().findViewById<TextView>(R.id.tv_tasker_hero_open_count).text.toString())
        assertEquals("1/3", taskerFragment.requireView().findViewById<TextView>(R.id.tv_tasker_hero_done_ratio).text.toString())
        assertEquals(3, taskerFragment.requireView().findViewById<LinearLayout>(R.id.ll_tasker_hero_segments).childCount)

        // To Do and Completed sections with badges & cards
        val rvTasks = taskerFragment.requireView().findViewById<RecyclerView>(R.id.rv_tasks)
        assertEquals(5, rvTasks.adapter?.itemCount)

        val todoHeader = rvTasks.getChildAt(0)
        assertEquals("To Do", todoHeader.findViewById<TextView>(R.id.tv_task_section_header).text.toString())
        assertEquals("2 left", todoHeader.findViewById<TextView>(R.id.tv_task_section_badge).text.toString())

        val todoRow = rvTasks.getChildAt(1)
        assertEquals("Submit sprint notes", todoRow.findViewById<TextView>(R.id.tv_task_title).text.toString())
        assertEquals("To Do", todoRow.findViewById<TextView>(R.id.tv_task_status_pill).text.toString())

        val completedHeader = rvTasks.getChildAt(3)
        assertEquals("Completed", completedHeader.findViewById<TextView>(R.id.tv_task_section_header).text.toString())
        assertEquals("1 done", completedHeader.findViewById<TextView>(R.id.tv_task_section_badge).text.toString())

        val completedRow = rvTasks.getChildAt(4)
        val completedTitle = completedRow.findViewById<TextView>(R.id.tv_task_title)
        assertEquals("Buy coffee beans", completedTitle.text.toString())
        assertTrue((completedTitle.paintFlags and Paint.STRIKE_THRU_TEXT_FLAG) != 0)
        assertEquals("Done", completedRow.findViewById<TextView>(R.id.tv_task_status_pill).text.toString())

        // Tapping whole pending card completes it
        todoRow.performClick()
        idleMain()
        assertEquals("1", taskerFragment.requireView().findViewById<TextView>(R.id.tv_tasker_hero_open_count).text.toString())
        assertEquals("2/3", taskerFragment.requireView().findViewById<TextView>(R.id.tv_tasker_hero_done_ratio).text.toString())

        // Tapping completed card moves it back to To Do
        layoutMobile(activity)
        rvTasks.getChildAt(3).performClick()
        idleMain()
        assertEquals("2", taskerFragment.requireView().findViewById<TextView>(R.id.tv_tasker_hero_open_count).text.toString())
        assertEquals("1/3", taskerFragment.requireView().findViewById<TextView>(R.id.tv_tasker_hero_done_ratio).text.toString())
    }

    @Test
    fun addTaskBottomSheetSupportsCloseButtonAndAddsTaskAndDashboardPillNavigatesBack() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        idleMain()
        activity.findViewById<View>(R.id.pill_nav_tasks).performClick()
        idleMain()

        val taskerFragment = activity.supportFragmentManager.findFragmentById(R.id.fragment_container) as TaskerFragment
        taskerFragment.requireView().findViewById<MaterialButton>(R.id.btn_add_task).performClick()
        idleMain()

        val sheet = taskerFragment.childFragmentManager.findFragmentByTag(AddTaskBottomSheet.TAG) as? AddTaskBottomSheet
        assertNotNull(sheet)
        assertEquals("New Task", sheet!!.requireView().findViewById<TextView>(R.id.tv_add_task_title).text.toString())

        // Close button dismisses without creating task
        sheet.requireView().findViewById<ImageButton>(R.id.btn_close_add_task).performClick()
        idleMain()
        assertNull(taskerFragment.childFragmentManager.findFragmentByTag(AddTaskBottomSheet.TAG))
        assertTrue(container.repository.getPendingTasks().isEmpty())

        // Re-open, add task, and verify Tasker updates
        taskerFragment.requireView().findViewById<MaterialButton>(R.id.btn_add_task).performClick()
        idleMain()
        val sheet2 = taskerFragment.childFragmentManager.findFragmentByTag(AddTaskBottomSheet.TAG) as AddTaskBottomSheet
        sheet2.requireView().findViewById<TextInputEditText>(R.id.et_task_title).setText("Send weekly update")
        sheet2.requireView().findViewById<MaterialButton>(R.id.btn_save_task).performClick()
        idleMain()

        assertEquals(1, container.repository.getPendingTasks().size)
        assertEquals("1", taskerFragment.requireView().findViewById<TextView>(R.id.tv_tasker_hero_open_count).text.toString())

        // Floating Dashboard pill navigates back to DashboardFragment
        taskerFragment.requireView().findViewById<View>(R.id.pill_tasker_dashboard).performClick()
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
