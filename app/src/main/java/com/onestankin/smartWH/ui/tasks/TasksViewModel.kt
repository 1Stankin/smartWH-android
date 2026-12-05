package com.onestankin.smartWH.ui.tasks

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.onestankin.smartWH.SmartWarehouseApplication
import com.onestankin.smartWH.data.model.WarehouseTask
import com.onestankin.smartWH.data.model.WorkMode
import com.onestankin.smartWH.data.repository.TaskRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface TasksUiState {
    data object Loading : TasksUiState
    data class Success(val tasks: List<WarehouseTask>) : TasksUiState
    data class Error(val message: String) : TasksUiState
}

class TasksViewModel(
    private val repository: TaskRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow<TasksUiState>(TasksUiState.Loading)
    val uiState = _uiState.asStateFlow()

    private val _mode = MutableStateFlow(WorkMode.RECEIVING)
    val mode = _mode.asStateFlow()

    private var loadJob: Job? = null

    init {
        loadTasks()
    }

    fun setMode(mode: WorkMode) {
        if (_mode.value == mode) return
        _mode.value = mode
        loadTasks()
    }

    fun shiftMode(offset: Int): Boolean {
        val modes = WorkMode.entries
        val currentIndex = modes.indexOf(_mode.value)
        val targetIndex = (currentIndex + offset).coerceIn(0, modes.lastIndex)

        if (targetIndex == currentIndex) return false

        setMode(modes[targetIndex])
        return true
    }

    fun retry() {
        loadTasks()
    }

    private fun loadTasks() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _uiState.value = TasksUiState.Loading
            _uiState.value = try {
                TasksUiState.Success(repository.getTasks(_mode.value))
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                TasksUiState.Error(exception.message.orEmpty())
            }
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val application = this[APPLICATION_KEY] as SmartWarehouseApplication
                TasksViewModel(application.container.taskRepository)
            }
        }
    }
}
