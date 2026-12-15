package com.kuotix.app.feature.debts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.kuotix.app.core.network.CreateDebtRequest
import com.kuotix.app.core.network.DebtDto
import java.text.NumberFormat
import java.time.LocalDate
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DebtsScreen(viewModel: DebtsViewModel) {
    val state by viewModel.uiState.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    var tab by remember { mutableIntStateOf(0) }
    var showCreate by remember { mutableStateOf(false) }
    val direction = if (tab == 0) "owed_by_me" else "owed_to_me"
    val filtered = state.debts.filter { it.direction == direction }
    val total = filtered.sumOf { it.remainingAmount?.toDoubleOrNull() ?: 0.0 }

    LaunchedEffect(state.message) { state.message?.let { snackbar.showSnackbar(it); viewModel.consumeMessage() } }
    LaunchedEffect(state.error) { state.error?.let { snackbar.showSnackbar(it); viewModel.clearError() } }

    Scaffold(
        floatingActionButton = { FloatingActionButton(onClick = { showCreate = true }) { Text("+") } },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Deudas y préstamos", style = MaterialTheme.typography.headlineSmall)
                TextButton(onClick = viewModel::refresh) { Text("Actualizar") }
            }
            SecondaryTabRow(selectedTabIndex = tab) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Debo") })
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Me deben") })
            }
            Spacer(Modifier.height(8.dp))
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text("Total por pagar", style = MaterialTheme.typography.labelMedium)
                    Text(formatMoney(total, filtered.firstOrNull()?.currency ?: "USD"), style = MaterialTheme.typography.titleLarge)
                    val next = filtered.mapNotNull { it.nextDueDate }.minOrNull()
                    Text(if (next != null) "Próxima cuota: $next" else "Sin cuotas pendientes", style = MaterialTheme.typography.bodySmall)
                }
            }
            Spacer(Modifier.height(8.dp))
            if (state.loading && state.debts.isEmpty()) {
                Text("Cargando...")
            } else if (filtered.isEmpty()) {
                Text("No hay registros en esta pestaña.")
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                    items(filtered, key = { it.uuid }) { debt ->
                        DebtCard(debt = debt, onClick = { viewModel.loadDetail(debt.uuid) })
                    }
                }
            }
        }
    }

    if (showCreate) {
        CreateDebtDialog(
            defaultDirection = direction,
            onDismiss = { showCreate = false },
            onCreate = { req -> viewModel.createDebt(req) { showCreate = false } }
        )
    }

    state.selected?.let { detail ->
        DebtDetailDialog(
            debt = detail,
            suggestedRateFor = viewModel::suggestedRateFor,
            onDismiss = viewModel::clearSelected,
            onPay = { installmentUuid, amount, currency, rateUsed ->
                viewModel.payInstallment(detail.uuid, installmentUuid, amount, currency, rateUsed)
            }
        )
    }
}

