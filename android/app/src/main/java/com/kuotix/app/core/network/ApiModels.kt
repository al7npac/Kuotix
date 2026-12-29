package com.kuotix.app.core.network

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ApiErrorResponse(
    val message: String? = null,
    val code: String? = null,
    val error: String? = null,
    @SerialName("error_description") val errorDescription: String? = null,
    val msg: String? = null,
    val details: String? = null,
    val hint: String? = null
) {
    fun bestMessage(): String? = message ?: errorDescription ?: msg ?: error ?: details
}

@Serializable
data class DeviceDto(
    val id: Long? = null,
    val uuid: String? = null,
    @SerialName("device_uuid") val deviceUuid: String? = null,
    @SerialName("user_id") val userId: String? = null,
    val name: String? = null,
    val model: String? = null,
    @SerialName("android_version") val androidVersion: String? = null,
    @SerialName("app_version") val appVersion: String? = null,
    val status: String = "pending",
    @SerialName("last_seen_at") val lastSeenAt: String? = null,
    @SerialName("blocked_reason") val blockedReason: String? = null
)

@Serializable
data class AdminUserDto(
    val id: String,
    val name: String = "",
    val email: String = "",
    val role: String = "user"
)

@Serializable
data class AppVersionDto(
    @SerialName("latest_version_name") val latestVersionName: String,
    @SerialName("latest_version_code") val latestVersionCode: Int,
    @SerialName("min_version_code") val minVersionCode: Int,
    @SerialName("release_url") val releaseUrl: String? = null,
    @SerialName("apk_url") val apkUrl: String? = null,
    @SerialName("apk_sha256") val apkSha256: String? = null,
    val notes: String? = null
)

@Serializable
data class AuthResponse(
    val token: String? = null,
    val user: AdminUserDto? = null,
    val device: DeviceDto? = null,
    val message: String? = null,
    val code: String? = null
)
