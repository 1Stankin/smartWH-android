package com.onestankin.smartWH.ui.voice

import java.util.Locale

// Spoken names of the warehouse's Latin zone letters. «Бэ» also round-trips through the voice input.
private val zoneNames = "а бэ цэ дэ е эф гэ аш и йот ка эль эм эн о пэ ку эр эс тэ у вэ дубль-вэ икс игрек зэт".split(' ')
private val smallNumbers = listOf(
    "ноль", "один", "два", "три", "четыре", "пять", "шесть", "семь", "восемь", "девять",
    "десять", "одиннадцать", "двенадцать", "тринадцать", "четырнадцать", "пятнадцать",
    "шестнадцать", "семнадцать", "восемнадцать", "девятнадцать",
)
private val tensNames = listOf("", "", "двадцать", "тридцать", "сорок", "пятьдесят", "шестьдесят", "семьдесят", "восемьдесят", "девяносто")
private val cellParts = Regex("""([A-Z])-([0-9]{1,2})-([0-9]{1,2})""")

private fun spokenNumber(value: Int): String {
    if (value < 20) return smallNumbers[value]
    val tens = tensNames[value / 10]
    return if (value % 10 == 0) tens else "$tens ${smallNumbers[value % 10]}"
}

internal fun spokenAddress(address: String): String {
    val (letter, aisle, cell) = cellParts.matchEntire(address)?.destructured ?: return address
    return "${zoneNames[letter.single() - 'A']}, ${spokenNumber(aisle.toInt())}, ${spokenNumber(cell.toInt())}"
}

private val unitForms = mapOf(
    "шт" to listOf("штука", "штуки", "штук"),
    "упак" to listOf("упаковка", "упаковки", "упаковок"),
    "бут" to listOf("бутылка", "бутылки", "бутылок"),
)

internal fun spokenStockQuantity(quantity: Int, unit: String): String {
    val forms = unitForms[unit.trim().trimEnd('.').lowercase(Locale.ROOT)] ?: return "$quantity $unit"
    val ending = when {
        quantity % 100 in 11..14 -> 2
        quantity % 10 == 1 -> 0
        quantity % 10 in 2..4 -> 1
        else -> 2
    }
    val number = if (quantity in 0..99) {
        spokenNumber(quantity).let {
            when {
                ending == 0 -> it.removeSuffix("один") + "одна"
                ending == 1 && quantity % 10 == 2 -> it.removeSuffix("два") + "две"
                else -> it
            }
        }
    } else quantity.toString()
    return "$number ${forms[ending]}"
}
