package com.kuotix.app.feature.main

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val veLocale = Locale("es", "VE")
private val dateFormatter = DateTimeFormatter.ofPattern("d MMM yyyy", veLocale)
private val shortDateFormatter = DateTimeFormatter.ofPattern("d MMM", veLocale)
private val longDateFormatter = DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM", veLocale)
private val monthFormatter = DateTimeFormatter.ofPattern("MMMM", veLocale)

fun todayHeaderLabel(): String = LocalDate.now().format(longDateFormatter)
    .replaceFirstChar { if (it.isLowerCase()) it.titlecase(veLocale) else it.toString() }

fun currentMonthLabel(): String = LocalDate.now().format(monthFormatter)
    .replaceFirstChar { if (it.isLowerCase()) it.titlecase(veLocale) else it.toString() }

fun parseDate(iso: String?): LocalDate? = runCatching {
    when {
        iso.isNullOrBlank() -> null
        iso.length >= 20 && (iso.contains('T') || iso.contains(' ')) -> Instant.parse(iso.replace(' ', 'T')).atZone(ZoneId.systemDefault()).toLocalDate()
        else -> LocalDate.parse(iso.take(10))
    }
}.getOrNull()

fun formatDate(iso: String?): String = parseDate(iso)?.format(dateFormatter) ?: "-"
fun formatShortDate(iso: String?): String = parseDate(iso)?.format(shortDateFormatter) ?: "-"

fun dayGroupLabel(iso: String?): String {
    val date = parseDate(iso) ?: return "Sin fecha"
    val today = LocalDate.now()
    return when (date) {
        today -> "Hoy"
        today.minusDays(1) -> "Ayer"
        else -> date.format(dateFormatter)
    }
}

fun dueLabel(daysLeft: Int, dueDate: String?): String = when {
    daysLeft < 0 -> "Vencida hace ${-daysLeft} d"
    daysLeft == 0 -> "Vence hoy"
    daysLeft == 1 -> "Vence mañana"
    else -> "En $daysLeft días · ${formatShortDate(dueDate)}"
}

fun frequencyLabel(frequency: String): String = when (frequency.lowercase()) {
    "weekly" -> "Semanal"
    "biweekly" -> "Quincenal"
    else -> "Mensual"
}

fun directionLabel(direction: String): String = when (direction) {
    "owed_by_me" -> "Yo debo"
    else -> "Me deben"
}
