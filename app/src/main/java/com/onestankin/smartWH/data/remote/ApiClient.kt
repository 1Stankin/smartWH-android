package com.onestankin.smartWH.data.remote

import com.onestankin.smartWH.BuildConfig
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

object ApiClient {
    private val retrofit: Retrofit by lazy {
        Retrofit.Builder()
            .baseUrl(BuildConfig.API_BASE_URL)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }

    val warehouseApi: WarehouseApi by lazy { retrofit.create(WarehouseApi::class.java) }
}
