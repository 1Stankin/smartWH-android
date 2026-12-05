package com.onestankin.smartWH.data.repository

import com.google.gson.JsonParser
import com.onestankin.smartWH.data.remote.ApiException
import com.onestankin.smartWH.data.remote.WarehouseApi
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

class TaskScanContractTest {

    private val requests = mutableListOf<Request>()

    private fun repository(status: Int, json: String): RemoteTaskRepository {
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            requests.add(request)
            Response.Builder()
                .request(request)
                .protocol(Protocol.HTTP_1_1)
                .code(status)
                .message("test response")
                .body(ResponseBody.create(MediaType.get("application/json"), json))
                .build()
        }.build()
        val api = Retrofit.Builder()
            .baseUrl("http://localhost/")
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build().create(WarehouseApi::class.java)
        return RemoteTaskRepository { api }
    }

    private fun assertPost(path: String, expectedJson: String) {
        val request = requests.single()
        assertEquals("POST", request.method())
        assertEquals(path, request.url().encodedPath())
        val body = Buffer()
        requireNotNull(request.body()).writeTo(body)
        assertEquals(JsonParser.parseString(expectedJson), JsonParser.parseString(body.readUtf8()))
    }

    @Test
    fun scanReturnsMatchedPositionWithoutConfirming() = runBlocking {
        val repo = repository(200, """{"ok":true,"match":true,"product":{"sku":"SKU-0001","name":"Вода"}}""")
        val product = repo.scanProduct(7, " 2000000000015 ")
        assertEquals("Вода", product.name)
        assertEquals("SKU-0001", product.sku)
        assertPost("/tasks/7/scan", """{"scanned_code":"2000000000015"}""")
    }

    @Test
    fun wrongProductAndAlreadyCompletedAreBothRejectedBeforeConfirming() {
        for ((status, code) in listOf(409 to "wrong_product", 200 to "already_done")) {
            requests.clear()
            val json = """{"ok":false,"code":"$code","message":"Закрыто","detail":"Другой товар"}"""
            val repo = repository(status, json)
            val error = assertThrows(ApiException::class.java) {
                runBlocking { repo.scanProduct(7, "2000000000022") }
            }
            assertEquals(code, error.code)
            assertPost("/tasks/7/scan", """{"scanned_code":"2000000000022"}""")
        }
    }

    @Test
    fun confirmIncludesQuantityAddressAndCodeForAtomicServerCheck() = runBlocking {
        val repo = repository(200, """{"ok":true,"task":7,"moved":3}""")
        assertEquals(3, repo.confirmTask(7, 3, "2000000000015", "A-1-2").moved)
        assertPost("/tasks/7/confirm", """{"actual_qty":3,"scanned_code":"2000000000015","scanned_address":"A-1-2"}""")
    }

    @Test
    fun readsSingleTaskToResolveLostConfirmation() = runBlocking {
        val repo = repository(200, """{"id":7,"type":"place","qty":3,"status":"done","planned_qty":8,"actual_qty":3}""")
        val task = repo.getTask(7)
        assertEquals("Выполнено", task.status)
        assertEquals(3, task.quantity)
        val request = requests.single()
        assertEquals("GET", request.method())
        assertEquals("/tasks/7", request.url().encodedPath())
    }
}
