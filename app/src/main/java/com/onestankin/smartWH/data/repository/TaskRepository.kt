package com.onestankin.smartWH.data.repository

import com.onestankin.smartWH.data.model.WarehouseTask
import com.onestankin.smartWH.data.model.WorkMode

interface TaskRepository {
    suspend fun getTasks(mode: WorkMode): List<WarehouseTask>
}
