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
import com.kuotix.app.ui.components.AppCard
import com.kuotix.app.ui.components.EmptyState
import com.kuotix.app.ui.components.ErrorBanner
import com.kuotix.app.ui.components.MetricCard
import com.kuotix.app.ui.components.PrimaryButton
import com.kuotix.app.ui.components.ScreenHeader
import com.kuotix.app.ui.components.SectionHeader
import java.text.NumberFormat
import java.util.Locale

@Composable
fun HomeScreen(viewModel: HomeViewModel, onOpenMovements: () -> Unit = {}) {
    val state by viewModel.uiState.collectAsState()
    val nf = NumberFormat.getNumberInstance(Locale("es", "VE")).apply {
        minimumFractionDigits = 2
        maximumFractionDigits = 2
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenHeader(
                title = "Inicio",
                subtitle = if (state.userName.isNotBlank()) "Hola, ${state.userName}" else "Resumen de tus finanzas"
            )
        }

        item {
            MetricCard(
                label = "Balance total",
                value = "US$ 0,00",
                caption = "Movimientos registrados: ${state.recentTransactions.size}${if (state.recentTransactions.size == 5) "+" else ""}"
            )
        }

        item {
            AppCard {
                SectionHeader(
                    title = "Tasas del día",
                    action = { TextButton(onClick = viewModel::refresh) { Text("Actualizar") } }
                )
                if (state.offlineNotice != null) {
                    Text(
                        state.offlineNotice!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (state.syncMessage != null) {
                    Text(state.syncMessage!!, style = MaterialTheme.typography.bodySmall)
                }
                if (state.error != null) {
                    ErrorBanner(message = state.error!!, onRetry = viewModel::refresh)
                }
                if (state.loading && state.rates.isEmpty()) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                        CircularProgressIndicator()
                    }
                } else if (state.rates.isEmpty() && state.error == null) {
                    EmptyState("Sin tasas guardadas", "Conéctate para cargar las últimas tasas.")
                }
            }
        }

        items(state.rates) { rate ->
            AppCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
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
            SectionHeader(
                title = "Movimientos recientes",
                action = { TextButton(onClick = onOpenMovements) { Text("Ver todos") } }
            )
        }

        if (state.recentTransactions.isEmpty()) {
            item {
                EmptyState(
                    title = "Sin movimientos aún",
                    message = "Registra tu primer ingreso o gasto.",
                    actionLabel = "Registrar movimiento",
                    onAction = onOpenMovements
                )
            }
        } else {
            items(state.recentTransactions) { tx ->
                AppCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(if (tx.type == "income") "Ingreso" else "Gasto", style = MaterialTheme.typography.titleSmall)
                            Text(
                                if (tx.pendingSync) "Pendiente de sincronizar" else "Sincronizado",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text("${tx.currency} ${tx.amount}", style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }

        item {
            Spacer(Modifier.height(4.dp))
            PrimaryButton(text = "Registrar movimiento", onClick = onOpenMovements)
        }
    }
}
