package com.onestankin.smartWH

import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import com.onestankin.smartWH.databinding.ActivityMainBinding
import com.onestankin.smartWH.ui.settings.SettingsFragment
import com.onestankin.smartWH.ui.settings.ThemeSettings
import com.onestankin.smartWH.ui.tasks.TasksFragment

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    companion object {
        private const val KEY_SELECTED_TAB = "selected_tab"
    }

    override fun onCreate(savedInstanceState: Bundle?) {

        ThemeSettings.applySaved(this)

        super.onCreate(savedInstanceState)

        enableEdgeToEdge()

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->

            val systemBars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars()
            )

            view.updatePadding(
                left = systemBars.left,
                top = systemBars.top,
                right = systemBars.right,
                bottom = systemBars.bottom
            )

            insets
        }

        val selectedTab = savedInstanceState?.getInt(
            KEY_SELECTED_TAB,
            R.id.navigation_tasks
        ) ?: R.id.navigation_tasks

        if (savedInstanceState == null) {
            showSection(TasksFragment())
        }

        binding.modeNavigation.selectedItemId = selectedTab
        updateSectionTitle(selectedTab)

        binding.modeNavigation.setOnItemSelectedListener { item ->

            updateSectionTitle(item.itemId)

            when (item.itemId) {

                R.id.navigation_tasks -> {
                    showSection(TasksFragment())
                    true
                }

                R.id.navigation_settings -> {
                    showSection(SettingsFragment())
                    true
                }

                else -> false
            }
        }
    }

    private fun showSection(fragment: Fragment) {
        supportFragmentManager.beginTransaction()
            .replace(
                R.id.tasksContainer,
                fragment
            )
            .commit()
    }

    private fun updateSectionTitle(itemId: Int) {
        binding.sectionTitle.setText(
            if (itemId == R.id.navigation_settings) {
                R.string.nav_settings
            } else {
                R.string.nav_tasks
            }
        )
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putInt(
            KEY_SELECTED_TAB,
            binding.modeNavigation.selectedItemId
        )

        super.onSaveInstanceState(outState)
    }
}
