package com.example.ui.util

import androidx.core.text.HtmlCompat
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val indonesianLocale = Locale.forLanguageTag("id-ID")
private val htmlTagRegex = Regex("<[^>]+>")
private val whitespaceCollapseRegex = Regex("\\s+")

fun formatRupiah(amount: Long): String {
    val formatter = NumberFormat.getCurrencyInstance(indonesianLocale)
    formatter.maximumFractionDigits = 0
    val absAmount = if (amount == Long.MIN_VALUE) Long.MAX_VALUE else kotlin.math.abs(amount)
    val formatted = formatter.format(absAmount)
        .replace("Rp", "Rp ")
        .replace(Regex("[()\\-]"), "")
        .replace(Regex("\\s+"), " ")
        .trim()
    return if (amount < 0L) "-$formatted" else formatted
}

fun formatNumberPlain(amount: Long): String {
    val formatter = NumberFormat.getIntegerInstance(indonesianLocale)
    return formatter.format(amount)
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

fun formatNewsBody(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return ""
    val decoded = if (htmlTagRegex.containsMatchIn(trimmed)) {
        HtmlCompat.fromHtml(trimmed, HtmlCompat.FROM_HTML_MODE_COMPACT).toString()
    } else {
        trimmed
    }
    return decoded
        .replace("\r\n", "\n")
        .replace(Regex("\n{3,}"), "\n\n")
        .trim()
}

fun formatNewsExcerpt(raw: String, maxChars: Int = 120): String {
    val plain = formatNewsBody(raw)
        .replace(whitespaceCollapseRegex, " ")
        .trim()
    if (plain.length <= maxChars) return plain
    val cut = plain.take(maxChars).substringBeforeLast(' ', missingDelimiterValue = plain.take(maxChars))
    return "${cut.trimEnd('.', ',', ';', ':')}..."
}

