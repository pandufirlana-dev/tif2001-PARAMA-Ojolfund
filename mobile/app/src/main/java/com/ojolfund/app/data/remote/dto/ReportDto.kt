package com.ojolfund.app.data.remote.dto

import com.google.gson.annotations.SerializedName

/** Isi `data` GET /reports (docs/api_specifications.md bagian 22). Semua nominal dalam rupiah. */
data class ReportDto(
    @SerializedName("income_gross") val incomeGross: Long,
    @SerializedName("expense_total") val expenseTotal: Long,
    val profit: Long,
    @SerializedName("date_from") val dateFrom: String,
    @SerializedName("date_to") val dateTo: String,
    @SerializedName("delta_amount") val deltaAmount: Long,
    @SerializedName("delta_percent") val deltaPercent: Int?,
    @SerializedName("work_seconds") val workSeconds: Long,
    @SerializedName("profit_per_hour") val profitPerHour: Long?,
    @SerializedName("distance_km") val distanceKm: Long?,
    @SerializedName("km_per_l") val kmPerLiter: Double?,
    @SerializedName("best_day") val bestDay: BestDayDto?,
    val bars: List<ReportBarDto>?
)

data class BestDayDto(val date: String, val profit: Long)

data class ReportBarDto(val label: String, val gross: Long, val net: Long)

data class ReportEnvelope(val data: ReportDto)
