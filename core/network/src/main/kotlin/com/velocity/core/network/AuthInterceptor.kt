package com.velocity.core.network

import com.velocity.core.network.di.ApiHost
import com.velocity.core.network.di.ApiKey
import javax.inject.Inject
import okhttp3.Interceptor
import okhttp3.Response

class AuthInterceptor @Inject constructor(
    @ApiKey private val apiKey: String,
    @ApiHost private val apiHost: String,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()

        // Never forward the upstream credential to a redirected or unrelated host.
        if (
            apiKey.isBlank() ||
            !request.url.host.equals(apiHost, ignoreCase = true)
        ) {
            return chain.proceed(request)
        }

        val authenticatedRequest = request.newBuilder()
            .header(API_KEY_HEADER, apiKey)
            .build()

        return chain.proceed(authenticatedRequest)
    }

    private companion object {
        const val API_KEY_HEADER = "x-api-key"
    }
}
