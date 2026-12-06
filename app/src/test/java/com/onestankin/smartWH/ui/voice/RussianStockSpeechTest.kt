package com.onestankin.smartWH.ui.voice

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class RussianStockSpeechTest {
    private val russian = Locale.forLanguageTag("ru-RU")

    @Test
    fun otherEngineConcreteRussianWinsOverDefaultLanguagePlaceholder() {
        val vivo = "com.vivo.aiservice"
        val google = "com.google.android.tts"
        val probes = russianVoiceProbes(listOf(vivo, google))
        val found = probes.first { probe ->
            if (probe.engine == vivo) probe.accepts("ru", Locale.forLanguageTag("ru"), false, emptySet())
            else probe.accepts("ru-ru-x-rud-local", russian, false, emptySet())
        }
        assertEquals(RussianVoiceProbe(google, exact = true), found)
        assertFalse(RussianVoiceProbe(vivo, false).accepts("ru", Locale.forLanguageTag("ru"), false, emptySet()))
        assertFalse(found.accepts("ru-RU-language", russian, false, setOf("legacySetLanguageVoice")))
    }

    @Test
    fun aGenericRussianEngineIsConsideredAfterAllExactVoices() {
        val probes = russianVoiceProbes(listOf("legacy", "modern"))
        assertEquals(listOf(true, true, false, false), probes.map { it.exact })
        val voice = probes.first { it.engine == "legacy" && it.accepts("ru1", Locale.forLanguageTag("ru"), false, emptySet()) }
        assertFalse(voice.exact)
    }

    @Test
    fun missingNetworkAndNonRussianVoicesAreNeverUsed() {
        for (probe in russianVoiceProbes(listOf("engine"))) {
            assertFalse(probe.accepts("ru1", russian, true, emptySet()))
            assertFalse(probe.accepts("ru1", russian, false, setOf("notInstalled")))
            assertFalse(probe.accepts("ru1", Locale.CHINESE, false, emptySet()))
        }
    }

    @Test
    fun formatsAddressesAndActualWarehouseUnitsForSpeech() {
        assertEquals("а, один, один", spokenAddress("A-1-1"))
        assertEquals("бэ, два, двадцать один", spokenAddress("B-2-21"))
        assertEquals("закрыта", spokenAddress("закрыта"))
        assertEquals("шесть бутылок", spokenStockQuantity(6, "бут."))
        assertEquals("одиннадцать штук", spokenStockQuantity(11, "шт."))
        assertEquals("двадцать одна упаковка", spokenStockQuantity(21, "упак."))
        assertEquals("двадцать две упаковки", spokenStockQuantity(22, "упак."))
        assertEquals("112 бутылок", spokenStockQuantity(112, "бут."))
        assertEquals("7 кг", spokenStockQuantity(7, "кг"))
    }
}
