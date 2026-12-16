package com.fybitq.beta.ui

import android.content.res.ColorStateList
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.fybitq.beta.R
import com.google.android.material.bottomnavigation.BottomNavigationView

class MainActivity : AppCompatActivity() {

    private var currentNavId: Int = R.id.nav_dashboard

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val bottomNav = findViewById<BottomNavigationView>(R.id.bottom_nav)
        configureFlatBottomNav(bottomNav)

        if (savedInstanceState == null) {
            currentNavId = R.id.nav_dashboard
            showFragment(DashboardFragment())
            bottomNav.selectedItemId = R.id.nav_dashboard
        } else {
            currentNavId = savedInstanceState.getInt(KEY_SELECTED_NAV_ID, R.id.nav_dashboard)
        }

        bottomNav.setOnItemSelectedListener { item ->
            if (item.itemId == currentNavId && supportFragmentManager.findFragmentById(R.id.fragment_container) != null) {
                return@setOnItemSelectedListener true
            }
            val fragment: Fragment = when (item.itemId) {
                R.id.nav_dashboard -> DashboardFragment()
                R.id.nav_habits -> HabitTrackerFragment()
                R.id.nav_tasks -> TaskerFragment()
                else -> return@setOnItemSelectedListener false
            }
            currentNavId = item.itemId
            showFragment(fragment)
            true
        }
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
