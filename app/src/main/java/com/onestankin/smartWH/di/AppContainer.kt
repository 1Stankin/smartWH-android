package com.onestankin.smartWH.di

import com.onestankin.smartWH.BuildConfig
import com.onestankin.smartWH.data.remote.ApiClient
import com.onestankin.smartWH.data.repository.DemoTaskRepository
import com.onestankin.smartWH.data.repository.RemoteTaskRepository
import com.onestankin.smartWH.data.repository.TaskRepository

class AppContainer {
    private val usesDemoData = BuildConfig.API_BASE_URL.startsWith("https://example.com")

    val taskRepository: TaskRepository =
        if (usesDemoData) DemoTaskRepository() else RemoteTaskRepository(ApiClient.warehouseApi)
}
