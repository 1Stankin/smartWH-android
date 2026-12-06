package com.onestankin.smartWH.ui.tasks

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.onestankin.smartWH.data.model.TaskType
import com.onestankin.smartWH.data.model.WarehouseTask
import com.onestankin.smartWH.data.repository.DemoTaskRepository
import com.onestankin.smartWH.data.repository.TaskRepository
import com.onestankin.smartWH.data.repository.TaskPage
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
    fun pageRetryKeepsLoadedRowsAndResetReloadsFromTheBeginning() = runBlocking {
        val original = WarehouseTask(42, "42", "A-1-1", TaskType.PLACE, 10, 0, status = "Новое")
        val replacement = original.copy(taskUid = "b".repeat(32), quantity = 1)
        val calls = mutableListOf<Long?>()
        val source = object : TaskRepository by DemoTaskRepository() {
            override suspend fun getPage(type: TaskType, beforeId: Long?): TaskPage {
                calls.add(beforeId)
                return when (calls.size) {
                    1 -> TaskPage(listOf(original), 42, "old")
                    2 -> throw java.io.IOException("offline")
                    3 -> TaskPage(listOf(original.copy(id = 41)), 41, "old")
                    4 -> TaskPage(listOf(original.copy(id = 40)), null, "new")
                    else -> TaskPage(listOf(replacement), null, "new")
                }
            }
        }
        val model = TasksViewModel { source }
        val pages = model.uiState.filterIsInstance<TasksUiState.Success>()
        withTimeout(5_000) {
            withContext(Dispatchers.Main) { model.refresh() }
            pages.first()
            withContext(Dispatchers.Main) { model.loadMore() }
            val failure = pages.first { it.pageError != null }
            assertEquals(listOf(original), failure.tasks)
            assertEquals("offline", failure.pageError)
            withContext(Dispatchers.Main) { model.loadMore() }
            assertEquals(listOf(42L, 41L), pages.first { it.tasks.size == 2 }.tasks.map { it.id })
            withContext(Dispatchers.Main) { model.loadMore() }
            assertEquals(listOf(replacement), pages.first { it.resetToken == "new" }.tasks)
            assertEquals(listOf(null, 42L, 42L, 41L, null), calls)
        }
    }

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
                override suspend fun getPage(type: TaskType, beforeId: Long?): TaskPage {
                    serverReady.await()
                    return TaskPage(serverTasks.filter { it.type == type })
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
