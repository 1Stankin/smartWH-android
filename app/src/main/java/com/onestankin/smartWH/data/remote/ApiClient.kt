package com.onestankin.smartWH.data.remote

import okhttp3.Call
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

object ApiClient {
    private val client = OkHttpClient.Builder()
        .followRedirects(false)
        .followSslRedirects(false)
        .retryOnConnectionFailure(false)
        .build()

    private var cachedUrl: String? = null
    private var cachedApi: WarehouseApi? = null

    @get:Synchronized
    val warehouseApi: WarehouseApi
        get() {
            val server = ServerConfig.baseUrl
            cachedApi?.let { if (cachedUrl == server) return it }

            val signed = client.newBuilder().addInterceptor { chain ->
                val request = chain.request()
                val response = chain.proceed(request)
                if (response.code() == 401) {
                    request.header("Authorization")?.removePrefix("Bearer ")?.let {
                        EmployeeAccount.expire(server, it)
                    }
                }
                response
            }.build()
            val calls = Call.Factory { request ->
                val token = EmployeeAccount.tokenFor(server, request.url().encodedPath().endsWith("/confirm"))
                if (token == null) client.newCall(request)
                else signed.newCall(request.newBuilder().header("Authorization", "Bearer " + token).build())
            }
            val api = retrofit(server, calls).create(WarehouseApi::class.java)
            cachedUrl = server
            cachedApi = api
            return api
        }

    internal fun accounts(server: String): AccountApi =
        retrofit(server, client).create(AccountApi::class.java)

    private fun retrofit(server: String, calls: Call.Factory): Retrofit = Retrofit.Builder()
        .baseUrl(server)
        .callFactory(calls)
        .addConverterFactory(GsonConverterFactory.create())
        .build()

    @Synchronized
    fun invalidate() {
        cachedUrl = null
        cachedApi = null
    }
}
