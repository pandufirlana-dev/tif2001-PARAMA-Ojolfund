package com.ojolfund.app.data.repository

import com.google.gson.Gson
import com.google.gson.JsonParseException
import com.ojolfund.app.data.remote.dto.ErrorResponse
import java.io.IOException
import retrofit2.Response

/** Jalankan panggilan API: galat jaringan atau body tak terbaca menjadi [ApiResult.Failure] berpesan siap tampil. */
internal suspend fun <T> safeApiCall(block: suspend () -> ApiResult<T>): ApiResult<T> = try {
    block()
} catch (_: IOException) {
    ApiResult.Failure(AuthRepository.MSG_NETWORK)
} catch (_: JsonParseException) {
    ApiResult.Failure(AuthRepository.MSG_SERVER)
}

/** Pesan dari body galat backend (`{ "message": "..." }`), dengan cadangan berdasarkan kode HTTP. */
internal fun errorMessageOf(response: Response<*>, gson: Gson = Gson()): String {
    val fromServer = try {
        response.errorBody()?.string()?.let { gson.fromJson(it, ErrorResponse::class.java)?.message }
    } catch (_: JsonParseException) {
        null
    }
    return fromServer?.takeIf { it.isNotBlank() } ?: when (response.code()) {
        400 -> "Permintaan tidak valid"
        401 -> "Sesi berakhir. Silakan masuk lagi."
        404 -> "Data tidak ditemukan"
        else -> AuthRepository.MSG_SERVER
    }
}
