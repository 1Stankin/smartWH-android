package com.onestankin.smartWH.data.mapper

import com.onestankin.smartWH.data.model.WarehouseTask
import com.onestankin.smartWH.data.model.WorkMode
import com.onestankin.smartWH.data.remote.dto.TaskDto

fun TaskDto.toDomain(): WarehouseTask = WarehouseTask(
    id = id,
    number = number,
    title = title,
    zone = zone,
    itemsCount = itemsCount,
    status = status,
    priority = priority,
    description = description,
    mode = WorkMode.fromApi(mode),
)
