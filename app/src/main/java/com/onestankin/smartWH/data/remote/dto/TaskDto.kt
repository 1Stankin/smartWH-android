package com.onestankin.smartWH.data.remote.dto

import com.google.gson.annotations.SerializedName

data class TaskDto(
    @SerializedName("id") val id: String = "",
    @SerializedName("number") val number: String = "",
    @SerializedName("title") val title: String = "",
    @SerializedName("zone") val zone: String = "",
    @SerializedName("itemsCount") val itemsCount: Int = 0,
    @SerializedName("status") val status: String = "",
    @SerializedName("priority") val priority: String = "",
    @SerializedName("description") val description: String = "",
    @SerializedName("mode") val mode: String = "",
)
