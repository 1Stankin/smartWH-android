package com.onestankin.smartWH.data.repository

import com.onestankin.smartWH.data.model.TaskType
import com.onestankin.smartWH.data.model.WarehouseTask
import com.onestankin.smartWH.data.remote.ApiException
import com.onestankin.smartWH.data.remote.dto.CellStockDto
import com.onestankin.smartWH.data.remote.dto.ConfirmResponse
import com.onestankin.smartWH.data.remote.dto.ScannedProductDto

data class TaskPage(
    val tasks: List<WarehouseTask>,
    val nextBeforeId: Long? = null,
    val resetToken: String = "",
)

interface TaskRepository {

    suspend fun getPage(type: TaskType, beforeId: Long? = null): TaskPage

    suspend fun getTasks(type: TaskType): List<WarehouseTask> = buildList {
        var cursor: Long? = null
        var resetToken: String? = null
        do {
            val page = getPage(type, cursor)
            if (resetToken != null && resetToken != page.resetToken) {
                throw ApiException("stale_warehouse", "Склад изменился. Обновите очередь")
            }
            resetToken = page.resetToken
            addAll(page.tasks)
            cursor = page.nextBeforeId
        } while (cursor != null)
    }

    suspend fun getTask(id: Long): WarehouseTask

    suspend fun scanProduct(id: Long, code: String, taskUid: String): ScannedProductDto

    /** Подтверждает задание. Для отбора backend требует [scannedCode]. */
    suspend fun confirmTask(
        id: Long,
        taskUid: String,
        actualQty: Int,
        scannedCode: String?,
        scannedAddress: String? = null,
    ): ConfirmResponse

    /** Остатки в ячейке по адресу (для голосового запроса). */
    suspend fun getCellStock(address: String): CellStockDto
}
