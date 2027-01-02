package com.ojolfund.app.data

import com.ojolfund.app.data.remote.dto.SummaryDto
import com.ojolfund.app.data.remote.dto.TransactionDto
import java.text.ParseException
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

/** Awalan judul grup untuk transaksi hari ini; dipakai layar untuk menandai grup yang sedang berjalan. */
const val GROUP_TODAY_PREFIX = "Hari Ini"

private const val GROUP_YESTERDAY_PREFIX = "Kemarin"
private const val ISO_DATE_TIME_LENGTH = 19
private const val MAX_TITLE = 150
private const val MAX_NOTES = 500
private const val MID_MONTH = 15

private val WIB: TimeZone = TimeZone.getTimeZone("Asia/Jakarta")
internal val DAY_NAMES = arrayOf("Minggu", "Senin", "Selasa", "Rabu", "Kamis", "Jumat", "Sabtu")
internal val MONTH_NAMES = arrayOf("Jan", "Feb", "Mar", "Apr", "Mei", "Jun", "Jul", "Agu", "Sep", "Okt", "Nov", "Des")

/** Isi yang dikirim ke POST/PUT /transactions, sudah memakai kode API (bukan label tampilan). */
data class TransactionInput(
    val type: String,
    val category: String,
    val platform: String?,
    val amount: Long,
    val commissionPercent: Int,
    val paymentMethod: String,
    val title: String?,
    val notes: String?,
    /** Shift yang sedang berjalan saat dicatat; server mengabaikan nilai null saat PUT (tetap pada shift lamanya). */
    val shiftId: String? = null
)

// ---------------------------------------------------------------- Server ke aplikasi

/** Memetakan satu baris API ke model tampilan. [nowMillis] dipakai untuk label "Hari Ini"/"Kemarin". */
fun TransactionDto.toTransaction(nowMillis: Long = System.currentTimeMillis()): Transaction {
    val income = type == "income"
    val kind = if (income) incomeKind(platform) else expenseKind(category)
    val note = notes.orEmpty()
    val pct = (commissionPercent ?: 0.0).roundToInt()
    val millis = occurredAt?.let { parseIsoMillis(it) }
    val noteSuffix = if (note.isNotBlank()) " • $note" else ""
    val subtitle = when {
        income && pct > 0 -> "Kotor: ${formatRupiah(amount)} (Komisi $pct%)$noteSuffix"
        income -> note.ifBlank { "Pendapatan manual" }
        else -> note.ifBlank { "Operasional Motor" }
    }
    return Transaction(
        id = id,
        tag = tagText(income, platform, category),
        tagKind = kind,
        time = millis?.let { timeLabel(it) } ?: "--:--",
        title = title?.takeIf { it.isNotBlank() } ?: kind.categoryLabel,
        subtitle = subtitle,
        amount = signedAmount,
        method = methodLabel(paymentMethod),
        group = millis?.let { groupLabel(it, nowMillis) } ?: "Tanggal tidak diketahui",
        notes = note,
        categoryCode = category.orEmpty(),
        commissionPercent = pct,
        receiptUrl = receiptUrl?.takeIf { it.isNotBlank() }
    )
}

private fun incomeKind(platform: String?): TagKind = when (platform) {
    "gojek" -> TagKind.GORIDE
    "grab" -> TagKind.GRAB
    "maxim" -> TagKind.MAXIM
    else -> TagKind.LAINNYA
}

private fun expenseKind(category: String?): TagKind = when (category) {
    "bbm" -> TagKind.BBM
    "parkir" -> TagKind.PARKIR
    "makan" -> TagKind.MAKAN
    else -> TagKind.LAINNYA
}

private fun tagText(income: Boolean, platform: String?, category: String?): String = if (income) {
    when (platform) {
        "gojek" -> "GoRide"
        "grab" -> "GrabBike"
        "maxim" -> "Maxim"
        else -> when (category) {
            "tip" -> "Tip"
            "bonus" -> "Bonus"
            else -> "Pendapatan"
        }
    }
} else {
    when (category) {
        "bbm" -> "Pengeluaran BBM"
        "parkir" -> "Parkir"
        "makan" -> "Makan & Es"
        "paket_data" -> "Paket Data"
        "servis" -> "Servis & Ban"
        else -> "Lainnya"
    }
}

private fun methodLabel(code: String?): String = when (code) {
    "dompet" -> "Dompet"
    "qris" -> "QRIS"
    "debit" -> "Debit"
    else -> "Tunai"
}

