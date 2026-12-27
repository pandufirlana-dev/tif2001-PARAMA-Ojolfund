package com.ojolfund.app.data

import com.ojolfund.app.data.remote.dto.ReportDto
import java.util.Calendar
import java.util.GregorianCalendar
import kotlin.math.abs

/** Periode laporan yang didukung layar; `custom` di server belum punya pemilih tanggal di aplikasi. */
enum class ReportPeriod(val code: String, val label: String, val previousLabel: String) {
    WEEKLY("weekly", "Mingguan", "pekan lalu"),
    MONTHLY("monthly", "Bulanan", "bulan lalu")
}

private class IsoDate(val year: Int, val month: Int, val day: Int) {
    /** Indeks `DAY_NAMES` (0 = Minggu). Tanggal sudah tanggal kalender WIB, jadi zona waktu tidak berperan. */
    val weekday: Int get() = GregorianCalendar(year, month - 1, day).get(Calendar.DAY_OF_WEEK) - 1
    val short: String get() = "$day ${MONTH_NAMES[month - 1]}"
}

private fun parseIso(date: String): IsoDate {
    val (year, month, day) = date.split("-").map { it.toInt() }
    return IsoDate(year, month, day)
}

private fun rangeLabel(from: String, to: String): String {
    val a = parseIso(from)
    val b = parseIso(to)
    return when {
        a.year != b.year -> "${a.short} ${a.year} - ${b.short} ${b.year}"
        a.month != b.month -> "${a.short} - ${b.short} ${b.year}"
        else -> "${a.day} - ${b.day} ${MONTH_NAMES[b.month - 1]} ${b.year}"
    }
}

private fun deltaLabel(dto: ReportDto, period: ReportPeriod): String {
    val suffix = "vs ${period.previousLabel}"
    val percent = dto.deltaPercent
    return when {
        percent != null -> "${if (percent > 0) "+" else ""}$percent% $suffix"
        dto.deltaAmount == 0L -> "Belum ada pembanding"
        else -> "${if (dto.deltaAmount > 0) "+" else "-"}Rp ${formatNumber(abs(dto.deltaAmount))} $suffix"
    }
}

/** Ubah isi GET /reports menjadi model layar. Angka turunan (jam kerja, efisiensi) hanya diformat. */
fun ReportDto.toPeriodReport(period: ReportPeriod): PeriodReport {
    val best = bestDay?.let { it to parseIso(it.date) }
    return PeriodReport(
        rangeLabel = rangeLabel(dateFrom, dateTo),
        net = profit,
        deltaLabel = deltaLabel(this, period),
        statusLabel = when {
            deltaAmount > 0 -> "Lebih tinggi dari periode sebelumnya"
            deltaAmount < 0 -> "Lebih rendah dari periode sebelumnya"
            else -> "Sama dengan periode sebelumnya"
        },
        onBidLabel = "${formatDecimal(workSeconds / SECONDS_PER_HOUR)} Jam",
        perHourLabel = profitPerHour?.let { "Rp ${formatNumber(it)}/jam kerja" } ?: "Belum ada data shift",
        distanceKm = (distanceKm ?: 0L).toInt(),
        efficiencyLabel = kmPerLiter?.let { "~${formatDecimal(it)} km/Liter" } ?: "Belum cukup catatan BBM",
        bars = bars.orEmpty().mapIndexed { index, bar ->
            val label = when (period) {
                ReportPeriod.WEEKLY -> DAY_NAMES[parseIso(bar.label).weekday].take(DAY_ABBREV)
                ReportPeriod.MONTHLY -> "Mgg ${index + 1}"
            }
            ReportBar(label, bar.gross, bar.net)
        },
        recordLabel = best?.let { (day, date) ->
            "Laba tertinggi: ${DAY_NAMES[date.weekday]}, ${date.short} (Rp ${formatNumber(day.profit)})"
        } ?: "Belum ada hari terbaik",
        recordTag = "Terbaik",
        isEmpty = incomeGross == 0L && expenseTotal == 0L
    )
}

private const val SECONDS_PER_HOUR = 3600.0
private const val DAY_ABBREV = 3
