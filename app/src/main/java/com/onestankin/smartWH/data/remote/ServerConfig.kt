package com.onestankin.smartWH.data.remote

import android.content.Context
import androidx.core.content.edit
import com.onestankin.smartWH.BuildConfig

/**
 * Адрес backend хранится в SharedPreferences, чтобы его можно было
 * поменять на телефоне без пересборки APK.
 */
object ServerConfig {

    const val DEMO_URL = "https://example.com/api/"
    private const val PREFS = "smartwh_settings"
    private const val KEY_BASE_URL = "base_url"

    private lateinit var appContext: Context

    fun init(context: Context) {
        appContext = context.applicationContext
        EmployeeAccount.init(appContext)
    }

    val defaultBaseUrl: String = BuildConfig.API_BASE_URL

    var baseUrl: String
        get() {
            val saved = prefs().getString(KEY_BASE_URL, null)
            return normalize(saved ?: defaultBaseUrl)
        }
        set(value) {
            val configured = normalize(value)
            if (configured != baseUrl) EmployeeAccount.clear()
            prefs().edit { putString(KEY_BASE_URL, configured) }
            ApiClient.invalidate()
        }

    fun reset() {
        if (baseUrl != normalize(defaultBaseUrl)) EmployeeAccount.clear()
        prefs().edit { remove(KEY_BASE_URL) }
        ApiClient.invalidate()
    }

    val isDemo: Boolean
        get() = baseUrl.startsWith("https://example.com/")

    val needsSetup: Boolean
        get() = requiresServerChoice(prefs().contains(KEY_BASE_URL), defaultBaseUrl)

    internal fun requiresServerChoice(hasSavedUrl: Boolean, buildUrl: String): Boolean =
        !hasSavedUrl && buildUrl.startsWith("https://example.com/")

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
                    uri.rawUserInfo == null && uri.rawQuery == null && uri.rawFragment == null
            }
            .getOrDefault(false)
    }
}
