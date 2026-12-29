package com.ojolfund.app.data

import java.util.Locale

private val ID_LOCALE: Locale = Locale.forLanguageTag("id-ID")

/** Angka desimal ala Indonesia: 3.0 -> "3,00" (digits = 2). */
fun formatDecimal(value: Double, digits: Int = 1): String = String.format(ID_LOCALE, "%.${digits}f", value)

/** Angka ribuan ala Indonesia tanpa "Rp": 24850 -> "24.850". */
fun formatNumber(value: Long): String = String.format(ID_LOCALE, "%,d", value)

/** Durasi `HHj MMm` (misal 4j 45m); di bawah satu jam hanya menit. */
fun formatDuration(seconds: Long): String {
    val minutes = seconds / SECONDS_PER_MINUTE
    val hours = minutes / MINUTES_PER_HOUR
    return if (hours > 0) "${hours}j ${minutes % MINUTES_PER_HOUR}m" else "${minutes}m"
}

/** Jam digital `HH:MM:SS` untuk timer shift. */
fun formatClock(seconds: Long): String {
    val h = seconds / SECONDS_PER_HOUR
    val m = seconds % SECONDS_PER_HOUR / SECONDS_PER_MINUTE
    return "%02d:%02d:%02d".format(Locale.US, h, m, seconds % SECONDS_PER_MINUTE)
}

private const val SECONDS_PER_MINUTE = 60L
private const val MINUTES_PER_HOUR = 60L
private const val SECONDS_PER_HOUR = 3600L
