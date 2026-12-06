package com.onestankin.smartWH.data.repository

import com.onestankin.smartWH.data.model.TaskType
import com.onestankin.smartWH.data.model.WarehouseTask
import com.onestankin.smartWH.data.remote.ApiException
import com.onestankin.smartWH.data.remote.dto.CellStockDto
import com.onestankin.smartWH.data.remote.dto.ConfirmResponse
import com.onestankin.smartWH.data.remote.dto.ScannedProductDto
import kotlinx.coroutines.delay

/**
 * Демо-данные на случай, если бэкенд не настроен.
 * Структура повторяет ответ API, чтобы UI работал одинаково в обоих режимах.
 */
class DemoTaskRepository : TaskRepository {
    override suspend fun getPage(type: TaskType, beforeId: Long?): TaskPage {
        delay(700)
        return TaskPage(tasks.filter { it.type == type })
    }

    override suspend fun scanProduct(id: Long, code: String, taskUid: String): ScannedProductDto = throw demoError()

    override suspend fun getTask(id: Long): WarehouseTask =
        tasks.firstOrNull { it.id == id } ?: throw ApiException("task_not_found", "Задание не найдено")

    override suspend fun confirmTask(
        id: Long,
        taskUid: String,
        actualQty: Int,
        scannedCode: String?,
        scannedAddress: String?,
    ): ConfirmResponse = throw demoError()

    override suspend fun getCellStock(address: String): CellStockDto = throw demoError()

    private fun demoError() = ApiException(
        code = "demo_mode",
        message = "Это демо-режим. Укажите адрес сервера в настройках.",
    )

    private val tasks = listOf(
        WarehouseTask(
            id = 1,
            number = "A-1042",
            cell = "A-12-03",
            type = TaskType.PLACE,
            quantity = 24,
            timestamp = 1796451300000,
            unit = "шт.",
            title = "Вода питьевая",
            status = "Новое",
            description = "SKU: SKU-0001 · Штрихкод: 2000000000015",
            sku = "SKU-0001",
        ),
        WarehouseTask(
            id = 2,
            number = "A-1043",
            cell = "B-04-01",
            type = TaskType.PLACE,
            quantity = 8,
            timestamp = 1796456400000,
            unit = "шт.",
            title = "Рис длиннозёрный",
            status = "Выполнено",
            description = "SKU: SKU-0002 · Штрихкод: 2000000000022",
            sku = "SKU-0002",
        ),
        WarehouseTask(
            id = 3,
            number = "P-2071",
            cell = "C-07-02 → D-01-01",
            type = TaskType.MOVE,
            quantity = 18,
            timestamp = 1796461200000,
            unit = "шт.",
            title = "Сахар-песок",
            status = "Новое",
            description = "SKU: SKU-0003 · Штрихкод: 2000000000039",
            sku = "SKU-0003",
        ),
        WarehouseTask(
            id = 4,
            number = "P-2072",
            cell = "B-02-05 → B-02-06",
            type = TaskType.MOVE,
            quantity = 11,
            timestamp = 1796535000000,
            unit = "шт.",
            title = "Мука пшеничная",
            status = "Отменено",
            description = "SKU: SKU-0004 · Штрихкод: 2000000000046",
            sku = "SKU-0004",
        ),
        WarehouseTask(
            id = 5,
            number = "S-8821",
            cell = "D-01-04",
            type = TaskType.PICK,
            quantity = 12,
            timestamp = 1796554800000,
            unit = "шт.",
            title = "Кофе молотый",
            status = "Новое",
            description = "SKU: SKU-0005 · Штрихкод: 2000000000053",
            sku = "SKU-0005",
        ),
        WarehouseTask(
            id = 6,
            number = "S-8822",
            cell = "C-02-01",
            type = TaskType.PICK,
            quantity = 7,
            timestamp = 1796618700000,
            unit = "шт.",
            title = "Чай чёрный",
            status = "Выполнено",
            description = "SKU: SKU-0006 · Штрихкод: 2000000000060",
            sku = "SKU-0006",
        ),
    )
}
