package com.kuotix.app.feature.debts

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kuotix.app.core.finance.Money
import com.kuotix.app.core.network.DebtDto
import com.kuotix.app.core.network.DebtInstallmentDto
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
import com.kuotix.app.ui.components.SecondaryButton
import com.kuotix.app.ui.components.TileShape
import com.kuotix.app.ui.components.TipStrip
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
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
        val (signalColor, signalSoft, signalText, strategy) = when {
            monthIncome <= Money.ZERO -> Quad(
                p.muted, p.background, "Sin base de ingresos",
                "Registra ingresos del mes para calcular tu nivel de compromiso."
            )
            commitmentPct <= BigDecimal("20") -> Quad(
                p.accent, p.accentSoft, "Saludable",
                "Tu carga de cuotas es saludable. Puedes mantener tu ritmo de pago."
            )
            commitmentPct <= BigDecimal("35") -> Quad(
                p.warning, p.warningSoft, "PrecauciÃ³n",
                "Considera liquidar la cuota mÃ¡s cercana antes de asumir nuevas compras."
            )
            else -> Quad(
                p.danger, p.dangerSoft, "Riesgo Alto",
                "Evita nuevas cuotas: prioriza vencimientos prÃ³ximos y reduce compromisos."
            )
        }
        val nextDue = dash.upcoming.firstOrNull()

        // Total comprometido + semÃ¡foro
        AppCard(accent = signalColor) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("TOTAL COMPROMETIDO", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = p.muted)
                Pill(text = signalText, color = signalColor, softColor = signalSoft)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    Money.formatUsd(totalCommitted, privacy),
                    style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.ExtraBold),
                    color = signalColor
                )
            }
            Text("â‰ˆ ${Money.format(Money.toVes(totalCommitted, bcv), "VES", privacy)}", style = MaterialTheme.typography.bodySmall, color = p.muted)
            Text("PrÃ³ximo pago mayor: ${Money.formatUsd(nextBig, privacy)}", style = MaterialTheme.typography.bodySmall, color = p.muted)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("SemÃ¡foro de endeudamiento", style = MaterialTheme.typography.labelMedium, color = p.muted)
                Text("${formatNumber(commitmentPct, privacy)} % de tus ingresos", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
            }
            LinearProgressIndicator(
                progress = { (commitmentPct.toFloat() / 50f).coerceIn(0.05f, 1f) },
                modifier = Modifier.fillMaxWidth().height(10.dp),
                color = signalColor,
                trackColor = p.background
            )
        }

        // Estrategia recomendada
        TipStrip(
            title = "Estrategia recomendada",
            body = if (nextDue != null) {
                "Prioriza ${nextDue.platform ?: "PrÃ©stamo"} (${Money.format(Money.bd(nextDue.amount), nextDue.currency, privacy)}) " +
                    "que vence ${com.kuotix.app.feature.main.dueLabel(nextDue.daysLeft, nextDue.dueDate)} para mantener tu lÃ­nea de crÃ©dito intacta."
            } else {
                "No tienes cuotas pendientes. Â¡Tus lÃ­neas estÃ¡n al dÃ­a!"
            }
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PrimaryButton("+ Compra a cuotas", onClick = { showBnpl = true }, modifier = Modifier.weight(1f))
            SecondaryButton("+ PrÃ©stamo", onClick = { showLoan = true }, modifier = Modifier.weight(1f))
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("all" to "Todos", "Cashea" to "Cashea", "Krece" to "Krece", "Ubi" to "Ubi", "loans" to "PrÃ©stamos").forEach { (value, label) ->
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
                message = "Registra una compra a cuotas o un prÃ©stamo para llevar su control.",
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
    onPay: (DebtInstallmentDto) -> Unit
) {
    val p = LocalKuotixPalette.current
    val progress = if (debt.installmentsCount > 0) debt.progressPaid.toFloat() / debt.installmentsCount else 0f
    val next = debt.installments.firstOrNull { it.status != "paid" }
    val done = next == null
    val isReceivable = debt.direction == "owed_to_me"
    val title = if (debt.kind == "bnpl") "${debt.platform ?: "BNPL"} Â· ${debt.personName}" else debt.personName
    val platformColor = when {
        debt.platform.equals("Cashea", true) -> p.warning to p.warningSoft
        debt.kind == "loan" -> p.danger to p.dangerSoft
        else -> p.accent to p.accentSoft
    }
    val amountColor = if (isReceivable) p.accent else p.onBackground
    val remaining = Money.format(Money.bd(debt.remainingAmount), debt.currency, privacy)
    val nextAmount = next?.let { Money.format(Money.bd(it.amount), debt.currency, privacy) } ?: ""

    AppCard {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Pill(
                text = (debt.platform ?: if (debt.kind == "loan") "PrÃ©stamo" else "Cuotas").uppercase(),
                color = platformColor.first,
                softColor = platformColor.second
            )
            Pill(
                text = if (isReceivable) "Por cobrar" else directionLabel(debt.direction),
                color = if (isReceivable) p.accent else p.danger,
                softColor = if (isReceivable) p.accentSoft else p.dangerSoft
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold))
                Text(
                    if (done) "Completado ðŸŽ‰" else "Vence: ${formatDate(next?.dueDate ?: debt.nextDueDate)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (done) p.accent else p.muted
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(remaining, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold), color = amountColor)
                Text(if (isReceivable) "A favor" else "Restante", style = MaterialTheme.typography.labelSmall, color = p.muted)
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Progreso", style = MaterialTheme.typography.labelMedium, color = p.muted)
                Text("${debt.progressPaid} / ${debt.installmentsCount}", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
            }
            LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().height(8.dp), color = p.accent, trackColor = p.background)
        }
        next?.let { inst ->
            androidx.compose.material3.Button(
                onClick = { onPay(inst) },
                modifier = Modifier.fillMaxWidth().height(42.dp),
                shape = TileShape,
                colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                    containerColor = p.accentSoft,
                    contentColor = p.accent
                )
            ) {
                Text(
                    if (isReceivable) "Marcar como cobrado ($nextAmount)"
                    else "Marcar cuota ${inst.number} pagada ($nextAmount)",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                )
            }
        }
        TextButton(onClick = onToggleCalendar) {
            Text(if (expanded) "Ocultar calendario" else "Ver calendario", color = p.accent)
        }
        AnimatedVisibility(visible = expanded) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                debt.installments.forEach { inst ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("#${inst.number} Â· ${formatDate(inst.dueDate)}", style = MaterialTheme.typography.bodySmall)
                        Text(
                            "${Money.format(Money.bd(inst.amount), debt.currency, privacy)} Â· ${if (inst.status == "paid") "Pagada" else "Pendiente"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (inst.status == "paid") p.accent else p.onBackground
                        )
                    }
                }
            }
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

private fun formatNumber(value: BigDecimal, privacy: Boolean): String =
    if (privacy) "â€¢â€¢â€¢â€¢â€¢â€¢" else Money.formatNumber(value)
