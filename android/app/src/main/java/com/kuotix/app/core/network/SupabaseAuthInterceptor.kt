package com.kuotix.app.core.network

import com.kuotix.app.core.security.SessionStore
import kotlinx.serialization.json.Json
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import javax.inject.Inject

class SupabaseAuthInterceptor @Inject constructor(
    private val sessionStore: SessionStore,
    private val json: Json
) : Interceptor {

    private val refreshClient = OkHttpClient()
    private val refreshLock = Any()

    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        if (original.header("X-Kuotix-No-Auth") == "true") {
            return chain.proceed(original.newBuilder().removeHeader("X-Kuotix-No-Auth").build())
        }

        val failedToken = sessionStore.getToken()
        val builder = original.newBuilder()
            .addHeader("apikey", SupabaseConfig.anonKey)
            .addHeader("Accept", "application/json")
            .addHeader("X-Device-Uuid", sessionStore.getDeviceUuid())
            .addHeader(
                "Authorization",
                if (!failedToken.isNullOrBlank()) "Bearer $failedToken" else "Bearer ${SupabaseConfig.anonKey}"
            )

        val response = chain.proceed(builder.build())
        if (isBlocked(response)) sessionStore.markBlocked()
        if (response.code != 401 || original.header("X-Kuotix-No-Refresh") == "true") return response

        val refreshed = tryRefresh(failedToken)
        response.close()
        if (!refreshed) return response

        val retry = original.newBuilder()
            .addHeader("apikey", SupabaseConfig.anonKey)
            .addHeader("Accept", "application/json")
            .addHeader("X-Device-Uuid", sessionStore.getDeviceUuid())
            .addHeader("Authorization", "Bearer ${sessionStore.getToken()}")
            .removeHeader("X-Kuotix-No-Refresh")
            .build()
        val retryResponse = chain.proceed(retry)
        if (isBlocked(retryResponse)) sessionStore.markBlocked()
        return retryResponse
    }

    private fun isBlocked(response: Response): Boolean {
        if (response.code != 400 && response.code != 403) return false
        val body = runCatching { response.peekBody(64 * 1024).string() }.getOrDefault("")
        return body.contains("device_blocked", true) ||
            body.contains("device_blocked_or_inactive", true) ||
            body.contains("has_active_device", true)
    }

    private fun tryRefresh(failedToken: String?): Boolean = synchronized(refreshLock) {
        // Another concurrent request may have already obtained a newer access token.
        val current = sessionStore.getToken()
        if (current != null && current != failedToken) return true
        val refreshToken = sessionStore.getRefreshToken() ?: return false
        val request = Request.Builder()
            .url("${SupabaseConfig.authUrl}/token?grant_type=refresh_token")
            .header("apikey", SupabaseConfig.anonKey)
            .header("Content-Type", "application/json")
            .post("""{"refresh_token":"$refreshToken"}""".toRequestBody("application/json".toMediaType()))
            .build()
        try {
            refreshClient.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) {
                    if (resp.code == 400 || resp.code == 401 || resp.code == 403) sessionStore.clearSession()
                    return false
                }
                val body = json.decodeFromString<SupabaseAuthResponse>(resp.body?.string().orEmpty())
                val access = body.accessToken ?: return false
                sessionStore.setTokens(access, body.refreshToken ?: refreshToken)
                true
            }
        } catch (_: Exception) {
            false
        }
    }
}
