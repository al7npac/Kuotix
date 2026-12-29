package com.kuotix.app.feature.currencies

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.kuotix.app.feature.home.HomeViewModel
import com.kuotix.app.ui.components.AppCard
import com.kuotix.app.ui.components.EmptyState
import com.kuotix.app.ui.components.ScreenHeader
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.util.Locale

@Composable
fun CurrenciesScreen(viewModel: HomeViewModel) {
    val state by viewModel.uiState.collectAsState()
    var amount by remember { mutableStateOf("1") }
    var targetCurrency by remember { mutableStateOf("VES") }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenHeader(
                title = "Monedas",
                subtitle = "Convierte con las tasas promedio guardadas en tu dispositivo."
            )
        }

        item {
            AppCard {
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it },
                    label = { Text("Monto") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("VES", "USD", "EUR").forEach { currency ->
                        TextButton(
                            onClick = { targetCurrency = currency },
                            enabled = currency != "USD"
                        ) { Text(currency) }
                    }
                }
            }
        }

        if (state.rates.isEmpty()) {
            item {
                EmptyState(
                    title = "Sin tasas disponibles",
                    message = "Actualiza el inicio con conexión para cargar las tasas."
                )
            }
        } else {
            items(state.rates, key = { it.currency }) { rate ->
                val value = runCatching<BigDecimal> {
                    amount.replace(",", ".").toBigDecimal()
                        .divide(rate.average.toBigDecimal(), 2, RoundingMode.HALF_UP)
                }.getOrNull()

                AppCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("USD a ${rate.currency}", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Tasa: ${nf().format(rate.average)} Bs",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Text(
                            if (value != null) nf().format(value) else "-",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }
            }
        }
    }
}

private fun nf(): NumberFormat = NumberFormat.getNumberInstance(Locale("es", "VE")).apply {
    minimumFractionDigits = 2
    maximumFractionDigits = 2
}
