package com.kuotix.app.feature.home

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
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.text.NumberFormat
import java.util.Locale

@Composable
fun HomeScreen(viewModel: HomeViewModel, onOpenMovements: () -> Unit = {}) {
    val state by viewModel.uiState.collectAsState()
    val ve = Locale("es", "VE")
    val nf = NumberFormat.getNumberInstance(ve).apply { minimumFractionDigits = 2; maximumFractionDigits = 2 }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Inicio", style = MaterialTheme.typography.headlineSmall)
            if (state.userName.isNotBlank()) Text("Hola, ${state.userName}", style = MaterialTheme.typography.bodyMedium)
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondary)) {
                Column(Modifier.padding(16.dp)) {
                    Text("Balance total", style = MaterialTheme.typography.titleMedium)
                    Text("US$ 0,00", style = MaterialTheme.typography.headlineMedium)
                    Text("Movimientos registrados: ${state.recentTransactions.size}${if (state.recentTransactions.size == 5) "+" else ""}", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Tasas del día", style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = viewModel::refresh) { Text("Actualizar") }
            }
            if (state.offlineNotice != null) Text(state.offlineNotice!!, color = MaterialTheme.colorScheme.tertiary, style = MaterialTheme.typography.bodySmall)
            if (state.error != null) Text(state.error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            if (state.syncMessage != null) Text(state.syncMessage!!, style = MaterialTheme.typography.bodySmall)
        }
        if (state.loading && state.rates.isEmpty()) {
            item { Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) { CircularProgressIndicator() } }
        }
        if (!state.loading && state.rates.isEmpty() && state.error == null) {
            item { Text("No hay tasas guardadas todavía.", style = MaterialTheme.typography.bodyMedium) }
        }
        items(state.rates) { rate ->
            val symbol = when (rate.currency.uppercase()) { "USD" -> "US$"; "EUR" -> "€"; else -> rate.currency }
            Card(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text("${rate.currency} · ${rate.name ?: rate.source}", style = MaterialTheme.typography.titleSmall)
                        Text("Fuente: ${rate.source}", style = MaterialTheme.typography.bodySmall)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Bs. ${nf.format(rate.average)}", style = MaterialTheme.typography.titleMedium)
                        Text(rate.sourceUpdatedAt?.take(10) ?: "Sin fecha", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Movimientos recientes", style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = onOpenMovements) { Text("Ver todos") }
            }
        }
        if (state.recentTransactions.isEmpty()) {
            item { Text("Sin movimientos aún.", style = MaterialTheme.typography.bodyMedium) }
        } else {
            items(state.recentTransactions) { tx ->
                Card(Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text(if (tx.type == "income") "Ingreso" else "Gasto", style = MaterialTheme.typography.titleSmall)
                            Text(if (tx.pendingSync) "Pendiente de sincronizar" else "Sincronizado", style = MaterialTheme.typography.bodySmall)
                        }
                        Text("${tx.currency} ${tx.amount}", style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        }
        item {
            Button(onClick = onOpenMovements, modifier = Modifier.fillMaxWidth()) { Text("Registrar movimiento") }
            Spacer(Modifier.height(24.dp))
        }
    }
}