package com.onestankin.smartWH.ui.tasks

import android.os.Bundle
import android.view.HapticFeedbackConstants
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.onestankin.smartWH.R
import com.onestankin.smartWH.data.model.WarehouseTask
import com.onestankin.smartWH.data.model.WorkMode
import com.onestankin.smartWH.databinding.FragmentTasksBinding
import com.onestankin.smartWH.ui.details.TaskDetailsBottomSheet
import kotlinx.coroutines.launch

class TasksFragment : Fragment() {

    private var _binding: FragmentTasksBinding? = null
    private val binding get() = _binding!!

    private val viewModel: TasksViewModel by activityViewModels {
        TasksViewModel.Factory
    }

    private val taskAdapter = TaskAdapter { task ->
        showTaskDetails(task)
    }

    private val modeButtons = mapOf(
        WorkMode.RECEIVING to R.id.modeReceiving,
        WorkMode.PLACEMENT to R.id.modePlacement,
        WorkMode.SHIPPING to R.id.modeShipping,
    )

    private val buttonModes = modeButtons.entries.associate { (mode, id) -> id to mode }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentTasksBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.tasksRecycler.layoutManager =
            LinearLayoutManager(requireContext())

        binding.tasksRecycler.adapter = taskAdapter

        binding.retryButton.setOnClickListener {
            viewModel.retry()
        }

        binding.root.onSwipeLeft = { switchMode(1) }
        binding.root.onSwipeRight = { switchMode(-1) }

        binding.modeGroup.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            buttonModes[checkedId]?.let(viewModel::setMode)
        }

        binding.modeGroup.check(modeButtons.getValue(viewModel.mode.value))

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.mode.collect { mode ->
                        binding.modeGroup.check(modeButtons.getValue(mode))
                    }
                }

                viewModel.uiState.collect(::render)
            }
        }
    }

    private fun switchMode(offset: Int) {
        if (viewModel.shiftMode(offset)) {
            binding.root.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        }
    }

    private fun render(state: TasksUiState) {
        val tasks = (state as? TasksUiState.Success)?.tasks.orEmpty()

        binding.loadingGroup.isVisible =
            state is TasksUiState.Loading

        binding.errorGroup.isVisible =
            state is TasksUiState.Error

        binding.emptyGroup.isVisible =
            state is TasksUiState.Success && tasks.isEmpty()

        binding.tasksRecycler.isVisible =
            state is TasksUiState.Success && tasks.isNotEmpty()

        binding.taskCount.isVisible =
            state is TasksUiState.Success

        if (state is TasksUiState.Success) {
            binding.taskCount.text = getString(R.string.tasks_total, tasks.size)

            taskAdapter.submitList(tasks) {
                binding.tasksRecycler.scrollToPosition(0)
            }
        }
    }

    private fun showTaskDetails(task: WarehouseTask) {
        TaskDetailsBottomSheet
            .newInstance(task)
            .show(parentFragmentManager, "task_details")
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
