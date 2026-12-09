package com.ojolfund.app.data.remote

import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response

/**
 * Menyematkan header `Authorization: Bearer <token>` pada setiap request
 * jika token tersedia dan request belum membawa header Authorization sendiri.
 *
 * Jika server membalas 401 untuk request yang membawa token milik sesi (bukan login atau register),
 * token dianggap kedaluwarsa dan [onSessionExpired] dipanggil agar sesi dibersihkan.
 *
 * [tokenProvider] dan [onSessionExpired] dipisah sebagai lambda agar mudah diuji tanpa Android/DataStore.
 */
class AuthInterceptor(private val tokenProvider: () -> String?, private val onSessionExpired: () -> Unit = {}) :
    Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val token = tokenProvider()

        if (token.isNullOrBlank() || original.header(HEADER_AUTHORIZATION) != null) {
            return chain.proceed(original)
        }

        val authorized = original.newBuilder()
            .header(HEADER_AUTHORIZATION, "$BEARER_PREFIX$token")
            .build()
        val response = chain.proceed(authorized)
        if (response.code == HTTP_UNAUTHORIZED && !original.isCredentialRequest()) {
            onSessionExpired()
        }
        return response
    }

    // Login dan register membalas 401 untuk kredensial salah, bukan untuk sesi kedaluwarsa.
    private fun Request.isCredentialRequest(): Boolean {
        val path = url.encodedPath
        return path.endsWith("/${AuthEndpoints.LOGIN}") || path.endsWith("/${AuthEndpoints.REGISTER}")
    }

    companion object {
        const val HEADER_AUTHORIZATION = "Authorization"
        const val BEARER_PREFIX = "Bearer "
        private const val HTTP_UNAUTHORIZED = 401
    }
}
