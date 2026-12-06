package com.onestankin.smartWH

import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.ImageView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.doOnPreDraw
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import com.onestankin.smartWH.data.remote.ServerConfig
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
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout() or WindowInsetsCompat.Type.ime()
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

        if (ServerConfig.needsSetup) selectedTab = R.id.navigation_settings
        if (savedInstanceState == null) {
            showSection(fragmentFor(selectedTab))
        }

        applySelectedTab(selectedTab)

        binding.navigationTasks.isEnabled = !ServerConfig.needsSetup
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

    internal fun openConfiguredWarehouse() {
        binding.navigationTasks.isEnabled = true
        selectTab(R.id.navigation_tasks)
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
        binding.navigationTasks.isSelected = itemId == R.id.navigation_tasks
        binding.navigationSettings.isSelected = itemId == R.id.navigation_settings
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putInt(
            KEY_SELECTED_TAB,
            selectedTab
        )

        super.onSaveInstanceState(outState)
    }
}
