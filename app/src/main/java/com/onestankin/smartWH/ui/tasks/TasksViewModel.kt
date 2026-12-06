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
    data class Success(
        val tasks: List<WarehouseTask>,
        val nextBeforeId: Long? = null,
        val resetToken: String = "",
        val pageError: String? = null,
    ) : TasksUiState
    data class Error(val message: String) : TasksUiState
}

class TasksViewModel(
    private val repositoryProvider: () -> TaskRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow<TasksUiState>(TasksUiState.Loading)
    val uiState = _uiState.asStateFlow()

    private val _type = MutableStateFlow(TaskType.PLACE)
    val type = _type.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing = _isRefreshing.asStateFlow()

    private var loadJob: Job? = null
    private var loadGeneration = 0

    fun setType(type: TaskType) {
        if (_type.value == type) return
        _type.value = type
        refresh(clearPrevious = true)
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

    fun refresh(clearPrevious: Boolean = false) = load(clearPrevious, null)

    fun loadMore() {
        val current = _uiState.value as? TasksUiState.Success ?: return
        if (current.nextBeforeId != null && !_isRefreshing.value) load(false, current)
    }

    private fun load(clearPrevious: Boolean, previous: TasksUiState.Success?) {
        loadJob?.cancel()
        val generation = ++loadGeneration
        val requestedType = _type.value

        if (clearPrevious || !hasVisibleTasks()) {
            _uiState.value = TasksUiState.Loading
            _isRefreshing.value = false
        } else {
            _isRefreshing.value = true
        }

        loadJob = viewModelScope.launch {
            // Пока на экране есть задания, обновляем список тихо: не подменяем
            // его большой карточкой «Загрузка заданий». Загрузку показываем
            // только если показывать нечего (первый запуск, пустой список, ошибка).
            try {
                val page = repositoryProvider().getPage(requestedType, previous?.nextBeforeId)
                if (generation == loadGeneration) {
                    if (previous != null && previous.resetToken != page.resetToken) {
                        // Курсор принадлежал другому складу. Загружаем первую страницу заново.
                        refresh(clearPrevious = true)
                    } else {
                        _uiState.value = TasksUiState.Success(
                            previous?.tasks.orEmpty() + page.tasks, page.nextBeforeId, page.resetToken
                        )
                    }
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                if (generation == loadGeneration) {
                    Log.e(TAG, "Не удалось загрузить задания", exception)
                    _uiState.value = previous?.copy(pageError = exception.message.orEmpty())
                        ?: TasksUiState.Error(exception.message.orEmpty())
                }
            } finally {
                if (generation == loadGeneration) {
                    _isRefreshing.value = false
                }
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
                TasksViewModel { application.container.taskRepository }
            }
        }
    }
}
