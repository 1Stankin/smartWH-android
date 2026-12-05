package com.onestankin.smartWH.ui.tasks

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.onestankin.smartWH.SmartWarehouseApplication
import com.onestankin.smartWH.data.model.TaskType
import com.onestankin.smartWH.data.model.WarehouseTask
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

    private val _type = MutableStateFlow(TaskType.PLACE)
    val type = _type.asStateFlow()

    private var loadJob: Job? = null

    init {
        loadTasks()
    }

    fun setType(type: TaskType) {
        if (_type.value == type) return
        _type.value = type
        loadTasks()
    }

    /**
     * Сдвигает выбранный тип на [offset] позиций в списке типов
     * (используется свайпами влево/вправо).
     * Возвращает true, если тип действительно изменился.
     */
    fun shiftType(offset: Int): Boolean {
        val types = TaskType.entries
        val currentIndex = types.indexOf(_type.value)
        val targetIndex = (currentIndex + offset).coerceIn(0, types.lastIndex)

        if (targetIndex == currentIndex) return false

        setType(types[targetIndex])
        return true
    }

    fun retry() {
        loadTasks()
    }

    private fun loadTasks() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            // Пока на экране есть задания, обновляем список тихо: не подменяем
            // его большой карточкой «Загрузка заданий». Загрузку показываем
            // только если показывать нечего (первый запуск, пустой список, ошибка).
            if (!hasVisibleTasks()) {
                _uiState.value = TasksUiState.Loading
            }

            _uiState.value = try {
                TasksUiState.Success(repository.getTasks(_type.value))
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                Log.e(TAG, "Не удалось загрузить задания", exception)
                TasksUiState.Error(exception.message.orEmpty())
            }
        }
    }

    /**
     * true, если на экране уже есть непустой список заданий.
     * В этом случае фоновое обновление не должно показывать экран загрузки.
     */
    private fun hasVisibleTasks(): Boolean {
        val state = _uiState.value
        return state is TasksUiState.Success && state.tasks.isNotEmpty()
    }

    companion object {
        private const val TAG = "TasksViewModel"

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val application = this[APPLICATION_KEY] as SmartWarehouseApplication
                TasksViewModel(application.container.taskRepository)
            }
        }
    }
}
