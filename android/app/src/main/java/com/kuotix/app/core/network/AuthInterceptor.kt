package com.kuotix.app.core.network

import com.kuotix.app.core.security.SessionStore
import okhttp3.Interceptor
import okhttp3.Response
import javax.inject.Inject

class AuthInterceptor @Inject constructor(
    private val sessionStore: SessionStore
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        if (chain.request().header("X-Kuotix-No-Auth") == "true") {
            val publicRequest = chain.request().newBuilder()
                .removeHeader("X-Kuotix-No-Auth")
                .build()
            return chain.proceed(publicRequest)
        }

        val token = sessionStore.getToken()
        val builder = chain.request().newBuilder()
            .addHeader("Accept", "application/json")
            .addHeader("X-Device-Uuid", sessionStore.getDeviceUuid())
        if (!token.isNullOrBlank()) {
            builder.addHeader("Authorization", "Bearer $token")
        }
        val request = builder.build()
        val response = chain.proceed(request)
        if (response.code == 403 && response.peekBody(16 * 1024).string().contains("device_blocked")) {
            sessionStore.markBlocked()
        }
        return response
    }
}