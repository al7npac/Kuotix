package com.kuotix.app.feature.admin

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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kuotix.app.core.network.DeviceDto

@Composable
fun AdminScreen(viewModel: AdminViewModel) {
    val state by viewModel.uiState.collectAsState()
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(state.message) { state.message?.let { snackbar.showSnackbar(it); viewModel.consumeMessage() } }
    LaunchedEffect(state.error) { state.error?.let { snackbar.showSnackbar(it); viewModel.clearError() } }

    Scaffold(snackbarHost = { SnackbarHost(snackbar) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Dispositivos (Owner)", style = MaterialTheme.typography.headlineSmall)
                TextButton(onClick = viewModel::refreshUsers) { Text("Actualizar") }
            }
            Text("Aprueba o bloquea dispositivos por cuenta.", style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(8.dp))

            if (state.users.isEmpty() && !state.loading) {
                Text("No hay usuarios para administrar.")
                return@Column
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                state.users.take(4).forEach { user ->
                    FilterChip(
                        selected = state.selectedUserId == user.id,
                        onClick = { viewModel.selectUser(user.id) },
                        label = { Text(user.email.substringBefore("@")) }
                    )
                }
            }
            Spacer(Modifier.height(8.dp))

            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(state.devices, key = { (it.deviceUuid ?: it.uuid ?: it.id.toString()) }) { device ->
                    val uuid = device.deviceUuid ?: device.uuid.orEmpty()
                    DeviceCard(
                        device = device,
                        onApprove = { if (uuid.isNotBlank()) viewModel.approve(uuid) },
                        onBlock = { if (uuid.isNotBlank()) viewModel.block(uuid) },
                        onUnblock = { if (uuid.isNotBlank()) viewModel.unblock(uuid) }
                    )
                }
                if (state.devices.isEmpty() && !state.loading) {
                    item { Text("Sin dispositivos para este usuario.") }
                }
            }
        }
    }
}

@Composable
private fun DeviceCard(device: DeviceDto, onApprove: () -> Unit, onBlock: () -> Unit, onUnblock: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(device.name ?: device.model ?: "Dispositivo", style = MaterialTheme.typography.titleMedium)
            Text("Estado: ${statusEs(device.status)}", style = MaterialTheme.typography.bodyMedium)
            Text("UUID: ${device.deviceUuid ?: device.uuid ?: "-"}", style = MaterialTheme.typography.bodySmall)
            Text("Modelo: ${device.model ?: "-"} · Android: ${device.androidVersion ?: "-"} · App: ${device.appVersion ?: "-"}", style = MaterialTheme.typography.bodySmall)
            if (!device.blockedReason.isNullOrBlank()) Text("Motivo: ${device.blockedReason}", style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (device.status == "pending") Button(onClick = onApprove) { Text("Aprobar") }
                if (device.status != "blocked") OutlinedButton(onClick = onBlock) { Text("Bloquear") }
                if (device.status == "blocked") Button(onClick = onUnblock) { Text("Desbloquear") }
            }
        }
    }
}

private fun statusEs(status: String): String = when (status) {
    "pending" -> "Pendiente"
    "active" -> "Activo"
    "blocked" -> "Bloqueado"
    else -> status
}