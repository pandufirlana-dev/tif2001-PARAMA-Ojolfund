package com.ojolfund.app.data.remote

import com.ojolfund.app.data.remote.dto.ReportEnvelope
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Query

/** Kontrak GET /reports (docs/api_specifications.md bagian 22); Authorization disematkan [AuthInterceptor]. */
interface ReportApiService {

    /** [period] `weekly` atau `monthly`; [date] `yyyy-MM-dd` (hari WIB) di dalam pekan atau bulan yang dimuat. */
    @GET("reports")
    suspend fun report(@Query("period") period: String, @Query("date") date: String): Response<ReportEnvelope>
}
