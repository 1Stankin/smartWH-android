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
import com.onestankin.smartWH.data.remote.dto.TaskDto
import com.onestankin.smartWH.data.remote.dto.ScannedProductDto
import com.onestankin.smartWH.data.remote.toApiException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import retrofit2.HttpException
import java.io.EOFException
import java.io.IOException
import java.net.SocketException
import java.net.SocketTimeoutException

class RemoteTaskRepository(
    private val apiProvider: () -> WarehouseApi = { ApiClient.warehouseApi },
) : TaskRepository {

    private val validUid = Regex("[a-fA-F0-9]{32}")

    private fun invalidResponse(): Nothing =
        throw ApiException("invalid_response", "Сервер вернул некорректные данные задания")

    private fun validatedUid(value: String?): String {
        if (value == null || !validUid.matches(value)) {
            throw ApiException("stale_task", "Задание устарело. Обновите очередь")
        }
        return value
    }

    private fun TaskDto.checkedTask(): WarehouseTask {
        validatedUid(taskUid)
        if (id <= 0 || qty <= 0 || status !in setOf("new", "done", "cancelled") ||
            type !in setOf("place", "move", "pick") || sku.isNullOrBlank() || productName.isNullOrBlank()
        ) invalidResponse()
        return toDomain()
    }

    override suspend fun getPage(type: TaskType, beforeId: Long?): TaskPage = read {
        val response = getTasks(type = type.apiValue, beforeId = beforeId)
        val rows = response.tasks ?: invalidResponse()
        val resetToken = response.resetToken?.takeIf { it.isNotBlank() } ?: invalidResponse()
        val next = if (response.hasMore == true) response.nextBeforeId ?: invalidResponse() else null
        if (response.hasMore == null || next != null && (next <= 0 || next != rows.lastOrNull()?.id) ||
            rows.any { it.type != type.apiValue || beforeId != null && it.id >= beforeId } ||
            rows.zipWithNext().any { (newer, older) -> newer.id <= older.id }
        ) invalidResponse()
        TaskPage(rows.map { it.checkedTask() }, next, resetToken)
    }

    override suspend fun getTask(id: Long): WarehouseTask = read {
        getTask(id).checkedTask().also { if (it.id != id) invalidResponse() }
    }

    override suspend fun scanProduct(id: Long, code: String, taskUid: String): ScannedProductDto = request {
        val scan = scanTask(id, validatedUid(taskUid), ScanRequest(code.trim()))
        if (!scan.ok || !scan.match || scan.product == null) {
            throw ApiException(scan.code, scan.message.ifBlank { "Сервер не подтвердил товар" })
        }
        if (scan.product.sku.isNullOrBlank() || scan.product.name.isNullOrBlank()) invalidResponse()
        scan.product
    }

    override suspend fun confirmTask(
        id: Long,
        taskUid: String,
        actualQty: Int,
        scannedCode: String?,
        scannedAddress: String?,
    ): ConfirmResponse = request {
        val response = confirmTask(
            id, validatedUid(taskUid),
            ConfirmRequest(actualQty, scannedCode?.trim()?.ifEmpty { null }, scannedAddress),
        )
        if (response.ok && (response.task != id || response.moved != actualQty)) {
            throw ApiException("invalid_response", "Проверяем результат подтверждения", outcomeUnknown = true)
        }
        response
    }

    override suspend fun getCellStock(address: String): CellStockDto = read {
        this.getCellStock(address)
    }

    // После простоя соединение может быть уже закрыто сервером. Повторяем только GET
    // и на том же экземпляре API, чтобы не перенести запрос на другой склад.
    private suspend fun <T> read(block: suspend WarehouseApi.() -> T): T = request {
        try {
            block()
        } catch (error: IOException) {
            if (error !is SocketException && error !is SocketTimeoutException &&
                error !is EOFException && error.cause !is EOFException
            ) throw error
            currentCoroutineContext().ensureActive()
            block()
        }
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
