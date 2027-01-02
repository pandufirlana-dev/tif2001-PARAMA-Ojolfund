package com.ojolfund.app.data.remote

import com.ojolfund.app.data.remote.dto.ChangePasswordRequest
import com.ojolfund.app.data.remote.dto.LoginRequest
import com.ojolfund.app.data.remote.dto.LoginResponse
import com.ojolfund.app.data.remote.dto.MeResponse
import com.ojolfund.app.data.remote.dto.MessageResponse
import com.ojolfund.app.data.remote.dto.RegisterRequest
import com.ojolfund.app.data.remote.dto.RegisterResponse
import com.ojolfund.app.data.remote.dto.UpdateMeRequest
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT

/** Path endpoint autentikasi, dipakai bersama oleh [AuthApiService] dan [AuthInterceptor]. */
object AuthEndpoints {
    const val REGISTER = "auth/register"
    const val LOGIN = "auth/login"
    const val ME = "auth/me"
    const val PASSWORD = "auth/password"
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

    @PUT(AuthEndpoints.ME)
    suspend fun updateMe(@Body body: UpdateMeRequest): Response<MeResponse>

    /** Sandi lama salah dibalas 400 (bukan 401) agar tidak dianggap sesi habis. */
    @PUT(AuthEndpoints.PASSWORD)
    suspend fun changePassword(@Body body: ChangePasswordRequest): Response<MessageResponse>
}
