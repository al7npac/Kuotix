package com.kuotix.app.feature.main

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kuotix.app.core.finance.Money
import com.kuotix.app.core.network.DashboardDto
import com.kuotix.app.core.notifications.DebtReminderScheduler
import com.kuotix.app.core.theme.ThemeMode
import com.kuotix.app.core.theme.ThemeSettings
import com.kuotix.app.core.theme.ThemeStore
import com.kuotix.app.data.repository.AuthRepository
import com.kuotix.app.data.repository.OnlineRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.math.BigDecimal
import javax.inject.Inject

data class MainUiState(
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val dashboard: DashboardDto? = null,
    val message: String? = null,
    val error: String? = null
)

@HiltViewModel
class MainViewModel @Inject constructor(
    private val repo: OnlineRepository,
    private val authRepository: AuthRepository,
    private val themeStore: ThemeStore,
    @ApplicationContext private val context: Context
) : ViewModel() {

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    val theme: StateFlow<ThemeSettings> = themeStore.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, ThemeSettings())

    init {
        if (authRepository.hasSession()) refresh(initial = true)
    }

    fun clear() {
        _uiState.value = MainUiState(loading = true)
    }

    fun refresh(initial: Boolean = false) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                loading = initial && _uiState.value.dashboard == null,
                refreshing = !initial,
                error = null
            )
            // Rates always come from ve.dolarapi.com and are written to Supabase by the app.
            val rateResult = repo.refreshRates()
            loadDashboard()
            if (rateResult.isFailure && _uiState.value.dashboard != null) {
                _uiState.value = _uiState.value.copy(
                    message = "No se pudieron actualizar las tasas desde dolarapi; se muestran las últimas registradas."
                )
            }
        }
    }

    fun refreshRates() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(refreshing = true, error = null)
            repo.refreshRates().fold(
                onSuccess = {
                    _uiState.value = _uiState.value.copy(message = "Tasas actualizadas desde ve.dolarapi.com.")
                    loadDashboard()
                },
                onFailure = {
                    _uiState.value = _uiState.value.copy(refreshing = false, error = it.message ?: "No se pudieron cargar las tasas.")
                }
            )
        }
    }

    fun consumeMessage() { _uiState.value = _uiState.value.copy(message = null) }
    fun dismissError() { _uiState.value = _uiState.value.copy(error = null) }

    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch { themeStore.setMode(mode) }
    fun setPrivacy(enabled: Boolean) = viewModelScope.launch { themeStore.setPrivacy(enabled) }

    fun activeRate(currency: String): BigDecimal {
        val dash = _uiState.value.dashboard ?: return BigDecimal.ONE
        return Money.bsRate(currency, dash.profile.defaultRateSource, dash.rates)
    }

    fun bcvRate(): BigDecimal {
        val dash = _uiState.value.dashboard ?: return BigDecimal.ONE
        return Money.bcvRate(dash.rates)
    }

    suspend fun addTransaction(
        type: String,
        amount: BigDecimal,
        currency: String,
        note: String?,
        account: String?
    ): Boolean = execute("Movimiento registrado") {
        val rate = activeRate(currency)
        val fullNote = listOfNotNull(note?.takeIf { it.isNotBlank() }, account?.takeIf { it.isNotBlank() })
            .joinToString(" · ")
            .ifBlank { null }
        repo.createTransaction(type, amount, currency, rate, fullNote)
    }

    suspend fun deleteTransaction(uuid: String): Boolean = execute("Movimiento eliminado") {
        repo.deleteTransaction(uuid)
    }

    suspend fun saveSalary(
        uuid: String?,
        name: String,
        amount: BigDecimal,
        currency: String,
        frequency: String,
        payDay: Int,
        account: String?,
        active: Boolean
    ): Boolean = execute(if (uuid == null) "Sueldo fijo creado" else "Sueldo fijo actualizado") {
        repo.saveFixedSalary(uuid, name, amount, currency, frequency, payDay, account, active)
    }

    suspend fun deleteSalary(uuid: String): Boolean = execute("Sueldo fijo eliminado") {
        repo.deleteFixedSalary(uuid)
    }

    suspend fun collectSalary(uuid: String): Boolean = execute("Sueldo cobrado y registrado en movimientos") {
        val salary = _uiState.value.dashboard?.salaries?.firstOrNull { it.uuid == uuid }
        val rate = if (salary != null) activeRate(salary.currency) else bcvRate()
        repo.collectSalary(uuid, rate)
    }

    suspend fun createBnpl(
        platform: String,
        itemName: String,
        total: BigDecimal,
        downPayment: BigDecimal,
        installments: Int,
        periodicity: String,
        startDate: String?,
        currency: String
    ): Boolean = execute("Compra a cuotas registrada") {
        repo.createBnplPurchase(
            platform = platform, itemName = itemName, totalAmount = total,
            downPayment = downPayment, installmentsCount = installments,
            periodicity = periodicity, startDate = startDate, currency = currency,
            rateUsed = activeRate(currency)
        )
    }

    suspend fun createLoan(
        direction: String,
        personName: String,
        amount: BigDecimal,
        currency: String,
        dueDate: String?,
        notes: String?
    ): Boolean = execute("Préstamo registrado") {
        repo.createLoan(
            direction = direction, personName = personName, amount = amount,
            currency = currency, dueDate = dueDate, notes = notes,
            rateUsed = activeRate(currency)
        )
    }

    suspend fun payInstallment(
        debtUuid: String,
        installmentUuid: String,
        amount: BigDecimal,
        currency: String
    ): Boolean = execute("Cuota pagada y registrada en movimientos") {
        repo.payInstallment(
            debtUuid = debtUuid, installmentUuid = installmentUuid,
            amount = amount, currency = currency, rateUsed = activeRate(currency)
        )
    }

    suspend fun updateProfile(
        name: String?,
        mainCurrency: String?,
        defaultRateSource: String?
    ): Boolean = execute("Preferencias guardadas") {
        repo.updateProfile(name, mainCurrency, defaultRateSource)
    }

    private suspend fun execute(success: String, action: suspend () -> Result<*>): Boolean {
        _uiState.value = _uiState.value.copy(refreshing = true, error = null)
        return action().fold(
            onSuccess = {
                _uiState.value = _uiState.value.copy(message = success)
                loadDashboard()
                true
            },
            onFailure = {
                _uiState.value = _uiState.value.copy(refreshing = false, error = it.message ?: "No se pudo completar la operación")
                false
            }
        )
    }

    private suspend fun loadDashboard() {
        repo.getDashboard().fold(
            onSuccess = { dash ->
                _uiState.value = _uiState.value.copy(
                    loading = false, refreshing = false, dashboard = dash, error = null
                )
                DebtReminderScheduler.schedule(context, dash.debts)
            },
            onFailure = {
                _uiState.value = _uiState.value.copy(
                    loading = false, refreshing = false,
                    error = _uiState.value.error ?: it.message ?: "Sin conexión con Supabase."
                )
            }
        )
    }
}
