package com.onestankin.smartWH.data.remote

import java.util.Locale

object InviteCode {
    private const val PREFIX = "smartwh:invite:v1:"
    private val canonical = Regex("[0-9A-F]{12}")
    private val manual = Regex("[0-9A-Fa-f]{12}|[0-9A-Fa-f]{4}( [0-9A-Fa-f]{4}){2}")

    fun fromQr(raw: String): String? =
        if (raw.startsWith(PREFIX)) raw.substring(PREFIX.length).takeIf(canonical::matches) else null

    fun fromManual(raw: String): String? =
        raw.trim().takeIf(manual::matches)?.replace(" ", "")?.uppercase(Locale.ROOT)
}
