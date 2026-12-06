package com.onestankin.smartWH.data.remote

import com.google.gson.Gson
import com.onestankin.smartWH.data.remote.dto.ApiErrorDto
import retrofit2.HttpException

/**
 * Ошибка обращения к API в удобном для UI виде.
 *
 * [code] — машиночитаемый код бэкенда (`task_not_found`, `wrong_product`, ...)
 * или наш собственный (`network_error`). По нему можно ветвить логику,
 * не разбирая текст [message].
 */
class ApiException(
    val code: String,
    override val message: String,
    val outcomeUnknown: Boolean = false,
) : Exception(message)

/**
 * Retrofit бросает [HttpException] на любой ответ не из 2xx.
 * Бэкенд кладёт в тело `{"detail", "code"}`, поэтому вытаскиваем их,
 * чтобы показать пользователю человекочитаемый текст.
 */
fun HttpException.toApiException(): ApiException {
    val body = response()?.errorBody()?.string()
    val error = body?.let {
        runCatching { Gson().fromJson(it, ApiErrorDto::class.java) }.getOrNull()
    }

    val outcomeUnknown = code() >= 500 || code() == 408
    return if (error != null && (!error.code.isNullOrBlank() || !error.detail.isNullOrBlank())) {
        ApiException(code = error.code.orEmpty(), message = error.detail.orEmpty().ifBlank { message() }, outcomeUnknown = outcomeUnknown)
    } else {
        ApiException(code = "http_${code()}", message = message(), outcomeUnknown = outcomeUnknown)
    }
}
