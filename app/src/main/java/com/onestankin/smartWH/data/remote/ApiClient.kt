package com.onestankin.smartWH.data.remote

import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

/**
 * Retrofit-клиент с адресом из [ServerConfig]. При смене адреса
 * в настройках кэш сбрасывается через [invalidate].
 */
object ApiClient {

    private var cachedUrl: String? = null

    private var cachedApi: WarehouseApi? = null

    @get:Synchronized
    val warehouseApi: WarehouseApi
        get() {
            val url = ServerConfig.baseUrl
            cachedApi?.let { if (cachedUrl == url) return it }

            val api = Retrofit.Builder()
                .baseUrl(url)
                .addConverterFactory(GsonConverterFactory.create())
                .build()
                .create(WarehouseApi::class.java)
            cachedUrl = url
            cachedApi = api
            return api
        }

    @Synchronized
    fun invalidate() {
        cachedUrl = null
        cachedApi = null
    }
}
