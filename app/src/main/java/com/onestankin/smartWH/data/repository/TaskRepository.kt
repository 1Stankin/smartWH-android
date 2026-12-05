package com.onestankin.smartWH.data.repository

import com.onestankin.smartWH.data.model.TaskType
import com.onestankin.smartWH.data.model.WarehouseTask

interface TaskRepository {
    suspend fun getTasks(type: TaskType): List<WarehouseTask>
}
