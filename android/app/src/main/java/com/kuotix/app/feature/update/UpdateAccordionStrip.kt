package com.kuotix.app.feature.update

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.kuotix.app.BuildConfig
import com.kuotix.app.core.update.UpdateUiState
import com.kuotix.app.ui.theme.LocalKuotixPalette

/**
 * Expandable changelog strip in normal document flow right below the fixed header.
 * Never uses dialogs, toasts, snackbars or overlays.
 */
@Composable
fun UpdateAccordionStrip(
    state: UpdateUiState,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onUpdate: () -> Unit,
    onDismiss: () -> Unit,
    onRetry: () -> Unit,
    onPermission: () -> Unit,
    modifier: Modifier = Modifier
) {
    val p = LocalKuotixPalette.current
    when (state) {
        UpdateUiState.Idle, UpdateUiState.Checking -> return
        is UpdateUiState.Available -> {
            val info = state.info
            Card(
                modifier = modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = p.accentSoft, contentColor = p.accent)
            ) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable(onClick = onToggleExpanded),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.SystemUpdate, contentDescription = null)
                        Column(Modifier.weight(1f)) {
                            Text("ACTUALIZACIÓN", style = MaterialTheme.typography.labelSmall)
                            Text(
                                "v${BuildConfig.VERSION_NAME} → v${info.latestVersionName}" +
                                    if (state.mandatory) " · obligatoria" else "",
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                        Text(
                            if (expanded) "Ocultar cambios" else "Ver cambios",
                            style = MaterialTheme.typography.labelSmall
                        )
                        Icon(
                            if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                            contentDescription = null
                        )
                    }
                    AnimatedVisibility(visible = expanded) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                info.notes?.takeIf { it.isNotBlank() }
                                    ?: "Mejoras en cuotas, conversor de tasas y rendimiento general.",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                TextButton(onClick = onUpdate) { Text("Actualizar ahora") }
                                if (!state.mandatory) {
                                    TextButton(onClick = onDismiss) { Text("Ocultar") }
                                }
                            }
                        }
                    }
                }
            }
        }
        is UpdateUiState.Downloading -> {
            Card(
                modifier = modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = p.accentSoft, contentColor = p.accent)
            ) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp)) {
                    Text(
                        "Descargando actualización... ${state.progress}%",
                        style = MaterialTheme.typography.titleSmall
                    )
                    LinearProgressIndicator(
                        progress = { state.progress / 100f },
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                        color = p.accent
                    )
                }
            }
        }
        is UpdateUiState.InstallPermissionNeeded -> {
            Card(
                modifier = modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = p.warningSoft, contentColor = p.warning)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "Permite instalar APKs de Kuotix para completar la actualización.",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onPermission) { Text("Permitir") }
                }
            }
        }
        is UpdateUiState.Error -> {
            Card(
                modifier = modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = p.dangerSoft, contentColor = p.danger)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(state.message, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    TextButton(onClick = onRetry) { Text("Reintentar") }
                }
            }
        }
    }
}
