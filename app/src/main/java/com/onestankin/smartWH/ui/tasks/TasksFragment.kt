package com.onestankin.smartWH.ui.tasks

import android.content.Intent
import android.os.Bundle
import android.view.HapticFeedbackConstants
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.DefaultItemAnimator
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.divider.MaterialDividerItemDecoration
import com.onestankin.smartWH.R
import com.onestankin.smartWH.data.model.TaskType
import com.onestankin.smartWH.data.model.WarehouseTask
import com.onestankin.smartWH.databinding.FragmentTasksBinding
import com.onestankin.smartWH.ui.common.SegmentSwitchAnimator
import com.onestankin.smartWH.ui.voice.VoiceQueryActivity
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

    private var modeSwitchAnimator: SegmentSwitchAnimator? = null

    /**
     * Соответствие кнопок сегментированного переключателя типам заданий.
     * Значения совпадают с `type` в API: place / move / pick.
     */
    private val modeButtons = mapOf(
        TaskType.PLACE to R.id.modePlace,
        TaskType.MOVE to R.id.modeMove,
        TaskType.PICK to R.id.modePick,
    )

    private val buttonModes = modeButtons.entries.associate { (type, id) -> id to type }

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

        binding.queuePanel.clipToOutline = true
        binding.tasksRecycler.layoutManager =
            LinearLayoutManager(requireContext())

        binding.tasksRecycler.adapter = taskAdapter
        val divider = MaterialDividerItemDecoration(requireContext(), LinearLayoutManager.VERTICAL)
        divider.dividerColor = ContextCompat.getColor(requireContext(), R.color.divider)
        divider.isLastItemDecorated = false
        binding.tasksRecycler.addItemDecoration(divider)

        binding.tasksRecycler.itemAnimator = DefaultItemAnimator().apply {
            addDuration = 220L
            removeDuration = 180L
            moveDuration = 220L
            changeDuration = 220L
        }

        binding.moreTasks.setOnClickListener { viewModel.loadMore() }

        binding.retryButton.setOnClickListener {
            viewModel.refresh()
        }

        binding.refreshButton.setOnClickListener {
            viewModel.refresh()
        }

        binding.voiceButton.setOnClickListener {
            startActivity(Intent(requireContext(), VoiceQueryActivity::class.java))
        }

        // Свайп влево/вправо переключает тип задания на соседний.
        binding.root.onSwipeLeft = { switchMode(1) }
        binding.root.onSwipeRight = { switchMode(-1) }

        modeSwitchAnimator = SegmentSwitchAnimator(
            binding.modeIndicator,
            binding.modeGroup
        )

        binding.modeGroup.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            buttonModes[checkedId]?.let(viewModel::setType)
        }

        binding.modeGroup.check(modeButtons.getValue(viewModel.type.value))

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.type.collect { type ->
                        binding.modeGroup.check(modeButtons.getValue(type))
                    }
                }

                launch {
                    viewModel.isRefreshing.collect { refreshing ->
                        binding.moreTasks.isEnabled = !refreshing
                        binding.refreshButton.isEnabled = !refreshing
                        binding.refreshIndicator.visibility =
                            if (refreshing) View.VISIBLE else View.INVISIBLE
                    }
                }

                viewModel.uiState.collect(::render)
            }
        }
    }

    /**
     * Переключает тип задания на [offset] позиций.
     * Возвращает true, если переключение произошло (для тактильного отклика).
     */
    private fun switchMode(offset: Int) {
        if (viewModel.shiftType(offset)) {
            binding.root.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        }
    }

    private fun render(state: TasksUiState) {
        val tasks = (state as? TasksUiState.Success)?.tasks.orEmpty()
        val error = state as? TasksUiState.Error

        binding.loadingGroup.isVisible =
            state is TasksUiState.Loading

        binding.errorGroup.isVisible =
            error != null

        // Техническая причина ошибки: адрес, таймаут, ошибка парсинга и т.п.
        binding.errorMessage.isVisible = !error?.message.isNullOrBlank()
        binding.errorMessage.text = error?.message.orEmpty()

        binding.emptyGroup.isVisible =
            state is TasksUiState.Success && tasks.isEmpty()

        binding.tasksRecycler.isVisible =
            state is TasksUiState.Success && tasks.isNotEmpty()

        binding.queueState.isVisible = !binding.tasksRecycler.isVisible

        binding.taskCount.isVisible =
            state is TasksUiState.Success
        binding.refreshButton.isVisible = state is TasksUiState.Success
        binding.moreTasks.isVisible = state is TasksUiState.Success && state.nextBeforeId != null
        val failedPage = state is TasksUiState.Success && state.pageError != null
        binding.moreTasks.setText(if (failedPage) R.string.queue_page_retry else R.string.queue_load_more)

        taskAdapter.submitList((state as? TasksUiState.Success)?.tasks)
        if (state is TasksUiState.Success) {
            val hasMore = state.nextBeforeId != null
            val countText = if (hasMore) "${tasks.size}+" else tasks.size.toString()
            binding.taskCount.contentDescription = getString(
                if (hasMore) R.string.tasks_loaded else R.string.tasks_total, tasks.size
            )
            if (binding.taskCount.text != countText) {
                binding.taskCount.animate().cancel()

                if (binding.taskCount.text.isNotEmpty()) {
                    binding.taskCount.alpha = 0.4f
                    binding.taskCount.animate()
                        .alpha(1f)
                        .setDuration(180L)
                        .start()
                }

                binding.taskCount.text = countText
            }
        }
    }

    private fun showTaskDetails(task: WarehouseTask) {
        TaskActivity.start(requireContext(), task)
    }

    override fun onResume() {
        super.onResume()
        // Пока список был закрыт, могли измениться склад или статус задания.
        viewModel.refresh(clearPrevious = true)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        binding.tasksRecycler.adapter = null
        modeSwitchAnimator = null
        _binding = null
    }
}
