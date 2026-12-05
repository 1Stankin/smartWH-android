package com.onestankin.smartWH.ui.common

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Форматирует epoch millis в дату для карточек и шторки.
 * Ноль означает, что дату распарсить не удалось, — показываем пустую строку.
 */
fun formatTaskDate(timestamp: Long): String =
    if (timestamp <= 0L) {
        ""
    } else {
        SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(Date(timestamp))
    }
