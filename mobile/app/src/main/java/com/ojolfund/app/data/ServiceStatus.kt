package com.ojolfund.app.data

import com.ojolfund.app.data.remote.dto.ReminderDto

enum class ServiceLevel { OVERDUE, SOON, OK, UNKNOWN }

data class ServiceStatus(val level: ServiceLevel, val detail: String)

private const val SOON_KM = 500L
private const val SOON_DAYS = 7L
private const val MILLIS_PER_DAY = 86_400_000L

/**
 * Status satu pengingat servis. Dua sumbernya (jarak: servis terakhir + interval vs odometer; tanggal: jatuh tempo vs
 * [today] `yyyy-MM-dd`) dinilai bersama, yang paling mendesak menang.
 */
fun serviceStatus(reminder: ReminderDto, odometerKm: Long, today: String): ServiceStatus {
    val last = reminder.lastServiceKm
    val interval = reminder.intervalKm
    val kmLeft = if (last != null && interval != null) last + interval - odometerKm else null
    val daysLeft = reminder.dueDate?.let { daysBetween(today, it) }

    val level = when {
        kmLeft == null && daysLeft == null -> ServiceLevel.UNKNOWN
        (kmLeft != null && kmLeft < 0) || (daysLeft != null && daysLeft < 0) -> ServiceLevel.OVERDUE
        (kmLeft != null && kmLeft <= SOON_KM) || (daysLeft != null && daysLeft <= SOON_DAYS) -> ServiceLevel.SOON
        else -> ServiceLevel.OK
    }
    val parts = listOfNotNull(
        kmLeft?.let { if (it < 0) "Lewat ${formatNumber(-it)} km" else "Sisa ${formatNumber(it)} km" },
        daysLeft?.let {
            if (it < 0) {
                "Lewat ${-it} hari"
            } else if (it == 0L) {
                "Jatuh tempo hari ini"
            } else {
                "$it hari lagi"
            }
        }
    )
    return ServiceStatus(level, parts.joinToString(" • ").ifEmpty { "Belum ada jadwal" })
}

/** Selisih hari kalender [to] dikurangi [from] (`yyyy-MM-dd`); null bila salah satunya tidak valid. */
private fun daysBetween(from: String, to: String): Long? {
    val a = parseIsoMillis("${from}T00:00:00") ?: return null
    val b = parseIsoMillis("${to}T00:00:00") ?: return null
    return (b - a) / MILLIS_PER_DAY
}

/** Seberapa jauh interval terpakai (0..1) untuk batang progres; pengingat tanpa interval jarak dianggap baru dibuat. */
fun serviceProgress(reminder: ReminderDto, odometerKm: Long): Float {
    val last = reminder.lastServiceKm
    val interval = reminder.intervalKm
    if (last == null || interval == null || interval <= 0) return 0f
    return ((odometerKm - last).toFloat() / interval).coerceIn(0f, 1f)
}

/** Keterangan batas di sisi kanan kartu: `Batas: 25.000 km` atau tanggal jatuh tempo. */
fun serviceLimitLabel(reminder: ReminderDto): String {
    val last = reminder.lastServiceKm
    val interval = reminder.intervalKm
    return when {
        last != null && interval != null -> "Batas: ${formatNumber(last + interval)} km"
        reminder.dueDate != null -> "Jatuh tempo: ${reminder.dueDate}"
        else -> "Tanpa batas"
    }
}
