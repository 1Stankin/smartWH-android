package com.onestankin.smartWH.data.model

data class WarehouseTask(
    val id: String,
    val number: String,
    val title: String,
    val zone: String,
    val itemsCount: Int,
    val status: String,
    val priority: String,
    val description: String,
    val mode: WorkMode,
)
