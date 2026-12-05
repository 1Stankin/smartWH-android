package com.onestankin.smartWH.data.repository

import com.onestankin.smartWH.data.mapper.toDomain
import com.onestankin.smartWH.data.model.WarehouseTask
import com.onestankin.smartWH.data.model.WorkMode
import com.onestankin.smartWH.data.remote.WarehouseApi

class RemoteTaskRepository(private val api: WarehouseApi) : TaskRepository {
    override suspend fun getTasks(mode: WorkMode): List<WarehouseTask> =
        api.getTasks(mode.apiValue).map { it.toDomain() }
}
