package com.velocity.core.network

import com.velocity.core.network.di.ApiHost
import java.util.Locale
import javax.inject.Inject
import okhttp3.Interceptor
import okhttp3.Response

class TerritoryInterceptor @Inject constructor(
    @ApiHost private val apiHost: String,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        if (!request.url.host.equals(apiHost, ignoreCase = true)) {
            return chain.proceed(request)
        }

        val territory = Locale.getDefault().country.uppercase(Locale.ROOT)
        if (!TERRITORY_PATTERN.matches(territory)) {
            return chain.proceed(request)
        }

        return chain.proceed(
            request.newBuilder()
                .header(TERRITORY_HEADER, territory)
                .build(),
        )
    }

    private companion object {
        const val TERRITORY_HEADER = "x-velocity-territory"
        val TERRITORY_PATTERN = Regex("^[A-Z]{2}$")
    }
}
