package com.onestankin.smartWH.data.remote.dto

import com.google.gson.annotations.SerializedName

/**
 * Задание в том виде, в каком его отдаёт бэкенд (`GET /tasks`).
 *
 * Поля намеренно повторяют JSON: `@SerializedName` нужен для snake_case,
 * потому что в Kotlin принято camelCase.
 */
data class TaskDto(
    @SerializedName("id") val id: Long = 0,
    @SerializedName("task_uid") val taskUid: String = "",
    @SerializedName("type") val type: String = "",
    @SerializedName("type_label") val typeLabel: String = "",
    @SerializedName("from_address") val fromAddress: String? = null,
    @SerializedName("to_address") val toAddress: String? = null,
    @SerializedName("qty") val qty: Int = 0,
    @SerializedName("status") val status: String = "",
    @SerializedName("created_at") val createdAt: String = "",
    @SerializedName("sku") val sku: String = "",
    @SerializedName("product_name") val productName: String = "",
    @SerializedName("barcode") val barcode: String = "",
    @SerializedName("unit") val unit: String = "",
    @SerializedName("planned_qty") val plannedQty: Int? = null,
    @SerializedName("actual_qty") val actualQty: Int? = null,
)
