package com.kuotix.app.core.network

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ApiErrorResponse(
    val message: String? = null,
    val code: String? = null
)

@Serializable
data class AuthRequestDevice(
    @SerialName("device_uuid") val deviceUuid: String,
    @SerialName("device_name") val deviceName: String? = null,
    @SerialName("device_model") val deviceModel: String? = null,
    @SerialName("android_version") val androidVersion: String? = null,
    @SerialName("app_version") val appVersion: String? = null
)

@Serializable
data class RegisterRequest(
    val name: String,
    val email: String,
    val password: String,
    @SerialName("password_confirmation") val passwordConfirmation: String,
    @SerialName("device_uuid") val deviceUuid: String,
    @SerialName("device_name") val deviceName: String? = null,
    @SerialName("device_model") val deviceModel: String? = null,
    @SerialName("android_version") val androidVersion: String? = null,
    @SerialName("app_version") val appVersion: String? = null
)

@Serializable
data class LoginRequest(
    val email: String,
    val password: String,
    @SerialName("device_uuid") val deviceUuid: String,
    @SerialName("device_name") val deviceName: String? = null,
    @SerialName("device_model") val deviceModel: String? = null,
    @SerialName("android_version") val androidVersion: String? = null,
    @SerialName("app_version") val appVersion: String? = null
)

@Serializable
data class UserDto(
    val id: Long,
    val name: String,
    val email: String,
    val role: String
)

@Serializable
data class DeviceDto(
    val id: Long? = null,
    @SerialName("device_uuid") val deviceUuid: String? = null,
    val name: String? = null,
    val model: String? = null,
    @SerialName("android_version") val androidVersion: String? = null,
    @SerialName("app_version") val appVersion: String? = null,
    val status: String? = null,
    @SerialName("last_seen_at") val lastSeenAt: String? = null
)

@Serializable
data class AuthResponse(
    val token: String? = null,
    val user: UserDto? = null,
    val device: DeviceDto? = null,
    val message: String? = null,
    val code: String? = null
)

@Serializable
data class RateDto(
    val currency: String,
    val source: String,
    val name: String? = null,
    val buy: Double? = null,
    val sell: Double? = null,
    val average: Double,
    @SerialName("source_updated_at") val sourceUpdatedAt: String? = null,
    @SerialName("fetched_at") val fetchedAt: String? = null
)

@Serializable
data class RatesResponse(
    val rates: List<RateDto> = emptyList()
)