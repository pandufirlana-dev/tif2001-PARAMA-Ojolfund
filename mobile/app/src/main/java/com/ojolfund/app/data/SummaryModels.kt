package com.ojolfund.app.data

/** Satu baris kontribusi platform pada ringkasan: [code] adalah singkatan dua huruf untuk kotak ikon. */
data class PlatformShare(
    val code: String,
    val name: String,
    val trips: Int,
    val sharePct: Double,
    val net: Long,
    val gross: Long
)

/**
 * Ringkasan keuangan satu hari dari GET /transactions/summary. Hanya berisi angka yang dihitung server;
 * data shift, durasi on-bid, dan jarak tempuh belum punya tabel di backend sehingga tidak ada di sini.
 */
data class DaySummary(
    val gross: Long,
    val commission: Long,
    val operational: Long,
    val net: Long,
    val orders: Int,
    val expenseCount: Int,
    val fuelCost: Long,
    val parkingCost: Long,
    val platforms: List<PlatformShare>
) {
    val avgNetPerTrip: Long get() = if (orders == 0) 0 else net / orders
    val commissionPct: Double get() = if (gross == 0L) 0.0 else commission * 100.0 / gross

    /** Pengeluaran selain BBM dan parkir (makan, lainnya). */
    val otherCost: Long get() = (operational - fuelCost - parkingCost).coerceAtLeast(0)

    val isEmpty: Boolean get() = orders == 0 && expenseCount == 0
}
