package com.ojolfund.app.data.remote

import com.ojolfund.app.data.remote.dto.BillBody
import com.ojolfund.app.data.remote.dto.BillDto
import com.ojolfund.app.data.remote.dto.EnvelopeBody
import com.ojolfund.app.data.remote.dto.EnvelopeDto
import com.ojolfund.app.data.remote.dto.ItemEnvelope
import com.ojolfund.app.data.remote.dto.ListEnvelope
import com.ojolfund.app.data.remote.dto.MessageResponse
import com.ojolfund.app.data.remote.dto.PlanBody
import com.ojolfund.app.data.remote.dto.PlanDto
import com.ojolfund.app.data.remote.dto.SavingBody
import com.ojolfund.app.data.remote.dto.SavingEntryDto
import com.ojolfund.app.data.remote.dto.SavingsDto
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path

/** Kontrak rencana, amplop, tagihan, dan dana darurat (docs/api_specifications.md bagian 19 sampai 21). */
interface PlanApiService {
    @GET("plan")
    suspend fun plan(): Response<ItemEnvelope<PlanDto>>

    @PUT("plan")
    suspend fun savePlan(@Body body: PlanBody): Response<ItemEnvelope<PlanDto>>

    @GET("envelopes")
    suspend fun envelopes(): Response<ListEnvelope<EnvelopeDto>>

    @POST("envelopes")
    suspend fun createEnvelope(@Body body: EnvelopeBody): Response<ItemEnvelope<EnvelopeDto>>

    @PUT("envelopes/{id}")
    suspend fun updateEnvelope(@Path("id") id: String, @Body body: EnvelopeBody): Response<ItemEnvelope<EnvelopeDto>>

    @DELETE("envelopes/{id}")
    suspend fun deleteEnvelope(@Path("id") id: String): Response<MessageResponse>

    @GET("bills")
    suspend fun bills(): Response<ListEnvelope<BillDto>>

    @POST("bills")
    suspend fun createBill(@Body body: BillBody): Response<ItemEnvelope<BillDto>>

    @PUT("bills/{id}")
    suspend fun updateBill(@Path("id") id: String, @Body body: BillBody): Response<ItemEnvelope<BillDto>>

    @DELETE("bills/{id}")
    suspend fun deleteBill(@Path("id") id: String): Response<MessageResponse>

    @GET("savings")
    suspend fun savings(): Response<ItemEnvelope<SavingsDto>>

    @POST("savings")
    suspend fun addSaving(@Body body: SavingBody): Response<ItemEnvelope<SavingEntryDto>>
}
