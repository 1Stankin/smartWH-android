package com.onestankin.smartWH.ui.tasks

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.GridLayoutManager
import com.onestankin.smartWH.data.model.WarehouseTask
import com.onestankin.smartWH.databinding.FragmentTasksBinding
import com.onestankin.smartWH.ui.details.TaskDetailsBottomSheet
import kotlinx.coroutines.launch

class TasksFragment : Fragment() {

    private var _binding: FragmentTasksBinding? = null
    private val binding get() = _binding!!

    private val viewModel: TasksViewModel by activityViewModels { TasksViewModel.Factory }
    private val taskAdapter = TaskAdapter { task -> showTaskDetails(task) }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentTasksBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.tasksRecycler.layoutManager = GridLayoutManager(requireContext(), 2)
        binding.tasksRecycler.adapter = taskAdapter
        binding.retryButton.setOnClickListener { viewModel.retry() }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect(::render)
            }
        }
    }

    private fun render(state: TasksUiState) {
        val tasks = (state as? TasksUiState.Success)?.tasks.orEmpty()

        binding.loadingGroup.isVisible = state is TasksUiState.Loading
        binding.errorGroup.isVisible = state is TasksUiState.Error
        binding.emptyGroup.isVisible = state is TasksUiState.Success && tasks.isEmpty()
        binding.tasksRecycler.isVisible = state is TasksUiState.Success && tasks.isNotEmpty()

        if (state is TasksUiState.Success) {
            taskAdapter.submitList(tasks) {
                binding.tasksRecycler.scrollToPosition(0)
            }
        }
    }

    private fun showTaskDetails(task: WarehouseTask) {
        TaskDetailsBottomSheet.newInstance(task).show(parentFragmentManager, "task_details")
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
