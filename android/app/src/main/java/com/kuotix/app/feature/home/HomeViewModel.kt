package com.kuotix.app.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kuotix.app.core.database.ExchangeRateEntity
import com.kuotix.app.data.repository.AuthRepository
import com.kuotix.app.data.repository.RatesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import javax.inject.Inject

data class HomeUiState(
    val loading: Boolean = true,
    val rates: List<ExchangeRateEntity> = emptyList(),
    val error: String? = null,
    val offlineNotice: String? = null,
    val userName: String = ""
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val ratesRepository: RatesRepository,
    private val authRepository: AuthRepository
) : ViewModel() {
    private val _uiState = MutableStateFlow(HomeUiState(userName = authRepository.getUserName()))
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            ratesRepository.observeRates().collectLatest { rates ->
                _uiState.value = _uiState.value.copy(rates = rates, loading = false)
            }
        }
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(loading = _uiState.value.rates.isEmpty(), error = null, offlineNotice = null)
            val result = ratesRepository.refreshRates()
            _uiState.value = _uiState.value.copy(
                loading = false,
                error = if (!result.success && !result.fromCache) result.message else null,
                offlineNotice = if (result.fromCache) result.message else null
            )
        }
    }
}