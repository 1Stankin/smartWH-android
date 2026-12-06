package com.onestankin.smartWH.data.remote.dto

import com.google.gson.annotations.SerializedName

/**
 * Ответ `GET /tasks`: бэкенд заворачивает список в объект,
 * а не отдаёт голый массив.
 */
data class TasksResponse(
    @SerializedName("reset_token") val resetToken: String? = null,
    @SerializedName("tasks") val tasks: List<TaskDto>? = null,
    @SerializedName("has_more") val hasMore: Boolean? = null,
    @SerializedName("next_before_id") val nextBeforeId: Long? = null,
)
