package com.kuotix.app.feature.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import com.kuotix.app.ui.components.InlineMessage
import com.kuotix.app.ui.components.Pill
import com.kuotix.app.ui.components.SectionTitle
import com.kuotix.app.ui.components.SecondaryButton
import com.kuotix.app.ui.theme.LocalKuotixPalette

@Composable
fun AdminScreen(viewModel: AdminViewModel) {
    val state by viewModel.uiState.collectAsState()
    val p = LocalKuotixPalette.current
    var filter by remember { mutableStateOf("all") }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        state.error?.let { InlineMessage(it, isError = true, onDismiss = viewModel::dismissError) }
        state.message?.let { InlineMessage(it, onDismiss = viewModel::consumeMessage) }

        SectionTitle("Dispositivos", "Recargar lista") { viewModel.reload() }
        Text("Aprueba o bloquea el acceso a tu cuenta.", style = MaterialTheme.typography.bodySmall, color = p.muted)

        if (state.users.size > 1) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                state.users.forEach { user ->
                    FilterChip(
                        selected = state.selectedUserId == user.id,
                        onClick = { viewModel.selectUser(user.id) },
                        label = { Text(user.name.ifBlank { user.email }) }
                    )
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("all" to "Todos", "pending" to "Pendientes", "active" to "Activos", "blocked" to "Bloqueados").forEach { (v, l) ->
                FilterChip(selected = filter == v, onClick = { filter = v }, label = { Text(l) })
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
                title = if (state.loading) "Cargando dispositivos..." else "No hay dispositivos en esta vista",
                message = if (state.loading) null else "Cambia el filtro o recarga la lista."
            )
        } else {
            devices.forEach { device ->
                DeviceCard(
                    device = device,
                    onApprove = { (device.deviceUuid ?: device.uuid)?.let { viewModel.setStatus(it, "active") } },
                    onBlock = { (device.deviceUuid ?: device.uuid)?.let { viewModel.setStatus(it, "blocked") } },
                    onUnblock = { (device.deviceUuid ?: device.uuid)?.let { viewModel.setStatus(it, "active") } }
                )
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
    val p = LocalKuotixPalette.current
    val active = device.status == "active" || device.status == "approved"
    AppCard {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(device.name ?: "Dispositivo", style = MaterialTheme.typography.titleSmall)
            Pill(
                text = statusEs(device.status),
                color = when (device.status) {
                    "active", "approved" -> p.accent
                    "blocked" -> p.danger
                    else -> p.warning
                },
                softColor = when (device.status) {
                    "active", "approved" -> p.accentSoft
                    "blocked" -> p.dangerSoft
                    else -> p.warningSoft
                }
            )
        }
        Text(device.model ?: "Modelo desconocido", style = MaterialTheme.typography.bodySmall, color = p.muted)
        Text(device.deviceUuid ?: device.uuid ?: "-", style = MaterialTheme.typography.labelSmall, color = p.muted)
        if (!device.blockedReason.isNullOrBlank()) {
            Text(device.blockedReason, style = MaterialTheme.typography.bodySmall, color = p.danger)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (device.status == "pending") SecondaryButton("Aprobar", onApprove, modifier = Modifier.weight(1f))
            if (device.status == "blocked") SecondaryButton("Desbloquear", onUnblock, modifier = Modifier.weight(1f))
            else if (!active || device.status == "active") SecondaryButton("Bloquear", onBlock, modifier = Modifier.weight(1f))
        }
    }
}

private fun statusEs(status: String): String = when (status) {
    "active", "approved" -> "Activo"
    "blocked" -> "Bloqueado"
    else -> "Pendiente"
}