// ---------------------------------------------------------------- Tanggal dan waktu (WIB)

/** Membaca waktu ISO 8601 UTC dari server (misal `2026-12-09T04:42:00.000Z`) jadi milidetik; null bila tidak valid. */
fun parseIsoMillis(iso: String): Long? = try {
    val format = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US)
    format.timeZone = TimeZone.getTimeZone("UTC")
    format.parse(iso.take(ISO_DATE_TIME_LENGTH))?.time
} catch (_: ParseException) {
    null
}

internal fun wibCalendar(millis: Long): Calendar = Calendar.getInstance(WIB).also { it.timeInMillis = millis }

/** Jam (0-23) pada zona WIB. */
fun wibHour(millis: Long = System.currentTimeMillis()): Int = wibCalendar(millis).get(Calendar.HOUR_OF_DAY)

/** Sapaan menurut jam WIB: pagi 4-10, siang 11-14, sore 15-17, selain itu malam. */
fun greeting(hour: Int): String = when (hour) {
    in 4..10 -> "Selamat pagi"
    in 11..14 -> "Selamat siang"
    in 15..17 -> "Selamat sore"
    else -> "Selamat malam"
}

fun timeLabel(millis: Long): String {
    val c = wibCalendar(millis)
    return "%02d:%02d".format(Locale.US, c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE))
}

private fun dayKey(c: Calendar): Int =
    c.get(Calendar.YEAR) * 10_000 + c.get(Calendar.MONTH) * 100 + c.get(Calendar.DAY_OF_MONTH)

/** Judul grup per hari, misal `Hari Ini — Kamis, 24 Okt 2026`, `Kemarin — ...`, atau hanya tanggalnya. */
fun groupLabel(millis: Long, nowMillis: Long): String {
    val c = wibCalendar(millis)
    val today = wibCalendar(nowMillis)
    val yesterday = wibCalendar(nowMillis).also { it.add(Calendar.DAY_OF_MONTH, -1) }
    val date = "${DAY_NAMES[c.get(Calendar.DAY_OF_WEEK) - 1]}, ${c.get(Calendar.DAY_OF_MONTH)} " +
        "${MONTH_NAMES[c.get(Calendar.MONTH)]} ${c.get(Calendar.YEAR)}"
    return when (dayKey(c)) {
        dayKey(today) -> "$GROUP_TODAY_PREFIX — $date"
        dayKey(yesterday) -> "$GROUP_YESTERDAY_PREFIX — $date"
        else -> date
    }
}

/** Milidetik pada hari WIB yang [offsetDays] hari sebelum [nowMillis] (0 = hari ini). */
fun wibDayMillis(nowMillis: Long, offsetDays: Int): Long =
    wibCalendar(nowMillis).also { it.add(Calendar.DAY_OF_MONTH, -offsetDays) }.timeInMillis

/** Pertengahan bulan WIB yang [offsetMonths] bulan sebelum bulan [nowMillis] (tanggal 15 aman dari bulan pendek). */
fun wibMonthMillis(nowMillis: Long, offsetMonths: Int): Long = wibCalendar(nowMillis).also {
    it.set(Calendar.DAY_OF_MONTH, MID_MONTH)
    it.add(Calendar.MONTH, -offsetMonths)
}.timeInMillis

/** Tanggal WIB berformat `yyyy-MM-dd` untuk parameter `date_from` dan `date_to`. */
fun wibDateParam(millis: Long): String {
    val c = wibCalendar(millis)
    val month = c.get(Calendar.MONTH) + 1
    return "%04d-%02d-%02d".format(Locale.US, c.get(Calendar.YEAR), month, c.get(Calendar.DAY_OF_MONTH))
}

/** Label tanggal lengkap, misal `Kamis, 24 Okt 2026`. */
fun fullDateLabel(millis: Long): String {
    val c = wibCalendar(millis)
    return "${DAY_NAMES[c.get(Calendar.DAY_OF_WEEK) - 1]}, ${c.get(Calendar.DAY_OF_MONTH)} " +
        "${MONTH_NAMES[c.get(Calendar.MONTH)]} ${c.get(Calendar.YEAR)}"
}

// ---------------------------------------------------------------- Ringkasan harian

