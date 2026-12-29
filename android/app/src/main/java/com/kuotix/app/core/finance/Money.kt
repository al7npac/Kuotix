package com.kuotix.app.core.finance

import com.kuotix.app.core.network.RateDto
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

object Money {
    val ZERO: BigDecimal = BigDecimal.ZERO.setScale(2)
    private val veSymbols = DecimalFormatSymbols(Locale("es", "VE")).apply {
        decimalSeparator = ','
        groupingSeparator = '.'
    }
    private val formatter = DecimalFormat("#,##0.00", veSymbols).apply {
        roundingMode = RoundingMode.HALF_UP
        isGroupingUsed = true
    }

    fun bd(value: String?): BigDecimal = runCatching {
        BigDecimal(value?.trim().orEmpty().ifBlank { "0" })
    }.getOrDefault(ZERO)

    fun round(value: BigDecimal): BigDecimal = value.setScale(2, RoundingMode.HALF_UP)

    fun format(value: BigDecimal, currency: String? = null, privacy: Boolean = false): String {
        if (privacy) return "••••••"
        val text = formatter.format(round(value))
        return when (currency?.uppercase()) {
            "USD" -> "USD $text"
            "EUR" -> "EUR $text"
            "VES", "BS" -> "Bs. $text"
            else -> text
        }
    }

    fun formatNumber(value: BigDecimal): String = formatter.format(round(value))

    fun formatUsd(value: BigDecimal, privacy: Boolean = false): String = format(value, "USD", privacy)

    /** Parses es-VE and standard decimal input without turning "25.50" into 2550.00. */
    fun parseAmount(input: String): BigDecimal? {
        val cleaned = input.trim()
            .replace("USD", "", ignoreCase = true)
            .replace("EUR", "", ignoreCase = true)
            .replace("Bs.", "", ignoreCase = true)
            .replace("Bs", "", ignoreCase = true)
            .replace("$", "")
            .replace("\u00A0", "")
            .trim()
        if (cleaned.isEmpty()) return null
        if (!cleaned.matches(Regex("[0-9.,]+"))) return null

        // Reject malformed grouping like "12,34,56" or "1.2.3".
        val groupsByComma = cleaned.split(',')
        val groupsByDot = cleaned.split('.')
        if (groupsByComma.size > 2 && groupsByComma.drop(1).any { it.length != 3 }) return null
        if (groupsByDot.size > 2 && groupsByDot.drop(1).any { it.length != 3 }) return null

        val lastDot = cleaned.lastIndexOf('.')
        val lastComma = cleaned.lastIndexOf(',')
        val normalized = when {
            lastDot >= 0 && lastComma >= 0 -> {
                if (lastComma > lastDot) cleaned.replace(".", "").replace(',', '.')
                else cleaned.replace(",", "")
            }
            lastComma >= 0 -> {
                val parts = cleaned.split(',')
                if (parts.size == 2 && parts[1].length <= 2) cleaned.replace(',', '.')
                else cleaned.replace(",", "")
            }
            lastDot >= 0 -> {
                val parts = cleaned.split('.')
                if (parts.size == 2 && parts[1].length in 1..2) cleaned
                else cleaned.replace(".", "")
            }
            else -> cleaned
        }
        return runCatching { BigDecimal(normalized).setScale(2, RoundingMode.HALF_UP) }.getOrNull()
    }

    /** Bs per 1 unit of currency from dolarapi rates. */
    fun bsRate(currency: String, source: String, rates: List<RateDto>): BigDecimal {
        val cur = currency.uppercase()
        if (cur == "VES") return BigDecimal.ONE.setScale(2)
        val targetSource = if (cur == "USD" && source == "paralelo") "paralelo" else "oficial"
        val match = rates.firstOrNull { it.currency.equals(cur, true) && it.source.equals(targetSource, true) }
            ?: rates.firstOrNull { it.currency.equals(cur, true) }
        return match?.let { bd(it.average) }?.takeIf { it > ZERO } ?: BigDecimal.ONE
    }

    fun bcvRate(rates: List<RateDto>): BigDecimal =
        rates.firstOrNull { it.currency.equals("USD", true) && it.source.equals("oficial", true) }
            ?.let { bd(it.average) }?.takeIf { it > ZERO } ?: BigDecimal.ONE

    fun paraleloRate(rates: List<RateDto>): BigDecimal =
        rates.firstOrNull { it.currency.equals("USD", true) && it.source.equals("paralelo", true) }
            ?.let { bd(it.average) }?.takeIf { it > ZERO } ?: bcvRate(rates)

    fun euroRate(rates: List<RateDto>): BigDecimal =
        rates.firstOrNull { it.currency.equals("EUR", true) && it.source.equals("oficial", true) }
            ?.let { bd(it.average) }?.takeIf { it > ZERO } ?: bcvRate(rates)

    fun brechaPercent(paralelo: BigDecimal, bcv: BigDecimal): BigDecimal =
        if (bcv <= ZERO) ZERO else round((paralelo - bcv) * BigDecimal("100") / bcv)

    /** Converts an amount to USD using the stored rate_used and current BCV. */
    fun toUsd(amount: BigDecimal, rateUsed: BigDecimal, bcv: BigDecimal): BigDecimal =
        if (bcv <= ZERO) ZERO else round(amount * rateUsed / bcv)

    fun toVes(amount: BigDecimal, rate: BigDecimal): BigDecimal = round(amount * rate)

    fun sourceLabel(source: String): String = when (source.lowercase()) {
        "oficial", "bcv" -> "BCV (Oficial)"
        "paralelo" -> "Paralelo"
        else -> source.replaceFirstChar { it.uppercase() }
    }
}
