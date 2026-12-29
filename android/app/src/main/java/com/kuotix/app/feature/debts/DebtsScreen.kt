package com.kuotix.app.feature.debts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.kuotix.app.core.network.CreateDebtRequest
import com.kuotix.app.core.network.DebtDto
import com.kuotix.app.ui.components.AppCard
import com.kuotix.app.ui.components.EmptyState
import com.kuotix.app.ui.components.ErrorBanner
import com.kuotix.app.ui.components.ScreenHeader
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.time.LocalDate
import java.util.Locale

@Composable
fun DebtsScreen(viewModel: DebtsViewModel) {
    val state by viewModel.uiState.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    var filter by remember { mutableStateOf("open") }
    var showCreate by remember { mutableStateOf(false) }
    var payDebt by remember { mutableStateOf<DebtDto?>(null) }

    LaunchedEffect(state.message) {
        state.message?.let {
            snackbar.showSnackbar(it)
            viewModel.consumeMessage()
        }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(onClick = { showCreate = true }) { Text("+") }
        },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ScreenHeader(
                title = "Deudas",
                subtitle = "Sigue tus compromisos y planes de pago.",
                action = {
                    TextButton(onClick = viewModel::refresh, enabled = !state.loading) {
                        Text(if (state.loading) "Cargando..." else "Actualizar")
                    }
                }
            )

            if (state.error != null) {
                ErrorBanner(message = state.error!!, onRetry = viewModel::refresh)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("open" to "Activas", "paid" to "Pagadas", "all" to "Todas").forEach { (value, label) ->
                    FilterChip(
                        selected = filter == value,
                        onClick = { filter = value },
                        label = { Text(label) }
                    )
                }
            }

            val debts = state.debts.filter { debt ->
                when (filter) {
                    "open" -> debt.progressPaid < 100
                    "paid" -> debt.progressPaid >= 100
                    else -> true
                }
            }

            if (debts.isEmpty()) {
                EmptyState(
                    title = "No hay deudas en esta vista",
                    message = "Toca + para registrar una deuda.",
                    actionLabel = "Nueva deuda",
                    onAction = { showCreate = true }
                )
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(debts, key = { it.uuid }) { debt ->
                        DebtCard(
                            debt = debt,
                            onClick = { viewModel.loadDetail(debt.uuid) },
                            onPay = { payDebt = debt }
                        )
                    }
                }
            }
        }
    }

    state.selected?.let { selected ->
        DebtDetailDialog(
            debt = selected,
            onDismiss = viewModel::clearSelected,
            onPay = {
                viewModel.clearSelected()
                payDebt = selected
            }
        )
    }

    payDebt?.let { debt ->
        PayDebtDialog(
            debt = debt,
            suggestedRate = viewModel.suggestedRateFor("USD", debt.currency),
            onDismiss = { payDebt = null },
            onPay = { installmentUuid, amount, currency, rateUsed ->
                viewModel.payInstallment(debt.uuid, installmentUuid, amount, currency, rateUsed)
                payDebt = null
            }
        )
    }

    if (showCreate) {
        CreateDebtDialog(
            onDismiss = { showCreate = false },
            onSave = { request -> viewModel.createDebt(request) { showCreate = false } }
        )
    }
}

@Composable
private fun DebtCard(debt: DebtDto, onClick: () -> Unit, onPay: () -> Unit) {
    AppCard(onClick = onClick) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(debt.personName, style = MaterialTheme.typography.titleMedium)
            Text(
                money(debt.totalPayable ?: debt.principalAmount, debt.currency),
                style = MaterialTheme.typography.titleMedium
            )
        }
        Text("Saldo: ${money(debt.remainingAmount, debt.currency)}")
        Text(
            "${debt.statusLabel ?: "Activa"} Â· ${debt.progressPaid}% pagado Â· Cuota ${debt.currentInstallmentNumber ?: 1}/${debt.installmentsCount}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (debt.progressPaid < 100) {
            TextButton(onClick = onPay) { Text("Registrar pago") }
        }
    }
}

