package com.onestankin.smartWH.data.model

/**
 * Задание склада в том виде, в котором его показывает UI.
 *
 * Базовые поля приходят из API бэкенда:
 * [id] — номер задания, [cell] — адрес (или два адреса для перемещения),
 * [type] — тип операции, [quantity] — количество, [timestamp] — время создания.
 *
 * Дополнительные поля нужны новому интерфейсу:
 * [title] — название товара, [status] — человекочитаемый статус,
 * [description] — SKU/штрихкод для карточки деталей.
 */
data class WarehouseTask(
    val id: Long,
    val number: String,
    val cell: String,
    val type: TaskType,
    val quantity: Int,
    val timestamp: Long,
    val unit: String = "",
    val title: String = "",
    val status: String = "",
    val description: String = "",
    val sku: String = "",
    val plannedQty: Int? = null,
    val actualQty: Int? = null,
    val taskUid: String = "",
)
