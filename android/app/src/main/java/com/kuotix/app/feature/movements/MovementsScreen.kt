package com.kuotix.app.feature.movements

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.kuotix.app.core.database.TransactionEntity
import com.kuotix.app.ui.components.AppCard
import com.kuotix.app.ui.components.EmptyState
import com.kuotix.app.ui.components.ScreenHeader
import java.text.NumberFormat
import java.util.Locale

@Composable
fun MovementsScreen(viewModel: MovementsViewModel) {
    val state by viewModel.uiState.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    var showForm by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<TransactionEntity?>(null) }

    LaunchedEffect(state.message) {
        state.message?.let {
            snackbar.showSnackbar(it)
            viewModel.consumeMessage()
        }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(onClick = { editing = null; showForm = true }) { Text("+") }
        },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ScreenHeader(
                title = "Movimientos",
                subtitle = "Ingresos y gastos guardados en tu dispositivo.",
                action = {
                    TextButton(onClick = viewModel::syncNow, enabled = !state.loading) {
                        Text(if (state.loading) "Sincronizando..." else "Sincronizar")
                    }
                }
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = state.filterType == null, onClick = { viewModel.setFilter(null) }, label = { Text("Todos") })
                FilterChip(selected = state.filterType == "income", onClick = { viewModel.setFilter("income") }, label = { Text("Ingresos") })
                FilterChip(selected = state.filterType == "expense", onClick = { viewModel.setFilter("expense") }, label = { Text("Gastos") })
            }

            if (state.transactions.isEmpty()) {
                EmptyState(
                    title = "No hay movimientos todavía",
                    message = "Toca + para registrar el primero.",
                    actionLabel = "Nuevo movimiento",
                    onAction = { editing = null; showForm = true }
                )
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(state.transactions, key = { it.uuid }) { tx ->
                        val categoryName = state.categories.firstOrNull { it.uuid == tx.categoryUuid }?.name
                        TransactionCard(
                            tx = tx,
                            categoryName = categoryName,
                            onEdit = { editing = tx; showForm = true },
                            onDelete = { viewModel.deleteTransaction(tx.uuid) }
                        )
                    }
                }
            }
        }
    }

    if (showForm) {
        TransactionFormDialog(
            initial = editing,
            onDismiss = { showForm = false },
            onSave = { type, amount, currency, note ->
                viewModel.saveTransaction(editing?.uuid, type, amount, currency, null, note)
                showForm = false
            }
        )
    }
}

@Composable
private fun TransactionCard(
    tx: TransactionEntity,
    categoryName: String?,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val nf = NumberFormat.getNumberInstance(Locale("es", "VE")).apply {
        minimumFractionDigits = 2
        maximumFractionDigits = 2
    }
    val amount = tx.amount.toBigDecimalOrNull()

    AppCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(if (tx.type == "income") "Ingreso" else "Gasto", style = MaterialTheme.typography.titleSmall)
            Text(
                "${tx.currency} ${if (amount != null) nf.format(amount) else tx.amount}",
                style = MaterialTheme.typography.titleMedium
            )
        }
        Text(categoryName ?: "Sin categoría", style = MaterialTheme.typography.bodySmall)
        if (!tx.note.isNullOrBlank()) {
            Text(tx.note!!, style = MaterialTheme.typography.bodySmall)
        }
        Text(
            if (tx.pendingSync) "Pendiente de sincronizar" else "Sincronizado",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton(onClick = onEdit) { Text("Editar") }
            TextButton(onClick = onDelete) { Text("Eliminar") }
        }
    }
}

@Composable
private fun TransactionFormDialog(
    initial: TransactionEntity?,
    onDismiss: () -> Unit,
    onSave: (type: String, amount: String, currency: String, note: String?) -> Unit
) {
    var type by remember { mutableStateOf(initial?.type ?: "expense") }
    var amount by remember { mutableStateOf(initial?.amount ?: "") }
    var currency by remember { mutableStateOf(initial?.currency ?: "USD") }
    var note by remember { mutableStateOf(initial?.note ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Nuevo movimiento" else "Editar movimiento") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = type == "expense", onClick = { type = "expense" }, label = { Text("Gasto") })
                    FilterChip(selected = type == "income", onClick = { type = "income" }, label = { Text("Ingreso") })
                }
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it },
                    label = { Text("Monto") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("USD", "EUR", "VES").forEach { c ->
                        FilterChip(selected = currency == c, onClick = { currency = c }, label = { Text(c) })
                    }
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Nota (opcional)") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = { Button(onClick = { onSave(type, amount, currency, note) }) { Text("Guardar") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}
