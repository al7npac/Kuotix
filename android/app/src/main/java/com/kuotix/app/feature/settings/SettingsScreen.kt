package com.kuotix.app.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kuotix.app.ui.components.AppCard
import com.kuotix.app.ui.components.ScreenHeader
import com.kuotix.app.ui.components.SecondaryButton
import com.kuotix.app.ui.components.ThemeSelector

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    userName: String?,
    userEmail: String?,
    role: String?,
    versionLabel: String,
    onLogout: () -> Unit,
    onOpenAdmin: (() -> Unit)? = null
) {
    val theme by viewModel.theme.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ScreenHeader(
            title = "Ajustes",
            subtitle = "Personaliza Kuotix y gestiona tu cuenta."
        )

        ThemeSelector(
            settings = theme,
            onModeChange = viewModel::setThemeMode,
            onPaletteChange = viewModel::setThemePalette
        )

        AppCard {
            Text("Cuenta", style = MaterialTheme.typography.titleMedium)
            Text("Nombre: ${userName ?: "-"}")
            Text("Correo: ${userEmail ?: "-"}")
            Text("Rol: ${role ?: "-"}")
        }

        AppCard {
            Text("App", style = MaterialTheme.typography.titleMedium)
            Text("Versión instalada: $versionLabel")
            Text("Moneda base: USD")
            Text("Notificaciones y seguridad activas")
        }

        if (role == "owner" && onOpenAdmin != null) {
            AppCard {
                Text("Administración", style = MaterialTheme.typography.titleMedium)
                Text("Gestiona los dispositivos vinculados a las cuentas.")
                OutlinedButton(onClick = onOpenAdmin) { Text("Abrir dispositivos") }
            }
        }

        SecondaryButton(text = "Cerrar sesión", onClick = onLogout)
    }
}
