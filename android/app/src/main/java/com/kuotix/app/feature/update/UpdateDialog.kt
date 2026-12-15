package com.kuotix.app.feature.update

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kuotix.app.core.update.UpdateRules
import com.kuotix.app.core.update.UpdateUiState

@Composable
fun UpdateDialog(
    state: UpdateUiState,
    onUpdate: () -> Unit,
    onLater: () -> Unit,
    onRetry: () -> Unit,
    onPermission: () -> Unit,
    onDismiss: () -> Unit
) {
    when (state) {
        UpdateUiState.Idle, UpdateUiState.Checking -> return

        is UpdateUiState.Available -> {
            val info = state.info
            AlertDialog(
                onDismissRequest = if (state.mandatory) { {} } else onLater,
                title = { Text(if (state.mandatory) "Actualización obligatoria" else "Hay una actualización") },
                text = {
                    Text("Versión ${info.latestVersionName} (${info.latestVersionCode})")
                    Spacer(Modifier.height(8.dp))
                    Text(UpdateRules.notesPreview(info.notes))
                },
                confirmButton = {
                    Button(onClick = onUpdate) { Text("Actualizar ahora") }
                },
                dismissButton = if (state.mandatory) null else {
                    { TextButton(onClick = onLater) { Text("Más tarde") } }
                }
            )
        }

        is UpdateUiState.Downloading -> {
            AlertDialog(
                onDismissRequest = {},
                title = { Text("Descargando actualización") },
                text = {
                    Text(if (state.progress >= 0) "Progreso: ${state.progress}%" else "Descargando APK…")
                    Spacer(Modifier.height(8.dp))
                    if (state.progress >= 0) {
                        LinearProgressIndicator(
                            progress = { state.progress / 100f },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                },
                confirmButton = {}
            )
        }

        is UpdateUiState.InstallPermissionNeeded -> {
            AlertDialog(
                onDismissRequest = if (state.mandatory) { {} } else onLater,
                title = { Text("Permiso de instalación") },
                text = {
                    Text(
                        "Android necesita permiso para instalar apps desconocidas. " +
                            "Activa «Permitir instalación de apps desconocidas» para Kuotix " +
                            "y vuelve a la app; la instalación continuará automáticamente."
                    )
                },
                confirmButton = {
                    Button(onClick = onPermission) { Text("Activar permiso") }
                },
                dismissButton = if (state.mandatory) null else {
                    { TextButton(onClick = onLater) { Text("Más tarde") } }
                }
            )
        }

        is UpdateUiState.Error -> {
            AlertDialog(
                onDismissRequest = onDismiss,
                title = { Text("No se pudo actualizar") },
                text = { Text(state.message) },
                confirmButton = {
                    Button(onClick = onRetry) { Text("Reintentar") }
                },
                dismissButton = {
                    TextButton(onClick = onDismiss) { Text("Cerrar") }
                }
            )
        }
    }
}
