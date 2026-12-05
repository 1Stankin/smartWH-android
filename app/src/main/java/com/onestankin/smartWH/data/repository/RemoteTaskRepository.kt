package com.onestankin.smartWH.data.repository

import com.onestankin.smartWH.data.mapper.toDomain
import com.onestankin.smartWH.data.model.TaskType
import com.onestankin.smartWH.data.model.WarehouseTask
import com.onestankin.smartWH.data.remote.ApiClient
import com.onestankin.smartWH.data.remote.ApiException
import com.onestankin.smartWH.data.remote.WarehouseApi
import com.onestankin.smartWH.data.remote.dto.CellStockDto
import com.onestankin.smartWH.data.remote.dto.ConfirmRequest
import com.onestankin.smartWH.data.remote.dto.ConfirmResponse
import com.onestankin.smartWH.data.remote.dto.ScanRequest
import com.onestankin.smartWH.data.remote.dto.ScannedProductDto
import com.onestankin.smartWH.data.remote.toApiException
import retrofit2.HttpException
import java.io.IOException

class RemoteTaskRepository(
    private val apiProvider: () -> WarehouseApi = { ApiClient.warehouseApi },
) : TaskRepository {

    override suspend fun getTasks(type: TaskType): List<WarehouseTask> = request {
        getTasks(type = type.apiValue).tasks.map { it.toDomain() }
    }

    override suspend fun getTask(id: Long): WarehouseTask = request { getTask(id).toDomain() }

    override suspend fun scanProduct(id: Long, code: String): ScannedProductDto = request {
        val scan = scanTask(id, ScanRequest(code.trim()))
        if (!scan.ok || !scan.match || scan.product == null) {
            throw ApiException(scan.code, scan.message.ifBlank { "Сервер не подтвердил товар" })
        }
        scan.product
    }

    override suspend fun confirmTask(
        id: Long,
        actualQty: Int,
        scannedCode: String?,
        scannedAddress: String?,
    ): ConfirmResponse = request {
        confirmTask(
            id,
            ConfirmRequest(actualQty, scannedCode?.trim()?.ifEmpty { null }, scannedAddress),
        )
    }

    override suspend fun getCellStock(address: String): CellStockDto = request {
        this.getCellStock(address)
    }

    private suspend fun <T> request(block: suspend WarehouseApi.() -> T): T =
        try {
            apiProvider().block()
        } catch (exception: HttpException) {
            throw exception.toApiException()
        } catch (exception: IOException) {
            throw ApiException(code = "network_error", message = "Нет связи с сервером", outcomeUnknown = true)
        }
}
