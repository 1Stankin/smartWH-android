package com.onestankin.smartWH.ui.tasks

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.onestankin.smartWH.data.model.TaskType
import com.onestankin.smartWH.data.model.WarehouseTask
import com.onestankin.smartWH.data.remote.ApiException
import com.onestankin.smartWH.data.remote.dto.ConfirmResponse
import com.onestankin.smartWH.data.repository.DemoTaskRepository
import com.onestankin.smartWH.data.repository.TaskRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TaskConfirmationTest {
    private val id = 6L
    private val uid = "a".repeat(32)
    private val completed = WarehouseTask(id, "6", "A-1-1", TaskType.PLACE, 3, 0, status = "Выполнено", taskUid = uid)

    @Test
    fun lostReplyAndRestartOnlyReadStatusUntilServerIsReachable() = runBlocking {
        var sends = 0
        var reads = 0
        var savedPending = false
        var offline = true
        val repo = object : TaskRepository by DemoTaskRepository() {
            override suspend fun confirmTask(id: Long, taskUid: String, actualQty: Int, scannedCode: String?, scannedAddress: String?): ConfirmResponse {
                sends++
                throw ApiException("network_error", "Обрыв ответа", outcomeUnknown = true)
            }

            override suspend fun getTask(id: Long): WarehouseTask {
                reads++
                if (offline) throw ApiException("network_error", "Нет связи", outcomeUnknown = true)
                return completed
            }
        }
        val first = TaskConfirmationViewModel(id, uid, repo, false) { savedPending = it }
        withContext(Dispatchers.Main) { first.submit(3, null, null) }
        withTimeout(3_000) { first.result.first { it == ConfirmationState.Pending } }
        assertTrue(savedPending)

        offline = false
        val restored = TaskConfirmationViewModel(id, uid, repo, savedPending) { savedPending = it }
        withContext(Dispatchers.Main) {
            restored.submit(3, null, null)
            restored.checkStatus()
        }
        assertEquals(ConfirmationState.Completed(3), withTimeout(3_000) {
            restored.result.first { it is ConfirmationState.Completed }
        })
        assertEquals(1, sends)
        assertEquals(2, reads)
        withContext(Dispatchers.Main) { restored.acknowledge() }
        assertFalse(savedPending)
    }

    @Test
    fun slowAndAlreadyDoneConfirmReadsServerQuantityWithoutReposting() = runBlocking {
        val response = CompletableDeferred<ConfirmResponse>()
        var sends = 0
        val repo = object : TaskRepository by DemoTaskRepository() {
            override suspend fun confirmTask(id: Long, taskUid: String, actualQty: Int, scannedCode: String?, scannedAddress: String?): ConfirmResponse {
                sends++
                return response.await()
            }

            override suspend fun getTask(id: Long) = completed
        }
        val model = TaskConfirmationViewModel(id, uid, repo, false) {}
        withContext(Dispatchers.Main) {
            model.submit(8, null, null)
            model.submit(8, null, null)
            model.checkStatus()
            assertEquals(ConfirmationState.Sending, model.result.value)
        }
        response.complete(ConfirmResponse(code = "already_done"))
        assertEquals(ConfirmationState.Completed(3, alreadyDone = true), withTimeout(3_000) {
            model.result.first { it is ConfirmationState.Completed }
        })
        assertEquals(1, sends)
    }

    @Test
    fun reusedNumberAfterRestartIsRejectedEvenIfTheNewTaskIsDone() = runBlocking {
        val repo = object : TaskRepository by DemoTaskRepository() {
            override suspend fun getTask(id: Long) = completed.copy(taskUid = "b".repeat(32))
        }
        val model = TaskConfirmationViewModel(id, uid, repo, true) {}
        withContext(Dispatchers.Main) { model.checkStatus() }
        val result = withTimeout(3000) { model.result.first { it is ConfirmationState.Rejected } }
        assertEquals("stale_task", (result as ConfirmationState.Rejected).error.code)
    }
}
