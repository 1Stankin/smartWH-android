package com.onestankin.smartWH.data.remote

import com.onestankin.smartWH.data.remote.dto.TasksResponse
import retrofit2.http.GET
import retrofit2.http.Query

/**
 * REST API склада (см. `server/API.md` в smartWH-backend).
 */
interface WarehouseApi {

    /**
     * `GET /tasks?status=&type=` — список заданий, новые сверху.
     *
     * @param type тип задания: `place`, `move` или `pick`
     * @param status фильтр по статусу: `new`, `done`, `cancelled`;
     *               `null` — без фильтра
     */
    @GET("tasks")
    suspend fun getTasks(
        @Query("type") type: String,
        @Query("status") status: String? = null,
    ): TasksResponse
}
