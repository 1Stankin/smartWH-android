package com.onestankin.smartWH.data.remote.dto

import com.google.gson.annotations.SerializedName

/**
 * Единый формат ошибок бэкенда:
 * `{"detail": "Задание не найдено", "code": "task_not_found"}`.
 */
data class ApiErrorDto(
    @SerializedName("detail") val detail: String = "",
    @SerializedName("code") val code: String = "",
)
