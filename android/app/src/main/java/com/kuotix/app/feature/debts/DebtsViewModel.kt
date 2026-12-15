package com.kuotix.app.feature.debts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import android.content.Context
import com.kuotix.app.core.notifications.DebtReminderScheduler
import com.kuotix.app.core.network.CreateDebtRequest
import com.kuotix.app.core.network.DebtDto
import com.kuotix.app.data.repository.DebtsRepository
import com.kuotix.app.data.repository.RatesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class DebtsUiState(
    val loading: Boolean = false,
    val debts: List<DebtDto> = emptyList(),
    val selected: DebtDto? = null,
    val message: String? = null,
    val error: String? = null
)

@HiltViewModel
class DebtsViewModel @Inject constructor(
    private val repo: DebtsRepository,
    private val ratesRepository: RatesRepository,
    @ApplicationContext private val appContext: Context
) : ViewModel() {
    private val _uiState = MutableStateFlow(DebtsUiState(loading = true))
    val uiState: StateFlow<DebtsUiState> = _uiState.asStateFlow()
    private var cachedRates: List<com.kuotix.app.core.database.ExchangeRateEntity> = emptyList()

    init {
        refresh()
        viewModelScope.launch { cachedRates = runCatching { ratesRepository.getRates() }.getOrDefault(emptyList()) }
    }

    fun suggestedRateFor(paymentCurrency: String, debtCurrency: String): String {
        val from = paymentCurrency.uppercase()
        val to = debtCurrency.uppercase()
        if (from == to) return "1.00000000"

        fun toVesRate(currency: String): java.math.BigDecimal? {
            val c = currency.uppercase()
            if (c == "VES" || c == "BS") return java.math.BigDecimal.ONE
            val rate = cachedRates.firstOrNull { it.currency.equals(c, true) && it.source.equals("oficial", true) }
                ?: cachedRates.firstOrNull { it.currency.equals(c, true) }
            return rate?.average?.toBigDecimal()
        }

        val fromVes = toVesRate(from)
        val toVes = toVesRate(to)
        if (fromVes == null || toVes == null || toVes.compareTo(java.math.BigDecimal.ZERO) == 0) {
            return "1.00000000"
        }
        return fromVes.divide(toVes, 8, java.math.RoundingMode.HALF_UP).toPlainString()
    }

    fun refresh() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(loading = true, error = null)
            val result = repo.listDebts()
            val debts = result.getOrElse { emptyList() }
            if (debts.isNotEmpty()) DebtReminderScheduler.schedule(appContext, debts)
            _uiState.value = _uiState.value.copy(
                loading = false,
                debts = debts,
                error = result.exceptionOrNull()?.message
            )
        }
    }

    fun loadDetail(uuid: String) {
        viewModelScope.launch {
            val result = repo.getDebt(uuid)
            result.onSuccess { _uiState.value = _uiState.value.copy(selected = it, error = null) }
                .onFailure { _uiState.value = _uiState.value.copy(error = it.message) }
        }
    }

    fun clearSelected() { _uiState.value = _uiState.value.copy(selected = null) }

    fun createDebt(request: CreateDebtRequest, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(loading = true, error = null)
            val result = repo.createDebt(request)
            if (result.isSuccess) {
                _uiState.value = _uiState.value.copy(message = "Deuda creada.")
                refresh()
                onDone()
            } else {
                _uiState.value = _uiState.value.copy(loading = false, error = result.exceptionOrNull()?.message ?: "No se pudo crear")
            }
        }
    }

    fun payInstallment(debtUuid: String, installmentUuid: String, amount: String?, currency: String?, rateUsed: String?) {
        viewModelScope.launch {
            val result = repo.payInstallment(debtUuid, installmentUuid, amount, currency, rateUsed)
            result.onSuccess {
                _uiState.value = _uiState.value.copy(selected = it, message = "Pago registrado.")
                refresh()
            }.onFailure {
                _uiState.value = _uiState.value.copy(error = it.message ?: "No se pudo registrar el pago")
            }
        }
    }

    fun consumeMessage() { _uiState.value = _uiState.value.copy(message = null) }
    fun clearError() { _uiState.value = _uiState.value.copy(error = null) }
}