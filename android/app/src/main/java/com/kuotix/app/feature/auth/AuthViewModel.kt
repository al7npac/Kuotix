package com.kuotix.app.feature.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kuotix.app.data.repository.AuthRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AuthUiState(
    val isLoginMode: Boolean = true,
    val name: String = "",
    val email: String = "",
    val password: String = "",
    val loading: Boolean = false,
    val error: String? = null,
    val message: String? = null,
    val pendingApproval: Boolean = false,
    val blocked: Boolean = false
)

@HiltViewModel
class AuthViewModel @Inject constructor(
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    fun onNameChange(value: String) { _uiState.value = _uiState.value.copy(name = value, error = null) }
    fun onEmailChange(value: String) { _uiState.value = _uiState.value.copy(email = value, error = null) }
    fun onPasswordChange(value: String) { _uiState.value = _uiState.value.copy(password = value, error = null) }
    fun toggleMode() {
        _uiState.value = _uiState.value.copy(
            isLoginMode = !_uiState.value.isLoginMode,
            error = null,
            message = null,
            pendingApproval = false
        )
    }
    fun clearError() { _uiState.value = _uiState.value.copy(error = null) }

    fun submit(onAuthenticated: () -> Unit) {
        val s = _uiState.value
        if (s.email.isBlank() || s.password.isBlank()) {
            _uiState.value = s.copy(error = "Completa tu correo y contraseña.")
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(loading = true, error = null, message = null, pendingApproval = false)
            val result = if (s.isLoginMode) {
                authRepository.login(s.email, s.password)
            } else {
                if (s.name.isBlank()) {
                    _uiState.value = _uiState.value.copy(loading = false, error = "Indica tu nombre.")
                    return@launch
                }
                authRepository.register(s.name, s.email, s.password)
            }
            _uiState.value = _uiState.value.copy(
                loading = false,
                error = result.message.takeUnless { result.success },
                message = result.message.takeIf { !result.success && !result.pendingApproval },
                pendingApproval = result.pendingApproval,
                blocked = result.blocked
            )
            if (result.success) onAuthenticated()
        }
    }
}
