package com.onestankin.smartWH.ui.tasks

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.onestankin.smartWH.data.model.TaskType
import com.onestankin.smartWH.data.model.WarehouseTask
import com.onestankin.smartWH.data.repository.DemoTaskRepository
import com.onestankin.smartWH.data.repository.TaskRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TasksRefreshTest {
    @Test
    fun returningFromSettingsSwitchesSourceAndRefreshShowsOperatorChanges() = runBlocking {
        val demo = DemoTaskRepository()
        var source: TaskRepository = demo
        val model = TasksViewModel { source }
        withContext(Dispatchers.Main) { model.refresh(clearPrevious = true) }
        val demoTasks = withTimeout(5_000) {
            model.uiState.filterIsInstance<TasksUiState.Success>().first().tasks
        }
        assertTrue(demoTasks.isNotEmpty())

        val task = WarehouseTask(42, "42", "A-1-1", TaskType.PLACE, 10, 0, status = "Новое")
        val serverReady = CompletableDeferred<Unit>()
        var serverTasks = listOf(task)
        withContext(Dispatchers.Main) {
            source = object : TaskRepository by demo {
                override suspend fun getTasks(type: TaskType): List<WarehouseTask> {
                    serverReady.await()
                    return serverTasks.filter { it.type == type }
                }
            }
            model.refresh(clearPrevious = true)
            assertEquals(TasksUiState.Loading, model.uiState.value)
        }
        serverReady.complete(Unit)
        val received = withTimeout(5_000) {
            model.uiState.filterIsInstance<TasksUiState.Success>().first().tasks
        }
        assertEquals(listOf(task), received)

        val completed = task.copy(status = "Выполнено")
        withContext(Dispatchers.Main) {
            serverTasks = listOf(completed)
            model.refresh()
        }
        withTimeout(5_000) {
            model.uiState.filterIsInstance<TasksUiState.Success>().first { it.tasks == listOf(completed) }
        }
        Unit
    }
}
