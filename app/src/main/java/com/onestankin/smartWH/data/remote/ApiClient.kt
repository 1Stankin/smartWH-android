package com.onestankin.smartWH.data.remote

import com.onestankin.smartWH.BuildConfig
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

/**
 * Единственный Retrofit-клиент приложения.
 * Создаётся лениво при первом обращении к API.
 */
object ApiClient {
    private val retrofit: Retrofit by lazy {
        Retrofit.Builder()
            .baseUrl(BuildConfig.API_BASE_URL.withTrailingSlash())
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }

    val warehouseApi: WarehouseApi by lazy { retrofit.create(WarehouseApi::class.java) }
}

/**
 * Retrofit требует, чтобы baseUrl заканчивался на "/",
 * иначе бросает IllegalArgumentException при создании клиента
 */
private fun String.withTrailingSlash(): String = if (endsWith("/")) this else "$this/"
