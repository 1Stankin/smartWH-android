package com.onestankin.smartWH.data.model

/**
 * Тип складского задания.
 *
 * Значения [apiValue] совпадают с полем `type` в API бэкенда:
 * `place` — размещение, `move` — перемещение, `pick` — отбор.
 */
enum class TaskType(val apiValue: String) {
    PLACE("place"),
    MOVE("move"),
    PICK("pick");

    companion object {
        /**
         * Разбирает строку из API. Неизвестное значение не роняет приложение,
         * а трактуется как размещение.
         */
        fun fromApi(value: String): TaskType =
            entries.firstOrNull { it.apiValue == value } ?: PLACE
    }
}
