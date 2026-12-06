package com.onestankin.smartWH.di

import com.onestankin.smartWH.data.remote.ApiClient
import com.onestankin.smartWH.data.remote.ServerConfig
import com.onestankin.smartWH.data.repository.DemoTaskRepository
import com.onestankin.smartWH.data.repository.RemoteTaskRepository
import com.onestankin.smartWH.data.repository.TaskRepository

/**
 * Ручная сборка зависимостей.
 *
 * Пока адрес остаётся демонстрационным (example.com), приложение работает
 * на локальных демо-данных. Как только в настройках указан реальный сервер,
 * используется RemoteTaskRepository.
 */
class AppContainer {

    val taskRepository: TaskRepository
        get() {
            if (ServerConfig.isDemo) return DemoTaskRepository()
            // Скан и проверка статуса должны обращаться к складу открытой карточки.
            val api = ApiClient.warehouseApi
            return RemoteTaskRepository { api }
        }
}
