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
    val pendingApproval: Boolean = false,
    val blocked: Boolean = false
)

@HiltViewModel
class AuthViewModel @Inject constructor(
    private val authRepository: AuthRepository
) : ViewModel() {
    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    fun onNameChange(v: String) { _uiState.value = _uiState.value.copy(name = v, error = null) }
    fun onEmailChange(v: String) { _uiState.value = _uiState.value.copy(email = v, error = null) }
    fun onPasswordChange(v: String) { _uiState.value = _uiState.value.copy(password = v, error = null) }
    fun toggleMode() { _uiState.value = _uiState.value.copy(isLoginMode = !_uiState.value.isLoginMode, error = null, pendingApproval = false, blocked = false) }

    fun submit(onSuccess: () -> Unit) {
        val s = _uiState.value
        if (s.loading) return
        if (s.email.isBlank() || s.password.isBlank() || (!s.isLoginMode && s.name.isBlank())) {
            _uiState.value = s.copy(error = "Completa todos los campos.")
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(loading = true, error = null, pendingApproval = false, blocked = false)
            val result = if (s.isLoginMode) {
                authRepository.login(s.email, s.password)
            } else {
                authRepository.register(s.name, s.email, s.password)
            }
            if (result.success) {
                _uiState.value = AuthUiState() // reset
                onSuccess()
            } else {
                _uiState.value = _uiState.value.copy(
                    loading = false,
                    error = result.message,
                    pendingApproval = result.pendingApproval,
                    blocked = result.blocked
                )
            }
        }
    }
}