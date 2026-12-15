package com.kuotix.app.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun SettingsScreen(
    userName: String?,
    userEmail: String?,
    role: String?,
    versionLabel: String,
    onLogout: () -> Unit,
    onOpenAdmin: (() -> Unit)? = null
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Ajustes", style = MaterialTheme.typography.headlineSmall)

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Cuenta", style = MaterialTheme.typography.titleMedium)
                Text("Nombre: ${userName ?: "-"}")
                Text("Correo: ${userEmail ?: "-"}")
                Text("Rol: ${role ?: "-"}")
            }
        }

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("App", style = MaterialTheme.typography.titleMedium)
                Text("Versión instalada: $versionLabel")
                Text("Moneda base: USD (configurable en fases siguientes)")
                Text("Notificaciones y seguridad activas")
            }
        }

        if (role == "owner" && onOpenAdmin != null) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Administración", style = MaterialTheme.typography.titleMedium)
                    Text("Gestiona dispositivos vinculados a las cuentas.")
                    OutlinedButton(onClick = onOpenAdmin) { Text("Abrir dispositivos") }
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        Button(onClick = onLogout, modifier = Modifier.fillMaxWidth()) {
            Text("Cerrar sesión")
        }
    }
}