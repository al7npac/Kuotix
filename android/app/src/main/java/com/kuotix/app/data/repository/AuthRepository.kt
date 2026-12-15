package com.kuotix.app.data.repository

import android.os.Build
import com.kuotix.app.BuildConfig
import com.kuotix.app.core.network.AuthResponse
import com.kuotix.app.core.network.KuotixApi
import com.kuotix.app.core.network.LoginRequest
import com.kuotix.app.core.network.RegisterRequest
import com.kuotix.app.core.security.SessionStore
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import javax.inject.Inject
import javax.inject.Singleton

data class AuthResult(
    val success: Boolean,
    val message: String? = null,
    val code: String? = null,
    val pendingApproval: Boolean = false,
    val blocked: Boolean = false
)

@Singleton
class AuthRepository @Inject constructor(
    private val api: KuotixApi,
    private val sessionStore: SessionStore,
    private val json: Json
) {
    val blocked = sessionStore.blocked

    fun acknowledgeBlocked() = sessionStore.acknowledgeBlocked()

    fun hasSession(): Boolean = !sessionStore.getToken().isNullOrBlank() && sessionStore.getDeviceStatus() == "active" && !sessionStore.blocked.value
    fun getRole(): String = sessionStore.getRole() ?: "user"
    fun getUserName(): String = sessionStore.getUserName() ?: ""
    fun getUserEmail(): String = sessionStore.getUserEmail() ?: ""

    suspend fun login(email: String, password: String): AuthResult {
        return try {
            val response = api.login(
                LoginRequest(
                    email = email.trim(),
                    password = password,
                    deviceUuid = sessionStore.getDeviceUuid(),
                    deviceName = Build.MODEL,
                    deviceModel = Build.MODEL,
                    androidVersion = Build.VERSION.RELEASE,
                    appVersion = BuildConfig.VERSION_NAME
                )
            )
            handleAuthResponse(response.isSuccessful, response.code(), response.body(), response.errorBody()?.string())
        } catch (e: Exception) {
            AuthResult(false, message = "No se pudo conectar al servidor. Verifica tu conexión.")
        }
    }

    suspend fun register(name: String, email: String, password: String): AuthResult {
        return try {
            val response = api.register(
                RegisterRequest(
                    name = name.trim(),
                    email = email.trim(),
                    password = password,
                    passwordConfirmation = password,
                    deviceUuid = sessionStore.getDeviceUuid(),
                    deviceName = Build.MODEL,
                    deviceModel = Build.MODEL,
                    androidVersion = Build.VERSION.RELEASE,
                    appVersion = BuildConfig.VERSION_NAME
                )
            )
            handleAuthResponse(response.isSuccessful, response.code(), response.body(), response.errorBody()?.string())
        } catch (e: Exception) {
            AuthResult(false, message = "No se pudo conectar al servidor. Verifica tu conexión.")
        }
    }

    suspend fun logout() {
        try { api.logout() } catch (_: Exception) {}
        sessionStore.clearSession()
    }

    private fun handleAuthResponse(success: Boolean, httpCode: Int, body: AuthResponse?, errorRaw: String?): AuthResult {
        if (success && body?.token != null) {
            sessionStore.setToken(body.token)
            sessionStore.setRole(body.user?.role)
            sessionStore.setUser(body.user?.name, body.user?.email)
            sessionStore.setDeviceStatus(body.device?.status ?: "active")
            return AuthResult(true)
        }

        val err = parseError(errorRaw)
        val code = err?.code ?: body?.code
        val msg = when (code) {
            "device_pending" -> "Este dispositivo está pendiente de aprobación por el dueño."
            "device_blocked" -> "Este dispositivo fue bloqueado. Contacta al dueño."
            "validation_error" -> parseFieldErrors(errorRaw) ?: err?.message ?: "Datos inválidos."
            else -> err?.message ?: body?.message ?: "Error de autenticación ($httpCode)."
        }
        if (code == "device_blocked") sessionStore.markBlocked()
        if (code == "device_pending") sessionStore.setDeviceStatus("pending")
        return AuthResult(
            success = false,
            message = msg,
            code = code,
            pendingApproval = code == "device_pending",
            blocked = code == "device_blocked"
        )
    }

    private fun parseFieldErrors(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        return try {
            val root = json.parseToJsonElement(raw).jsonObject
            val errors = root["errors"]?.jsonObject ?: return null
            val first = errors.entries.firstOrNull() ?: return null
            val firstMsg = first.value.jsonArray.firstOrNull()?.jsonPrimitive?.content
            firstMsg
        } catch (_: Exception) {
            null
        }
    }

    private fun parseError(raw: String?): com.kuotix.app.core.network.ApiErrorResponse? {
        if (raw.isNullOrBlank()) return null
        return try { json.decodeFromString(com.kuotix.app.core.network.ApiErrorResponse.serializer(), raw) } catch (_: Exception) { null }
    }
}