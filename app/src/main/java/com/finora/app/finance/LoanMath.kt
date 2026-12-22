package com.finora.app.finance

import com.finora.app.data.Loan
import kotlin.math.max
import kotlin.math.min

/**
 * Per-installment amounts of a loan (web: loanInstallmentAt & co). Installment #n costs its `specialInstallments`
 * amount when listed there, otherwise the regular [Loan.installmentAmount].
 */
fun Loan.installmentAt(n: Double): Double =
    specialInstallments.firstOrNull { it.n.toDouble() == n && it.amount > 0 }?.amount?.toDouble() ?: installmentAmount

fun Loan.hasSpecial(): Boolean = specialInstallments.isNotEmpty()

/** sum of installments 1..[count] */
fun Loan.sumInstallments(count: Double): Double {
    var sum = 0.0
    var i = 1.0
    while (i <= count) { sum += installmentAt(i); i += 1.0 }
    return sum
}

fun Loan.totalAmount(): Double = sumInstallments(totalInstallments)

fun Loan.paidAmount(): Double = sumInstallments(min(paidInstallments, totalInstallments))

/** amount of the next unpaid installment (0 once the loan is settled) */
fun Loan.nextInstallmentAmount(): Double = if (paidInstallments < totalInstallments) installmentAt(paidInstallments + 1) else 0.0

/**
 * What the loan costs in the current month: the installment already paid this month (if any), otherwise the next one.
 * [paidThisMonthTx] is the sum of this loan's transactions in the month.
 */
fun Loan.monthDueAmount(paidThisMonthTx: Double): Double {
    if (paidThisMonthTx > 0) return installmentAt(min(max(paidInstallments, 1.0), max(totalInstallments, 1.0)))
    return if (paidInstallments < totalInstallments) installmentAt(paidInstallments + 1) else 0.0
}
