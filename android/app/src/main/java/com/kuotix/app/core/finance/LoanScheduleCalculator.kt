package com.kuotix.app.core.finance

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate

data class InstallmentScheduleItem(
    val number: Int,
    val dueDate: LocalDate,
    val amount: BigDecimal,
    val principal: BigDecimal,
    val interest: BigDecimal,
    val balanceAfter: BigDecimal
)

data class LoanScheduleResult(
    val installmentAmount: BigDecimal,
    val totalPayable: BigDecimal,
    val totalInterest: BigDecimal,
    val installments: List<InstallmentScheduleItem>
)

object LoanScheduleCalculator {
    fun calculate(
        principal: BigDecimal,
        interestRatePercent: BigDecimal,
        rateBase: String, // annual|monthly
        interestType: String, // fixed_balance|simple|none
        installmentsCount: Int,
        periodicity: String, // monthly|biweekly|weekly
        startDate: LocalDate
    ): LoanScheduleResult {
        require(installmentsCount >= 1) { "Installments count must be >= 1" }
        val p = principal.setScale(2, RoundingMode.HALF_UP)
        val r = periodRate(interestRatePercent, rateBase, periodicity)
        return when (interestType) {
            "none" -> noInterest(p, installmentsCount, periodicity, startDate)
            "simple" -> simpleInterest(p, interestRatePercent, rateBase, installmentsCount, periodicity, startDate)
            "fixed_balance" -> fixedBalance(p, r, installmentsCount, periodicity, startDate)
            else -> error("Invalid interest type")
        }
    }

    private fun periodRate(ratePct: BigDecimal, rateBase: String, periodicity: String): BigDecimal {
        val rate = ratePct.divide(BigDecimal(100), 12, RoundingMode.HALF_UP)
        val periodsPerYear = when (periodicity) {
            "monthly" -> BigDecimal(12)
            "biweekly" -> BigDecimal(26)
            "weekly" -> BigDecimal(52)
            else -> error("Invalid periodicity")
        }
        val periodsPerMonth = when (periodicity) {
            "monthly" -> BigDecimal.ONE
            "biweekly" -> BigDecimal(26).divide(BigDecimal(12), 12, RoundingMode.HALF_UP)
            "weekly" -> BigDecimal(52).divide(BigDecimal(12), 12, RoundingMode.HALF_UP)
            else -> error("Invalid periodicity")
        }
        return when (rateBase) {
            "annual" -> rate.divide(periodsPerYear, 12, RoundingMode.HALF_UP)
            "monthly" -> rate.divide(periodsPerMonth, 12, RoundingMode.HALF_UP)
            else -> error("Invalid rate base")
        }
    }

    private fun fixedBalance(p: BigDecimal, r: BigDecimal, n: Int, periodicity: String, start: LocalDate): LoanScheduleResult {
        if (r.compareTo(BigDecimal.ZERO) == 0) return noInterest(p, n, periodicity, start)
        val onePlusR = BigDecimal.ONE.add(r)
        val pow = onePlusR.pow(n)
        val paymentRaw = p.multiply(r).divide(BigDecimal.ONE.subtract(BigDecimal.ONE.divide(pow, 12, RoundingMode.HALF_UP)), 12, RoundingMode.HALF_UP)
        val payment = paymentRaw.setScale(2, RoundingMode.DOWN) // floor to cents to match common schedule expectation
        var balance = p
        val rows = mutableListOf<InstallmentScheduleItem>()
        for (i in 1..n) {
            val interest = balance.multiply(r).setScale(2, RoundingMode.HALF_UP)
            var principalPart = payment.subtract(interest)
            val amount: BigDecimal
            val balanceAfter: BigDecimal
            if (i == n) {
                principalPart = balance.setScale(2, RoundingMode.HALF_UP)
                val lastAmount = payment // keep payment; adjust interest/principal
                val adjustedInterest = lastAmount.subtract(principalPart).setScale(2, RoundingMode.HALF_UP)
                val finalInterest = if (adjustedInterest < BigDecimal.ZERO) BigDecimal.ZERO.setScale(2) else adjustedInterest
                val finalAmount = if (adjustedInterest < BigDecimal.ZERO) principalPart else lastAmount
                amount = finalAmount
                balanceAfter = BigDecimal.ZERO.setScale(2)
                rows += InstallmentScheduleItem(i, addPeriod(start, periodicity, i), amount, principalPart.setScale(2, RoundingMode.HALF_UP), finalInterest, balanceAfter)
                balance = BigDecimal.ZERO
            } else {
                amount = payment
                balanceAfter = balance.subtract(principalPart).setScale(2, RoundingMode.HALF_UP).coerceAtLeast(BigDecimal.ZERO.setScale(2))
                rows += InstallmentScheduleItem(i, addPeriod(start, periodicity, i), amount, principalPart.setScale(2, RoundingMode.HALF_UP), interest, balanceAfter)
                balance = balanceAfter
            }
        }
        val normalized = normalizeLast(rows, p)
        val totalPayable = normalized.fold(BigDecimal.ZERO) { acc, it -> acc + it.amount }.setScale(2, RoundingMode.HALF_UP)
        val totalInterest = normalized.fold(BigDecimal.ZERO) { acc, it -> acc + it.interest }.setScale(2, RoundingMode.HALF_UP)
        return LoanScheduleResult(normalized.first().amount, totalPayable, totalInterest, normalized)
    }

