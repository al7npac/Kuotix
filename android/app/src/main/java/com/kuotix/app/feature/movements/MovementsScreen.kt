package com.kuotix.app.feature.movements

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kuotix.app.core.finance.Money
import com.kuotix.app.feature.main.MainUiState
import com.kuotix.app.feature.main.MainViewModel
import com.kuotix.app.feature.main.TransactionModal
import com.kuotix.app.feature.main.dayGroupLabel
import com.kuotix.app.ui.components.AppCard
import com.kuotix.app.ui.components.AppField
import com.kuotix.app.ui.components.EmptyState
import com.kuotix.app.ui.components.IconTile
import com.kuotix.app.ui.components.InlineMessage
import com.kuotix.app.ui.components.Pill
import com.kuotix.app.ui.theme.LocalKuotixPalette
import kotlinx.coroutines.launch

@Composable
fun MovementsScreen(viewModel: MainViewModel, state: MainUiState, privacy: Boolean) {
    val p = LocalKuotixPalette.current
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("all") }
    var showModal by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<String?>(null) }

    val dash = state.dashboard
    val bcv = dash?.let { Money.bcvRate(it.rates) } ?: Money.bcvRate(emptyList())

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        state.error?.let { InlineMessage(it, isError = true, onDismiss = viewModel::dismissError) }
        state.message?.let { InlineMessage(it, onDismiss = viewModel::consumeMessage) }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Movimientos", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold))
                Text("Historial en USD con tasa guardada", style = MaterialTheme.typography.bodySmall, color = p.muted)
            }
            androidx.compose.material3.Button(
                onClick = { showModal = true },
                shape = com.kuotix.app.ui.components.TileShape,
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp)
            ) { Text("+ Agregar", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)) }
        }

        AppField(value = query, onValueChange = { query = it }, label = "Buscar supermercado, Cashea, préstamo...")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("all" to "Todos", "income" to "Ingresos", "expense" to "Gastos").forEach { (value, label) ->
                FilterChip(selected = filter == value, onClick = { filter = value }, label = { Text(label) })
            }
        }

        if (dash == null) {
            EmptyState(title = "Cargando movimientos...", message = state.error)
            return@Column
        }

        val filtered = dash.transactions.filter { tx ->
            (filter == "all" || tx.type == filter) &&
                (query.isBlank() || (tx.note ?: "").contains(query, true) || tx.currency.contains(query, true) || tx.amount.contains(query))
        }.groupBy { dayGroupLabel(it.occurredAt ?: it.createdAt) }

        if (filtered.isEmpty()) {
            EmptyState(
                title = "Sin movimientos",
                message = if (dash.transactions.isEmpty()) "Registra tu primer ingreso o gasto." else "No hay resultados para este filtro.",
                actionLabel = "+ Agregar",
                onAction = { showModal = true }
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                filtered.forEach { (day, items) ->
                    item(key = "header_$day") {
                        Text(
                            day.uppercase(),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = p.muted,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }
                    items(items, key = { it.uuid }) { tx ->
                        val amount = Money.bd(tx.amount)
                        val rate = Money.bd(tx.rateUsed)
                        val usd = Money.toUsd(amount, rate, bcv)
                        val isIncome = tx.type == "income"
                        val title = tx.note?.substringBefore(" · ") ?: if (isIncome) "Ingreso" else "Gasto"
                        val account = tx.note?.substringAfter(" · ", "")?.takeIf { it.isNotBlank() && it != tx.note }
                        AppCard {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                IconTile(
                                    label = title.take(1),
                                    color = if (isIncome) p.accent else p.muted,
                                    softColor = if (isIncome) p.accentSoft else p.background
                                )
                                Column(Modifier.weight(1f)) {
                                    Text(title, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), maxLines = 1)
                                    Text(
                                        listOfNotNull(account, tx.currency, "Tasa Bs. ${Money.formatNumber(rate)}").joinToString(" · "),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = p.muted
                                    )
                                    Text(
                                        "USD ${Money.formatNumber(usd)}" +
                                            if (!tx.currency.equals("VES", true)) " · ${Money.format(Money.toVes(amount, rate), "VES", privacy)}" else "",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = p.muted
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        (if (isIncome) "+" else "-") + Money.format(amount, tx.currency, privacy),
                                        color = if (isIncome) p.accent else p.danger,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.ExtraBold)
                                    )
                                    Pill(
                                        text = if (isIncome) "Ingreso" else "Gasto",
                                        color = if (isIncome) p.accent else p.danger,
                                        softColor = if (isIncome) p.accentSoft else p.dangerSoft
                                    )
                                }
                                if (pendingDelete == tx.uuid) {
                                    IconButton(onClick = {
                                        pendingDelete = null
                                        scope.launch { viewModel.deleteTransaction(tx.uuid) }
                                    }) {
                                        Icon(Icons.Filled.DeleteOutline, "Confirmar eliminación", tint = p.danger)
                                    }
                                } else {
                                    IconButton(onClick = { pendingDelete = tx.uuid }, modifier = Modifier.size(36.dp)) {
                                        Icon(Icons.Filled.DeleteOutline, "Eliminar", tint = p.muted, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(4.dp))
    }

    if (showModal && dash != null) {
        TransactionModal(
            initialType = "expense",
            rates = dash.rates,
            defaultSource = dash.profile.defaultRateSource,
            onSave = { type, amount, currency, note, account -> viewModel.addTransaction(type, amount, currency, note, account) },
            onDismiss = { showModal = false }
        )
    }
}
