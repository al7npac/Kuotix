package com.kuotix.app.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kuotix.app.BuildConfig

@Composable
fun SettingsScreen(
    userName: String,
    userEmail: String,
    role: String,
    onLogout: () -> Unit
) {
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Ajustes", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(8.dp))
        Text("Cuenta", style = MaterialTheme.typography.titleMedium)
        Text(userName.ifBlank { "Usuario" })
        Text(userEmail)
        Text("Rol: $role")
        Spacer(Modifier.height(16.dp))
        Text("App", style = MaterialTheme.typography.titleMedium)
        Text("Versión instalada: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
        Text("Moneda base: USD")
        Spacer(Modifier.height(24.dp))
        Button(onClick = onLogout) { Text("Cerrar sesión") }
    }
}