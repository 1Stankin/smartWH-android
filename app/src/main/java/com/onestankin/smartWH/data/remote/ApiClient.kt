package com.onestankin.smartWH.data.remote

import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

/**
 * Retrofit-клиент с адресом из [ServerConfig]. При смене адреса
 * в настройках кэш сбрасывается через [invalidate].
 */
object ApiClient {

    @Volatile
    private var cachedUrl: String? = null

    @Volatile
    private var cachedApi: WarehouseApi? = null

    val warehouseApi: WarehouseApi
        get() {
            val url = ServerConfig.baseUrl
            cachedApi?.let { if (cachedUrl == url) return it }

            synchronized(this) {
                val current = cachedApi
                if (current != null && cachedUrl == url) return current

                val api = Retrofit.Builder()
                    .baseUrl(url)
                    .addConverterFactory(GsonConverterFactory.create())
                    .build()
                    .create(WarehouseApi::class.java)

                cachedUrl = url
                cachedApi = api
                return api
            }
        }

    fun invalidate() {
        synchronized(this) {
            cachedUrl = null
            cachedApi = null
        }
    }
}
