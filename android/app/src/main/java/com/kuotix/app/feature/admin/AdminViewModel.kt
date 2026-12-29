package com.kuotix.app.feature.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kuotix.app.core.network.AdminUserDto
import com.kuotix.app.core.network.DeviceDto
import com.kuotix.app.data.repository.OnlineRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AdminUiState(
    val loading: Boolean = true,
    val users: List<AdminUserDto> = emptyList(),
    val devices: List<DeviceDto> = emptyList(),
    val selectedUserId: String? = null,
    val error: String? = null,
    val message: String? = null
)

@HiltViewModel
class AdminViewModel @Inject constructor(
    private val repo: OnlineRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(AdminUiState())
    val uiState: StateFlow<AdminUiState> = _uiState.asStateFlow()

    init { reload() }

    fun reload() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(loading = true, error = null)
            repo.listUsers().fold(
                onSuccess = { users ->
                    val selected = _uiState.value.selectedUserId ?: users.firstOrNull()?.id
                    _uiState.value = _uiState.value.copy(users = users, selectedUserId = selected)
                    if (selected != null) loadDevices(selected) else _uiState.value = _uiState.value.copy(loading = false)
                },
                onFailure = { _uiState.value = _uiState.value.copy(loading = false, error = it.message ?: "No se pudieron cargar usuarios") }
            )
        }
    }

    fun selectUser(userId: String) {
        _uiState.value = _uiState.value.copy(selectedUserId = userId)
        viewModelScope.launch { loadDevices(userId) }
    }

    private suspend fun loadDevices(userId: String) {
        repo.listDevices(userId).fold(
            onSuccess = { _uiState.value = _uiState.value.copy(loading = false, devices = it, error = null) },
            onFailure = { _uiState.value = _uiState.value.copy(loading = false, error = it.message ?: "No se pudieron cargar dispositivos") }
        )
    }

    fun setStatus(deviceUuid: String, status: String, reason: String? = null) {
        viewModelScope.launch {
            repo.setDeviceStatus(deviceUuid, status, reason).fold(
                onSuccess = {
                    _uiState.value = _uiState.value.copy(
                        message = when (status) {
                            "active" -> "Dispositivo activado"
                            "blocked" -> "Dispositivo bloqueado"
                            else -> "Dispositivo actualizado"
                        }
                    )
                    _uiState.value.selectedUserId?.let { loadDevices(it) }
                },
                onFailure = { _uiState.value = _uiState.value.copy(error = it.message ?: "No se pudo actualizar el dispositivo") }
            )
        }
    }

    fun consumeMessage() { _uiState.value = _uiState.value.copy(message = null) }
    fun dismissError() { _uiState.value = _uiState.value.copy(error = null) }
}
