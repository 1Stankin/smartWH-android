package com.onestankin.smartWH.data.remote

import com.onestankin.smartWH.data.remote.dto.TaskDto
import retrofit2.http.GET
import retrofit2.http.Query

interface WarehouseApi {
    @GET("tasks")
    suspend fun getTasks(@Query("mode") mode: String): List<TaskDto>
}
