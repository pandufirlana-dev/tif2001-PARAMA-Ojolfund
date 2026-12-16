package com.ojolfund.app.data.remote.dto

import com.google.gson.annotations.SerializedName

/** Isi `data` GET /transactions/summary (docs/api_specifications.md bagian 12). Semua nominal dalam rupiah. */
data class SummaryDto(
    @SerializedName("income_gross") val incomeGross: Long,
    @SerializedName("commission_total") val commissionTotal: Long,
    @SerializedName("expense_total") val expenseTotal: Long,
    val profit: Long,
    @SerializedName("income_count") val incomeCount: Int,
    @SerializedName("expense_count") val expenseCount: Int,
    @SerializedName("fuel_cost") val fuelCost: Long,
    @SerializedName("parking_cost") val parkingCost: Long,
    @SerializedName("by_platform") val byPlatform: List<PlatformSummaryDto>?
)

data class PlatformSummaryDto(
    val platform: String?,
    val name: String?,
    val trips: Int,
    val gross: Long,
    val net: Long,
    @SerializedName("share_percent") val sharePercent: Double
)

data class SummaryEnvelope(val data: SummaryDto)
