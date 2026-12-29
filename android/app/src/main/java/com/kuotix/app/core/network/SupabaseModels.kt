package com.kuotix.app.core.network

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// ---------- Auth (GoTrue) ----------
@Serializable
data class SupabaseAuthRequest(
    val email: String,
    val password: String,
    val data: SupabaseUserMeta? = null
)

@Serializable
data class SupabaseRefreshRequest(
    @SerialName("refresh_token") val refreshToken: String
)

@Serializable
data class SupabaseUserMeta(
    val name: String? = null
)

@Serializable
data class SupabaseAuthResponse(
    @SerialName("access_token") val accessToken: String? = null,
    @SerialName("refresh_token") val refreshToken: String? = null,
    @SerialName("token_type") val tokenType: String? = null,
    @SerialName("expires_in") val expiresIn: Long? = null,
    val user: SupabaseUser? = null,
    @SerialName("error_description") val errorDescription: String? = null,
    val error: String? = null,
    val msg: String? = null
)

@Serializable
data class SupabaseUser(
    val id: String = "",
    val email: String? = null,
    @SerialName("user_metadata") val userMetadata: SupabaseUserMeta? = null
)

// ---------- DB rows ----------
@Serializable
data class DeviceRowDto(
    val id: Long? = null,
    @SerialName("user_id") val userId: String? = null,
    val uuid: String? = null,
    val name: String? = null,
    val model: String? = null,
    @SerialName("android_version") val androidVersion: String? = null,
    @SerialName("app_version") val appVersion: String? = null,
    val status: String = "pending",
    @SerialName("last_seen_at") val lastSeenAt: String? = null,
    @SerialName("blocked_reason") val blockedReason: String? = null
)

@Serializable
data class AppConfigRow(val key: String = "", val value: String? = null)

@Serializable
data class RegisterDeviceRpcArgs(
    @SerialName("p_device_uuid") val pDeviceUuid: String,
    @SerialName("p_name") val pName: String? = null,
    @SerialName("p_model") val pModel: String? = null,
    @SerialName("p_android_version") val pAndroidVersion: String? = null,
    @SerialName("p_app_version") val pAppVersion: String? = null
)

@Serializable
data class AdminListDevicesArgs(@SerialName("p_user_id") val pUserId: String)

@Serializable
data class AdminSetDeviceStatusArgs(
    @SerialName("p_device_uuid") val pDeviceUuid: String,
    @SerialName("p_status") val pStatus: String,
    @SerialName("p_reason") val pReason: String? = null
)
