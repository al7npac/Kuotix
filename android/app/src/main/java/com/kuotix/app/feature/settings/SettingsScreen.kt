package com.kuotix.app.feature.settings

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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kuotix.app.BuildConfig
import com.kuotix.app.core.finance.Money
import com.kuotix.app.core.theme.ThemeMode
import com.kuotix.app.core.theme.ThemeSettings
import com.kuotix.app.core.update.UpdateManager
import com.kuotix.app.feature.main.MainUiState
import com.kuotix.app.feature.main.MainViewModel
import com.kuotix.app.feature.main.SalaryModal
import com.kuotix.app.feature.main.frequencyLabel
import com.kuotix.app.ui.components.AppCard
import com.kuotix.app.ui.components.AppField
import com.kuotix.app.ui.components.IconTile
import com.kuotix.app.ui.components.InlineMessage
import com.kuotix.app.ui.components.Pill
import com.kuotix.app.ui.components.PrimaryButton
import com.kuotix.app.ui.components.SectionTitle
import com.kuotix.app.ui.components.SecondaryButton
import com.kuotix.app.ui.theme.LocalKuotixPalette
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    viewModel: MainViewModel,
    state: MainUiState,
    theme: ThemeSettings,
    updateManager: UpdateManager,
    userName: String,
    userEmail: String,
    role: String,
    onOpenDevices: (() -> Unit)?,
    onLogout: () -> Unit
) {
    val p = LocalKuotixPalette.current
    val scope = rememberCoroutineScope()
    val dash = state.dashboard
    var name by remember(dash?.profile?.name) { mutableStateOf(dash?.profile?.name ?: userName) }
    var mainCurrency by remember(dash?.profile?.mainCurrency) { mutableStateOf(dash?.profile?.mainCurrency ?: "USD") }
    var rateSource by remember(dash?.profile?.defaultRateSource) { mutableStateOf(dash?.profile?.defaultRateSource ?: "bcv") }
    var salaryModal by remember { mutableStateOf<com.kuotix.app.core.network.FixedSalaryDto?>(null) }
    var showNewSalary by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        state.error?.let { InlineMessage(it, isError = true, onDismiss = viewModel::dismissError) }
        state.message?.let { InlineMessage(it, onDismiss = viewModel::consumeMessage) }

        // Perfil
        SettingHeader("U", "Perfil / Usuario")
        AppCard {
            AppField(value = name, onValueChange = { name = it }, label = "Nombre")
            Text("Correo: $userEmail · Rol: ${if (role == "owner") "Propietario" else "Usuario"}", style = MaterialTheme.typography.bodySmall, color = p.muted)
            Text("Moneda principal de visualización", style = MaterialTheme.typography.labelMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("USD", "VES").forEach { c ->
                    FilterChip(selected = mainCurrency == c, onClick = { mainCurrency = c }, label = { Text(c) })
                }
            }
            PrimaryButton("Guardar perfil", onClick = { scope.launch { viewModel.updateProfile(name, mainCurrency, rateSource) } })
        }

        // Tasas por defecto (solo lectura)
        SettingHeader("$", "Tasas de referencia (Bs)")
        AppCard {
            val rates = dash?.rates.orEmpty()
            Text("BCV (Oficial): Bs. ${Money.formatNumber(Money.bcvRate(rates))} por USD", style = MaterialTheme.typography.bodySmall)
            Text("Paralelo: Bs. ${Money.formatNumber(Money.paraleloRate(rates))} por USD", style = MaterialTheme.typography.bodySmall)
            Text("Euro (BCV): Bs. ${Money.formatNumber(Money.euroRate(rates))} por EUR", style = MaterialTheme.typography.bodySmall)
            Text("Tasas automáticas de ve.dolarapi.com (no editables)", style = MaterialTheme.typography.labelSmall, color = p.muted)
            Text("Tasa usada para el saldo consolidado", style = MaterialTheme.typography.labelMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = rateSource == "bcv", onClick = { rateSource = "bcv" }, label = { Text("BCV") })
                FilterChip(selected = rateSource == "paralelo", onClick = { rateSource = "paralelo" }, label = { Text("Paralelo") })
            }
            SecondaryButton("Obtener tasas del día", onClick = viewModel::refreshRates)
        }

        // Apariencia
        SettingHeader("A", "Apariencia")
        AppCard {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Modo oscuro", style = MaterialTheme.typography.bodyMedium)
                Switch(
                    checked = theme.mode == ThemeMode.DARK,
                    onCheckedChange = { viewModel.setThemeMode(if (it) ThemeMode.DARK else ThemeMode.LIGHT) }
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Ocultar saldos (privacidad)", style = MaterialTheme.typography.bodyMedium)
                Switch(checked = theme.privacy, onCheckedChange = viewModel::setPrivacy)
            }
        }

        // Sueldos fijos CRUD
        SettingHeader("S", "Sueldo Fijo", "+ Añadir") { showNewSalary = true }
        val salaries = dash?.salaries.orEmpty()
        if (salaries.isEmpty()) {
            AppCard {
                Text("Todavía no has configurado sueldos fijos.", style = MaterialTheme.typography.bodySmall, color = p.muted)
            }
        } else {
            salaries.forEach { salary ->
                AppCard {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(salary.name, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${Money.format(Money.bd(salary.amount), salary.currency)} · ${frequencyLabel(salary.frequency)} · día ${salary.payDay}" +
                                    if (!salary.account.isNullOrBlank()) " · ${salary.account}" else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = p.muted
                            )
                        }
                        Pill(
                            text = if (salary.active) "Activo" else "Pausado",
                            color = if (salary.active) p.accent else p.warning,
                            softColor = if (salary.active) p.accentSoft else p.warningSoft
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        TextButton(onClick = { scope.launch { viewModel.collectSalary(salary.uuid) } }) { Text("Cobrar", color = p.accent) }
                        TextButton(onClick = { salaryModal = salary }) { Text("Editar") }
                        TextButton(onClick = {
                            scope.launch {
                                viewModel.saveSalary(
                                    salary.uuid, salary.name, Money.bd(salary.amount), salary.currency,
                                    salary.frequency, salary.payDay, salary.account, !salary.active
                                )
                            }
                        }) { Text(if (salary.active) "Pausar" else "Activar") }
                        TextButton(onClick = { scope.launch { viewModel.deleteSalary(salary.uuid) } }) { Text("Eliminar", color = p.danger) }
                    }
                }
            }
        }

        // Dispositivos (solo owner)
        if (role == "owner" && onOpenDevices != null) {
            SettingHeader("D", "Dispositivos")
            AppCard {
                Text("Administra los dispositivos y solicitudes de acceso a tu cuenta.", style = MaterialTheme.typography.bodySmall, color = p.muted)
                SecondaryButton("Abrir dispositivos", onClick = onOpenDevices)
            }
        }

        // Versión y actualizaciones
        SettingHeader("v", "Versión y actualizaciones")
        AppCard {
            Text("Kuotix v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})", style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (BuildConfig.ENABLE_SELF_UPDATE) {
                    SecondaryButton("Reabrir aviso", onClick = { scope.launch { updateManager.reopen() } }, modifier = Modifier.weight(1f))
                } else {
                    SecondaryButton("Comprobar versión", onClick = { scope.launch { updateManager.checkIfNeeded(force = true) } }, modifier = Modifier.weight(1f))
                }
            }
        }

        SecondaryButton("Cerrar sesión", onClick = onLogout)
    }

    val editing = salaryModal
    if (showNewSalary && dash != null) {
        SalaryModal(
            rates = dash.rates,
            defaultSource = dash.profile.defaultRateSource,
            onSave = { uuid, n, a, c, f, d, acc, active ->
                viewModel.saveSalary(uuid, n, a, c, f, d, acc, active)
            },
            onDismiss = { showNewSalary = false }
        )
    } else if (editing != null && dash != null) {
        SalaryModal(
            initialUuid = editing.uuid,
            initialName = editing.name,
            initialAmount = editing.amount,
            initialCurrency = editing.currency,
            initialFrequency = editing.frequency,
            initialPayDay = editing.payDay,
            initialAccount = editing.account.orEmpty(),
            initialActive = editing.active,
            rates = dash.rates,
            defaultSource = dash.profile.defaultRateSource,
            onSave = { uuid, n, a, c, f, d, acc, active ->
                viewModel.saveSalary(uuid, n, a, c, f, d, acc, active)
            },
            onDismiss = { salaryModal = null }
        )
    }
}

@Composable
private fun SettingHeader(
    letter: String,
    title: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    val p = LocalKuotixPalette.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            IconTile(label = letter, color = p.accent, softColor = p.accentSoft)
            Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
        }
        if (actionLabel != null && onAction != null) {
            TextButton(onClick = onAction) { Text(actionLabel, color = p.accent) }
        }
    }
}
