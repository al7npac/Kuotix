package com.kuotix.app.feature.converter

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.kuotix.app.core.finance.Money
import com.kuotix.app.core.network.RateDto
import com.kuotix.app.feature.main.MainUiState
import com.kuotix.app.feature.main.MainViewModel
import com.kuotix.app.ui.components.AppCard
import com.kuotix.app.ui.components.AppField
import com.kuotix.app.ui.components.EmptyState
import com.kuotix.app.ui.components.InlineMessage
import com.kuotix.app.ui.components.PrimaryButton
import com.kuotix.app.ui.components.SecondaryButton
import com.kuotix.app.ui.components.SectionTitle
import com.kuotix.app.ui.theme.LocalKuotixPalette
import kotlinx.coroutines.launch
import java.math.BigDecimal

private val CURRENCIES = listOf("USD", "VES", "EUR")

@Composable
fun ConverterScreen(viewModel: MainViewModel, state: MainUiState, privacy: Boolean) {
    val p = LocalKuotixPalette.current
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    var amountText by remember { mutableStateOf("100") }
    var from by remember { mutableStateOf("USD") }
    var to by remember { mutableStateOf("VES") }
    var source by remember { mutableStateOf("bcv") }
    var localMessage by remember { mutableStateOf<String?>(null) }

    val dash = state.dashboard
    val rates = dash?.rates ?: emptyList()
    val amount = Money.parseAmount(amountText) ?: Money.ZERO
    val converted = convert(amount, from, to, source, rates)
    val rateUsed = Money.bsRate(to, source, rates)

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        state.error?.let { InlineMessage(it, isError = true, onDismiss = viewModel::dismissError) }
        state.message?.let { InlineMessage(it, onDismiss = viewModel::consumeMessage) }
        localMessage?.let { InlineMessage(it, onDismiss = { localMessage = null }) }

        if (dash == null) {
            EmptyState(title = "Cargando tasas...", message = state.error)
            return@Column
        }

        // Tasas de referencia (solo lectura; escritas desde ve.dolarapi.com)
        val bcv = Money.bcvRate(rates)
        val paralelo = Money.paraleloRate(rates)
        val euro = Money.euroRate(rates)
        val brecha = Money.brechaPercent(paralelo, bcv)
        SectionTitle("Tasas de referencia", "Obtener tasas") { viewModel.refreshRates() }
        AppCard {
            RateRow("BCV (Oficial)", "Bs. ${Money.formatNumber(bcv)} por USD", p.accent)
            RateRow("Paralelo / Promedio", "Bs. ${Money.formatNumber(paralelo)} por USD", p.warning)
            RateRow("Euro (BCV)", "Bs. ${Money.formatNumber(euro)} por EUR", p.muted)
            RateRow("Brecha cambiaria", "${Money.formatNumber(brecha)} %", p.danger)
            Text(
                "Fuente: ve.dolarapi.com · sin edición manual" +
                    (rates.firstOrNull()?.sourceUpdatedAt?.take(16)?.let { " · $it" } ?: ""),
                style = MaterialTheme.typography.labelSmall,
                color = p.muted
            )
        }

        // Calculadora bidireccional
        SectionTitle("Calculadora")
        AppCard(accent = p.accent) {
            AppField(value = amountText, onValueChange = { amountText = it }, label = "Monto a convertir")
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                CURRENCIES.forEach { c -> FilterChip(selected = from == c, onClick = { from = c }, label = { Text(c) }) }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconButton(onClick = {
                    val oldFrom = from
                    from = to
                    to = oldFrom
                }) {
                    Icon(Icons.Filled.SwapVert, "Invertir monedas", tint = p.accent)
                }
                Text("A", style = MaterialTheme.typography.labelMedium, color = p.muted)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CURRENCIES.forEach { c -> FilterChip(selected = to == c, onClick = { to = c }, label = { Text(c) }) }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(selected = source == "bcv", onClick = { source = "bcv" }, label = { Text("Tasa BCV") })
                FilterChip(selected = source == "paralelo", onClick = { source = "paralelo" }, label = { Text("Tasa Paralelo") })
            }
            Text(
                Money.format(converted, to, privacy),
                style = MaterialTheme.typography.headlineMedium,
                color = p.accent
            )
            Text(
                "Tasa aplicada: Bs. ${Money.formatNumber(Money.bsRate(from, source, rates))} por $from",
                style = MaterialTheme.typography.bodySmall,
                color = p.muted
            )
            if (from != "VES" && to != "VES") {
                Text(
                    "Equivalente en Bs: ${Money.format(Money.toVes(converted, rateUsed), "VES", privacy)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = p.muted
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SecondaryButton("Copiar resultado", onClick = {
                    clipboard.setText(AnnotatedString("${Money.formatNumber(amount)} $from = ${Money.formatNumber(converted)} $to"))
                    localMessage = "Resultado copiado"
                }, modifier = Modifier.weight(1f))
            }
            PrimaryButton("Guardar como gasto", onClick = {
                if (converted <= Money.ZERO) {
                    localMessage = "Introduce un monto válido."
                } else {
                    scope.launch {
                        val ok = viewModel.addTransaction(
                            type = "expense",
                            amount = converted,
                            currency = to,
                            note = "Conversión $from → $to",
                            account = "Conversor"
                        )
                        if (ok) localMessage = "Gasto guardado con la tasa del día."
                    }
                }
            })
        }
    }
}

@Composable
private fun RateRow(label: String, value: String, valueColor: androidx.compose.ui.graphics.Color) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Text(value, style = MaterialTheme.typography.titleSmall, color = valueColor)
    }
}

private fun convert(amount: BigDecimal, from: String, to: String, source: String, rates: List<RateDto>): BigDecimal {
    if (from == to) return amount
    val ves = Money.toVes(amount, Money.bsRate(from, source, rates))
    return if (to == "VES") ves else Money.round(ves / Money.bsRate(to, source, rates))
}
