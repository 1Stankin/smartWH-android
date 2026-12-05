package com.onestankin.smartWH.data.repository

import com.onestankin.smartWH.data.model.TaskType
import com.onestankin.smartWH.data.model.WarehouseTask
import com.onestankin.smartWH.data.remote.dto.CellStockDto
import com.onestankin.smartWH.data.remote.dto.ConfirmResponse
import com.onestankin.smartWH.data.remote.dto.ScannedProductDto

interface TaskRepository {

    suspend fun getTasks(type: TaskType): List<WarehouseTask>

    suspend fun getTask(id: Long): WarehouseTask

    suspend fun scanProduct(id: Long, code: String): ScannedProductDto

    /** Подтверждает задание. Для отбора backend требует [scannedCode]. */
    suspend fun confirmTask(
        id: Long,
        actualQty: Int,
        scannedCode: String?,
        scannedAddress: String? = null,
    ): ConfirmResponse

    /** Остатки в ячейке по адресу (для голосового запроса). */
    suspend fun getCellStock(address: String): CellStockDto
}
