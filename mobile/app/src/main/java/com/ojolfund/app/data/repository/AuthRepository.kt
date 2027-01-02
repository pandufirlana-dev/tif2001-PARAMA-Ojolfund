package com.ojolfund.app.data.repository

import com.google.gson.Gson
import com.google.gson.JsonParseException
import com.ojolfund.app.data.local.StoredProfile
import com.ojolfund.app.data.local.TokenStore
import com.ojolfund.app.data.remote.AuthApiService
import com.ojolfund.app.data.remote.dto.ChangePasswordRequest
import com.ojolfund.app.data.remote.dto.ErrorResponse
import com.ojolfund.app.data.remote.dto.LoginRequest
import com.ojolfund.app.data.remote.dto.LoginResponse
import com.ojolfund.app.data.remote.dto.MeResponse
import com.ojolfund.app.data.remote.dto.RegisterRequest
import com.ojolfund.app.data.remote.dto.RegisterResponse
import com.ojolfund.app.data.remote.dto.UpdateMeRequest
import com.ojolfund.app.data.remote.dto.UserDto
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.Response

/** Hasil pemanggilan API yang sudah dipetakan: sukses membawa data, gagal membawa pesan siap tampil. */
sealed class AuthResult<out T> {
    data class Success<T>(val data: T) : AuthResult<T>()

    data class Failure(val message: String, val code: Int? = null) : AuthResult<Nothing>()
}

class AuthRepository(
    private val api: AuthApiService,
    private val tokenStore: TokenStore,
    private val gson: Gson = Gson()
) {

    suspend fun login(email: String, password: String): AuthResult<LoginResponse> = safeCall {
        val response = api.login(LoginRequest(email = email.trim(), password = password))
        val body = response.body()
        if (response.isSuccessful && body != null) {
            tokenStore.saveToken(body.token)
            tokenStore.saveProfile(body.user.name.orEmpty(), body.user.email ?: email.trim())
            AuthResult.Success(body)
        } else {
            AuthResult.Failure(errorMessage(response), response.code())
        }
    }

    suspend fun register(name: String, email: String, password: String): AuthResult<RegisterResponse> = safeCall {
        val response = api.register(RegisterRequest(name = name.trim(), email = email.trim(), password = password))
        val body = response.body()
        if (response.isSuccessful && body != null) {
            AuthResult.Success(body)
        } else {
            AuthResult.Failure(errorMessage(response), response.code())
        }
    }

    val profile: Flow<StoredProfile?> get() = tokenStore.profileFlow

    /** Profil lengkap dari server (`GET /auth/me`); nama dan email juga disimpan untuk header layar. */
    suspend fun loadMe(): AuthResult<UserDto> = safeCall { saveUser(api.me()) }

    /** `PUT /auth/me`: ubah nama, nomor WhatsApp, dan area narik. */
    suspend fun updateMe(name: String, phone: String, area: String): AuthResult<UserDto> = safeCall {
        saveUser(api.updateMe(UpdateMeRequest(name.trim(), phone.trim(), area.trim())))
    }

    suspend fun changePassword(current: String, new: String): AuthResult<String> = safeCall {
        val response = api.changePassword(ChangePasswordRequest(current, new))
        val body = response.body()
        if (response.isSuccessful && body != null) {
            AuthResult.Success(body.message.orEmpty())
        } else {
            AuthResult.Failure(errorMessage(response), response.code())
        }
    }

    /** `POST /auth/me/avatar`: unggah foto profil (JPEG, maks. 2 MB); server menyimpan `avatar_url`. */
    suspend fun uploadAvatar(jpeg: ByteArray): AuthResult<UserDto> = safeCall {
        val body = jpeg.toRequestBody("image/jpeg".toMediaType())
        val part = MultipartBody.Part.createFormData("avatar", "avatar.jpg", body)
        saveUser(api.uploadAvatar(part))
    }

    private suspend fun saveUser(response: Response<MeResponse>): AuthResult<UserDto> {
        val user = response.body()?.user
        if (!response.isSuccessful || user == null) return AuthResult.Failure(errorMessage(response), response.code())
        tokenStore.saveProfile(user.name.orEmpty(), user.email.orEmpty())
        return AuthResult.Success(user)
    }

    /** Menghapus token sesi dari penyimpanan lokal. */
    suspend fun logout() = tokenStore.clear()

    private suspend fun <T> safeCall(block: suspend () -> AuthResult<T>): AuthResult<T> = try {
        block()
    } catch (_: IOException) {
        AuthResult.Failure(MSG_NETWORK)
    } catch (_: JsonParseException) {
        AuthResult.Failure(MSG_SERVER)
    }

    /** Pesan dari body galat backend (`{ "message": "..." }`), dengan cadangan berdasarkan kode HTTP. */
    private fun errorMessage(response: Response<*>): String {
        val fromServer = try {
            response.errorBody()?.string()?.let { gson.fromJson(it, ErrorResponse::class.java)?.message }
        } catch (_: JsonParseException) {
            null
        }
        return fromServer?.takeIf { it.isNotBlank() } ?: when (response.code()) {
            400 -> "Permintaan tidak valid"
            401 -> MSG_INVALID_CREDENTIALS
            409 -> "Email sudah terdaftar"
            else -> MSG_SERVER
        }
    }

    companion object {
        const val MSG_INVALID_CREDENTIALS = "Email atau kata sandi salah"
        const val MSG_NETWORK = "Tidak dapat terhubung ke server. Periksa koneksi internet kamu."
        const val MSG_SERVER = "Terjadi kesalahan di server. Coba lagi nanti."
    }
}
