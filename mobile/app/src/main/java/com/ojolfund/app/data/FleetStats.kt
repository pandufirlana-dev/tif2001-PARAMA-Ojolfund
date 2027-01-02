package com.ojolfund.app.data

import androidx.compose.foundation.layout.size
import com.ojolfund.app.data.remote.dto.FuelLogDto
import com.ojolfund.app.data.remote.dto.ShiftDto
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToLong

private val MONTH_FULL = arrayOf(
    "Januari", "Februari", "Maret", "April", "Mei", "Juni",
    "Juli", "Agustus", "September", "Oktober", "November", "Desember"
)
private const val SECONDS_PER_HOUR = 3600L
private const val VERY_FRUGAL_RATIO = 1.05
private const val FRUGAL_RATIO = 0.95
private const val VERY_FRUGAL_KM_PER_L = 40.0
private const val FRUGAL_KM_PER_L = 30.0

/** `24 Okt 2026` menurut WIB. */
fun shortDateLabel(millis: Long): String {
    val c = wibCalendar(millis)
    return "${c.get(Calendar.DAY_OF_MONTH)} ${MONTH_NAMES[c.get(Calendar.MONTH)]} ${c.get(Calendar.YEAR)}"
}

/** `Desember 2026` menurut WIB. */
fun monthYearLabel(millis: Long): String {
    val c = wibCalendar(millis)
    return "${MONTH_FULL[c.get(Calendar.MONTH)]} ${c.get(Calendar.YEAR)}"
}

/** Nama bulan penuh (`Desember`) menurut WIB. */
fun monthLabel(millis: Long): String = MONTH_FULL[wibCalendar(millis).get(Calendar.MONTH)]

/** `yyyy-MM` menurut WIB, untuk mengelompokkan data per bulan. */
fun wibMonthKey(millis: Long): String = wibDateParam(millis).take(MONTH_KEY_LENGTH)

private const val MONTH_KEY_LENGTH = 7

/** `07:15 - 16:45 WIB`; tanpa jam selesai bila shift masih berjalan. */
fun shiftClockRange(shift: ShiftDto): String {
    val start = parseIsoMillis(shift.startedAt) ?: return "-"
    val end = shift.endedAt?.let { parseIsoMillis(it) }
    return if (end == null) "${timeLabel(start)} WIB" else "${timeLabel(start)} - ${timeLabel(end)} WIB"
}

/** Nama BBM untuk tampilan dari kode server (`pertalite`, `shell_super`, ...). */
fun String?.fuelLabel(): String = when (this) {
    "pertalite" -> "Pertalite"
    "pertamax" -> "Pertamax"
    "shell_super" -> "Shell Super"
    "lainnya" -> "BBM Lain"
    else -> "BBM"
}

fun formatKmPerL(value: Double): String = String.format(Locale("id", "ID"), "%.1f", value)

/**
 * Konsumsi tiap pengisian (km/L) untuk [logs] yang diurutkan terbaru dulu: jarak sejak isi sebelumnya dibagi liter
 * pengisian ini (metode tangki penuh). Null bila odometer atau liter tidak ada, atau odometer tidak naik.
 */
fun fuelEfficiencies(logs: List<FuelLogDto>): List<Double?> = logs.mapIndexed { i, log ->
    val previous = logs.getOrNull(i + 1)
    val now = log.odometerKm
    val before = previous?.odometerKm
    val liters = log.liters
    if (now != null && before != null && liters != null && liters > 0 && now > before) {
        (now - before) / liters
    } else {
        null
    }
}

fun averageKmPerL(efficiencies: List<Double?>): Double? =
    efficiencies.filterNotNull().takeIf { it.isNotEmpty() }?.average()

