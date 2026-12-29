package com.kuotix.app.core.network

import com.kuotix.app.core.security.SessionStore
import okhttp3.Interceptor
import okhttp3.Response
import javax.inject.Inject

class SupabaseAuthInterceptor @Inject constructor(
    private val sessionStore: SessionStore
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        if (original.header("X-Kuotix-No-Auth") == "true") {
            return chain.proceed(original.newBuilder().removeHeader("X-Kuotix-No-Auth").build())
        }

        val builder = original.newBuilder()
            .addHeader("apikey", SupabaseConfig.anonKey)
            .addHeader("Accept", "application/json")
            .addHeader("X-Device-Uuid", sessionStore.getDeviceUuid())

        val token = sessionStore.getToken()
        if (!token.isNullOrBlank()) {
            builder.addHeader("Authorization", "Bearer $token")
        } else {
            builder.addHeader("Authorization", "Bearer ${SupabaseConfig.anonKey}")
        }

        val response = chain.proceed(builder.build())
        val body = response.peekBody(64 * 1024).string()
        if (response.code == 401) {
            // keep session clear for expired token; UI handles re-login
        }
        val blockedBody = body.contains("device_blocked", true) ||
            body.contains("device_blocked_or_inactive", true) ||
            body.contains("has_active_device", true)
        if ((response.code == 403 || response.code == 400) && blockedBody) {
            sessionStore.markBlocked()
        }
        return response
    }
}
