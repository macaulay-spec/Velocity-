package com.velocity.core.network

import java.util.concurrent.TimeUnit
import okhttp3.Call
import okhttp3.Connection
import okhttp3.Interceptor
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AuthInterceptorTest {
    @Test
    fun `adds key only to configured API host`() {
        val interceptor = AuthInterceptor("development-key", "api.zstlab.cyou")
        val chain = CapturingChain(Request.Builder().url("https://api.zstlab.cyou/api/search").build())

        interceptor.intercept(chain)

        assertEquals("development-key", chain.proceededRequest?.header("x-api-key"))
    }

    @Test
    fun `allows credential-free release client without adding an empty header`() {
        val interceptor = AuthInterceptor("", "api.zstlab.cyou")
        val chain = CapturingChain(Request.Builder().url("https://api.zstlab.cyou/api/search").build())

        interceptor.intercept(chain)

        assertNull(chain.proceededRequest?.header("x-api-key"))
    }

    @Test
    fun `does not leak key to another host`() {
        val interceptor = AuthInterceptor("development-key", "api.zstlab.cyou")
        val chain = CapturingChain(Request.Builder().url("https://cdn.example/video.mp4").build())

        interceptor.intercept(chain)

        assertNull(chain.proceededRequest?.header("x-api-key"))
    }
}

private class CapturingChain(
    private val initialRequest: Request,
) : Interceptor.Chain {
    var proceededRequest: Request? = null

    override fun request(): Request = initialRequest
    override fun proceed(request: Request): Response {
        proceededRequest = request
        return Response.Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(200)
            .message("OK")
            .body("{}".toResponseBody())
            .build()
    }

    override fun connection(): Connection? = null
    override fun call(): Call = error("Not required")
    override fun connectTimeoutMillis(): Int = 10_000
    override fun withConnectTimeout(timeout: Int, unit: TimeUnit): Interceptor.Chain = this
    override fun readTimeoutMillis(): Int = 10_000
    override fun withReadTimeout(timeout: Int, unit: TimeUnit): Interceptor.Chain = this
    override fun writeTimeoutMillis(): Int = 10_000
    override fun withWriteTimeout(timeout: Int, unit: TimeUnit): Interceptor.Chain = this
}