/** Label kehematan dibanding standar motor (bila ada) atau ambang umum bila standar belum diisi. */
fun efficiencyBadge(avgKmPerL: Double, standardKmPerL: Double?): String = if (standardKmPerL != null) {
    when {
        avgKmPerL >= standardKmPerL * VERY_FRUGAL_RATIO -> "Sangat Irit"
        avgKmPerL >= standardKmPerL * FRUGAL_RATIO -> "Normal"
        else -> "Boros"
    }
} else {
    when {
        avgKmPerL >= VERY_FRUGAL_KM_PER_L -> "Sangat Irit"
        avgKmPerL >= FRUGAL_KM_PER_L -> "Normal"
        else -> "Boros"
    }
}

/** Biaya BBM per km (rupiah) dari harga liter terakhir dan konsumsi rata-rata; null bila salah satunya kosong. */
fun fuelCostPerKm(pricePerLiter: Long?, avgKmPerL: Double?): Long? =
    if (pricePerLiter == null || avgKmPerL == null || avgKmPerL <= 0) {
        null
    } else {
        (pricePerLiter / avgKmPerL).roundToLong()
    }

/** Total BBM satu bulan WIB ([monthKey] `yyyy-MM`): jumlah rupiah dan liter. */
data class FuelMonthTotal(val amount: Long, val liters: Double)

fun fuelMonthTotal(logs: List<FuelLogDto>, monthKey: String): FuelMonthTotal {
    val inMonth = logs.filter { log ->
        log.filledAt?.let { parseIsoMillis(it) }?.let { wibMonthKey(it) } == monthKey
    }
    return FuelMonthTotal(inMonth.sumOf { it.amount }, inMonth.sumOf { it.liters ?: 0.0 })
}

/** Ringkasan riwayat shift satu bulan: jumlah shift, jam narik, bersih, dan rata-rata per jam. */
data class ShiftMonthSummary(val count: Int, val seconds: Long, val net: Long, val orders: Int) {
    val hours: Long get() = seconds / SECONDS_PER_HOUR
    val perHour: Long get() = if (seconds <= 0) 0 else (net * SECONDS_PER_HOUR) / seconds
}

fun shiftMonthSummary(shifts: List<ShiftDto>, monthKey: String): ShiftMonthSummary {
    val inMonth = shifts.filter { s -> parseIsoMillis(s.startedAt)?.let { wibMonthKey(it) } == monthKey }
    return ShiftMonthSummary(
        count = inMonth.size,
        seconds = inMonth.sumOf { it.durationSeconds },
        net = inMonth.sumOf { it.profit },
        orders = inMonth.sumOf { it.orderCount }
    )
}

/** Bagian hari untuk filter riwayat: pagi/siang (04-15), malam (selain itu), menurut jam mulai WIB. */
enum class ShiftPeriod { ALL, THIS_WEEK, DAYTIME, NIGHT }

fun ShiftDto.matches(period: ShiftPeriod, nowMillis: Long): Boolean {
    val start = parseIsoMillis(startedAt) ?: return false
    val hour = wibHour(start)
    return when (period) {
        ShiftPeriod.ALL -> true
        ShiftPeriod.THIS_WEEK -> start >= wibDayMillis(nowMillis, WEEK_DAYS - 1)
        ShiftPeriod.DAYTIME -> hour in DAY_START_HOUR until NIGHT_START_HOUR
        ShiftPeriod.NIGHT -> hour !in DAY_START_HOUR until NIGHT_START_HOUR
    }
}

private const val WEEK_DAYS = 7
private const val DAY_START_HOUR = 4
private const val NIGHT_START_HOUR = 16

/** Pilihan platform di form: label tampilan dan kode API (`active_platforms`). ShopeeFood masuk ke `lainnya`. */
val PLATFORM_CHOICES = listOf("GoRide" to "gojek", "GrabBike" to "grab", "Maxim" to "maxim", "ShopeeFood" to "lainnya")

fun platformLabel(code: String): String = PLATFORM_CHOICES.firstOrNull { it.second == code }?.first ?: code
