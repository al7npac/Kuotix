package com.kuotix.app.data.repository

import com.kuotix.app.core.network.AdminListDevicesArgs
import com.kuotix.app.core.network.AdminSetDeviceStatusArgs
import com.kuotix.app.core.network.AdminUserDto
import com.kuotix.app.core.network.DeviceDto
import com.kuotix.app.core.network.SupabaseRestApi
import com.kuotix.app.core.network.apiErrorMessage
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AdminRepository @Inject constructor(
    private val api: SupabaseRestApi
) {
    suspend fun listUsers(): Result<List<AdminUserDto>> = runCatching {
        val resp = api.adminListUsers()
        if (!resp.isSuccessful) error(resp.apiErrorMessage("No se pudieron cargar usuarios"))
        resp.body() ?: emptyList()
    }

    suspend fun listDevices(userId: String): Result<List<DeviceDto>> = runCatching {
        val resp = api.adminListDevices(AdminListDevicesArgs(pUserId = userId))
        if (!resp.isSuccessful) error(resp.apiErrorMessage("No se pudieron cargar dispositivos"))
        resp.body() ?: emptyList()
    }

    suspend fun approveDevice(uuid: String): Result<DeviceDto> = runCatching {
        val resp = api.adminSetDeviceStatus(AdminSetDeviceStatusArgs(pDeviceUuid = uuid, pStatus = "active"))
        if (!resp.isSuccessful) error(resp.apiErrorMessage("No se pudo aprobar el dispositivo"))
        resp.body() ?: error("Respuesta inválida")
    }

    suspend fun blockDevice(uuid: String, reason: String?): Result<DeviceDto> = runCatching {
        val resp = api.adminSetDeviceStatus(AdminSetDeviceStatusArgs(pDeviceUuid = uuid, pStatus = "blocked", pReason = reason))
        if (!resp.isSuccessful) error(resp.apiErrorMessage("No se pudo bloquear el dispositivo"))
        resp.body() ?: error("Respuesta inválida")
    }

    suspend fun unblockDevice(uuid: String): Result<DeviceDto> = runCatching {
        val resp = api.adminSetDeviceStatus(AdminSetDeviceStatusArgs(pDeviceUuid = uuid, pStatus = "active"))
        if (!resp.isSuccessful) error(resp.apiErrorMessage("No se pudo desbloquear el dispositivo"))
        resp.body() ?: error("Respuesta inválida")
    }
}
