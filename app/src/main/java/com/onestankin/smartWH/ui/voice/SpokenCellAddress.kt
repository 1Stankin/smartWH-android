package com.onestankin.smartWH.ui.voice

import java.util.Locale

private val units = listOf("один", "два", "три", "четыре", "пять", "шесть", "семь", "восемь", "девять")
private val tens = listOf("двадцать", "тридцать", "сорок", "пятьдесят", "шестьдесят", "семьдесят", "восемьдесят", "девяносто")
private val numbers = buildMap {
    val small = listOf("ноль") + units + listOf(
        "десять", "одиннадцать", "двенадцать", "тринадцать", "четырнадцать",
        "пятнадцать", "шестнадцать", "семнадцать", "восемнадцать", "девятнадцать",
    )
    small.forEachIndexed { index, word -> put(word, index) }
    tens.forEachIndexed { index, word -> put(word, (index + 2) * 10) }
    put("одна", 1)
    put("две", 2)
}

private val compoundNumber = Regex(
    """(?<!\p{L})(${tens.joinToString("|")})\s+(${(units + listOf("одна", "две")).joinToString("|")})(?!\p{L})""",
)
private val word = Regex("""\p{L}+""")
private val zoneAliases = mapOf(
    "а" to "a", "эй" to "a", "б" to "b", "бэ" to "b", "би" to "b", "в" to "b", "вэ" to "b", "г" to "g",
    "е" to "e", "к" to "k", "м" to "m", "н" to "h", "о" to "o", "р" to "p",
    "с" to "c", "т" to "t", "у" to "y", "х" to "x",
)
private const val SEPARATOR = """(?:\s*[-–—‑,]\s*|\s+)"""
private val address = Regex(
    """(?<![\p{L}\p{N}])([a-zа-я])${SEPARATOR}?([0-9]{1,2})$SEPARATOR([0-9]{1,2})(?![\p{L}\p{N}]|$SEPARATOR[0-9])""",
)

internal fun parseSpokenCellAddress(phrase: String): String? {
    val text = phrase.lowercase(Locale.ROOT).replace('ё', 'е')
    val withCompounds = compoundNumber.replace(text) { match ->
        (numbers.getValue(match.groupValues[1]) + numbers.getValue(match.groupValues[2])).toString()
    }
    val normalized = word.replace(withCompounds) { match ->
        numbers[match.value]?.toString() ?: zoneAliases[match.value] ?: match.value
    }
    val (zone, aisle, cell) = address.find(normalized)?.destructured ?: return null
    return "${zone.uppercase(Locale.ROOT)}-$aisle-$cell"
}
