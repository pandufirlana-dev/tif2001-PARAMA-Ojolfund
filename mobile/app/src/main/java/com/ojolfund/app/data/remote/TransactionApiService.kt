package com.ojolfund.app.data.remote

import com.ojolfund.app.data.remote.dto.MessageResponse
import com.ojolfund.app.data.remote.dto.SummaryEnvelope
import com.ojolfund.app.data.remote.dto.TransactionListResponse
import com.ojolfund.app.data.remote.dto.TransactionRequest
import com.ojolfund.app.data.remote.dto.TransactionResponse
import okhttp3.MultipartBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * Kontrak endpoint transaksi (docs/api_specifications.md bagian 8 sampai 10).
 * Semua endpoint butuh header Authorization yang disematkan otomatis oleh [AuthInterceptor].
 * Parameter query bernilai null tidak dikirim oleh Retrofit.
 */
interface TransactionApiService {

    @GET("transactions")
    suspend fun list(
        @Query("search") search: String?,
        @Query("type") type: String?,
        @Query("category") category: String?,
        @Query("page") page: Int,
        @Query("limit") limit: Int,
        @Query("shift_id") shiftId: String? = null
    ): Response<TransactionListResponse>

    /**
     * Ringkasan keuangan per periode (zona WIB). Tanpa parameter: hari ini. Hanya [dateFrom]: satu hari itu.
     * Format tanggal `yyyy-MM-dd`. Rutenya didaftarkan server sebelum `/:id`.
     */
    @GET("transactions/summary")
    suspend fun summary(
        @Query("date_from") dateFrom: String? = null,
        @Query("date_to") dateTo: String? = null
    ): Response<SummaryEnvelope>

    @POST("transactions")
    suspend fun create(@Body body: TransactionRequest): Response<TransactionResponse>

    @PUT("transactions/{id}")
    suspend fun update(@Path("id") id: String, @Body body: TransactionRequest): Response<TransactionResponse>

    @DELETE("transactions/{id}")
    suspend fun delete(@Path("id") id: String): Response<MessageResponse>

    /** multipart/form-data dengan satu berkas pada field bernama `receipt`. */
    @Multipart
    @POST("transactions/{id}/receipt")
    suspend fun uploadReceipt(@Path("id") id: String, @Part receipt: MultipartBody.Part): Response<TransactionResponse>
}
