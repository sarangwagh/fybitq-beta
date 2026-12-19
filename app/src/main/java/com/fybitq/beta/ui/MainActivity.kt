package com.fybitq.beta.ui

import android.content.res.ColorStateList
import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.fybitq.beta.R
import com.google.android.material.bottomnavigation.BottomNavigationView

class MainActivity : AppCompatActivity() {

    private var currentNavId: Int = R.id.nav_dashboard
    private lateinit var topHeaderBar: View
    private lateinit var dividerTopHeader: View
    private lateinit var dividerBottomNav: View
    private lateinit var bottomNav: BottomNavigationView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        topHeaderBar = findViewById(R.id.top_header_bar)
        dividerTopHeader = findViewById(R.id.divider_top_header)
        dividerBottomNav = findViewById(R.id.divider_bottom_nav)
        bottomNav = findViewById(R.id.bottom_nav)
        configureFlatBottomNav(bottomNav)

        if (savedInstanceState == null) {
            currentNavId = R.id.nav_dashboard
            showFragment(DashboardFragment())
            bottomNav.selectedItemId = R.id.nav_dashboard
        } else {
            currentNavId = savedInstanceState.getInt(KEY_SELECTED_NAV_ID, R.id.nav_dashboard)
        }
        updateChromeForDestination(currentNavId)

        bottomNav.setOnItemSelectedListener { item ->
            if (item.itemId == currentNavId && supportFragmentManager.findFragmentById(R.id.fragment_container) != null) {
                updateChromeForDestination(currentNavId)
                return@setOnItemSelectedListener true
            }
            val fragment: Fragment = when (item.itemId) {
                R.id.nav_dashboard -> DashboardFragment()
                R.id.nav_habits -> HabitTrackerFragment()
                R.id.nav_tasks -> TaskerFragment()
                else -> return@setOnItemSelectedListener false
            }
            currentNavId = item.itemId
            updateChromeForDestination(currentNavId)
            showFragment(fragment)
            true
        }
    }

    fun navigateToTab(navItemId: Int) {
        bottomNav.selectedItemId = navItemId
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(KEY_SELECTED_NAV_ID, currentNavId)
    }

    private fun showFragment(fragment: Fragment) {
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragment_container, fragment)
            .commit()
    }

    @Suppress("DEPRECATION")
    private fun updateChromeForDestination(navItemId: Int) {
        val isEditorialBento = navItemId == R.id.nav_dashboard ||
            navItemId == R.id.nav_habits ||
            navItemId == R.id.nav_tasks
        val chromeVisibility = if (isEditorialBento) View.GONE else View.VISIBLE
        topHeaderBar.visibility = chromeVisibility
        dividerTopHeader.visibility = chromeVisibility
        dividerBottomNav.visibility = chromeVisibility
        bottomNav.visibility = chromeVisibility
        window.statusBarColor = ContextCompat.getColor(
            this,
            if (isEditorialBento) R.color.sanctuary_surface else R.color.color_bg_primary
        )
    }

    private fun configureFlatBottomNav(bottomNav: BottomNavigationView) {
        val activeColor = ContextCompat.getColor(this, R.color.color_accent_plum)
        val inactiveColor = ContextCompat.getColor(this, R.color.color_text_secondary)
        val states = arrayOf(
            intArrayOf(android.R.attr.state_checked),
            intArrayOf(-android.R.attr.state_checked)
        )
        val colors = intArrayOf(activeColor, inactiveColor)
        val stateList = ColorStateList(states, colors)
        bottomNav.itemIconTintList = stateList
        bottomNav.itemTextColor = stateList
    }

    companion object {
        private const val KEY_SELECTED_NAV_ID = "selected_nav_id"
    }
}