@Composable
private fun DebtDetailDialog(debt: DebtDto, onDismiss: () -> Unit, onPay: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(debt.personName) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("Total: ${money(debt.totalPayable ?: debt.principalAmount, debt.currency)}")
                Text("Saldo: ${money(debt.remainingAmount, debt.currency)}")
                Text("Cuota: ${money(debt.installmentAmount, debt.currency)}")
                Text(
                    "InterÃ©s: ${debt.interestRatePercent ?: "0"}% Â· ${debt.interestType ?: "fijo"} Â· ${debt.rateBase ?: "anual"}",
                    style = MaterialTheme.typography.bodySmall
                )
                Text("Progreso: ${debt.progressPaid}%", style = MaterialTheme.typography.bodySmall)
                debt.installments.forEach {
                    Text(
                        "Cuota ${it.number}: ${money(it.amount, debt.currency)} Â· ${it.status}",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = { Button(onClick = onPay, enabled = debt.progressPaid < 100) { Text("Pagar") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cerrar") } }
    )
}

@Composable
private fun CreateDebtDialog(
    onDismiss: () -> Unit,
    onSave: (CreateDebtRequest) -> Unit
) {
    var direction by remember { mutableStateOf("owed_by_me") }
    var personName by remember { mutableStateOf("") }
    var principal by remember { mutableStateOf("") }
    var currency by remember { mutableStateOf("USD") }
    var interestRate by remember { mutableStateOf("0") }
    var interestType by remember { mutableStateOf("fixed_balance") }
    var rateBase by remember { mutableStateOf("annual") }
    var installmentsCount by remember { mutableStateOf("12") }
    var periodicity by remember { mutableStateOf("monthly") }
    var notes by remember { mutableStateOf("") }
    val startDate = LocalDate.now().toString()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nueva deuda") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = direction == "owed_by_me", onClick = { direction = "owed_by_me" }, label = { Text("Debo") })
                    FilterChip(selected = direction == "owed_to_me", onClick = { direction = "owed_to_me" }, label = { Text("Me deben") })
                }
                OutlinedTextField(value = personName, onValueChange = { personName = it }, label = { Text("Persona") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = principal, onValueChange = { principal = it }, label = { Text("Monto principal") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("USD", "EUR", "VES").forEach { c -> FilterChip(selected = currency == c, onClick = { currency = c }, label = { Text(c) }) }
                }
                OutlinedTextField(value = interestRate, onValueChange = { interestRate = it }, label = { Text("Tasa de interés (%)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("fixed_balance" to "Fija (saldo)", "simple" to "Simple", "none" to "Sin interés").forEach { (value, label) ->
                        FilterChip(selected = interestType == value, onClick = { interestType = value }, label = { Text(label) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("annual" to "Anual", "monthly" to "Mensual").forEach { (value, label) ->
                        FilterChip(selected = rateBase == value, onClick = { rateBase = value }, label = { Text(label) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("monthly" to "Mensual", "biweekly" to "Quincenal", "weekly" to "Semanal").forEach { (value, label) ->
                        FilterChip(selected = periodicity == value, onClick = { periodicity = value }, label = { Text(label) })
                    }
                }
                OutlinedTextField(value = installmentsCount, onValueChange = { installmentsCount = it }, label = { Text("Número de cuotas") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notas (opcional)") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        CreateDebtRequest(
                            direction = direction,
                            personName = personName,
                            principalAmount = principal,
                            currency = currency,
                            interestRatePercent = if (interestType == "none") "0" else interestRate,
                            rateBase = rateBase,
                            interestType = interestType,
                            installmentsCount = installmentsCount.toIntOrNull() ?: 12,
                            periodicity = periodicity,
                            startDate = startDate,
                            notes = notes.ifBlank { null }
                        )
                    )
                },
                enabled = personName.isNotBlank() && principal.toBigDecimalOrNull() != null
            ) { Text("Guardar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

@Composable
private fun PayDebtDialog(
    debt: DebtDto,
    suggestedRate: String,
    onDismiss: () -> Unit,
    onPay: (String, String, String, String) -> Unit
) {
    val unpaid = debt.installments.filter { it.status != "paid" }
    var selectedInstallment by remember { mutableStateOf(unpaid.firstOrNull()?.uuid ?: "") }
    var amount by remember { mutableStateOf(unpaid.firstOrNull()?.amount ?: debt.installmentAmount.orEmpty()) }
    var currency by remember { mutableStateOf("USD") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Registrar pago") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(debt.personName, style = MaterialTheme.typography.titleSmall)
                Text("Saldo: ${money(debt.remainingAmount, debt.currency)}")
                if (unpaid.isEmpty()) {
                    Text("No hay cuotas pendientes. El saldo se abonarÃ¡ a la deuda.", style = MaterialTheme.typography.bodySmall)
                } else {
                    unpaid.forEach {
                        FilterChip(
                            selected = selectedInstallment == it.uuid,
                            onClick = {
                                selectedInstallment = it.uuid
                                amount = it.amount
                            },
                            label = { Text("Cuota ${it.number}") }
                        )
                    }
                }
                OutlinedTextField(value = amount, onValueChange = { amount = it }, label = { Text("Monto del pago") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("USD", "VES").forEach { c -> FilterChip(selected = currency == c, onClick = { currency = c }, label = { Text(c) }) }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onPay(selectedInstallment, amount, currency, suggestedRate) },
                enabled = amount.toBigDecimalOrNull() != null
            ) { Text("Pagar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

private fun money(value: String?, currency: String): String {
    val amount = value?.toBigDecimalOrNull() ?: return "-"
    val nf = NumberFormat.getNumberInstance(Locale("es", "VE")).apply {
        minimumFractionDigits = 2
        maximumFractionDigits = 2
    }
    return "$currency ${nf.format(amount.setScale(2, RoundingMode.HALF_UP))}"
}

