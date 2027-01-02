package com.ojolfund.app.data

import androidx.compose.foundation.layout.size
import com.ojolfund.app.data.remote.dto.BillDto
import java.util.Calendar

/** Hari kerja per bulan yang dipakai untuk membagi target bulanan menjadi target harian (sama dengan desain). */
const val WORK_DAYS_PER_MONTH = 26

/** Target harian yang disarankan dari target bulanan. */
fun suggestedDailyTarget(monthly: Long): Long = monthly / WORK_DAYS_PER_MONTH

/** Sisa hari di bulan berjalan (WIB), termasuk hari ini; minimal 1 supaya pembagian aman. */
fun daysLeftInMonth(nowMillis: Long): Int {
    val c = wibCalendar(nowMillis)
    return c.getActualMaximum(Calendar.DAY_OF_MONTH) - c.get(Calendar.DAY_OF_MONTH) + 1
}

/** Perlu berapa per hari untuk menutup [remaining] di sisa bulan. */
fun neededPerDay(remaining: Long, nowMillis: Long): Long =
    if (remaining <= 0) 0 else remaining / daysLeftInMonth(nowMillis)

/**
 * Tanggal jatuh tempo berikutnya (`YYYY-MM-DD`) untuk "Setiap tgl [day]": bulan ini bila belum lewat,
 * kalau sudah lewat bulan depan. Tanggal 29-31 dipotong ke hari terakhir bulan itu.
 */
fun nextDueDate(day: Int, nowMillis: Long): String {
    val c = wibCalendar(nowMillis)
    if (day < c.get(Calendar.DAY_OF_MONTH)) {
        c.set(Calendar.DAY_OF_MONTH, 1)
        c.add(Calendar.MONTH, 1)
    }
    c.set(Calendar.DAY_OF_MONTH, day.coerceAtMost(c.getActualMaximum(Calendar.DAY_OF_MONTH)))
    return wibDateParam(c.timeInMillis)
}

/** Setoran otomatis dana darurat: [percent] persen dari pemasukan, dibulatkan; 0 bila tanpa pemasukan atau persen. */
fun autoSaveAmount(income: Long, percent: Int): Long =
    if (income <= 0 || percent <= 0) 0 else (income * percent + HALF_PERCENT) / PERCENT

private const val PERCENT = 100L
private const val HALF_PERCENT = 50L

/** Hari dalam bulan dari `due_date` server, atau null bila kosong. */
fun BillDto.dueDay(): Int? = dueDate?.takeIf { it.length >= DATE_LENGTH }?.substring(DAY_START)?.toIntOrNull()

private const val DATE_LENGTH = 10
private const val DAY_START = 8

val ENVELOPE_ICONS = listOf("bbm", "servis", "makan", "rumah", "pulsa", "lainnya")

private const val REMIND_HOUR = 8

/** Waktu (ms) pengingat tagihan: 08.00 WIB pada hari jatuh tempo dikurangi [remindDays]; null bila tanggal rusak. */
fun reminderTriggerMillis(dueDate: String, remindDays: Int): Long? {
    val parts = dueDate.take(DATE_LENGTH).split('-').mapNotNull(String::toIntOrNull)
    if (parts.size != 3) return null
    val c = wibCalendar(0L)
    c.clear()
    c.set(parts[0], parts[1] - 1, parts[2], REMIND_HOUR, 0, 0)
    c.add(Calendar.DAY_OF_MONTH, -remindDays)
    return c.timeInMillis
}
