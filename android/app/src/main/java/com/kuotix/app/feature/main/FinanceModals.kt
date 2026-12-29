package com.kuotix.app.feature.main

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.kuotix.app.core.finance.Money
import com.kuotix.app.core.network.RateDto
import com.kuotix.app.ui.components.AppField
import com.kuotix.app.ui.components.CardShape
import com.kuotix.app.ui.components.InlineMessage
import com.kuotix.app.ui.components.PrimaryButton
import com.kuotix.app.ui.components.SecondaryButton
import kotlinx.coroutines.launch
import java.math.BigDecimal

private val CURRENCIES = listOf("USD", "VES", "EUR")
private val ACCOUNTS = listOf("Banesco", "Binance", "Efectivo", "Otro")

@Composable
private fun ModalShell(
    title: String,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = CardShape,
            color = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.sizeIn(maxWidth = 460.dp).padding(4.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(title, style = MaterialTheme.typography.titleLarge)
                content()
            }
        }
    }
}

private fun numericKeyboard() = KeyboardOptions(keyboardType = KeyboardType.Decimal)

@Composable
fun TransactionModal(
    initialType: String,
    rates: List<RateDto>,
    defaultSource: String,
    onSave: suspend (String, BigDecimal, String, String?, String?) -> Boolean,
    onDismiss: () -> Unit
) {
    var type by remember(initialType) { mutableStateOf(initialType) }
    var amountText by remember { mutableStateOf("") }
    var currency by remember { mutableStateOf("USD") }
    var note by remember { mutableStateOf("") }
    var account by remember { mutableStateOf("Banesco") }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val rate = Money.bsRate(currency, defaultSource, rates)

    ModalShell(
        title = if (type == "income") "Registrar ingreso" else "Registrar gasto",
        onDismiss = onDismiss
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = type == "income", onClick = { type = "income" }, label = { Text("Ingreso") })
            FilterChip(selected = type == "expense", onClick = { type = "expense" }, label = { Text("Gasto") })
        }
        AppField(
            value = amountText,
            onValueChange = { amountText = it; error = null },
            label = "Monto",
            keyboardOptions = numericKeyboard()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            CURRENCIES.forEach { c ->
                FilterChip(selected = currency == c, onClick = { currency = c }, label = { Text(c) })
            }
        }
        Text(
            "Tasa guardada en el movimiento: Bs. ${Money.formatNumber(rate)} por $currency (${Money.sourceLabel(defaultSource)})",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        AppField(value = note, onValueChange = { note = it }, label = "Concepto / categoría")
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ACCOUNTS.forEach { a ->
                FilterChip(selected = account == a, onClick = { account = a }, label = { Text(a) })
            }
        }
        error?.let { InlineMessage(it, isError = true) }
        PrimaryButton("Guardar movimiento", onClick = {
            val amount = Money.parseAmount(amountText)
            if (amount == null || amount <= Money.ZERO) {
                error = "Introduce un monto válido."
            } else {
                scope.launch {
                    val ok = onSave(type, amount, currency, note, account)
                    if (ok) onDismiss() else error = "No se pudo guardar. Verifica tu conexión."
                }
            }
        })
        SecondaryButton("Cancelar", onClick = onDismiss)
    }
}

@Composable
fun LoanModal(
    rates: List<RateDto>,
    defaultSource: String,
    onSave: suspend (String, String, BigDecimal, String, String?, String?) -> Boolean,
    onDismiss: () -> Unit
) {
    var direction by remember { mutableStateOf("owed_by_me") }
    var person by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var currency by remember { mutableStateOf("USD") }
    var dueDate by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    ModalShell("Nuevo préstamo", onDismiss) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = direction == "owed_by_me", onClick = { direction = "owed_by_me" }, label = { Text("Me prestaron") })
            FilterChip(selected = direction == "owed_to_me", onClick = { direction = "owed_to_me" }, label = { Text("Yo presté") })
        }
        AppField(value = person, onValueChange = { person = it; error = null }, label = "Persona o entidad")
        AppField(value = amountText, onValueChange = { amountText = it; error = null }, label = "Monto", keyboardOptions = numericKeyboard())
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            CURRENCIES.forEach { c ->
                FilterChip(selected = currency == c, onClick = { currency = c }, label = { Text(c) })
            }
        }
        AppField(
            value = dueDate,
            onValueChange = { dueDate = it },
            label = "Fecha de vencimiento (AAAA-MM-DD)",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
        )
        AppField(value = notes, onValueChange = { notes = it }, label = "Notas (opcional)")
        Text(
            if (direction == "owed_by_me") "Sube tu saldo y crea la deuda por cobrar/pagar en Deudas."
            else "Descuenta de tu saldo y queda como cuenta por cobrar.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        error?.let { InlineMessage(it, isError = true) }
        PrimaryButton("Registrar préstamo", onClick = {
            val amount = Money.parseAmount(amountText)
            if (person.isBlank() || amount == null || amount <= Money.ZERO) {
                error = "Completa la persona y un monto válido."
            } else {
                scope.launch {
                    val ok = onSave(direction, person, amount, currency, dueDate.takeIf { it.isNotBlank() }, notes)
                    if (ok) onDismiss() else error = "No se pudo registrar el préstamo."
                }
            }
        })
        SecondaryButton("Cancelar", onClick = onDismiss)
    }
}

