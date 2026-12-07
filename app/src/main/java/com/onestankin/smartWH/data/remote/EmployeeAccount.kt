package com.onestankin.smartWH.data.remote

import android.content.Context
import androidx.core.content.edit
import com.onestankin.smartWH.BuildConfig
import java.net.URI
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.ResponseBody
import retrofit2.HttpException
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST

internal class LoginRequest(val login: String, val password: String)
internal class RegisterRequest(val code: String, val name: String, val login: String, val password: String)

internal interface AccountApi {
    @POST("auth/login")
    suspend fun login(@Body credentials: LoginRequest): Response<ResponseBody>

    @POST("auth/register")
    suspend fun register(@Body credentials: RegisterRequest): Response<ResponseBody>

    @POST("auth/logout")
    suspend fun logout(@Header("Authorization") bearer: String): retrofit2.Response<Unit>
}

object EmployeeAccount {
    private lateinit var store: AccountSessionStore
    private lateinit var state: android.content.SharedPreferences
    private var session: EmployeeSession? = null
    private var generation = 0L
    private val accountOperation = Mutex()

    @Synchronized
    internal fun init(context: Context) {
        state = context.getSharedPreferences("account_state", Context.MODE_PRIVATE)
        store = AccountSessionStore(context)
        session = store.read()
        if (session != null && (session?.server != ServerConfig.baseUrl || !serverReady)) clear()
    }

    internal val active: EmployeeSession?
        @Synchronized get() {
            val current = session?.takeIf { it.server == ServerConfig.baseUrl } ?: return null
            if (!current.expiredAt(System.currentTimeMillis())) return current
            expire(current.server, current.token)
            return null
        }

    val name: String? get() = active?.name

    val expired: Boolean
        @Synchronized get() = active == null && state.getString("expired_server", null) == ServerConfig.baseUrl

    @Synchronized
    fun continueAsGuest() {
        state.edit { remove("expired_server") }
    }

    val serverReady: Boolean
        get() = !ServerConfig.isDemo && credentialTransport(ServerConfig.baseUrl, BuildConfig.DEBUG)

    internal fun credentialTransport(address: String, debug: Boolean): Boolean {
        if (!ServerConfig.isValid(address)) return false
        val uri = URI(address.trim())
        return uri.scheme == "https" || uri.host in setOf("localhost", "127.0.0.1", "[::1]") ||
            (debug && isPrivateIpv4(uri.host))
    }

    // Local debug builds only. Never resolve hostnames to decide whether to send credentials.
    private fun isPrivateIpv4(host: String): Boolean {
        val parts = host.split('.')
        if (parts.size != 4) return false
        val octets = parts.map { part ->
            val value = part.toIntOrNull() ?: return false
            if (value !in 0..255 || value.toString() != part) return false
            value
        }
        return when (octets[0]) {
            10 -> true
            172 -> octets[1] in 16..31
            192 -> octets[1] == 168
            else -> false
        }
    }

    @Synchronized
    internal fun tokenFor(server: String, confirming: Boolean): String? {
        if (server != ServerConfig.baseUrl) throw ApiException("stale_task", "Подключение к складу изменилось")
        val member = active
        if (confirming && member == null && expired) {
            throw ApiException("invalid_session", "Сеанс завершён. Выберите исполнителя")
        }
        return member?.token
    }

    @Synchronized
    internal fun expire(server: String, token: String) {
        if (session?.server == server && session?.token == token) {
            clear()
            state.edit { putString("expired_server", server) }
        }
    }

    @Synchronized
    internal fun clear() {
        generation++
        continueAsGuest()
        session = null
        store.clear()
    }

    suspend fun register(code: String, name: String, login: String, password: String) {
        val normalized = InviteCode.fromManual(code)
            ?: throw ApiException("invalid_code", "Проверьте код регистрации")
        authenticate { register(RegisterRequest(normalized, name.trim(), login.trim(), password)) }
    }

    suspend fun login(login: String, password: String) {
        authenticate { login(LoginRequest(login.trim(), password)) }
    }

    private suspend fun authenticate(call: suspend AccountApi.() -> Response<ResponseBody>) = accountOperation.withLock {
        val server = ServerConfig.baseUrl
        if (!credentialTransport(server, BuildConfig.DEBUG) || ServerConfig.isDemo) {
            throw ApiException("server_required", "Укажите HTTPS-адрес склада в настройках")
        }
        val start = synchronized(this) { generation }
        val response = ApiClient.accounts(server).call()
        if (!response.isSuccessful) throw HttpException(response).toApiException()
        val next = parseSession(server, response.body()?.use { it.string() })
        withContext(Dispatchers.IO) {
            synchronized(this@EmployeeAccount) {
                if (start != generation || server != ServerConfig.baseUrl) {
                    throw ApiException("server_changed", "Адрес склада изменился. Войдите снова")
                }
                try {
                    store.write(next)
                } catch (_: Exception) {
                    throw ApiException("session_storage", "Не удалось сохранить сеанс на телефоне. Повторите вход")
                }
                continueAsGuest()
                session = next
            }
        }
    }

    suspend fun logout() = accountOperation.withLock {
        val active = synchronized(this) { session?.also { clear() } } ?: return@withLock
        val response = ApiClient.accounts(active.server).logout("Bearer " + active.token)
        if (!response.isSuccessful && response.code() != 401) throw HttpException(response).toApiException()
    }
}
