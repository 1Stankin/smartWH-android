package com.onestankin.smartWH.ui.voice

import java.util.Locale

/** Try every engine for a concrete ru-RU voice before accepting less specific language data. */
internal data class RussianVoiceProbe(val engine: String, val exact: Boolean) {
    fun accepts(name: String, locale: Locale?, network: Boolean, features: Set<String>): Boolean {
        if (locale?.language !in setOf("ru", "rus") || network || "notInstalled" in features) return false
        // This provider advertises a generic ru placeholder on Vivo even when it speaks another language.
        if (engine == "com.vivo.aiservice" && name == "ru" && locale?.country.isNullOrEmpty()) return false
        val concrete = locale?.country == "RU" && "legacySetLanguageVoice" !in features
        return concrete == exact
    }
}

internal fun russianVoiceProbes(engines: List<String>): List<RussianVoiceProbe> =
    engines.map { RussianVoiceProbe(it, exact = true) } + engines.map { RussianVoiceProbe(it, exact = false) }
