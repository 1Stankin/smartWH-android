package com.onestankin.smartWH

import android.content.res.ColorStateList
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.doOnPreDraw
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import com.onestankin.smartWH.databinding.ActivityMainBinding
import com.onestankin.smartWH.ui.settings.SettingsFragment
import com.onestankin.smartWH.ui.settings.ThemeSettings
import com.onestankin.smartWH.ui.settings.ThemeTransition
import com.onestankin.smartWH.ui.tasks.TasksFragment

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private var selectedTab = R.id.navigation_tasks

    companion object {
        private const val KEY_SELECTED_TAB = "selected_tab"
        private const val THEME_CROSSFADE_DURATION = 300L
    }

    override fun onCreate(savedInstanceState: Bundle?) {

        ThemeSettings.applySaved(this)

        super.onCreate(savedInstanceState)

        enableEdgeToEdge()

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        showThemeTransitionIfNeeded()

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

        selectedTab = savedInstanceState?.getInt(
            KEY_SELECTED_TAB,
            R.id.navigation_tasks
        ) ?: R.id.navigation_tasks

        if (savedInstanceState == null) {
            showSection(fragmentFor(selectedTab))
        }

        applySelectedTab(selectedTab)

        binding.navigationTasks.setOnClickListener {
            selectTab(R.id.navigation_tasks)
        }

        binding.navigationSettings.setOnClickListener {
            selectTab(R.id.navigation_settings)
        }
    }

    /**
     * Сразу в первом кадре кладёт снимок старой темы поверх окна
     * и плавно растворяет его — без вспышки новой темы.
     */
    private fun showThemeTransitionIfNeeded() {
        val snapshot = ThemeTransition.consume() ?: return
        val decor = window.decorView as? ViewGroup

        if (decor == null) {
            snapshot.recycle()
            return
        }

        val overlay = ImageView(this).apply {
            setImageBitmap(snapshot)
            scaleType = ImageView.ScaleType.FIT_XY
            isClickable = true
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }

        decor.addView(
            overlay,
            ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )

        overlay.doOnPreDraw {
            overlay.animate()
                .alpha(0f)
                .setDuration(THEME_CROSSFADE_DURATION)
                .setInterpolator(DecelerateInterpolator())
                .withEndAction {
                    decor.removeView(overlay)
                    snapshot.recycle()
                }
                .start()
        }
    }

    private fun selectTab(itemId: Int) {
        if (selectedTab == itemId) return

        selectedTab = itemId
        applySelectedTab(itemId)
        showSection(fragmentFor(itemId))
    }

    private fun fragmentFor(itemId: Int): Fragment =
        if (itemId == R.id.navigation_settings) {
            SettingsFragment()
        } else {
            TasksFragment()
        }

    private fun showSection(fragment: Fragment) {
        supportFragmentManager.beginTransaction()
            .replace(
                R.id.tasksContainer,
                fragment
            )
            .commit()
    }

    private fun applySelectedTab(itemId: Int) {
        updateSectionTitle(itemId)

        styleNavItem(
            icon = binding.navTasksIcon,
            label = binding.navTasksLabel,
            indicator = binding.navTasksIndicator,
            selected = itemId == R.id.navigation_tasks
        )

        styleNavItem(
            icon = binding.navSettingsIcon,
            label = binding.navSettingsLabel,
            indicator = binding.navSettingsIndicator,
            selected = itemId == R.id.navigation_settings
        )
    }

    private fun styleNavItem(
        icon: ImageView,
        label: TextView,
        indicator: View,
        selected: Boolean
    ) {
        val color = ContextCompat.getColor(
            this,
            if (selected) R.color.text_primary else R.color.text_secondary
        )

        icon.imageTintList = ColorStateList.valueOf(color)
        label.setTextColor(color)
        indicator.visibility = if (selected) View.VISIBLE else View.INVISIBLE
    }

    private fun updateSectionTitle(itemId: Int) {
        binding.sectionTitle.setText(
            if (itemId == R.id.navigation_settings) {
                R.string.nav_settings
            } else {
                R.string.nav_tasks
            }
        )
        binding.sectionSubtitle.setText(
            if (itemId == R.id.navigation_settings) {
                R.string.header_subtitle_settings
            } else {
                R.string.header_subtitle_tasks
            }
        )
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putInt(
            KEY_SELECTED_TAB,
            selectedTab
        )

        super.onSaveInstanceState(outState)
    }
}
