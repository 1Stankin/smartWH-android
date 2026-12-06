package com.onestankin.smartWH.ui.tasks

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.onestankin.smartWH.data.remote.ApiException
import com.onestankin.smartWH.data.repository.TaskRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal sealed interface ConfirmationState {
    data object Idle : ConfirmationState
    data object Sending : ConfirmationState
    data object Checking : ConfirmationState
    data object Pending : ConfirmationState
    data object StillOpen : ConfirmationState
    data class Completed(val quantity: Int, val alreadyDone: Boolean = false) : ConfirmationState
    data class Rejected(val error: ApiException) : ConfirmationState
}

internal class TaskConfirmationViewModel(
    private val id: Long,
    private val taskUid: String,
    private val repository: TaskRepository,
    pending: Boolean,
    private val rememberPending: (Boolean) -> Unit,
) : ViewModel() {
    private var alreadyDone = false
    private val state = MutableStateFlow<ConfirmationState>(
        if (pending) ConfirmationState.Pending else ConfirmationState.Idle
    )
    val result = state.asStateFlow()

    fun submit(quantity: Int, code: String?, address: String?) {
        if (state.value != ConfirmationState.Idle) return
        alreadyDone = false
        state.value = ConfirmationState.Sending
        rememberPending(true)
        viewModelScope.launch {
            try {
                val response = repository.confirmTask(id, taskUid, quantity, code, address)
                if (response.ok && response.task == id && response.moved == quantity) {
                    state.value = ConfirmationState.Completed(response.moved)
                } else if (response.code.isNotBlank()) {
                    handleFailure(ApiException(response.code, response.message))
                } else {
                    readStatus()
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: ApiException) {
                handleFailure(error)
            } catch (_: Exception) {
                // The server may have committed even if the response could not be decoded.
                readStatus()
            }
        }
    }

    fun checkStatus() {
        if (state.value != ConfirmationState.Pending) return
        state.value = ConfirmationState.Checking
        viewModelScope.launch { readStatus() }
    }

    fun checkAlreadyDone() {
        if (state.value != ConfirmationState.Idle) return
        alreadyDone = true
        rememberPending(true)
        state.value = ConfirmationState.Pending
        checkStatus()
    }

    fun acknowledge() {
        when (state.value) {
            is ConfirmationState.Completed, is ConfirmationState.Rejected, ConfirmationState.StillOpen -> {
                rememberPending(false)
                state.value = ConfirmationState.Idle
            }
            else -> Unit
        }
    }

    private suspend fun handleFailure(error: ApiException) {
        if (error.outcomeUnknown || error.code == "already_done") {
            alreadyDone = error.code == "already_done"
            readStatus()
        } else {
            state.value = ConfirmationState.Rejected(error)
        }
    }

    private suspend fun readStatus() {
        state.value = ConfirmationState.Checking
        state.value = try {
            val task = repository.getTask(id)
            if (task.id != id || task.taskUid != taskUid) {
                throw ApiException("stale_task", "Задание заменено. Обновите очередь")
            }
            when (task.statusKey()) {
                "done" -> ConfirmationState.Completed(task.actualQty ?: task.quantity, alreadyDone)
                "new" -> ConfirmationState.StillOpen
                "cancelled" -> ConfirmationState.Rejected(ApiException("task_cancelled", "Задание отменено"))
                else -> ConfirmationState.Pending
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: ApiException) {
            if (error.code in setOf("task_not_found", "stale_task")) ConfirmationState.Rejected(error) else ConfirmationState.Pending
        } catch (_: Exception) {
            ConfirmationState.Pending
        }
    }
}
