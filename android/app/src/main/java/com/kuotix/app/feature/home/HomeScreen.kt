package com.kuotix.app.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kuotix.app.core.finance.Money
import com.kuotix.app.feature.main.LoanModal
import com.kuotix.app.feature.main.MainUiState
import com.kuotix.app.feature.main.MainViewModel
import com.kuotix.app.feature.main.SalaryModal
import com.kuotix.app.feature.main.TransactionModal
import com.kuotix.app.feature.main.currentMonthLabel
import com.kuotix.app.feature.main.dueLabel
import com.kuotix.app.feature.main.frequencyLabel
import com.kuotix.app.ui.components.AppCard
import com.kuotix.app.ui.components.EmptyState
import com.kuotix.app.ui.components.IconTile
import com.kuotix.app.ui.components.InlineMessage
import com.kuotix.app.ui.components.MetricTile
import com.kuotix.app.ui.components.Pill
import com.kuotix.app.ui.components.PillShape
import com.kuotix.app.ui.components.TileShape
import com.kuotix.app.ui.components.TipStrip
import com.kuotix.app.ui.theme.LocalKuotixPalette
import kotlinx.coroutines.launch
import java.math.BigDecimal

@Composable
fun HomeScreen(
    viewModel: MainViewModel,
    state: MainUiState,
    privacy: Boolean,
    onOpenMovements: () -> Unit,
    onOpenDebts: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val p = LocalKuotixPalette.current
    val scope = rememberCoroutineScope()
    var txModal by remember { mutableStateOf<String?>(null) }
    var loanModal by remember { mutableStateOf(false) }
    var salaryModal by remember { mutableStateOf(false) }

    val dash = state.dashboard
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 10.dp),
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
        val mainCurrency = dash.profile.mainCurrency.uppercase()
        val useVes = mainCurrency == "VES"

        // Saldo disponible + 3 acciones rápidas
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = p.accent, contentColor = Color.White)
        ) {
            Box(Modifier.fillMaxWidth()) {
                Box(
                    Modifier.align(Alignment.TopEnd).padding(end = 12.dp)
                        .size(120.dp).background(Color.White.copy(alpha = 0.10f), CircleShape)
                )
                Box(
                    Modifier.align(Alignment.BottomStart).padding(start = 12.dp)
                        .size(100.dp).background(Color.White.copy(alpha = 0.10f), CircleShape)
                )
                Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            "SALDO DISPONIBLE",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = Color.White.copy(alpha = 0.90f)
                        )
                        IconButton(onClick = { viewModel.setPrivacy(!privacy) }) {
                            Icon(
                                if (privacy) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = if (privacy) "Mostrar saldos" else "Ocultar saldos",
                                tint = Color.White
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val primary = if (useVes) Money.toVes(balance, bcv) else balance
                        Text(
                            Money.format(primary, mainCurrency, privacy),
                            style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.ExtraBold),
                            color = Color.White
                        )
                        Text(
                            mainCurrency,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            modifier = Modifier.background(Color.White.copy(alpha = 0.18f), TileShape).padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    Text(
                        if (useVes) "≈ ${Money.formatUsd(balance, privacy)} USD (a tasa BCV)"
                        else "≈ ${Money.format(Money.toVes(balance, bcv), "VES", privacy)} (a tasa BCV)",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.90f)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        QuickAction(
                            "+ Ingreso",
                            containerColor = Color.White,
                            contentColor = p.accent,
                            modifier = Modifier.weight(1f)
                        ) { txModal = "income" }
                        QuickAction(
                            "- Gasto",
                            containerColor = Color.White.copy(alpha = 0.20f),
                            contentColor = Color.White,
                            modifier = Modifier.weight(1f)
                        ) { txModal = "expense" }
                        QuickAction(
                            "Préstamo",
                            containerColor = p.warning,
                            contentColor = p.onBackground,
                            modifier = Modifier.weight(1f)
                        ) { loanModal = true }
                    }
                }
            }
        }

        // Sueldo fijo compacto
        val activeSalaries = dash.salaries.filter { it.active }
        if (activeSalaries.isEmpty()) {
            AppCard {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    IconTile(icon = Icons.Filled.Work, color = p.muted, softColor = p.background)
                    Column(Modifier.weight(1f)) {
                        Text("Sueldo Fijo no configurado", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                        Text("Semanal, quincenal o mensual", style = MaterialTheme.typography.bodySmall, color = p.muted)
                    }
                    SmallAction("+ Configurar") { salaryModal = true }
                }
            }
        } else {
            activeSalaries.forEach { salary ->
                AppCard {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        IconTile(icon = Icons.Filled.DateRange)
                        Column(Modifier.weight(1f)) {
                            Text(
                                "SUELDO ${frequencyLabel(salary.frequency).uppercase()}",
                                style = MaterialTheme.typography.labelMedium,
                                color = p.muted
                            )
                            Text(
                                "${Money.format(Money.bd(salary.amount), salary.currency, privacy)} · día ${salary.payDay}",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                        SmallAction("Cobrar ahora") { scope.launch { viewModel.collectSalary(salary.uuid) } }
                        IconButton(onClick = { salaryModal = true }) {
                            Icon(Icons.Filled.Add, "Configurar sueldos", tint = p.muted)
                        }
                    }
                }
            }
        }

        // Apartado inteligente
        val weeklyNeeded = dash.upcoming
            .filter { it.daysLeft <= 7 }
            .fold(Money.ZERO) { acc, u -> acc + Money.bd(u.amountUsd) }
        TipStrip(
            title = "Apartado inteligente",
            body = if (weeklyNeeded > Money.ZERO) {
                "Tienes ${Money.formatUsd(weeklyNeeded, privacy)} comprometidos esta semana en cuotas. " +
                    "Aparta ese monto (${Money.format(Money.toVes(weeklyNeeded, bcv), "VES", privacy)}) antes de gastar."
            } else {
                "¡Excelente! No tienes cuotas urgentes para los próximos 7 días. Buen momento para ahorrar."
            }
        )

        // Resumen del mes
        val income = Money.bd(summary.monthIncomeUsd)
        val expense = Money.bd(summary.monthExpenseUsd)
        val totalFlow = income + expense
        val incomeWeight = if (totalFlow > Money.ZERO) income / totalFlow else BigDecimal.ZERO
        val expenseWeight = if (totalFlow > Money.ZERO) BigDecimal.ONE - incomeWeight else BigDecimal.ZERO
        AppCard {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Resumen del mes", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                Pill(text = currentMonthLabel(), color = p.muted, softColor = p.background)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricTile(
                    label = "Ingresos",
                    value = Money.formatUsd(income, privacy),
                    valueColor = p.accent,
                    softColor = p.accentSoft,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "Gastos",
                    value = Money.formatUsd(expense, privacy),
                    valueColor = p.danger,
                    softColor = p.dangerSoft,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(Modifier.fillMaxWidth().height(10.dp).background(p.background, RoundedCornerShape(5.dp))) {
                if (incomeWeight > Money.ZERO) {
                    Box(Modifier.weight(incomeWeight.toFloat()).fillMaxWidth().background(p.accent))
                }
                if (expenseWeight > Money.ZERO) {
                    Box(Modifier.weight(expenseWeight.toFloat()).fillMaxWidth().background(p.danger))
                }
            }
            Text(
                "Disponible neto del mes: ${Money.formatUsd(income - expense, privacy)}",
                style = MaterialTheme.typography.bodySmall,
                color = p.muted
            )
        }

        // Próximos vencimientos
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Próximos vencimientos", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                Pill(text = "${dash.upcoming.size}", color = p.warning, softColor = p.warningSoft)
            }
            TextButton(onClick = onOpenDebts) { Text("Ver todos", color = p.accent) }
        }
        AppCard {
            if (dash.upcoming.isEmpty()) {
                Text("¡Estás al día con todas tus cuotas!", style = MaterialTheme.typography.bodySmall, color = p.muted)
            } else {
                dash.upcoming.take(3).forEachIndexed { index, item ->
                    if (index > 0) Spacer(Modifier.height(8.dp))
                    val badge = platformBadge(item.platform, item.kind)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        IconTile(label = badge.first, color = badge.second, softColor = badge.third)
                        Column(Modifier.weight(1f)) {
                            Text(
                                "${item.platform ?: "Préstamo"} · ${item.title}",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1
                            )
                            Text(
                                "Cuota ${item.number} · ${dueLabel(item.daysLeft, item.dueDate)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (item.daysLeft <= 1) p.danger else p.muted
                            )
                        }
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                Money.format(Money.bd(item.amount), item.currency, privacy),
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.ExtraBold)
                            )
                            SmallAction("Pagar") {
                                scope.launch {
                                    viewModel.payInstallment(item.debtUuid, item.installmentUuid, Money.bd(item.amount), item.currency)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Últimos movimientos
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Últimos movimientos", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
            TextButton(onClick = onOpenMovements) { Text("Ver todos", color = p.accent) }
        }
        if (dash.transactions.isEmpty()) {
            EmptyState(
                title = "Aún no hay movimientos",
                message = "Tu historial se construye con cada ingreso o gasto que registres.",
                actionLabel = "+ Registrar ingreso",
                onAction = { txModal = "income" }
            )
        } else {
            AppCard {
                dash.transactions.take(4).forEachIndexed { index, tx ->
                    if (index > 0) Spacer(Modifier.height(10.dp))
                    val amount = Money.bd(tx.amount)
                    val rate = Money.bd(tx.rateUsed)
                    val isIncome = tx.type == "income"
                    val title = tx.note?.substringBefore(" · ") ?: if (isIncome) "Ingreso" else "Gasto"
                    val account = tx.note?.substringAfter(" · ", "")?.takeIf { it.isNotBlank() && it != tx.note }
                    val soft = if (isIncome) p.accentSoft else p.background
                    val tint = if (isIncome) p.accent else p.muted
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        IconTile(label = title.take(1), color = tint, softColor = soft)
                        Column(Modifier.weight(1f)) {
                            Text(title, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), maxLines = 1)
                            Text(
                                listOfNotNull(account, tx.currency, "Tasa Bs. ${Money.formatNumber(rate)}").joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = p.muted
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                (if (isIncome) "+" else "-") + Money.format(amount, tx.currency, privacy),
                                color = if (isIncome) p.accent else p.danger,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.ExtraBold)
                            )
                            if (!tx.currency.equals("VES", true)) {
                                Text(
                                    Money.format(Money.toVes(amount, rate), "VES", privacy),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = p.muted
                                )
                            }
                        }
                    }
                }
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

@Composable
private fun QuickAction(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        modifier = modifier.height(40.dp),
        shape = TileShape,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp),
        colors = ButtonDefaults.buttonColors(containerColor = containerColor, contentColor = contentColor)
    ) {
        Text(text, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold), maxLines = 1)
    }
}

@Composable
private fun SmallAction(text: String, onClick: () -> Unit) {
    val p = LocalKuotixPalette.current
    Button(
        onClick = onClick,
        shape = PillShape,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 2.dp),
        colors = ButtonDefaults.buttonColors(containerColor = p.accent, contentColor = p.onAccent)
    ) {
        Text(text, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), maxLines = 1)
    }
}

@Composable
private fun platformBadge(platform: String?, kind: String): Triple<String, Color, Color> {
    val p = LocalKuotixPalette.current
    return when {
        platform.equals("Cashea", true) -> Triple("C", p.warning, p.warningSoft)
        kind == "loan" -> Triple("P", p.danger, p.dangerSoft)
        else -> Triple(platform?.take(1)?.uppercase() ?: "D", p.accent, p.accentSoft)
    }
}
