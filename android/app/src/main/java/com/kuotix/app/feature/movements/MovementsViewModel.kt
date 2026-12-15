package com.kuotix.app.feature.movements

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kuotix.app.core.database.CategoryEntity
import com.kuotix.app.core.database.TransactionEntity
import com.kuotix.app.core.sync.SyncScheduler
import com.kuotix.app.data.repository.RatesRepository
import com.kuotix.app.data.repository.TransactionsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.util.UUID
import javax.inject.Inject

data class MovementsUiState(
    val transactions: List<TransactionEntity> = emptyList(),
    val categories: List<CategoryEntity> = emptyList(),
    val filterType: String? = null, // null/all, income, expense
    val loading: Boolean = false,
    val message: String? = null
)

@HiltViewModel
class MovementsViewModel @Inject constructor(
    private val repo: TransactionsRepository,
    private val ratesRepository: RatesRepository,
    private val syncScheduler: SyncScheduler
) : ViewModel() {

    private val filter = MutableStateFlow<String?>(null)
    private val message = MutableStateFlow<String?>(null)
    private val loading = MutableStateFlow(false)

    val uiState: StateFlow<MovementsUiState> = combine(
        repo.observeTransactions(null),
        repo.observeCategories(),
        filter,
        message,
        loading
    ) { txs, cats, f, msg, isLoading ->
        MovementsUiState(
            transactions = if (f == null) txs else txs.filter { it.type == f },
            categories = cats,
            filterType = f,
            loading = isLoading,
            message = msg
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), MovementsUiState())

    fun setFilter(type: String?) { filter.value = type }

    fun syncNow() {
        viewModelScope.launch {
            loading.value = true
            val result = repo.syncPending()
            loading.value = false
            message.value = result.fold(
                onSuccess = { "Sincronización completada." },
                onFailure = { e ->
                    val detail = e.message?.takeIf { it.isNotBlank() }?.let { " ($it)" } ?: ""
                    "No se pudo sincronizar$detail. Se reintentará al reconectar."
                }
            )
            if (result.isFailure) syncScheduler.enqueueNow()
        }
    }

    fun saveTransaction(
        existingUuid: String?,
        type: String,
        amountInput: String,
        currency: String,
        categoryUuid: String?,
        note: String?
    ) {
        viewModelScope.launch {
            val amount = normalizeAmount(amountInput) ?: run {
                message.value = "Monto inválido."
                return@launch
            }
            val rate = resolveRateUsed(currency)
            repo.saveTransaction(
                uuid = existingUuid,
                type = type,
                amount = amount,
                currency = currency,
                rateUsed = rate,
                categoryUuid = categoryUuid,
                note = note,
                occurredAtIso = Instant.now().toString()
            )
            message.value = "Movimiento guardado."
            syncScheduler.enqueueNow()
        }
    }

    fun deleteTransaction(uuid: String) {
        viewModelScope.launch {
            repo.deleteTransaction(uuid)
            message.value = "Movimiento eliminado."
            syncScheduler.enqueueNow()
        }
    }

    fun saveCategory(name: String, kind: String) {
        viewModelScope.launch {
            if (name.isBlank()) return@launch
            repo.saveCategory(name = name, kind = kind)
            syncScheduler.enqueueNow()
        }
    }

    fun consumeMessage() { message.value = null }

    private fun normalizeAmount(input: String): String? {
        val cleaned = input.trim().replace(".", "").replace(",", ".")
        val value = cleaned.toBigDecimalOrNull() ?: return null
        if (value <= java.math.BigDecimal.ZERO) return null
        return value.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString()
    }

    private suspend fun resolveRateUsed(currency: String): String {
        if (currency == "USD") {
            // store USD rate as Bs per USD when available; if unknown keep 1
        }
        val rates = ratesRepository.getRates()
        val rate = rates.firstOrNull { it.currency.equals(currency, true) && it.source.equals("oficial", true) }
            ?: rates.firstOrNull { it.currency.equals(currency, true) }
        return when (currency) {
            "VES", "Bs", "BS" -> "1.00000000"
            else -> (rate?.average?.toBigDecimal()?.setScale(8, java.math.RoundingMode.HALF_UP)?.toPlainString() ?: "1.00000000")
        }
    }
}