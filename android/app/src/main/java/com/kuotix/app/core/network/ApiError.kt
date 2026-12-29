package com.kuotix.app.core.network

import retrofit2.Response

fun Response<*>.apiErrorMessage(fallback: String): String {
    val raw = try { errorBody()?.string() } catch (_: Exception) { null }
    val parsed = parseSupabaseError(raw)
    val msg = parsed?.bestMessage()

    return when {
        raw?.contains("device_belongs_to_other_user", true) == true -> "Este identificador de dispositivo pertenece a otra cuenta."
        raw?.contains("device_limit_reached", true) == true -> "Se alcanzó el límite de dispositivos."
        raw?.contains("device_blocked", true) == true || raw?.contains("has_active_device", true) == true -> "Este dispositivo fue bloqueado o no está activo. Contacta al dueño."
        raw?.contains("Invalid login credentials", true) == true -> "Correo o contraseña incorrectos."
        raw?.contains("User already registered", true) == true || raw?.contains("already registered", true) == true -> "Este correo ya está registrado."
        raw?.contains("Email not confirmed", true) == true -> "Debes confirmar tu correo antes de iniciar sesión."
        raw?.contains("partial_payment_not_supported", true) == true -> "Los pagos parciales aún no están soportados."
        raw?.contains("installment_already_paid", true) == true -> "La cuota ya fue pagada."
        raw?.contains("device_blocked_or_inactive", true) == true -> "Este dispositivo no está activo o fue bloqueado."
        code() == 401 -> "Sesión inválida. Inicia sesión nuevamente."
        code() == 403 -> msg ?: "No tienes permisos para esta acción."
        !msg.isNullOrBlank() -> msg
        !raw.isNullOrBlank() -> "$fallback (${code()})"
        else -> "$fallback (${code()})"
    }
}

private fun parseSupabaseError(raw: String?): ApiErrorResponse? {
    if (raw.isNullOrBlank()) return null
    return try {
        kotlinx.serialization.json.Json { ignoreUnknownKeys = true }.decodeFromString(ApiErrorResponse.serializer(), raw)
    } catch (_: Exception) {
        null
    }
}

