package com.ojolfund.app.data.remote.dto

import com.google.gson.annotations.SerializedName

/** Pembungkus respons daftar `{ data: [...] }` dan satu data `{ data: {...} }` dari backend. */
data class ListEnvelope<T>(val data: List<T>)

data class ItemEnvelope<T>(val data: T)

/** Kendaraan (docs/api_specifications.md bagian 15). Satu motor bertanda [isPrimary] dipakai otomatis. */
data class VehicleDto(
    val id: String,
    val name: String,
    val plate: String?,
    @SerializedName("odometer_km") val odometerKm: Long,
    @SerializedName("standard_km_per_l") val standardKmPerL: Double?,
    @SerializedName("manufacture_year") val manufactureYear: Int? = null,
    @SerializedName("main_fuel") val mainFuel: String? = null,
    @SerializedName("tank_capacity_l") val tankCapacityL: Double? = null,
    @SerializedName("is_primary") val isPrimary: Boolean = false
)

/** PUT mengganti semua kolom, jadi body selalu memuat semua field (lihat [VehicleDto.toBody]). */
data class VehicleBody(
    val name: String,
    val plate: String?,
    @SerializedName("odometer_km") val odometerKm: Long,
    @SerializedName("standard_km_per_l") val standardKmPerL: Double?,
    @SerializedName("manufacture_year") val manufactureYear: Int? = null,
    @SerializedName("main_fuel") val mainFuel: String? = null,
    @SerializedName("tank_capacity_l") val tankCapacityL: Double? = null,
    @SerializedName("is_primary") val isPrimary: Boolean = false
)

fun VehicleDto.toBody() = VehicleBody(
    name,
    plate,
    odometerKm,
    standardKmPerL,
    manufactureYear,
    mainFuel,
    tankCapacityL,
    isPrimary
)

/** Pengingat servis (bagian 16). */
data class ReminderDto(
    val id: String,
    val name: String,
    @SerializedName("interval_km") val intervalKm: Long?,
    @SerializedName("last_service_km") val lastServiceKm: Long?,
    @SerializedName("due_date") val dueDate: String?,
    val component: String? = null,
    @SerializedName("estimated_cost") val estimatedCost: Long? = null
)

data class ReminderBody(
    @SerializedName("vehicle_id") val vehicleId: String,
    val name: String,
    @SerializedName("interval_km") val intervalKm: Long?,
    @SerializedName("last_service_km") val lastServiceKm: Long?,
    @SerializedName("due_date") val dueDate: String?,
    val component: String? = null,
    @SerializedName("estimated_cost") val estimatedCost: Long? = null
)

/** Catatan BBM (bagian 17). */
data class FuelLogDto(
    val id: String,
    @SerializedName("fuel_type") val fuelType: String,
    @SerializedName("price_per_liter") val pricePerLiter: Long,
    val amount: Long,
    val liters: Double?,
    @SerializedName("odometer_km") val odometerKm: Long?,
    @SerializedName("filled_at") val filledAt: String?
)

data class FuelLogBody(
    @SerializedName("vehicle_id") val vehicleId: String,
    @SerializedName("fuel_type") val fuelType: String,
    @SerializedName("price_per_liter") val pricePerLiter: Long,
    val amount: Long,
    @SerializedName("odometer_km") val odometerKm: Long,
    val station: String?,
    @SerializedName("payment_method") val paymentMethod: String,
    @SerializedName("transaction_id") val transactionId: String? = null
)

/**
 * Shift (bagian 18). [durationSeconds] adalah durasi bersih tanpa jeda, dihitung server. Kolom total
 * ([incomeGross] dst.) hanya ada pada GET daftar dan detail; pada respons lain nilainya 0.
 */
data class ShiftDto(
    val id: String,
    @SerializedName("vehicle_id") val vehicleId: String?,
    @SerializedName("started_at") val startedAt: String,
    @SerializedName("ended_at") val endedAt: String?,
    @SerializedName("paused_at") val pausedAt: String?,
    @SerializedName("is_active") val isActive: Boolean,
    @SerializedName("duration_seconds") val durationSeconds: Long,
    @SerializedName("start_odometer_km") val startOdometerKm: Long? = null,
    @SerializedName("end_odometer_km") val endOdometerKm: Long? = null,
    @SerializedName("distance_km") val distanceKm: Long? = null,
    @SerializedName("active_platforms") val activePlatforms: List<String>? = null,
    @SerializedName("start_capital") val startCapital: Long = 0,
    @SerializedName("income_gross") val incomeGross: Long = 0,
    @SerializedName("commission_total") val commissionTotal: Long = 0,
    @SerializedName("income_net") val incomeNet: Long = 0,
    @SerializedName("expense_total") val expenseTotal: Long = 0,
    val profit: Long = 0,
    @SerializedName("order_count") val orderCount: Int = 0
)

/** Body opsional `POST /shifts/:id/finish`; tanpa odometer akhir shift tetap selesai. */
data class FinishShiftBody(@SerializedName("end_odometer_km") val endOdometerKm: Long? = null)

data class ShiftBody(
    @SerializedName("vehicle_id") val vehicleId: String?,
    @SerializedName("start_odometer_km") val startOdometerKm: Long? = null,
    @SerializedName("active_platforms") val activePlatforms: List<String>? = null,
    @SerializedName("start_capital") val startCapital: Long = 0
)
