package com.kuotix.app.core.network

import retrofit2.Response

fun Response<*>.apiErrorMessage(fallback: String): String {
    val raw = try { errorBody()?.string() } catch (_: Exception) { null }
    return when {
        raw?.contains("device_blocked") == true -> "Este dispositivo fue bloqueado. Inicia sesión con un dispositivo autorizado."
        raw?.contains("device_pending") == true -> "Este dispositivo está pendiente de aprobación."
        raw?.contains("forbidden") == true || code() == 403 -> "No tienes permisos para esta acción."
        code() == 401 -> "Sesión inválida. Inicia sesión nuevamente."
        !raw.isNullOrBlank() -> "$fallback (${code()})"
        else -> "$fallback (${code()})"
    }
}