package com.onestankin.smartWH

import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.onestankin.smartWH.data.model.WorkMode
import com.onestankin.smartWH.databinding.ActivityMainBinding
import com.onestankin.smartWH.ui.tasks.TasksFragment
import com.onestankin.smartWH.ui.tasks.TasksViewModel

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private val viewModel: TasksViewModel by viewModels { TasksViewModel.Factory }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.updatePadding(
                left = systemBars.left,
                top = systemBars.top,
                right = systemBars.right,
                bottom = systemBars.bottom,
            )
            insets
        }

        if (savedInstanceState == null) {
            supportFragmentManager.beginTransaction()
                .replace(R.id.tasksContainer, TasksFragment())
                .commit()
        }

        binding.modeNavigation.setOnItemSelectedListener { item ->
            val mode = when (item.itemId) {
                R.id.mode_receiving -> WorkMode.RECEIVING
                R.id.mode_placement -> WorkMode.PLACEMENT
                R.id.mode_shipping -> WorkMode.SHIPPING
                else -> null
            }
            mode?.let(viewModel::setMode)
            true
        }
        binding.modeNavigation.selectedItemId = viewModel.mode.value.menuItemId()
    }

    private fun WorkMode.menuItemId(): Int = when (this) {
        WorkMode.RECEIVING -> R.id.mode_receiving
        WorkMode.PLACEMENT -> R.id.mode_placement
        WorkMode.SHIPPING -> R.id.mode_shipping
    }
}
