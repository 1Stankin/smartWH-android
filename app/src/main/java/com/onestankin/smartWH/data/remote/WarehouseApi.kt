package com.onestankin.smartWH.data.remote

import com.onestankin.smartWH.data.remote.dto.CellStockDto
import com.onestankin.smartWH.data.remote.dto.ConfirmRequest
import com.onestankin.smartWH.data.remote.dto.ConfirmResponse
import com.onestankin.smartWH.data.remote.dto.ScanRequest
import com.onestankin.smartWH.data.remote.dto.ScanResponse
import com.onestankin.smartWH.data.remote.dto.TaskDto
import com.onestankin.smartWH.data.remote.dto.TasksResponse
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * REST API склада (см. `server/API.md` в smartWH-backend).
 */
interface WarehouseApi {

    /**
     * `GET /tasks?status=&type=` — список заданий, новые сверху.
     */
    @GET("tasks")
    suspend fun getTasks(
        @Query("type") type: String,
        @Query("status") status: String? = null,
        @Query("limit") limit: Int = 50,
        @Query("before_id") beforeId: Long? = null,
    ): TasksResponse

    @GET("tasks/{id}")
    suspend fun getTask(@Path("id") id: Long): TaskDto

    @POST("tasks/{id}/scan")
    suspend fun scanTask(
        @Path("id") id: Long,
        @Header("X-Task-Uid") taskUid: String,
        @Body body: ScanRequest,
    ): ScanResponse

    /** `POST /tasks/{id}/confirm` — выполнить задание. */
    @POST("tasks/{id}/confirm")
    suspend fun confirmTask(
        @Path("id") id: Long,
        @Header("X-Task-Uid") taskUid: String,
        @Body body: ConfirmRequest,
    ): ConfirmResponse

    /** `GET /cells/{address}/stock` — товары и количество в ячейке. */
    @GET("cells/{address}/stock")
    suspend fun getCellStock(
        @Path("address") address: String,
    ): CellStockDto
}
