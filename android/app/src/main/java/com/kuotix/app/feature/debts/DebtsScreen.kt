package com.kuotix.app.feature.debts

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.unit.dp
import com.kuotix.app.core.finance.Money
import com.kuotix.app.core.network.DebtDto
import com.kuotix.app.feature.main.BnplModal
import com.kuotix.app.feature.main.LoanModal
import com.kuotix.app.feature.main.MainUiState
import com.kuotix.app.feature.main.MainViewModel
import com.kuotix.app.feature.main.directionLabel
import com.kuotix.app.feature.main.formatDate
import com.kuotix.app.ui.components.AppCard
import com.kuotix.app.ui.components.EmptyState
import com.kuotix.app.ui.components.InlineMessage
import com.kuotix.app.ui.components.Pill
import com.kuotix.app.ui.components.PrimaryButton
import com.kuotix.app.ui.components.SectionTitle
import com.kuotix.app.ui.components.SecondaryButton
import com.kuotix.app.ui.theme.LocalKuotixPalette
import kotlinx.coroutines.launch
import java.math.BigDecimal

@Composable
fun DebtsScreen(viewModel: MainViewModel, state: MainUiState, privacy: Boolean) {
    val p = LocalKuotixPalette.current
    val scope = rememberCoroutineScope()
    var filter by remember { mutableStateOf("all") }
    var showBnpl by remember { mutableStateOf(false) }
    var showLoan by remember { mutableStateOf(false) }
    var calendars by remember { mutableStateOf(setOf<String>()) }

    val dash = state.dashboard
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        state.error?.let { InlineMessage(it, isError = true, onDismiss = viewModel::dismissError) }
        state.message?.let { InlineMessage(it, onDismiss = viewModel::consumeMessage) }

        if (dash == null) {
            EmptyState(title = "Cargando deudas...", message = state.error)
            return@Column
        }

        val bcv = Money.bcvRate(dash.rates)
        val totalCommitted = dash.debts.fold(Money.ZERO) { acc, d ->
            acc + Money.toUsd(Money.bd(d.remainingAmount), Money.bsRate(d.currency, dash.profile.defaultRateSource, dash.rates), bcv)
        }
        val nextBig = dash.debts.mapNotNull { d ->
            d.installments.firstOrNull { it.status != "paid" }?.let { inst ->
                Money.toUsd(Money.bd(inst.amount), Money.bsRate(d.currency, dash.profile.defaultRateSource, dash.rates), bcv)
            }
        }.maxOrNull() ?: Money.ZERO
        val monthIncome = Money.bd(dash.summary.monthIncomeUsd)
        val commitmentPct = if (monthIncome > Money.ZERO) Money.round(totalCommitted * BigDecimal("100") / monthIncome) else Money.ZERO
        val (signalColor, signalText, strategy) = when {
            monthIncome <= Money.ZERO -> Triple(p.muted, "Sin base de ingresos", "Registra ingresos del mes para calcular tu nivel de compromiso.")
            commitmentPct <= BigDecimal("20") -> Triple(p.accent, "Verde · ${Money.formatNumber(commitmentPct)} %", "Tu carga de cuotas es saludable. Puedes mantener tu ritmo de pago.")
            commitmentPct <= BigDecimal("35") -> Triple(p.warning, "Amarillo · ${Money.formatNumber(commitmentPct)} %", "Considera liquidar la cuota más cercana antes de asumir nuevas compras.")
            else -> Triple(p.danger, "Rojo · ${Money.formatNumber(commitmentPct)} %", "Evita nuevas cuotas: prioriza vencimientos próximos y reduce compromisos.")
        }

        AppCard(accent = signalColor) {
            Text("Resumen de deudas", style = MaterialTheme.typography.titleMedium)
            Text("Total comprometido: ${Money.formatUsd(totalCommitted, privacy)}", style = MaterialTheme.typography.titleLarge, color = signalColor)
            Text("Próximo pago mayor: ${Money.formatUsd(nextBig, privacy)}", style = MaterialTheme.typography.bodySmall, color = p.muted)
            Text("Semáforo de endeudamiento: $signalText", style = MaterialTheme.typography.bodySmall)
            LinearProgressIndicator(
                progress = { (commitmentPct.toFloat() / 50f).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                color = signalColor
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PrimaryButton("+ Compra a cuotas", onClick = { showBnpl = true }, modifier = Modifier.weight(1f))
            SecondaryButton("+ Préstamo", onClick = { showLoan = true }, modifier = Modifier.weight(1f))
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("all" to "Todos", "Cashea" to "Cashea", "Krece" to "Krece", "Ubi" to "Ubi", "loans" to "Préstamos").forEach { (value, label) ->
                FilterChip(selected = filter == value, onClick = { filter = value }, label = { Text(label) })
            }
        }

        val filtered = dash.debts.filter { d ->
            when (filter) {
                "loans" -> d.kind == "loan"
                "all" -> true
                else -> d.kind == "bnpl" && d.platform.equals(filter, true)
            }
        }

        if (filtered.isEmpty()) {
            EmptyState(
                title = "No hay deudas en esta vista",
                message = "Registra una compra a cuotas o un préstamo para llevar su control.",
                actionLabel = "+ Compra a cuotas",
                onAction = { showBnpl = true }
            )
        } else {
            filtered.forEach { debt ->
                DebtCard(
                    debt = debt,
                    privacy = privacy,
                    expanded = calendars.contains(debt.uuid),
                    onToggleCalendar = {
                        calendars = if (calendars.contains(debt.uuid)) calendars - debt.uuid else calendars + debt.uuid
                    },
                    onPay = { inst ->
                        scope.launch { viewModel.payInstallment(debt.uuid, inst.uuid, Money.bd(inst.amount), debt.currency) }
                    }
                )
            }
        }

        SectionTitle("Estrategia recomendada")
        AppCard(accent = p.warning) {
            Text(strategy, style = MaterialTheme.typography.bodySmall)
        }
    }

    if (showBnpl && dash != null) {
        BnplModal(
            onSave = { platform, item, total, initial, count, period, start, currency ->
                viewModel.createBnpl(platform, item, total, initial, count, period, start, currency)
            },
            onDismiss = { showBnpl = false }
        )
    }
    if (showLoan && dash != null) {
        LoanModal(
            rates = dash.rates,
            defaultSource = dash.profile.defaultRateSource,
            onSave = { dir, person, amount, currency, due, notes ->
                viewModel.createLoan(dir, person, amount, currency, due, notes)
            },
            onDismiss = { showLoan = false }
        )
    }
}

@Composable
private fun DebtCard(
    debt: DebtDto,
    privacy: Boolean,
    expanded: Boolean,
    onToggleCalendar: () -> Unit,
    onPay: (com.kuotix.app.core.network.DebtInstallmentDto) -> Unit
) {
    val p = LocalKuotixPalette.current
    val progress = if (debt.installmentsCount > 0) debt.progressPaid.toFloat() / debt.installmentsCount else 0f
    val next = debt.installments.firstOrNull { it.status != "paid" }
    val title = if (debt.kind == "bnpl") "${debt.platform ?: "BNPL"} · ${debt.personName}" else debt.personName

    AppCard {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(
                    if (debt.kind == "bnpl") "Compra a cuotas · ${directionLabel(debt.direction)}"
                    else "Préstamo · ${directionLabel(debt.direction)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = p.muted
                )
            }
            Pill(
                text = debt.statusLabel ?: "Al día",
                color = if (debt.statusLabel == "Atrasada") p.danger else p.warning,
                softColor = if (debt.statusLabel == "Atrasada") p.dangerSoft else p.warningSoft
            )
        }
        Text(
            "Cuota ${Money.format(Money.bd(debt.installmentAmount ?: "0"), debt.currency, privacy)} · " +
                "Progreso ${debt.progressPaid}/${debt.installmentsCount} · " +
                "Pendiente ${Money.format(Money.bd(debt.remainingAmount), debt.currency, privacy)}",
            style = MaterialTheme.typography.bodySmall
        )
        LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth(), color = p.accent)
        next?.let { inst ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Próxima: ${formatDate(inst.dueDate)} · ${Money.format(Money.bd(inst.amount), debt.currency, privacy)}", style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = { onPay(inst) }) { Text("Marcar como pagada") }
            }
        }
        TextButton(onClick = onToggleCalendar) { Text(if (expanded) "Ocultar calendario" else "Ver calendario") }
        AnimatedVisibility(visible = expanded) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                debt.installments.forEach { inst ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("#${inst.number} · ${formatDate(inst.dueDate)}", style = MaterialTheme.typography.bodySmall)
                        Text(
                            "${Money.format(Money.bd(inst.amount), debt.currency, privacy)} · ${if (inst.status == "paid") "Pagada" else "Pendiente"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (inst.status == "paid") p.accent else p.onBackground
                        )
                    }
                }
            }
        }
    }
}
