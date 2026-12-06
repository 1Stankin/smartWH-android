package com.onestankin.smartWH.data.mapper

import com.onestankin.smartWH.data.model.TaskType
import com.onestankin.smartWH.data.model.WarehouseTask
import com.onestankin.smartWH.data.remote.dto.TaskDto
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * Преобразует ответ бэкенда в модель, с которой работает UI.
 *
 * В API нет отдельного номера задания, поэтому номером считаем `id`.
 * Ячейка одна в модели, но у перемещения их две — показываем обе через стрелку.
 */
fun TaskDto.toDomain(): WarehouseTask = WarehouseTask(
    id = id,
    taskUid = taskUid,
    number = id.toString(),
    cell = cellLabel(),
    type = TaskType.fromApi(type),
    quantity = qty,
    timestamp = createdAt.toEpochMillis(),
    unit = unit.ifBlank { "шт." },
    title = productName.ifBlank { typeLabel.ifBlank { "Задание №$id" } },
    status = status.toStatusLabel(),
    description = buildDescription(),
    sku = sku,
    plannedQty = plannedQty ?: qty.takeUnless { status == "done" },
    actualQty = actualQty ?: qty.takeIf { status == "done" },
)

/**
 * Для `move` показываем оба адреса, для `place`/`pick` — один.
 */
private fun TaskDto.cellLabel(): String = when {
    fromAddress != null && toAddress != null -> "$fromAddress → $toAddress"
    toAddress != null -> toAddress
    else -> fromAddress.orEmpty()
}

/**
 * Новый интерфейс рисует статус цветной меткой, поэтому переводим
 * машинные значения API в русский текст. [StatusStyle] ориентируется
 * на подстроки «нов», «выполн», «отмен».
 */
private fun String.toStatusLabel(): String = when (this) {
    "new" -> "Новое"
    "done" -> "Выполнено"
    "cancelled" -> "Отменено"
    else -> this
}

/**
 * Описание для нижней шторки: что именно лежит в ячейке.
 */
private fun TaskDto.buildDescription(): String = buildList {
    if (sku.isNotBlank()) add("SKU: $sku")
    if (barcode.isNotBlank()) add("Штрихкод: $barcode")
}.joinToString(" · ")

/**
 * Бэкенд отдаёт время в ISO 8601 с offset: `2026-12-05T09:12:00+00:00`.
 * Переводим в epoch millis, чтобы UI форматировал дату под локаль устройства.
 * Если строка не распарсилась, возвращаем 0 — карточка просто покажет пустую дату.
 */
private fun String.toEpochMillis(): Long =
    runCatching {
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.US).parse(this)?.time
    }.getOrNull() ?: 0L
