package com.kuotix.app.data.repository

import android.os.Build
import com.kuotix.app.BuildConfig
import com.kuotix.app.core.network.AdminListDevicesArgs
import com.kuotix.app.core.network.AdminSetDeviceStatusArgs
import com.kuotix.app.core.network.RegisterDeviceRpcArgs
import com.kuotix.app.core.network.SupabaseAuthApi
import com.kuotix.app.core.network.SupabaseAuthRequest
import com.kuotix.app.core.network.SupabaseConfig
import com.kuotix.app.core.network.SupabaseRestApi
import com.kuotix.app.core.network.SupabaseUserMeta
import com.kuotix.app.core.network.apiErrorMessage
import com.kuotix.app.core.security.SessionStore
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
    private val authApi: SupabaseAuthApi,
    private val restApi: SupabaseRestApi,
    private val sessionStore: SessionStore
) {
    val blocked = sessionStore.blocked

    fun acknowledgeBlocked() = sessionStore.acknowledgeBlocked()

    fun hasSession(): Boolean = !sessionStore.getToken().isNullOrBlank() && sessionStore.getDeviceStatus() == "active" && !sessionStore.blocked.value
    fun getRole(): String = sessionStore.getRole() ?: "user"
    fun getUserName(): String = sessionStore.getUserName() ?: ""
    fun getUserEmail(): String = sessionStore.getUserEmail() ?: ""
    fun getUserId(): String = sessionStore.getUserId() ?: ""

    suspend fun login(email: String, password: String): AuthResult {
        if (!SupabaseConfig.isConfigured()) return AuthResult(false, message = "Configura SUPABASE_URL y SUPABASE_ANON_KEY en local.properties.")
        return try {
            val response = authApi.signIn(SupabaseAuthRequest(email = email.trim(), password = password))
            if (!response.isSuccessful) {
                return AuthResult(false, message = response.apiErrorMessage("No se pudo iniciar sesión"))
            }
            val body = response.body()
            val token = body?.accessToken ?: return AuthResult(false, message = body?.errorDescription ?: "No se recibió token de sesión.")
            val user = body.user ?: return AuthResult(false, message = "No se recibió el usuario.")
            sessionStore.setToken(token)
            sessionStore.setUserId(user.id)
            sessionStore.setUser(user.userMetadata?.name ?: email.substringBefore('@'), user.email ?: email)

            val profile = fetchProfile(user.id)
            sessionStore.setRole(profile?.role ?: "user")
            if (profile?.name?.isNotBlank() == true) sessionStore.setUser(profile.name, profile.email)

            registerDevice(user.id)
        } catch (e: Exception) {
            AuthResult(false, message = "No se pudo conectar a Supabase. Verifica tu conexión.")
        }
    }

    suspend fun register(name: String, email: String, password: String): AuthResult {
        if (!SupabaseConfig.isConfigured()) return AuthResult(false, message = "Configura SUPABASE_URL y SUPABASE_ANON_KEY en local.properties.")
        return try {
            val response = authApi.signUp(
                SupabaseAuthRequest(
                    email = email.trim(),
                    password = password,
                    data = SupabaseUserMeta(name = name.trim())
                )
            )
            if (!response.isSuccessful) {
                return AuthResult(false, message = response.apiErrorMessage("No se pudo registrar"))
            }
            val body = response.body()
            val token = body?.accessToken
            val user = body?.user
            if (token.isNullOrBlank() || user == null) {
                return AuthResult(
                    success = false,
                    message = "Cuenta creada. Revisa tu correo para confirmar y luego inicia sesión (o desactiva confirmación de correo en Supabase para desarrollo)."
                )
            }
            sessionStore.setToken(token)
            sessionStore.setUserId(user.id)
            sessionStore.setUser(name.trim(), user.email ?: email.trim())
            val profile = fetchProfile(user.id)
            sessionStore.setRole(profile?.role ?: "user")
            registerDevice(user.id)
        } catch (e: Exception) {
            AuthResult(false, message = "No se pudo conectar a Supabase. Verifica tu conexión.")
        }
    }

    private suspend fun fetchProfile(userId: String): com.kuotix.app.core.network.ProfileDto? {
        return try {
            val resp = restApi.getProfile(userIdEq = "eq.$userId")
            if (resp.isSuccessful) resp.body()?.firstOrNull() else null
        } catch (_: Exception) { null }
    }

    private suspend fun registerDevice(userId: String): AuthResult {
        return try {
            val resp = restApi.registerDevice(
                RegisterDeviceRpcArgs(
                    pDeviceUuid = sessionStore.getDeviceUuid(),
                    pName = Build.MODEL,
                    pModel = Build.MODEL,
                    pAndroidVersion = Build.VERSION.RELEASE,
                    pAppVersion = BuildConfig.VERSION_NAME
                )
            )
            if (!resp.isSuccessful) {
                val msg = resp.apiErrorMessage("No se pudo registrar el dispositivo")
                val raw = (try { resp.errorBody()?.string() } catch (_: Exception) { null }) ?: ""
                if (raw.contains("device_limit_reached", true)) {
                    sessionStore.clearSession()
                    return AuthResult(false, message = "Se alcanzó el límite de dispositivos para esta cuenta.")
                }
                if (raw.contains("device_belongs_to_other_user", true)) {
                    sessionStore.clearSession()
                    return AuthResult(false, message = "Este dispositivo está asociado a otra cuenta.")
                }
                sessionStore.clearSession()
                return AuthResult(false, message = msg)
            }
            val device = resp.body()
            val status = device?.status ?: "pending"
            sessionStore.setDeviceStatus(status)
            when (status) {
                "active" -> AuthResult(true)
                "blocked" -> {
                    sessionStore.markBlocked()
                    AuthResult(false, message = "Este dispositivo fue bloqueado. Contacta al dueño.", code = "device_blocked", blocked = true)
                }
                else -> {
                    // pending
                    sessionStore.setToken(null)
                    AuthResult(false, message = "Este dispositivo está pendiente de aprobación por el dueño.", code = "device_pending", pendingApproval = true)
                }
            }
        } catch (e: Exception) {
            sessionStore.clearSession()
            AuthResult(false, message = "No se pudo registrar el dispositivo: ${e.message ?: "error"}")
        }
    }

    suspend fun logout() {
        try { authApi.logout() } catch (_: Exception) {}
        sessionStore.clearSession()
    }
}
