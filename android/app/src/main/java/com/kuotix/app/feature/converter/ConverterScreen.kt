package com.kuotix.app.feature.converter

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kuotix.app.core.finance.Money
import com.kuotix.app.core.network.RateDto
import com.kuotix.app.feature.main.MainUiState
import com.kuotix.app.feature.main.MainViewModel
import com.kuotix.app.ui.components.AppCard
import com.kuotix.app.ui.components.AppField
import com.kuotix.app.ui.components.EmptyState
import com.kuotix.app.ui.components.InlineMessage
import com.kuotix.app.ui.components.MetricTile
import com.kuotix.app.ui.components.PrimaryButton
import com.kuotix.app.ui.components.SectionTitle
import com.kuotix.app.ui.components.SecondaryButton
import com.kuotix.app.ui.components.TileShape
import com.kuotix.app.ui.theme.LocalKuotixPalette
import kotlinx.coroutines.launch
import java.math.BigDecimal

private val CURRENCIES = listOf("USD", "VES", "EUR")

@Composable
fun ConverterScreen(viewModel: MainViewModel, state: MainUiState, privacy: Boolean) {
    val p = LocalKuotixPalette.current
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    var amountText by remember { mutableStateOf("50") }
    var from by remember { mutableStateOf("USD") }
    var to by remember { mutableStateOf("VES") }
    var source by remember { mutableStateOf("bcv") }
    var localMessage by remember { mutableStateOf<String?>(null) }

    val dash = state.dashboard
    val rates = dash?.rates ?: emptyList()
    val amount = Money.parseAmount(amountText) ?: Money.ZERO
    val converted = convert(amount, from, to, source, rates)

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricTile(
                    label = "BCV (Oficial)",
                    value = "Bs. ${formatNumber(bcv, privacy)}",
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "Paralelo / Prom.",
                    value = "Bs. ${formatNumber(paralelo, privacy)}",
                    modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricTile(
                    label = "Euro (BCV)",
                    value = "Bs. ${formatNumber(euro, privacy)}",
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "Brecha cambiaria",
                    value = "${formatNumber(brecha, privacy)} %",
                    valueColor = p.warning,
                    softColor = p.warningSoft,
                    modifier = Modifier.weight(1f)
                )
            }
            Text(
                "Fuente: ve.dolarapi.com Â· sin ediciÃ³n manual" +
                    (rates.firstOrNull()?.sourceUpdatedAt?.take(16)?.let { " Â· $it" } ?: ""),
                style = MaterialTheme.typography.labelSmall,
                color = p.muted
            )
        }

        // Calculadora rÃ¡pida
        SectionTitle("Calculadora rÃ¡pida")
        AppCard(accent = p.accent) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(selected = source == "bcv", onClick = { source = "bcv" }, label = { Text("Usar Tasa BCV") })
                FilterChip(selected = source == "paralelo", onClick = { source = "paralelo" }, label = { Text("Usar Tasa Paralelo") })
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    CURRENCIES.forEach { c ->
                        FilterChip(selected = from == c, onClick = { from = c }, label = { Text(c) })
                    }
                }
                AppField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = "Monto",
                    modifier = Modifier.weight(1.4f)
                )
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                Button(
                    onClick = {
                        val oldFrom = from
                        from = to
                        to = oldFrom
                    },
                    modifier = Modifier.size(40.dp),
                    shape = CircleShape,
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = p.accent, contentColor = p.onAccent)
                ) {
                    Icon(Icons.Filled.SwapVert, "Invertir monedas", modifier = Modifier.size(18.dp))
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = TileShape,
                colors = CardDefaults.cardColors(containerColor = p.accentSoft, contentColor = p.onBackground)
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        CURRENCIES.forEach { c ->
                            FilterChip(selected = to == c, onClick = { to = c }, label = { Text(c) })
                        }
                    }
                    Text(
                        Money.format(converted, to, privacy),
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = p.accent
                    )
                }
            }

            val usdSourceRate = Money.bsRate("USD", source, rates)
            val usdBase = when (from) {
                "USD" -> amount
                "VES" -> if (usdSourceRate > Money.ZERO) Money.round(amount / usdSourceRate) else Money.ZERO
                else -> if (usdSourceRate > Money.ZERO) Money.round(Money.toVes(amount, euro) / usdSourceRate) else Money.ZERO
            }
            val valBcv = Money.toVes(usdBase, bcv)
            val valPar = Money.toVes(usdBase, paralelo)
            ComparisonRow("Pagando a tasa BCV", "Bs. ${formatNumber(valBcv, privacy)}", p.onBackground)
            ComparisonRow("Pagando a tasa Paralelo", "Bs. ${formatNumber(valPar, privacy)}", p.warning)
            ComparisonRow("Diferencia cambiaria", "Bs. ${formatNumber((valPar - valBcv).abs(), privacy)}", p.accent)

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SecondaryButton("Copiar", onClick = {
                    clipboard.setText(AnnotatedString("${formatNumber(converted, privacy)} $to"))
                    localMessage = "Resultado copiado"
                }, modifier = Modifier.weight(1f))
                PrimaryButton("Guardar gasto", onClick = {
                    if (converted <= Money.ZERO) {
                        localMessage = "Introduce un monto vÃ¡lido."
                    } else {
                        scope.launch {
                            val ok = viewModel.addTransaction(
                                type = "expense",
                                amount = converted,
                                currency = to,
                                note = "ConversiÃ³n $from â†’ $to",
                                account = "Conversor"
                            )
                            if (ok) localMessage = "Gasto guardado con la tasa del dÃ­a."
                        }
                    }
                }, modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(2.dp))
        }
    }
}

@Composable
private fun ComparisonRow(label: String, value: String, valueColor: androidx.compose.ui.graphics.Color) {
    val p = LocalKuotixPalette.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = p.muted)
        Text(value, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold), color = valueColor)
    }
}

private fun formatNumber(value: BigDecimal, privacy: Boolean): String =
    if (privacy) "â€¢â€¢â€¢â€¢â€¢â€¢" else Money.formatNumber(value)

private fun convert(amount: BigDecimal, from: String, to: String, source: String, rates: List<RateDto>): BigDecimal {
    if (from == to) return amount
    val ves = Money.toVes(amount, Money.bsRate(from, source, rates))
    return if (to == "VES") ves else Money.round(ves / Money.bsRate(to, source, rates))
}
