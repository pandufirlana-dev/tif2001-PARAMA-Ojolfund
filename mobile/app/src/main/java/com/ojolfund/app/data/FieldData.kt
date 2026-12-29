package com.ojolfund.app.data

/** Platform mitra untuk pencatatan order beserta komisi bawaannya. */
enum class Platform(val label: String, val commissionPct: Int, val tagKind: TagKind) {
    GORIDE("GoRide", 20, TagKind.GORIDE),
    GRAB("GrabBike", 20, TagKind.GRAB),
    MAXIM("Maxim", 15, TagKind.MAXIM),
    LAINNYA("Lainnya", 10, TagKind.LAINNYA)
}

/** Pilihan komisi aplikasi pada layar Tambah Order. */
data class CommissionOption(val pct: Int, val title: String, val subtitle: String)

val commissionOptions: List<CommissionOption> = listOf(
    CommissionOption(20, "20%", "GoRide / GrabBike"),
    CommissionOption(15, "15%", "Maxim Motor"),
    CommissionOption(10, "10%", "Promo / Kurir"),
    CommissionOption(0, "0% (Bebas)", "Langganan / Tip")
)

/** Jenis BBM dengan harga per liter. [pricePerLiter] = 0 berarti harga diisi sendiri. */
enum class FuelType(val label: String, val ron: String, val pricePerLiter: Long) {
    PERTALITE("Pertalite", "RON 90", 10_000),
    PERTAMAX("Pertamax", "RON 92", 12_950),
    SHELL_SUPER("Shell Super", "RON 92 Swasta", 13_250),
    LAINNYA("Lainnya", "BP / Vivo / Solar", 0)
}

object VehicleData {
    const val NAME = "Honda Vario 160 CBS"
    const val PLATE = "B 4821 TGB"
    const val LAST_ODOMETER = 24_850L
    const val LAST_FILL = "24 Okt • Pertalite"
    const val STANDARD_KM_PER_LITER = 42.0
}

// ------------------------------------------------------------------ Ringkasan & laporan

data class ReportBar(val label: String, val gross: Long, val net: Long)

data class PeriodReport(
    val rangeLabel: String,
    val net: Long,
    val deltaLabel: String,
    val statusLabel: String,
    val onBidLabel: String,
    val perHourLabel: String,
    val distanceKm: Int,
    val efficiencyLabel: String,
    val bars: List<ReportBar>,
    val recordLabel: String,
    val recordTag: String,
    val isEmpty: Boolean = false
)

object ReportData {
    const val DEPRECIATION_PER_KM = 120L
}

// ------------------------------------------------------------------ Target & cicilan

data class Envelope(val title: String, val amount: Long, val subtitle: String, val status: String)

data class Bill(val name: String, val dueLabel: String, val amount: Long, val statusLabel: String)
