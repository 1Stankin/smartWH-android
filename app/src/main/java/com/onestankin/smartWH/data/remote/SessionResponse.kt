package com.onestankin.smartWH.data.remote

import com.google.gson.GsonBuilder
import com.google.gson.JsonElement
import com.google.gson.JsonParseException
import com.google.gson.Strictness
import java.text.SimpleDateFormat
import java.util.Locale

private val sessionJson = GsonBuilder().setStrictness(Strictness.STRICT).create()
private val utcTimestamp = Regex("""(\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2})(?:\.\d+)?(Z|\+00:00)""")

internal fun parseSession(server: String, body: String?): EmployeeSession {
    fun invalid(): Nothing = throw ApiException("invalid_session_response", "Не удалось проверить ответ сервера при входе")
    val json = try {
        sessionJson.fromJson(body, JsonElement::class.java)?.takeIf { it.isJsonObject }?.asJsonObject ?: invalid()
    } catch (_: JsonParseException) {
        invalid()
    }

    fun field(key: String): String {
        val value = json.get(key)
        if (value == null || !value.isJsonPrimitive || !value.asJsonPrimitive.isString) invalid()
        return value.asString.takeIf { it.isNotBlank() } ?: invalid()
    }

    val timestamp = utcTimestamp.matchEntire(field("expires_at")) ?: invalid()
    val format = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.US).apply { isLenient = false }
    val expires = try {
        format.parse(timestamp.groupValues[1] + timestamp.groupValues[2])?.time ?: invalid()
    } catch (_: java.text.ParseException) {
        invalid()
    }
    val token = field("token")
    if (token.any { it.code !in 33..126 }) invalid()
    val role = field("role")
    if (role !in setOf("admin", "employee") || expires <= System.currentTimeMillis()) invalid()
    return EmployeeSession(server, field("name"), token, field("login"), role, expires)
}
