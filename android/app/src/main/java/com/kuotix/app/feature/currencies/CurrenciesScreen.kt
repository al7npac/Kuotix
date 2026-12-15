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
import androidx.compose.material3.Card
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
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.util.Locale

@Composable
fun CurrenciesScreen(viewModel: HomeViewModel) {
    val state by viewModel.uiState.collectAsState()
    var amountText by remember { mutableStateOf("100") }
    val ve = Locale("es", "VE")
    val nf = NumberFormat.getNumberInstance(ve).apply { minimumFractionDigits = 2; maximumFractionDigits = 2 }
    val amount = amountText.replace(".", "").replace(",", ".").toBigDecimalOrNull() ?: BigDecimal.ZERO

    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text("Monedas y tasas", style = MaterialTheme.typography.headlineSmall)
            Text("Tasa = bolívares por 1 unidad.", style = MaterialTheme.typography.bodySmall)
        }
        item {
            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it },
                label = { Text("Monto a convertir") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Tasas", style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = viewModel::refresh) { Text("Actualizar") }
            }
            if (state.offlineNotice != null) Text(state.offlineNotice!!, color = MaterialTheme.colorScheme.tertiary)
        }
        items(state.rates) { rate ->
            val bs = amount.multiply(BigDecimal.valueOf(rate.average)).setScale(2, RoundingMode.HALF_UP)
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("${rate.currency} (${rate.name ?: rate.source})", style = MaterialTheme.typography.titleSmall)
                    Text("1 ${rate.currency} = Bs. ${nf.format(rate.average)}", style = MaterialTheme.typography.bodyMedium)
                    Text("${nf.format(amount)} ${rate.currency} = Bs. ${nf.format(bs)}", style = MaterialTheme.typography.bodyLarge)
                    Text("Actualización: ${rate.sourceUpdatedAt ?: "sin fecha"}", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        if (state.rates.isEmpty()) item { Text("Sin tasas disponibles. Conéctate para cargarlas.") }
    }
}