    private fun simpleInterest(p: BigDecimal, ratePct: BigDecimal, rateBase: String, n: Int, periodicity: String, start: LocalDate): LoanScheduleResult {
        val rate = ratePct.divide(BigDecimal(100), 12, RoundingMode.HALF_UP)
        val periodsPerYear = when (periodicity) { "monthly" -> BigDecimal(12); "biweekly" -> BigDecimal(26); "weekly" -> BigDecimal(52); else -> error("bad") }
        val timeYears = when (rateBase) { "annual" -> BigDecimal(n).divide(periodsPerYear, 12, RoundingMode.HALF_UP); "monthly" -> BigDecimal(n).divide(BigDecimal(12), 12, RoundingMode.HALF_UP); else -> error("bad") }
        val totalInterest = p.multiply(rate).multiply(timeYears).setScale(2, RoundingMode.HALF_UP)
        val totalPayable = p.add(totalInterest).setScale(2, RoundingMode.HALF_UP)
        val basePayment = totalPayable.divide(BigDecimal(n), 2, RoundingMode.HALF_UP)
        var remaining = totalPayable
        var remPrincipal = p
        var remInterest = totalInterest
        val rows = mutableListOf<InstallmentScheduleItem>()
        for (i in 1..n) {
            val amount = if (i == n) remaining.setScale(2, RoundingMode.HALF_UP) else basePayment
            val interest = if (i == n) remInterest.setScale(2, RoundingMode.HALF_UP) else totalInterest.divide(BigDecimal(n), 2, RoundingMode.HALF_UP)
            val principalPart = if (i == n) remPrincipal.setScale(2, RoundingMode.HALF_UP) else amount.subtract(interest).setScale(2, RoundingMode.HALF_UP)
            remaining = remaining.subtract(amount)
            remPrincipal = remPrincipal.subtract(principalPart)
            remInterest = remInterest.subtract(interest)
            val bal = if (i == n) BigDecimal.ZERO.setScale(2) else remPrincipal.setScale(2, RoundingMode.HALF_UP).coerceAtLeast(BigDecimal.ZERO.setScale(2))
            rows += InstallmentScheduleItem(i, addPeriod(start, periodicity, i), amount, principalPart, interest, bal)
        }
        val normalized = normalizeLast(rows, p)
        val tp = normalized.fold(BigDecimal.ZERO) { a, it -> a + it.amount }.setScale(2, RoundingMode.HALF_UP)
        val ti = normalized.fold(BigDecimal.ZERO) { a, it -> a + it.interest }.setScale(2, RoundingMode.HALF_UP)
        return LoanScheduleResult(normalized.first().amount, tp, ti, normalized)
    }

    private fun noInterest(p: BigDecimal, n: Int, periodicity: String, start: LocalDate): LoanScheduleResult {
        val base = p.divide(BigDecimal(n), 2, RoundingMode.HALF_UP)
        var remaining = p
        val rows = mutableListOf<InstallmentScheduleItem>()
        for (i in 1..n) {
            val principalPart = if (i == n) remaining.setScale(2, RoundingMode.HALF_UP) else base
            remaining = remaining.subtract(principalPart)
            rows += InstallmentScheduleItem(i, addPeriod(start, periodicity, i), principalPart, principalPart, BigDecimal.ZERO.setScale(2), if (i == n) BigDecimal.ZERO.setScale(2) else remaining.setScale(2, RoundingMode.HALF_UP))
        }
        return LoanScheduleResult(rows.first().amount, p.setScale(2, RoundingMode.HALF_UP), BigDecimal.ZERO.setScale(2), rows)
    }

    private fun normalizeLast(rows: List<InstallmentScheduleItem>, principal: BigDecimal): List<InstallmentScheduleItem> {
        val sumPrincipal = rows.fold(BigDecimal.ZERO) { a, it -> a + it.principal }
        val diff = principal.setScale(2, RoundingMode.HALF_UP).subtract(sumPrincipal.setScale(2, RoundingMode.HALF_UP))
        if (diff.compareTo(BigDecimal.ZERO) == 0) return rows
        val mutable = rows.toMutableList()
        val last = mutable.last()
        val newPrincipal = last.principal.add(diff).setScale(2, RoundingMode.HALF_UP)
        val newAmount = newPrincipal.add(last.interest).setScale(2, RoundingMode.HALF_UP)
        mutable[mutable.lastIndex] = last.copy(principal = newPrincipal, amount = newAmount, balanceAfter = BigDecimal.ZERO.setScale(2))
        return mutable
    }

    private fun addPeriod(start: LocalDate, periodicity: String, n: Int): LocalDate = when (periodicity) {
        "monthly" -> start.plusMonths(n.toLong())
        "biweekly" -> start.plusDays(n.toLong() * 14)
        "weekly" -> start.plusDays(n.toLong() * 7)
        else -> error("Invalid periodicity")
    }
}