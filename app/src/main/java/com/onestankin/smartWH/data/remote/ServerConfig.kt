package com.onestankin.smartWH.data.remote

import android.content.Context
import com.onestankin.smartWH.BuildConfig

/**
 * Адрес backend хранится в SharedPreferences, чтобы его можно было
 * поменять на телефоне без пересборки APK.
 */
object ServerConfig {

    private const val PREFS = "smartwh_settings"
    private const val KEY_BASE_URL = "base_url"

    private lateinit var appContext: Context

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    val defaultBaseUrl: String = BuildConfig.API_BASE_URL

    var baseUrl: String
        get() {
            val saved = prefs().getString(KEY_BASE_URL, null)
            return normalize(saved ?: defaultBaseUrl)
        }
        set(value) {
            prefs().edit().putString(KEY_BASE_URL, normalize(value)).apply()
            ApiClient.invalidate()
        }

    fun reset() {
        prefs().edit().remove(KEY_BASE_URL).apply()
        ApiClient.invalidate()
    }

    val isDemo: Boolean
        get() = baseUrl.startsWith("https://example.com/")

    private fun prefs() = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun normalize(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return defaultBaseUrl
        val withScheme = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            trimmed
        } else {
            "http://$trimmed"
        }
        return if (withScheme.endsWith("/")) withScheme else "$withScheme/"
    }

    fun isValid(raw: String): Boolean {
        val value = raw.trim()
        if (!value.startsWith("http://") && !value.startsWith("https://")) return false
        return runCatching { java.net.URI(value) }
            .map { uri ->
                !uri.host.isNullOrBlank() && (uri.port == -1 || uri.port in 1..65535) &&
                    uri.rawQuery == null && uri.rawFragment == null
            }
            .getOrDefault(false)
    }
}