@Composable
fun BnplModal(
    onSave: suspend (String, String, BigDecimal, BigDecimal, Int, String, String?, String) -> Boolean,
    onDismiss: () -> Unit
) {
    var platform by remember { mutableStateOf("Cashea") }
    var item by remember { mutableStateOf("") }
    var totalText by remember { mutableStateOf("") }
    var initialText by remember { mutableStateOf("0") }
    var countText by remember { mutableStateOf("3") }
    var periodicity by remember { mutableStateOf("monthly") }
    var startDate by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val total = Money.parseAmount(totalText) ?: Money.ZERO
    val initial = Money.parseAmount(initialText) ?: Money.ZERO
    val count = countText.toIntOrNull() ?: 0
    val estimated = if (count > 0 && total > initial) Money.round((total - initial) / BigDecimal(count)) else Money.ZERO

    ModalShell("Nueva compra a cuotas", onDismiss) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Cashea", "Krece", "Ubi", "Otro").forEach { p ->
                FilterChip(selected = platform == p, onClick = { platform = p }, label = { Text(p) })
            }
        }
        AppField(value = item, onValueChange = { item = it; error = null }, label = "Artículo")
        AppField(value = totalText, onValueChange = { totalText = it; error = null }, label = "Total de la compra (USD)", keyboardOptions = numericKeyboard())
        AppField(value = initialText, onValueChange = { initialText = it; error = null }, label = "Inicial (USD)", keyboardOptions = numericKeyboard())
        AppField(value = countText, onValueChange = { countText = it; error = null }, label = "Cantidad de cuotas", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("monthly" to "Mensual", "biweekly" to "Quincenal", "weekly" to "Semanal").forEach { (v, l) ->
                FilterChip(selected = periodicity == v, onClick = { periodicity = v }, label = { Text(l) })
            }
        }
        AppField(value = startDate, onValueChange = { startDate = it }, label = "Primera fecha (AAAA-MM-DD, opcional)", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
        Text("Cuota estimada: USD ${Money.formatNumber(estimated)}", style = MaterialTheme.typography.bodySmall)
        error?.let { InlineMessage(it, isError = true) }
        PrimaryButton("Crear compra a cuotas", onClick = {
            if (item.isBlank() || total <= initial || count < 1 || initial < Money.ZERO) {
                error = "Verifica el artículo, el total, la inicial y las cuotas."
            } else {
                scope.launch {
                    val ok = onSave(platform, item, total, initial, count, periodicity, startDate.takeIf { it.isNotBlank() }, "USD")
                    if (ok) onDismiss() else error = "No se pudo crear la compra a cuotas."
                }
            }
        })
        SecondaryButton("Cancelar", onClick = onDismiss)
    }
}

@Composable
fun SalaryModal(
    initialUuid: String? = null,
    initialName: String = "",
    initialAmount: String = "",
    initialCurrency: String = "USD",
    initialFrequency: String = "monthly",
    initialPayDay: Int = 1,
    initialAccount: String = "",
    initialActive: Boolean = true,
    rates: List<RateDto>,
    defaultSource: String,
    onSave: suspend (String?, String, BigDecimal, String, String, Int, String?, Boolean) -> Boolean,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var amountText by remember { mutableStateOf(initialAmount) }
    var currency by remember { mutableStateOf(initialCurrency) }
    var frequency by remember { mutableStateOf(initialFrequency) }
    var payDayText by remember { mutableStateOf(initialPayDay.toString()) }
    var account by remember { mutableStateOf(initialAccount) }
    var active by remember { mutableStateOf(initialActive) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    ModalShell(if (initialUuid == null) "Nuevo sueldo fijo" else "Editar sueldo fijo", onDismiss) {
        AppField(value = name, onValueChange = { name = it; error = null }, label = "Nombre")
        AppField(value = amountText, onValueChange = { amountText = it; error = null }, label = "Monto", keyboardOptions = numericKeyboard())
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            CURRENCIES.forEach { c -> FilterChip(selected = currency == c, onClick = { currency = c }, label = { Text(c) }) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("weekly" to "Semanal", "biweekly" to "Quincenal", "monthly" to "Mensual").forEach { (v, l) ->
                FilterChip(selected = frequency == v, onClick = { frequency = v }, label = { Text(l) })
            }
        }
        AppField(value = payDayText, onValueChange = { payDayText = it }, label = "Día de cobro (1-31)", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
        AppField(value = account, onValueChange = { account = it }, label = "Cuenta destino")
        FilterChip(selected = active, onClick = { active = !active }, label = { Text(if (active) "Activo" else "Inactivo") })
        error?.let { InlineMessage(it, isError = true) }
        PrimaryButton("Guardar sueldo", onClick = {
            val amount = Money.parseAmount(amountText)
            val day = payDayText.toIntOrNull()?.coerceIn(1, 31) ?: 1
            if (name.isBlank() || amount == null || amount <= Money.ZERO) {
                error = "Completa el nombre y un monto válido."
            } else {
                scope.launch {
                    val ok = onSave(initialUuid, name, amount, currency, frequency, day, account, active)
                    if (ok) onDismiss() else error = "No se pudo guardar el sueldo."
                }
            }
        })
        SecondaryButton("Cancelar", onClick = onDismiss)
    }
}
