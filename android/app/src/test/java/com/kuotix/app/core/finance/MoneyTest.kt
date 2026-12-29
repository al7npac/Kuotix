package com.kuotix.app.core.finance

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal

class MoneyTest {

    @Test
    fun parse_amount_supports_es_ve_and_standard_formats() {
        assertEquals(BigDecimal("25.50"), Money.parseAmount("25.50"))
        assertEquals(BigDecimal("25.50"), Money.parseAmount("25,50"))
        assertEquals(BigDecimal("2550.00"), Money.parseAmount("2.550,00"))
        assertEquals(BigDecimal("2550.00"), Money.parseAmount("2,550.00"))
        assertEquals(BigDecimal("1000.00"), Money.parseAmount("USD 1.000"))
        assertEquals(BigDecimal("950.05"), Money.parseAmount("Bs. 950,05"))
    }

    @Test
    fun parse_amount_rejects_invalid_input() {
        assertNull(Money.parseAmount(""))
        assertNull(Money.parseAmount("abc"))
        assertNull(Money.parseAmount("12,34,56"))
    }

    @Test
    fun conversions_use_big_decimal_half_up() {
        val rates = listOf(
            com.kuotix.app.core.network.RateDto("USD", "oficial", "Dólar oficial", average = "950.0484"),
            com.kuotix.app.core.network.RateDto("USD", "paralelo", "Dólar paralelo", average = "1095.615625"),
            com.kuotix.app.core.network.RateDto("EUR", "oficial", "Euro oficial", average = "1013.55913554")
        )
        assertEquals(BigDecimal("950.0484"), Money.bsRate("USD", "bcv", rates))
        assertEquals(BigDecimal("1095.615625"), Money.bsRate("USD", "paralelo", rates))
        assertEquals(BigDecimal("950.05"), Money.toUsd(BigDecimal("950.05"), BigDecimal("950.0484"), BigDecimal("950.0484")))
        assertEquals(
            ((BigDecimal("1095.615625") - BigDecimal("950.0484")) * BigDecimal("100") / BigDecimal("950.0484"))
                .setScale(2, java.math.RoundingMode.HALF_UP),
            Money.brechaPercent(BigDecimal("1095.615625"), BigDecimal("950.0484"))
        )
    }
}
