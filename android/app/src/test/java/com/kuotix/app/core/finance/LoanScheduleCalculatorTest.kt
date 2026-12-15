package com.kuotix.app.core.finance

import org.junit.Assert.assertEquals
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

class LoanScheduleCalculatorTest {
    @Test
    fun `mandatory french amortization example`() {
        val result = LoanScheduleCalculator.calculate(
            principal = BigDecimal("2200.00"),
            interestRatePercent = BigDecimal("18"),
            rateBase = "annual",
            interestType = "fixed_balance",
            installmentsCount = 12,
            periodicity = "monthly",
            startDate = LocalDate.parse("2026-01-01")
        )

        assertEquals(BigDecimal("201.69"), result.installmentAmount)
        assertEquals(BigDecimal("2420.28"), result.totalPayable)
        assertEquals(BigDecimal("220.28"), result.totalInterest)
        assertEquals(12, result.installments.size)
        assertEquals(BigDecimal("0.00"), result.installments.last().balanceAfter)
    }
}