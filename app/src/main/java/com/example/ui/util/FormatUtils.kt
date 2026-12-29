package com.example.ui.util

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val indonesianLocale = Locale.forLanguageTag("id-ID")

fun formatRupiah(amount: Long): String {
    val formatter = NumberFormat.getCurrencyInstance(indonesianLocale)
    formatter.maximumFractionDigits = 0
    return formatter.format(amount).replace("Rp", "Rp ")
        .replace(Regex("\\s+"), " ")
        .trim()
}

fun formatDateShort(timestamp: Long): String {
    if (timestamp <= 0L) return "-"
    val sdf = SimpleDateFormat("dd MMM yyyy", indonesianLocale)
    return sdf.format(Date(timestamp))
}

fun formatDateTime(timestamp: Long): String {
    if (timestamp <= 0L) return "Belum pernah"
    val sdf = SimpleDateFormat("dd MMM yyyy, HH:mm", indonesianLocale)
    return sdf.format(Date(timestamp))
}

fun parseDigitsToLong(raw: String): Long {
    val digits = raw.filter { it.isDigit() }
    return digits.toLongOrNull() ?: 0L
}
