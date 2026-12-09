package com.ojolfund.app.data.remote

import com.ojolfund.app.data.remote.dto.LoginRequest
import com.ojolfund.app.data.remote.dto.LoginResponse
import com.ojolfund.app.data.remote.dto.MeResponse
import com.ojolfund.app.data.remote.dto.RegisterRequest
import com.ojolfund.app.data.remote.dto.RegisterResponse
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST

/** Path endpoint autentikasi, dipakai bersama oleh [AuthApiService] dan [AuthInterceptor]. */
object AuthEndpoints {
    const val REGISTER = "auth/register"
    const val LOGIN = "auth/login"
    const val ME = "auth/me"
}

/**
 * Kontrak endpoint autentikasi (lihat docs/api_specifications.md).
 * Base URL: [com.ojolfund.app.BuildConfig.BASE_URL] (berakhir dengan `/`).
 */
interface AuthApiService {

    @POST(AuthEndpoints.REGISTER)
    suspend fun register(@Body body: RegisterRequest): Response<RegisterResponse>

    @POST(AuthEndpoints.LOGIN)
    suspend fun login(@Body body: LoginRequest): Response<LoginResponse>

    /** Butuh header `Authorization: Bearer <token>` (disematkan otomatis oleh [AuthInterceptor]). */
    @GET(AuthEndpoints.ME)
    suspend fun me(): Response<MeResponse>
}
