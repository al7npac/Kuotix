package com.kuotix.app.feature.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kuotix.app.core.network.AdminUserDto
import com.kuotix.app.core.network.DeviceDto
import com.kuotix.app.data.repository.AdminRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AdminUiState(
    val loading: Boolean = false,
    val users: List<AdminUserDto> = emptyList(),
    val selectedUserId: String? = null,
    val devices: List<DeviceDto> = emptyList(),
    val message: String? = null,
    val error: String? = null
)

@HiltViewModel
class AdminViewModel @Inject constructor(
    private val repo: AdminRepository
) : ViewModel() {
    private val _uiState = MutableStateFlow(AdminUiState(loading = true))
    val uiState: StateFlow<AdminUiState> = _uiState.asStateFlow()

    init { refreshUsers() }

    fun refreshUsers() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(loading = true, error = null)
            val result = repo.listUsers()
            val users = result.getOrElse { emptyList() }
            val selected = _uiState.value.selectedUserId?.takeIf { id -> users.any { it.id == id } } ?: users.firstOrNull()?.id
            _uiState.value = _uiState.value.copy(loading = false, users = users, selectedUserId = selected, error = result.exceptionOrNull()?.message)
            if (selected != null) loadDevices(selected, showLoading = false)
        }
    }

    fun selectUser(userId: String) {
        _uiState.value = _uiState.value.copy(selectedUserId = userId)
        loadDevices(userId)
    }

    fun loadDevices(userId: String, showLoading: Boolean = true) {
        viewModelScope.launch {
            if (showLoading) _uiState.value = _uiState.value.copy(loading = true, error = null)
            val result = repo.listDevices(userId)
            _uiState.value = _uiState.value.copy(loading = false, devices = result.getOrElse { emptyList() }, error = result.exceptionOrNull()?.message)
        }
    }

    fun approve(deviceUuid: String) = deviceAction(deviceUuid, "approved") { repo.approveDevice(it) }
    fun block(deviceUuid: String) = deviceAction(deviceUuid, "blocked") { repo.blockDevice(it, "Bloqueado por owner") }
    fun unblock(deviceUuid: String) = deviceAction(deviceUuid, "unblocked") { repo.unblockDevice(it) }

    private fun deviceAction(deviceUuid: String, ok: String, action: suspend (String) -> Result<DeviceDto>) {
        viewModelScope.launch {
            val result = action(deviceUuid)
            result.onSuccess {
                _uiState.value = _uiState.value.copy(message = "Dispositivo $ok.")
                _uiState.value.selectedUserId?.let { loadDevices(it, showLoading = false) }
            }.onFailure {
                _uiState.value = _uiState.value.copy(error = it.message ?: "No se pudo actualizar el dispositivo")
            }
        }
    }

    fun consumeMessage() { _uiState.value = _uiState.value.copy(message = null) }
    fun clearError() { _uiState.value = _uiState.value.copy(error = null) }
}
