package com.kuotix.app.data.repository

import com.kuotix.app.core.network.AdminUserDto
import com.kuotix.app.core.network.BlockDeviceRequest
import com.kuotix.app.core.network.DeviceDto
import com.kuotix.app.core.network.KuotixApi
import com.kuotix.app.core.network.apiErrorMessage
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AdminRepository @Inject constructor(
    private val api: KuotixApi
) {
    suspend fun listUsers(): Result<List<AdminUserDto>> = runCatching {
        val resp = api.getAdminUsers()
        if (!resp.isSuccessful) error(resp.apiErrorMessage("No se pudieron cargar usuarios"))
        resp.body()?.users ?: emptyList()
    }

    suspend fun listDevices(userId: Long): Result<List<DeviceDto>> = runCatching {
        val resp = api.getAdminUserDevices(userId)
        if (!resp.isSuccessful) error(resp.apiErrorMessage("No se pudieron cargar dispositivos"))
        resp.body()?.devices ?: emptyList()
    }

    suspend fun approveDevice(uuid: String): Result<DeviceDto> = runCatching {
        val resp = api.approveDevice(uuid)
        if (!resp.isSuccessful) error(resp.apiErrorMessage("No se pudo aprobar el dispositivo"))
        resp.body()?.device ?: error("Respuesta inválida")
    }

    suspend fun blockDevice(uuid: String, reason: String?): Result<DeviceDto> = runCatching {
        val resp = api.blockDevice(uuid, BlockDeviceRequest(reason = reason))
        if (!resp.isSuccessful) error(resp.apiErrorMessage("No se pudo bloquear el dispositivo"))
        resp.body()?.device ?: error("Respuesta inválida")
    }

    suspend fun unblockDevice(uuid: String): Result<DeviceDto> = runCatching {
        val resp = api.unblockDevice(uuid)
        if (!resp.isSuccessful) error(resp.apiErrorMessage("No se pudo desbloquear el dispositivo"))
        resp.body()?.device ?: error("Respuesta inválida")
    }
}