@Composable
private fun DebtCard(debt: DebtDto, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(debt.personName, style = MaterialTheme.typography.titleMedium)
                Text(debt.statusLabel ?: "Al día", style = MaterialTheme.typography.labelMedium)
            }
            Text("Cuota ${debt.currentInstallmentNumber ?: "-"} de ${debt.installmentsCount} · ${debt.currency} ${debt.installmentAmount ?: "-"}")
            Text("Tasa: ${debt.interestRatePercent ?: "0"}% · Restante: ${debt.currency} ${debt.remainingAmount ?: "-"}")
            Text("Progreso: ${debt.progressPaid}/${debt.installmentsCount} cuotas pagadas", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun DebtDetailDialog(
    debt: DebtDto,
    suggestedRateFor: (paymentCurrency: String, debtCurrency: String) -> String,
    onDismiss: () -> Unit,
    onPay: (installmentUuid: String, amount: String?, currency: String?, rateUsed: String?) -> Unit
) {
    var payInstallmentUuid by remember { mutableStateOf<String?>(null) }
    var payAmount by remember { mutableStateOf("") }
    var payCurrency by remember { mutableStateOf(debt.currency) }
    var payRate by remember { mutableStateOf(suggestedRateFor(debt.currency, debt.currency)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cerrar") } },
        title = { Text(debt.personName) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Estado: ${debt.statusLabel ?: "-"}")
                Text("Total: ${debt.currency} ${debt.totalPayable ?: "-"} · Interés: ${debt.currency} ${debt.totalInterest ?: "-"}")
                Text("Restante: ${debt.currency} ${debt.remainingAmount ?: "-"}")
                Text("Cuotas", style = MaterialTheme.typography.titleSmall)
                debt.installments.forEach { inst ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(8.dp)) {
                            Text("#${inst.number} · ${inst.dueDate ?: "-"} · ${debt.currency} ${inst.amount}")
                            Text("Estado: ${statusEs(inst.status)}${if ((inst.lateFeeAmount ?: "0.00") != "0.00") " · Mora: ${inst.lateFeeAmount}" else ""}", style = MaterialTheme.typography.bodySmall)
                            if (inst.status != "paid") {
                                TextButton(onClick = {
                                    payInstallmentUuid = inst.uuid
                                    payAmount = inst.amount
                                    payCurrency = debt.currency
                                    payRate = suggestedRateFor(debt.currency, debt.currency)
                                }) { Text("Registrar pago") }
                            } else {
                                Text("Pagada: ${inst.paidAt ?: ""}", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }
    )

    val target = payInstallmentUuid
    if (target != null) {
        AlertDialog(
            onDismissRequest = { payInstallmentUuid = null },
            title = { Text("Registrar pago de cuota") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(payAmount, { payAmount = it }, label = { Text("Monto pagado") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("USD", "EUR", "VES").forEach { c ->
                            FilterChip(selected = payCurrency == c, onClick = { payCurrency = c; payRate = suggestedRateFor(c, debt.currency) }, label = { Text(c) })
                        }
                    }
                    OutlinedTextField(payRate, { payRate = it }, label = { Text("Tasa usada (manual)") }, singleLine = true)
                    Text("Si pagas en otra moneda, registra la tasa usada del día (puedes ajustarla).", style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                Button(onClick = {
                    onPay(target, payAmount.replace(',', '.'), payCurrency, payRate.replace(',', '.'))
                    payInstallmentUuid = null
                }) { Text("Confirmar pago") }
            },
            dismissButton = { TextButton(onClick = { payInstallmentUuid = null }) { Text("Cancelar") } }
        )
    }
}

@Composable
private fun CreateDebtDialog(defaultDirection: String, onDismiss: () -> Unit, onCreate: (CreateDebtRequest) -> Unit) {
    var direction by remember { mutableStateOf(defaultDirection) }
    var person by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var currency by remember { mutableStateOf("USD") }
    var rate by remember { mutableStateOf("18") }
    var rateBase by remember { mutableStateOf("annual") }
    var interestType by remember { mutableStateOf("fixed_balance") }
    var count by remember { mutableStateOf("12") }
    var periodicity by remember { mutableStateOf("monthly") }
    var startDate by remember { mutableStateOf(LocalDate.now().toString()) }
    var lateFee by remember { mutableStateOf("0") }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nueva deuda/préstamo") },
        confirmButton = {
            Button(onClick = {
                val req = CreateDebtRequest(
                    direction = direction,
                    personName = person.trim(),
                    principalAmount = amount.replace(',', '.'),
                    currency = currency,
                    interestRatePercent = rate.replace(',', '.'),
                    rateBase = rateBase,
                    interestType = interestType,
                    installmentsCount = count.toIntOrNull() ?: 1,
                    periodicity = periodicity,
                    startDate = startDate,
                    lateFeePercent = lateFee.replace(',', '.'),
                    notes = notes.ifBlank { null }
                )
                onCreate(req)
            }, enabled = person.isNotBlank() && (amount.toDoubleOrNull() != null)) { Text("Guardar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = direction == "owed_by_me", onClick = { direction = "owed_by_me" }, label = { Text("Debo") })
                    FilterChip(selected = direction == "owed_to_me", onClick = { direction = "owed_to_me" }, label = { Text("Me deben") })
                }
                OutlinedTextField(person, { person = it }, label = { Text("Persona/entidad") }, singleLine = true)
                OutlinedTextField(amount, { amount = it }, label = { Text("Monto") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("USD","EUR","VES").forEach { c -> FilterChip(selected = currency==c, onClick={currency=c}, label={Text(c)}) }
                }
                OutlinedTextField(rate, { rate = it }, label = { Text("Interés %") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = rateBase=="annual", onClick={rateBase="annual"}, label={Text("Anual")})
                    FilterChip(selected = rateBase=="monthly", onClick={rateBase="monthly"}, label={Text("Mensual")})
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = interestType=="fixed_balance", onClick={interestType="fixed_balance"}, label={Text("Cuota fija")})
                    FilterChip(selected = interestType=="simple", onClick={interestType="simple"}, label={Text("Simple")})
                    FilterChip(selected = interestType=="none", onClick={interestType="none"}, label={Text("Sin interés")})
                }
                OutlinedTextField(count, { count = it }, label = { Text("N° cuotas") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = periodicity=="monthly", onClick={periodicity="monthly"}, label={Text("Mensual")})
                    FilterChip(selected = periodicity=="biweekly", onClick={periodicity="biweekly"}, label={Text("Quincenal")})
                    FilterChip(selected = periodicity=="weekly", onClick={periodicity="weekly"}, label={Text("Semanal")})
                }
                OutlinedTextField(startDate, { startDate = it }, label = { Text("Inicio (YYYY-MM-DD)") }, singleLine = true)
                OutlinedTextField(lateFee, { lateFee = it }, label = { Text("Mora %") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                OutlinedTextField(notes, { notes = it }, label = { Text("Notas") })
            }
        }
    )
}

private fun statusEs(status: String): String = when (status) {
    "pending" -> "Pendiente"
    "paid" -> "Pagada"
    "late" -> "Atrasada"
    else -> status
}

private fun formatMoney(value: Double, currency: String): String {
    val nf = NumberFormat.getNumberInstance(Locale("es", "VE")).apply { minimumFractionDigits = 2; maximumFractionDigits = 2 }
    val symbol = when (currency.uppercase()) { "USD" -> "US$"; "EUR" -> "€"; "VES" -> "Bs."; else -> currency }
    return "$symbol ${nf.format(value)}"
}