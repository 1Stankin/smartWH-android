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
import com.onestankin.smartWH.data.remote.toApiException
import retrofit2.HttpException
import java.io.IOException

/**
 * Репозиторий, который берёт данные из REST API бэкенда.
 */
class RemoteTaskRepository(
    private val apiProvider: () -> WarehouseApi = { ApiClient.warehouseApi },
) : TaskRepository {

    override suspend fun getTasks(type: TaskType): List<WarehouseTask> =
        try {
            apiProvider().getTasks(type = type.apiValue)
                .tasks
                .map { it.toDomain() }
        } catch (exception: HttpException) {
            throw exception.toApiException()
        } catch (exception: IOException) {
            throw ApiException(code = "network_error", message = "Нет связи с сервером")
        }

    override suspend fun confirmTask(
        id: Long,
        actualQty: Int,
        scannedCode: String?,
    ): ConfirmResponse =
        try {
            apiProvider().confirmTask(
                id = id,
                body = ConfirmRequest(
                    actualQty = actualQty,
                    scannedCode = scannedCode?.trim()?.takeIf { it.isNotEmpty() },
                ),
            )
        } catch (exception: HttpException) {
            throw exception.toApiException()
        } catch (exception: IOException) {
            throw ApiException(code = "network_error", message = "Нет связи с сервером")
        }

    override suspend fun getCellStock(address: String): CellStockDto =
        try {
            apiProvider().getCellStock(address)
        } catch (exception: HttpException) {
            throw exception.toApiException()
        } catch (exception: IOException) {
            throw ApiException(code = "network_error", message = "Нет связи с сервером")
        }
}
