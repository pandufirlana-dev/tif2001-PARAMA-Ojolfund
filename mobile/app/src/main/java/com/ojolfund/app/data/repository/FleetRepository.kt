package com.ojolfund.app.data.repository

import com.ojolfund.app.data.remote.FleetApiService
import com.ojolfund.app.data.remote.dto.FinishShiftBody
import com.ojolfund.app.data.remote.dto.FuelLogBody
import com.ojolfund.app.data.remote.dto.FuelLogDto
import com.ojolfund.app.data.remote.dto.ItemEnvelope
import com.ojolfund.app.data.remote.dto.ListEnvelope
import com.ojolfund.app.data.remote.dto.ReminderBody
import com.ojolfund.app.data.remote.dto.ReminderDto
import com.ojolfund.app.data.remote.dto.ShiftBody
import com.ojolfund.app.data.remote.dto.ShiftDto
import com.ojolfund.app.data.remote.dto.VehicleBody
import com.ojolfund.app.data.remote.dto.VehicleDto
import retrofit2.Response

enum class ShiftAction { PAUSE, RESUME, FINISH }

/** Kendaraan, pengingat servis, catatan BBM, dan shift milik pengguna (docs/api_specifications.md bagian 15-18). */
interface FleetRepository {
    suspend fun vehicles(): ApiResult<List<VehicleDto>>

    /** [id] null membuat kendaraan baru, selain itu memperbarui (PUT mengganti semua kolom). */
    suspend fun saveVehicle(id: String?, body: VehicleBody): ApiResult<VehicleDto>

    suspend fun reminders(vehicleId: String): ApiResult<List<ReminderDto>>

    suspend fun addReminder(body: ReminderBody): ApiResult<ReminderDto>

    suspend fun deleteReminder(id: String): ApiResult<Unit>

    suspend fun fuelLogs(vehicleId: String, limit: Int): ApiResult<List<FuelLogDto>>

    suspend fun addFuelLog(body: FuelLogBody): ApiResult<FuelLogDto>

    suspend fun activeShift(): ApiResult<ShiftDto?>

    suspend fun shifts(limit: Int): ApiResult<List<ShiftDto>>

    suspend fun startShift(body: ShiftBody): ApiResult<ShiftDto>

    /** [endOdometerKm] hanya dipakai untuk [ShiftAction.FINISH]. */
    suspend fun shiftAction(id: String, action: ShiftAction, endOdometerKm: Long? = null): ApiResult<ShiftDto>
}

class RemoteFleetRepository(private val api: FleetApiService) : FleetRepository {

    override suspend fun vehicles() = listCall { api.vehicles() }

    override suspend fun saveVehicle(id: String?, body: VehicleBody) =
        itemCall { if (id == null) api.createVehicle(body) else api.updateVehicle(id, body) }

    override suspend fun reminders(vehicleId: String) = listCall { api.reminders(vehicleId) }

    override suspend fun addReminder(body: ReminderBody) = itemCall { api.createReminder(body) }

    override suspend fun deleteReminder(id: String) = unitCall { api.deleteReminder(id) }

    override suspend fun fuelLogs(vehicleId: String, limit: Int) = listCall { api.fuelLogs(vehicleId, limit) }

    override suspend fun addFuelLog(body: FuelLogBody) = itemCall { api.createFuelLog(body) }

    override suspend fun activeShift() = itemCall { api.activeShift() }

    override suspend fun shifts(limit: Int) = listCall { api.shifts(limit) }

    override suspend fun startShift(body: ShiftBody) = itemCall { api.startShift(body) }

    override suspend fun shiftAction(id: String, action: ShiftAction, endOdometerKm: Long?) = itemCall {
        when (action) {
            ShiftAction.PAUSE -> api.pauseShift(id)
            ShiftAction.RESUME -> api.resumeShift(id)
            ShiftAction.FINISH -> api.finishShift(id, FinishShiftBody(endOdometerKm))
        }
    }
}

internal suspend fun <T> listCall(call: suspend () -> Response<ListEnvelope<T>>): ApiResult<List<T>> = safeApiCall {
    val response = call()
    val body = response.body()
    if (response.isSuccessful && body != null) {
        ApiResult.Success(body.data)
    } else {
        ApiResult.Failure(errorMessageOf(response), response.code())
    }
}

internal suspend fun <T> itemCall(call: suspend () -> Response<ItemEnvelope<T>>): ApiResult<T> = safeApiCall {
    val response = call()
    val body = response.body()
    if (response.isSuccessful && body != null) {
        ApiResult.Success(body.data)
    } else {
        ApiResult.Failure(errorMessageOf(response), response.code())
    }
}
