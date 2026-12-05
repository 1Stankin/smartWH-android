package com.onestankin.smartWH.data.repository

import com.onestankin.smartWH.data.mapper.toDomain
import com.onestankin.smartWH.data.model.TaskType
import com.onestankin.smartWH.data.model.WarehouseTask
import com.onestankin.smartWH.data.remote.ApiException
import com.onestankin.smartWH.data.remote.WarehouseApi
import com.onestankin.smartWH.data.remote.toApiException
import retrofit2.HttpException
import java.io.IOException

/**
 * Репозиторий, который берёт задания из REST API бэкенда.
 */
class RemoteTaskRepository(private val api: WarehouseApi) : TaskRepository {

    /**
     * Загружает задания выбранного типа.
     *
     * Статус не фильтруем: новый интерфейс показывает его цветной меткой,
     * поэтому в списке нужны и новые, и выполненные, и отменённые задания.
     * Если понадобится оставить только невыполненные — передайте `status = "new"`.
     */
    override suspend fun getTasks(type: TaskType): List<WarehouseTask> =
        try {
            api.getTasks(type = type.apiValue)
                .tasks
                .map { it.toDomain() }
        } catch (exception: HttpException) {
            // Сервер ответил ошибкой — достаём detail/code из тела ответа.
            throw exception.toApiException()
        } catch (exception: IOException) {
            // Нет сети или сервер недоступен — показываем понятный текст.
            throw ApiException(code = "network_error", message = "Нет связи с сервером")
        }
}
