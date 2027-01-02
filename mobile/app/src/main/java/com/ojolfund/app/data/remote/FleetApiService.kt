package com.ojolfund.app.data.remote

import com.ojolfund.app.data.remote.dto.FinishShiftBody
import com.ojolfund.app.data.remote.dto.FuelLogBody
import com.ojolfund.app.data.remote.dto.FuelLogDto
import com.ojolfund.app.data.remote.dto.ItemEnvelope
import com.ojolfund.app.data.remote.dto.ListEnvelope
import com.ojolfund.app.data.remote.dto.MessageResponse
import com.ojolfund.app.data.remote.dto.ReminderBody
import com.ojolfund.app.data.remote.dto.ReminderDto
import com.ojolfund.app.data.remote.dto.ShiftBody
import com.ojolfund.app.data.remote.dto.ShiftDto
import com.ojolfund.app.data.remote.dto.VehicleBody
import com.ojolfund.app.data.remote.dto.VehicleDto
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

/** Kontrak kendaraan, pengingat servis, catatan BBM, dan shift (docs/api_specifications.md bagian 15 sampai 18). */
interface FleetApiService {
    @GET("vehicles")
    suspend fun vehicles(): Response<ListEnvelope<VehicleDto>>

    @POST("vehicles")
    suspend fun createVehicle(@Body body: VehicleBody): Response<ItemEnvelope<VehicleDto>>

    @PUT("vehicles/{id}")
    suspend fun updateVehicle(@Path("id") id: String, @Body body: VehicleBody): Response<ItemEnvelope<VehicleDto>>

    @GET("service-reminders")
    suspend fun reminders(@Query("vehicle_id") vehicleId: String): Response<ListEnvelope<ReminderDto>>

    @POST("service-reminders")
    suspend fun createReminder(@Body body: ReminderBody): Response<ItemEnvelope<ReminderDto>>

    @DELETE("service-reminders/{id}")
    suspend fun deleteReminder(@Path("id") id: String): Response<MessageResponse>

    @GET("fuel-logs")
    suspend fun fuelLogs(
        @Query("vehicle_id") vehicleId: String,
        @Query("limit") limit: Int
    ): Response<ListEnvelope<FuelLogDto>>

    @POST("fuel-logs")
    suspend fun createFuelLog(@Body body: FuelLogBody): Response<ItemEnvelope<FuelLogDto>>

    @GET("shifts/active")
    suspend fun activeShift(): Response<ItemEnvelope<ShiftDto?>>

    @GET("shifts")
    suspend fun shifts(@Query("limit") limit: Int): Response<ListEnvelope<ShiftDto>>

    @POST("shifts")
    suspend fun startShift(@Body body: ShiftBody): Response<ItemEnvelope<ShiftDto>>

    @POST("shifts/{id}/pause")
    suspend fun pauseShift(@Path("id") id: String): Response<ItemEnvelope<ShiftDto>>

    @POST("shifts/{id}/resume")
    suspend fun resumeShift(@Path("id") id: String): Response<ItemEnvelope<ShiftDto>>

    @POST("shifts/{id}/finish")
    suspend fun finishShift(@Path("id") id: String, @Body body: FinishShiftBody): Response<ItemEnvelope<ShiftDto>>
}
