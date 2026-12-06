package com.onestankin.smartWH.data.repository

import com.google.gson.JsonParser
import com.onestankin.smartWH.data.model.TaskType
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
import java.net.SocketException

class TaskScanContractTest {

    private val uid = "0123456789abcdef0123456789abcdef"
    private val requests = mutableListOf<Request>()

    private fun repository(status: Int, json: String, disconnects: Int = 0): RemoteTaskRepository {
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            requests.add(request)
            if (requests.size <= disconnects) throw SocketException("Connection reset")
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
        assertEquals(uid, request.header("X-Task-Uid"))
        assertEquals("POST", request.method())
        assertEquals(path, request.url().encodedPath())
        val body = Buffer()
        requireNotNull(request.body()).writeTo(body)
        assertEquals(JsonParser.parseString(expectedJson), JsonParser.parseString(body.readUtf8()))
    }

    @Test
    fun scanReturnsMatchedPositionWithoutConfirming() = runBlocking {
        val repo = repository(200, """{"ok":true,"match":true,"product":{"sku":"SKU-0001","name":"Вода"}}""")
        val product = repo.scanProduct(7, " 2000000000015 ", uid)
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
                runBlocking { repo.scanProduct(7, "2000000000022", uid) }
            }
            assertEquals(code, error.code)
            assertPost("/tasks/7/scan", """{"scanned_code":"2000000000022"}""")
        }
    }

    @Test
    fun confirmIncludesQuantityAddressAndCodeForAtomicServerCheck() = runBlocking {
        val repo = repository(200, """{"ok":true,"task":7,"moved":3}""")
        assertEquals(3, repo.confirmTask(7, uid, 3, "2000000000015", "A-1-2").moved)
        assertPost("/tasks/7/confirm", """{"actual_qty":3,"scanned_code":"2000000000015","scanned_address":"A-1-2"}""")
    }

    @Test
    fun readsSingleTaskToResolveLostConfirmation() = runBlocking {
        val repo = repository(200, """{"id":7,"task_uid":"$uid","sku":"SKU-0001","product_name":"Вода","type":"place","qty":3,"status":"done","planned_qty":8,"actual_qty":3}""")
        val task = repo.getTask(7)
        assertEquals("Выполнено", task.status)
        assertEquals(3, task.quantity)
        val request = requests.single()
        assertEquals("GET", request.method())
        assertEquals("/tasks/7", request.url().encodedPath())
    }

    @Test
    fun invalidUidDoesNotSendAnUnguardedRequest() {
        val repo = repository(200, "{}")
        val error = assertThrows(ApiException::class.java) {
            runBlocking { repo.confirmTask(7, "", 1, null) }
        }
        assertEquals("stale_task", error.code)
        assertEquals(0, requests.size)
    }

    @Test
    fun staleServerResponseIsTerminal() {
        val repo = repository(409, """{"code":"stale_task","detail":"Задание изменилось"}""")
        val error = assertThrows(ApiException::class.java) {
            runBlocking { repo.confirmTask(7, uid, 1, null) }
        }
        assertEquals("stale_task", error.code)
        assertPost("/tasks/7/confirm", """{"actual_qty":1}""")
    }

    @Test
    fun anotherTasksSuccessCannotCloseTheCard() {
        val repo = repository(200, """{"ok":true,"task":42,"moved":1}""")
        val error = assertThrows(ApiException::class.java) {
            runBlocking { repo.confirmTask(7, uid, 1, null) }
        }
        assertEquals(true, error.outcomeUnknown)
    }

    @Test
    fun pageUsesTheCursorAndRetainsTaskIdentity() = runBlocking {
        val repo = repository(200, """{"tasks":[{"id":7,"task_uid":"$uid","sku":"SKU-0001","product_name":"Вода","type":"place","qty":3,"status":"new"}],"reset_token":"snapshot","has_more":true,"next_before_id":7}""")
        val page = repo.getPage(com.onestankin.smartWH.data.model.TaskType.PLACE, 10)
        assertEquals(uid, page.tasks.single().taskUid)
        assertEquals(7L, page.nextBeforeId)
        assertEquals("snapshot", page.resetToken)
        assertEquals("10", requests.single().url().queryParameter("before_id"))
        assertEquals("50", requests.single().url().queryParameter("limit"))
    }

    @Test
    fun reconnectsOnceToReadTheSameQueuePage() = runBlocking {
        val repo = repository(200, """{"tasks":[],"reset_token":"same","has_more":false}""", disconnects = 1)
        val page = repo.getPage(TaskType.PLACE, 12)
        assertEquals("same", page.resetToken)
        assertEquals(listOf("GET", "GET"), requests.map { it.method() })
        assertEquals(requests.first().url(), requests.last().url())
        assertEquals("12", requests.last().url().queryParameter("before_id"))
    }

    @Test
    fun repeatedDisconnectStopsAfterTwoReads() {
        val repo = repository(200, "{}", disconnects = 3)
        val error = assertThrows(ApiException::class.java) {
            runBlocking { repo.getPage(TaskType.MOVE) }
        }
        assertEquals("network_error", error.code)
        assertEquals(2, requests.size)
    }

    @Test
    fun lostConfirmationResponseNeverReplaysThePost() {
        val repo = repository(200, "{}", disconnects = 1)
        val error = assertThrows(ApiException::class.java) {
            runBlocking { repo.confirmTask(7, uid, 1, null) }
        }
        assertEquals(true, error.outcomeUnknown)
        assertEquals("POST", requests.single().method())
    }
}
