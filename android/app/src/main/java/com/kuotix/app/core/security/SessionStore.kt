package com.kuotix.app.core.security

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SessionStore @Inject constructor(
    @ApplicationContext context: Context
) {
    private val _blocked = MutableStateFlow(false)
    val blocked: StateFlow<Boolean> = _blocked.asStateFlow()

    private val prefs: SharedPreferences by lazy {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            context,
            "kuotix_secure_prefs",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    init {
        _blocked.value = prefs.getBoolean(KEY_DEVICE_BLOCKED, false)
    }

    fun getToken(): String? = prefs.getString(KEY_TOKEN, null)
    fun getRefreshToken(): String? = prefs.getString(KEY_REFRESH_TOKEN, null)

    fun setTokens(access: String?, refresh: String?) {
        prefs.edit()
            .putString(KEY_TOKEN, access)
            .putString(KEY_REFRESH_TOKEN, refresh)
            .apply()
    }

    fun getUserId(): String? = prefs.getString(KEY_USER_ID, null)
    fun setUserId(value: String?) { prefs.edit().putString(KEY_USER_ID, value).apply() }
    fun getRole(): String? = prefs.getString(KEY_ROLE, null)
    fun setRole(value: String?) { prefs.edit().putString(KEY_ROLE, value).apply() }
    fun getUserName(): String? = prefs.getString(KEY_USER_NAME, null)
    fun getUserEmail(): String? = prefs.getString(KEY_USER_EMAIL, null)

    fun setUser(name: String?, email: String?) {
        prefs.edit().putString(KEY_USER_NAME, name).putString(KEY_USER_EMAIL, email).apply()
    }

    fun setSession(
        access: String?,
        refresh: String?,
        userId: String?,
        name: String?,
        email: String?,
        role: String?
    ) {
        prefs.edit()
            .putString(KEY_TOKEN, access)
            .putString(KEY_REFRESH_TOKEN, refresh)
            .putString(KEY_USER_ID, userId)
            .putString(KEY_USER_NAME, name)
            .putString(KEY_USER_EMAIL, email)
            .putString(KEY_ROLE, role)
            .apply()
    }

    fun hasSession(): Boolean = !getToken().isNullOrBlank() &&
        !getRefreshToken().isNullOrBlank() &&
        getDeviceStatus() == "active" &&
        !_blocked.value

    fun markBlocked() {
        prefs.edit()
            .remove(KEY_TOKEN)
            .remove(KEY_REFRESH_TOKEN)
            .remove(KEY_ROLE)
            .remove(KEY_USER_NAME)
            .remove(KEY_USER_EMAIL)
            .remove(KEY_USER_ID)
            .putString(KEY_DEVICE_STATUS, "blocked")
            .putBoolean(KEY_DEVICE_BLOCKED, true)
            .apply()
        _blocked.value = true
    }

    fun acknowledgeBlocked() {
        prefs.edit().remove(KEY_DEVICE_BLOCKED).apply()
        _blocked.value = false
    }

    fun getDeviceUuid(): String {
        val existing = prefs.getString(KEY_DEVICE_UUID, null)
        if (!existing.isNullOrBlank()) return existing
        val created = UUID.randomUUID().toString()
        prefs.edit().putString(KEY_DEVICE_UUID, created).apply()
        return created
    }

    fun setDeviceStatus(status: String?) { prefs.edit().putString(KEY_DEVICE_STATUS, status).apply() }
    fun getDeviceStatus(): String? = prefs.getString(KEY_DEVICE_STATUS, null)

    fun clearSession() {
        prefs.edit()
            .remove(KEY_TOKEN)
            .remove(KEY_REFRESH_TOKEN)
            .remove(KEY_ROLE)
            .remove(KEY_USER_NAME)
            .remove(KEY_USER_EMAIL)
            .remove(KEY_USER_ID)
            .remove(KEY_DEVICE_STATUS)
            .remove(KEY_DEVICE_BLOCKED)
            .apply()
        _blocked.value = false
    }

    companion object {
        private const val KEY_TOKEN = "auth_token"
        private const val KEY_REFRESH_TOKEN = "auth_refresh_token"
        private const val KEY_ROLE = "user_role"
        private const val KEY_USER_NAME = "user_name"
        private const val KEY_USER_EMAIL = "user_email"
        private const val KEY_USER_ID = "user_id"
        private const val KEY_DEVICE_UUID = "device_uuid"
        private const val KEY_DEVICE_STATUS = "device_status"
        private const val KEY_DEVICE_BLOCKED = "device_blocked"
    }
}
