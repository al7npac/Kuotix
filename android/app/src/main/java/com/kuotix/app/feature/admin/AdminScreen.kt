package com.kuotix.app.feature.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
import com.kuotix.app.core.network.DeviceDto
import com.kuotix.app.ui.components.AppCard
import com.kuotix.app.ui.components.EmptyState
import com.kuotix.app.ui.components.ErrorBanner
import com.kuotix.app.ui.components.ScreenHeader

@Composable
fun AdminScreen(viewModel: AdminViewModel) {
    val state by viewModel.uiState.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    var filter by remember { mutableStateOf("all") }

    LaunchedEffect(state.message) {
        state.message?.let {
            snackbar.showSnackbar(it)
            viewModel.consumeMessage()
        }
    }

    Scaffold(snackbarHost = { SnackbarHost(snackbar) }) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ScreenHeader(
                title = "Dispositivos",
                subtitle = "Administra el acceso a tu cuenta.",
                action = {
                    TextButton(onClick = viewModel::refreshUsers, enabled = !state.loading) {
                        Text(if (state.loading) "Cargando..." else "Actualizar")
                    }
                }
            )

            if (state.error != null) {
                ErrorBanner(message = state.error!!, onRetry = viewModel::refreshUsers)
            }

            if (state.users.size > 1) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.users.forEach { user ->
                        FilterChip(
                            selected = state.selectedUserId == user.id,
                            onClick = { viewModel.selectUser(user.id) },
                            label = { Text(user.name) }
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("all" to "Todos", "pending" to "Pendientes", "active" to "Activos", "blocked" to "Bloqueados").forEach { (value, label) ->
                    FilterChip(
                        selected = filter == value,
                        onClick = { filter = value },
                        label = { Text(label) }
                    )
                }
            }

            val devices = state.devices.filter { device ->
                when (filter) {
                    "pending" -> device.status == "pending"
                    "active" -> device.status == "active" || device.status == "approved"
                    "blocked" -> device.status == "blocked"
                    else -> true
                }
            }

            if (devices.isEmpty()) {
                EmptyState(
                    title = "No hay dispositivos en esta vista",
                    message = "Selecciona otro usuario o actualiza la lista."
                )
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(devices, key = { it.deviceUuid ?: it.uuid ?: it.id ?: 0 }) { device ->
                        DeviceCard(
                            device = device,
                            onApprove = { device.deviceUuid?.let(viewModel::approve) ?: device.uuid?.let(viewModel::approve) },
                            onBlock = { device.deviceUuid?.let(viewModel::block) ?: device.uuid?.let(viewModel::block) },
                            onUnblock = { device.deviceUuid?.let(viewModel::unblock) ?: device.uuid?.let(viewModel::unblock) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DeviceCard(
    device: DeviceDto,
    onApprove: () -> Unit,
    onBlock: () -> Unit,
    onUnblock: () -> Unit
) {
    AppCard {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(device.name ?: "Dispositivo", style = MaterialTheme.typography.titleMedium)
            Text(statusEs(device.status), style = MaterialTheme.typography.labelMedium)
        }
        Text(device.model ?: "Modelo desconocido", style = MaterialTheme.typography.bodySmall)
        Text(device.deviceUuid ?: device.uuid ?: "-", style = MaterialTheme.typography.bodySmall)
        if (!device.blockedReason.isNullOrBlank()) {
            Text(device.blockedReason!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (device.status == "pending") {
                TextButton(onClick = onApprove) { Text("Aprobar") }
            }
            if (device.status == "blocked") {
                TextButton(onClick = onUnblock) { Text("Desbloquear") }
            } else {
                TextButton(onClick = onBlock) { Text("Bloquear") }
            }
        }
    }
}

private fun statusEs(status: String): String = when (status) {
    "active", "approved" -> "Activo"
    "blocked" -> "Bloqueado"
    else -> "Pendiente"
}
