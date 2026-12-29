package com.kuotix.app.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kuotix.app.core.finance.Money
import com.kuotix.app.feature.main.LoanModal
import com.kuotix.app.feature.main.MainUiState
import com.kuotix.app.feature.main.MainViewModel
import com.kuotix.app.feature.main.SalaryModal
import com.kuotix.app.feature.main.TransactionModal
import com.kuotix.app.feature.main.dueLabel
import com.kuotix.app.feature.main.frequencyLabel
import com.kuotix.app.ui.components.AppCard
import com.kuotix.app.ui.components.EmptyState
import com.kuotix.app.ui.components.InlineMessage
import com.kuotix.app.ui.components.PrimaryButton
import com.kuotix.app.ui.components.Pill
import com.kuotix.app.ui.components.SectionTitle
import com.kuotix.app.ui.components.SecondaryButton
import com.kuotix.app.ui.theme.LocalKuotixPalette
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(
    viewModel: MainViewModel,
    state: MainUiState,
    privacy: Boolean,
    onOpenMovements: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val p = LocalKuotixPalette.current
    val scope = rememberCoroutineScope()
    var txModal by remember { mutableStateOf<String?>(null) }
    var loanModal by remember { mutableStateOf(false) }
    var salaryModal by remember { mutableStateOf(false) }

    val dash = state.dashboard
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        state.error?.let { InlineMessage(it, isError = true, onDismiss = viewModel::dismissError) }
        state.message?.let { InlineMessage(it, onDismiss = viewModel::consumeMessage) }

        if (state.loading || dash == null) {
            if (state.error == null) {
                Column(Modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = p.accent)
                    Spacer(Modifier.height(12.dp))
                    Text("Cargando tus finanzas...", style = MaterialTheme.typography.bodySmall, color = p.muted)
                }
            }
            return@Column
        }

        val summary = dash.summary
        val balance = Money.bd(summary.balanceUsd)
        val bcv = Money.bcvRate(dash.rates)

        // Saldo consolidado
        AppCard(accent = p.accent) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Saldo consolidado", style = MaterialTheme.typography.labelLarge, color = p.muted)
                IconButton(onClick = { viewModel.setPrivacy(!privacy) }) {
                    Icon(
                        if (privacy) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                        contentDescription = if (privacy) "Mostrar saldos" else "Ocultar saldos"
                    )
                }
            }
            Text(
                Money.formatUsd(balance, privacy),
                style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
                color = p.onBackground
            )
            Text(
                "Aprox. ${Money.format(Money.toVes(balance, bcv), "VES", privacy)} · BCV Bs. ${Money.formatNumber(bcv)}",
                style = MaterialTheme.typography.bodySmall,
                color = p.muted
            )
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PrimaryButton("+ Ingreso", onClick = { txModal = "income" }, modifier = Modifier.weight(1f))
                PrimaryButton(
                    "- Gasto",
                    onClick = { txModal = "expense" },
                    modifier = Modifier.weight(1f),
                    containerColor = p.danger
                )
            }
            SecondaryButton("Préstamo", onClick = { loanModal = true })
        }

        // Sueldo fijo
        val activeSalaries = dash.salaries.filter { it.active }
        SectionTitle("Sueldos fijos", "Gestionar") { onOpenSettings() }
        if (activeSalaries.isEmpty()) {
            AppCard {
                Text(
                    "No tienes sueldos fijos registrados.",
                    style = MaterialTheme.typography.bodySmall,
                    color = p.muted
                )
                TextButton(onClick = { salaryModal = true }) { Text("+ Añadir sueldo fijo") }
            }
        } else {
            activeSalaries.forEach { salary ->
                AppCard {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(Modifier.weight(1f)) {
                            Text(salary.name, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${frequencyLabel(salary.frequency)} · día ${salary.payDay}" +
                                    if (!salary.account.isNullOrBlank()) " · ${salary.account}" else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = p.muted
                            )
                        }
                        Text(
                            Money.format(Money.bd(salary.amount), salary.currency, privacy),
                            style = MaterialTheme.typography.titleSmall,
                            color = p.accent
                        )
                    }
                    PrimaryButton("Cobrar ahora", onClick = { scope.launch { viewModel.collectSalary(salary.uuid) } })
                }
            }
        }

        // Próximos vencimientos (7 días)
        SectionTitle("Próximos vencimientos")
        if (dash.upcoming.isEmpty()) {
            AppCard {
                Text("No hay vencimientos en los próximos 7 días.", style = MaterialTheme.typography.bodySmall, color = p.muted)
            }
        } else {
            dash.upcoming.forEach { item ->
                AppCard {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(item.title, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Cuota ${item.number} · ${dueLabel(item.daysLeft, item.dueDate)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (item.daysLeft <= 1) p.warning else p.muted
                            )
                        }
                        Text(
                            Money.format(Money.bd(item.amount), item.currency, privacy),
                            style = MaterialTheme.typography.titleSmall
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Pill(
                            text = if (item.daysLeft < 0) "Atrasada" else if (item.daysLeft <= 1) "Pronto" else "Programada",
                            color = if (item.daysLeft <= 1) p.warning else p.accent,
                            softColor = if (item.daysLeft <= 1) p.warningSoft else p.accentSoft
                        )
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = {
                            scope.launch {
                                viewModel.payInstallment(item.debtUuid, item.installmentUuid, Money.bd(item.amount), item.currency)
                            }
                        }) { Text("Pagar") }
                    }
                }
            }
        }

        // Resumen del mes
        val income = Money.bd(summary.monthIncomeUsd)
        val expense = Money.bd(summary.monthExpenseUsd)
        val totalFlow = income + expense
        val incomeRatio = if (totalFlow > Money.ZERO) (income / totalFlow).toFloat().coerceIn(0f, 1f) else 0f
        AppCard {
            Text("Resumen del mes", style = MaterialTheme.typography.titleMedium)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text("Ingresos", style = MaterialTheme.typography.labelSmall, color = p.muted)
                    Text(Money.formatUsd(income, privacy), color = p.accent, style = MaterialTheme.typography.titleSmall)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Gastos", style = MaterialTheme.typography.labelSmall, color = p.muted)
                    Text(Money.formatUsd(expense, privacy), color = p.danger, style = MaterialTheme.typography.titleSmall)
                }
            }
            LinearProgressIndicator(progress = { incomeRatio }, modifier = Modifier.fillMaxWidth().height(8.dp), color = p.accent, trackColor = p.dangerSoft)
            Text(
                "Disponible neto del mes: ${Money.formatUsd(income - expense, privacy)}",
                style = MaterialTheme.typography.bodySmall,
                color = p.muted
            )
        }

        // Tip / Apartado inteligente
        val apartado = dash.upcoming.fold(Money.ZERO) { acc, u -> acc + Money.bd(u.amountUsd) }
        AppCard(accent = p.warning) {
            Text("Apartado inteligente", style = MaterialTheme.typography.titleSmall, color = p.warning)
            Text(
                if (apartado > Money.ZERO) {
                    "Tienes ${Money.formatUsd(apartado, privacy)} comprometidos en cuotas próximas. Apártalos en USD para no afectar tu saldo disponible."
                } else {
                    "Registra cuotas o préstamos para recibir sugerencias de apartado en USD."
                },
                style = MaterialTheme.typography.bodySmall
            )
        }

        SectionTitle("Últimos movimientos", "Ver todos") { onOpenMovements() }
        if (dash.transactions.isEmpty()) {
            EmptyState(
                title = "Aún no hay movimientos",
                message = "Tu historial se construye con cada ingreso o gasto que registres.",
                actionLabel = "+ Registrar ingreso",
                onAction = { txModal = "income" }
            )
        } else {
            dash.transactions.take(4).forEach { tx ->
                val amount = Money.bd(tx.amount)
                val usd = Money.toUsd(amount, Money.bd(tx.rateUsed), bcv)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(Modifier.weight(1f)) {
                        Text(tx.note?.substringBefore(" · ") ?: if (tx.type == "income") "Ingreso" else "Gasto", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "${tx.currency} · tasa ${Money.formatNumber(Money.bd(tx.rateUsed))}",
                            style = MaterialTheme.typography.bodySmall,
                            color = p.muted
                        )
                    }
                    Text(
                        (if (tx.type == "income") "+" else "-") + Money.format(amount, tx.currency, privacy),
                        color = if (tx.type == "income") p.accent else p.danger,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                Text("Equiv. USD ${Money.formatNumber(usd)}", style = MaterialTheme.typography.labelSmall, color = p.muted)
            }
        }
    }

    if (dash != null) txModal?.let { type ->
        androidx.compose.runtime.key(type) {
        TransactionModal(
            initialType = type,
            rates = dash.rates,
            defaultSource = dash.profile.defaultRateSource,
            onSave = { t, a, c, n, acc -> viewModel.addTransaction(t, a, c, n, acc) },
            onDismiss = { txModal = null }
        )
        }
    }
    if (loanModal && dash != null) {
        LoanModal(
            rates = dash.rates,
            defaultSource = dash.profile.defaultRateSource,
            onSave = { d, person, a, c, due, notes -> viewModel.createLoan(d, person, a, c, due, notes) },
            onDismiss = { loanModal = false }
        )
    }
    if (salaryModal && dash != null) {
        SalaryModal(
            rates = dash.rates,
            defaultSource = dash.profile.defaultRateSource,
            onSave = { uuid, name, amount, cur, freq, day, acc, active ->
                viewModel.saveSalary(uuid, name, amount, cur, freq, day, acc, active)
            },
            onDismiss = { salaryModal = false }
        )
    }
}
