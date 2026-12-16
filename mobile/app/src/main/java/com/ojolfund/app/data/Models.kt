package com.ojolfund.app.data

import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs

/** Jenis tag pada baris transaksi (menentukan warna badge & ikon). */
enum class TagKind { GORIDE, GRAB, MAXIM, BBM, PARKIR, MAKAN, LAINNYA }

data class Transaction(
    val id: String,
    val tag: String,
    val tagKind: TagKind,
    val time: String,
    val title: String,
    val subtitle: String,
    val amount: Long,
    val method: String,
    val group: String,
    /** Catatan asli dari server (subtitle dirakit dari catatan dan komisi, jadi tidak dipakai untuk mengubah data). */
    val notes: String = "",
    /** Kode kategori server (misal `paket_data`), dipertahankan saat transaksi diubah. */
    val categoryCode: String = "",
    val commissionPercent: Int = 0,
    val receiptUrl: String? = null
) {
    val isIncome: Boolean get() = amount >= 0
}

enum class ExpenseCategory(val label: String) {
    BBM("BBM Motor"),
    PARKIR("Parkir"),
    MAKAN("Makan & Es"),
    DATA("Paket Data"),
    SERVIS("Servis & Ban"),
    LAINNYA("Lainnya")
}

/** Format Rupiah ala Indonesia: Rp125.000, dengan tanda opsional (+/-). */
fun formatRupiah(value: Long, withSign: Boolean = false): String {
    val body = NumberFormat.getInstance(Locale("id", "ID")).format(abs(value))
    val sign = when {
        value < 0 -> "-"
        withSign -> "+"
        else -> ""
    }
    return "${sign}Rp$body"
}

/** Format nomor telepon 3-4-4 : "81287654321" -> "812 8765 4321". */
fun formatPhone(digits: String): String {
    val d = digits.take(12)
    val a = d.take(3)
    val b = d.drop(3).take(4)
    val c = d.drop(7)
    return listOf(a, b, c).filter { it.isNotEmpty() }.joinToString(" ")
}