/** Singkatan dua huruf untuk kotak ikon platform. */
private fun platformCode(platform: String): String = when (platform) {
    "gojek" -> "GR"
    "grab" -> "GB"
    "maxim" -> "MX"
    else -> "LN"
}

fun SummaryDto.toDaySummary(): DaySummary = DaySummary(
    gross = incomeGross,
    commission = commissionTotal,
    operational = expenseTotal,
    net = profit,
    orders = incomeCount,
    expenseCount = expenseCount,
    fuelCost = fuelCost,
    parkingCost = parkingCost,
    platforms = byPlatform.orEmpty().map {
        val key = it.platform ?: "lainnya"
        PlatformShare(
            code = platformCode(key),
            name = it.name ?: key.replaceFirstChar { c -> c.uppercase() },
            trips = it.trips,
            sharePct = it.sharePercent,
            net = it.net,
            gross = it.gross
        )
    }
)

// ---------------------------------------------------------------- Aplikasi ke server

/** Kode kategori atau platform untuk parameter `category` pada GET /transactions. */
val TagKind.filterCode: String
    get() = when (this) {
        TagKind.GORIDE -> "gojek"
        TagKind.GRAB -> "grab"
        TagKind.MAXIM -> "maxim"
        TagKind.BBM -> "bbm"
        TagKind.PARKIR -> "parkir"
        TagKind.MAKAN -> "makan"
        TagKind.LAINNYA -> "lainnya"
    }

/** Kode metode bayar API dari label di layar (misal "Dompet / Non-Tunai" menjadi `dompet`). */
fun methodCode(label: String): String {
    val key = label.lowercase()
    return when {
        "qris" in key -> "qris"
        "dompet" in key -> "dompet"
        "debit" in key -> "debit"
        else -> "tunai"
    }
}

private fun cleanTitle(value: String, fallback: String): String = value.trim().ifBlank { fallback }.take(MAX_TITLE)

private fun cleanNotes(value: String): String? = value.trim().takeIf { it.isNotEmpty() }?.take(MAX_NOTES)

/**
 * Isian form menjadi isi request. Saat [original] diubah tanpa mengganti jenis dan kategori, kode kategori
 * server (misal `paket_data` atau `tip`) dan komisinya dipertahankan.
 */
fun TransactionDraft.toInput(original: Transaction? = null): TransactionInput {
    val kept = original?.takeIf { it.isIncome == isIncome && it.tagKind == category && it.categoryCode.isNotBlank() }
    return TransactionInput(
        type = if (isIncome) "income" else "expense",
        category = kept?.categoryCode ?: if (isIncome) "order" else category.filterCode,
        platform = if (isIncome) category.filterCode else null,
        amount = amount,
        commissionPercent = if (isIncome) original?.commissionPercent ?: 0 else 0,
        paymentMethod = methodCode(method),
        title = cleanTitle(title, category.categoryLabel),
        notes = cleanNotes(note)
    )
}

fun expenseInput(amount: Long, category: ExpenseCategory, note: String): TransactionInput = TransactionInput(
    type = "expense",
    category = when (category) {
        ExpenseCategory.BBM -> "bbm"
        ExpenseCategory.PARKIR -> "parkir"
        ExpenseCategory.MAKAN -> "makan"
        ExpenseCategory.DATA -> "paket_data"
        ExpenseCategory.SERVIS -> "servis"
        ExpenseCategory.LAINNYA -> "lainnya"
    },
    platform = null,
    amount = amount,
    commissionPercent = 0,
    paymentMethod = "tunai",
    title = cleanTitle(note, category.label),
    notes = null
)

fun orderInput(
    platform: Platform,
    gross: Long,
    commissionPct: Int,
    route: String,
    method: String,
    note: String
): TransactionInput = TransactionInput(
    type = "income",
    category = "order",
    platform = platform.tagKind.filterCode,
    amount = gross,
    commissionPercent = commissionPct,
    paymentMethod = methodCode(method),
    title = cleanTitle(route, "Order ${platform.label}"),
    notes = cleanNotes(note)
)

fun fuelInput(fuelLabel: String, liters: Double, amount: Long, method: String, station: String): TransactionInput =
    TransactionInput(
        type = "expense",
        category = "bbm",
        platform = null,
        amount = amount,
        commissionPercent = 0,
        paymentMethod = methodCode(method),
        title = cleanTitle("$fuelLabel ${formatDecimal(liters, 2)}L ${station.ifBlank { "SPBU" }}", "BBM"),
        notes = null
    )
