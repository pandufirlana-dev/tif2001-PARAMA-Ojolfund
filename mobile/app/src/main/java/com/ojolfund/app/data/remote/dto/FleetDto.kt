package com.ojolfund.app.data.remote.dto

import com.google.gson.annotations.SerializedName

/** Pembungkus respons daftar `{ data: [...] }` dan satu data `{ data: {...} }` dari backend. */
data class ListEnvelope<T>(val data: List<T>)

data class ItemEnvelope<T>(val data: T)

/** Kendaraan (docs/api_specifications.md bagian 15). */
data class VehicleDto(
    val id: String,
    val name: String,
    val plate: String?,
    @SerializedName("odometer_km") val odometerKm: Long,
    @SerializedName("standard_km_per_l") val standardKmPerL: Double?
)

data class VehicleBody(
    val name: String,
    val plate: String?,
    @SerializedName("odometer_km") val odometerKm: Long,
    @SerializedName("standard_km_per_l") val standardKmPerL: Double?
)

/** Pengingat servis (bagian 16). */
data class ReminderDto(
    val id: String,
    val name: String,
    @SerializedName("interval_km") val intervalKm: Long?,
    @SerializedName("last_service_km") val lastServiceKm: Long?,
    @SerializedName("due_date") val dueDate: String?
)

data class ReminderBody(
    @SerializedName("vehicle_id") val vehicleId: String,
    val name: String,
    @SerializedName("interval_km") val intervalKm: Long?,
    @SerializedName("last_service_km") val lastServiceKm: Long?,
    @SerializedName("due_date") val dueDate: String?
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
    @SerializedName("payment_method") val paymentMethod: String
)

/** Shift (bagian 18). [durationSeconds] adalah durasi bersih tanpa jeda, dihitung server. */
data class ShiftDto(
    val id: String,
    @SerializedName("vehicle_id") val vehicleId: String?,
    @SerializedName("started_at") val startedAt: String,
    @SerializedName("ended_at") val endedAt: String?,
    @SerializedName("paused_at") val pausedAt: String?,
    @SerializedName("is_active") val isActive: Boolean,
    @SerializedName("duration_seconds") val durationSeconds: Long
)

data class ShiftBody(@SerializedName("vehicle_id") val vehicleId: String?)
