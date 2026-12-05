package com.onestankin.smartWH.data.remote.dto

import com.google.gson.annotations.SerializedName

/**
 * Ответ `GET /tasks`: бэкенд заворачивает список в объект,
 * а не отдаёт голый массив.
 */
data class TasksResponse(
    @SerializedName("tasks") val tasks: List<TaskDto> = emptyList(),
)
