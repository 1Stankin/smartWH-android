package com.onestankin.smartWH.di

import com.onestankin.smartWH.BuildConfig
import com.onestankin.smartWH.data.remote.ApiClient
import com.onestankin.smartWH.data.repository.DemoTaskRepository
import com.onestankin.smartWH.data.repository.RemoteTaskRepository
import com.onestankin.smartWH.data.repository.TaskRepository

/**
 * Ручная сборка зависимостей.
 *
 * Пока URL остаётся демонстрационным (example.com), приложение работает
 * на локальных демо-данных. Если собрать с реальным API_BASE_URL,
 * подключается RemoteTaskRepository и данные идут с бэкенда.
 */
class AppContainer {
    private val usesDemoData = BuildConfig.API_BASE_URL.startsWith("https://example.com")

    val taskRepository: TaskRepository =
        if (usesDemoData) DemoTaskRepository() else RemoteTaskRepository(ApiClient.warehouseApi)
}
