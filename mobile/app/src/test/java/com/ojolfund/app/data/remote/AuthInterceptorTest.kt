package com.ojolfund.app.data.remote

import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import okhttp3.Interceptor
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AuthInterceptorTest {

    private val url = "http://localhost/api/v1/auth/me"

    @Test
    fun addsBearerHeaderWhenTokenAvailable() {
        val sent = interceptWith(token = "abc.def.ghi", request = Request.Builder().url(url).build())

        assertEquals("Bearer abc.def.ghi", sent.header("Authorization"))
    }

    @Test
    fun skipsHeaderWhenTokenNull() {
        val sent = interceptWith(token = null, request = Request.Builder().url(url).build())

        assertNull(sent.header("Authorization"))
    }

    @Test
    fun skipsHeaderWhenTokenBlank() {
        val sent = interceptWith(token = "  ", request = Request.Builder().url(url).build())

        assertNull(sent.header("Authorization"))
    }

    @Test
    fun keepsExistingAuthorizationHeader() {
        val request = Request.Builder().url(url).header("Authorization", "Bearer manual").build()

        val sent = interceptWith(token = "other", request = request)

        assertEquals("Bearer manual", sent.header("Authorization"))
    }

    @Test
    fun callsSessionExpiredWhenTokenRequestGets401() {
        var expired = 0

        interceptWith(token = "abc", request = Request.Builder().url(url).build(), code = 401) { expired++ }

        assertEquals(1, expired)
    }

    @Test
    fun ignores401OnLoginRequest() {
        var expired = 0
        val login = Request.Builder().url("http://localhost/api/v1/auth/login").build()

        interceptWith(token = "stale", request = login, code = 401) { expired++ }

        assertEquals(0, expired)
    }

    @Test
    fun doesNotCallSessionExpiredOnSuccess() {
        var expired = 0

        interceptWith(token = "abc", request = Request.Builder().url(url).build(), code = 200) { expired++ }

        assertEquals(0, expired)
    }

    private fun interceptWith(token: String?, request: Request, code: Int = 200, onExpired: () -> Unit = {}): Request {
        val captured = slot<Request>()
        val chain = mockk<Interceptor.Chain>()
        every { chain.request() } returns request
        every { chain.proceed(capture(captured)) } answers {
            Response.Builder()
                .request(captured.captured)
                .protocol(Protocol.HTTP_1_1)
                .code(code)
                .message(if (code == 200) "OK" else "Unauthorized")
                .build()
        }

        AuthInterceptor({ token }, onExpired).intercept(chain)
        return captured.captured
    }
}
