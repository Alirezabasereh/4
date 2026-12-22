package com.finora.app.finance

import com.finora.app.data.Account
import com.finora.app.data.Loan
import com.finora.app.util.Fa
import com.finora.app.util.Jalali
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

// ───────────── monthly budgets ─────────────

data class BudgetItem(
    val key: String, val emoji: String, val name: String, val colorHex: String,
    val limit: Long, val spent: Double, val pct: Double, val remaining: Double,
    val statusClass: String, val statusText: String
) {
    val limitText: String get() = "سقف ماهانه: " + (if (limit != 0L) Fa.money(limit) else "بدون سقف")
    val pctText: String get() = "مصرف شده: " + Fa.percent(pct, 1)
    val amountText: String get() = Fa.money(spent) + " / " + Fa.money(limit)
    val remainingText: String get() = "باقی‌مانده: " + Fa.money(remaining)
    val fillPct: Double get() = min(100.0, pct)
}

/** renderBudgets(): only expense categories with a limit; spending is taken from the LIVE list like the web app. */
fun Finance.budgetItems(): List<BudgetItem> =
    data.categories.filter { it.type == "expense" && it.budgetLimit > 0 }.map { cat ->
        val spent = data.transactions.filter { it.type == "expense" && it.category == cat.key }.sumOf { it.amount.toDouble() }
        val limit = cat.budgetLimit.toDouble()
        val pct = if (limit > 0) min(999.0, max(0.0, spent / limit * 100)) else 0.0
        val remaining = limit - spent
        val cls = if (remaining < 0) "bad" else if (remaining <= limit * 0.15) "warn" else "good"
        val txt = if (remaining < 0) "از سقف بودجه عبور کردی" else if (remaining <= limit * 0.15) "نزدیک سقف بودجه‌ای" else "وضعیت خوبه"
        BudgetItem(cat.key, cat.emoji, cat.name, cat.color, cat.budgetLimit, spent, pct, remaining, cls, txt)
    }

// ───────────── goals ─────────────

data class GoalDeadline(val label: String, val cls: String, val left: String?)

data class GoalItem(
    val id: String, val title: String, val saved: Long, val target: Long, val colorHex: String,
    val pct: Double, val completed: Boolean, val remaining: Long,
    val deadline: GoalDeadline?, val eta: String?,
    /** the goal was paid out as transactions («ثبت تراکنش هدف»): only the «هدف تکمیل شد» badge is shown */
    val spent: Boolean = false,
    /** money is still set aside for it → the «برداشت» button is shown */
    val hasSaved: Boolean = false
) {
    val savedText: String get() = Fa.money(saved)
    val ofText: String get() = "از " + Fa.money(target)
    val pctText: String get() = Fa.percent(pct, 1)
    val remainingText: String get() = if (completed) "" else Fa.money(remaining) + " باقی‌مانده"
}

/** JS Date#setMonth(m - 3) on "now": day overflow rolls into the next month (e.g. May 31 − 3 months = Mar 3). */
private fun minusMonthsJs(nowMillis: Long, zone: java.time.ZoneId, months: Int): Long {
    val z = Instant.ofEpochMilli(nowMillis).atZone(zone)
    var idx = z.year * 12 + (z.monthValue - 1) - months
    val y = Math.floorDiv(idx, 12)
    val m = Math.floorMod(idx, 12) + 1
    val first = LocalDate.of(y, m, 1)
    val date = first.plusDays((z.dayOfMonth - 1).toLong())
    return date.atTime(z.toLocalTime()).atZone(zone).toInstant().toEpochMilli()
}

fun Finance.goalItems(): List<GoalItem> {
    val goals = data.goals
    if (goals.isEmpty()) return emptyList()
    val threeAgo = minusMonthsJs(nowMillis, zone, 3)
    val recent = allCombined
    val recentIncome = recent.filter { it.type == "income" && it.createdAt >= threeAgo }.sumOf { it.amount.toDouble() }
    val recentExpense = recent.filter { it.type == "expense" && it.createdAt >= threeAgo }.sumOf { it.amount.toDouble() }
    val monthlySurplus = max(0.0, (recentIncome - recentExpense) / 3)
    val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()

    return goals.map { g ->
        // a spent goal shows its full target, whatever is left in its reserve
        val gSaved = if (g.spent) g.target else g.saved
        val pct = if (g.target > 0) min(100.0, max(0.0, gSaved.toDouble() / g.target * 100)) else 0.0
        val completed = pct >= 100
        val remaining = g.target - gSaved
        var deadline: GoalDeadline? = null
        val dl = Jd.toJ(g.deadline)
        if (dl != null) {
            val d = LocalDate.parse(g.deadline)
            val diff = ChronoUnit.DAYS.between(today, d).toInt()
            val cls = if (completed) "" else if (diff < 0) "is-late" else if (diff < 30) "is-soon" else ""
            val left = if (diff > 0) Fa.digits(diff) + " روز مانده" else if (diff == 0) "امروز" else "گذشته"
            deadline = GoalDeadline(Jd.label(g.deadline), cls, if (completed) null else left)
        }
        var eta: String? = null
        if (!completed && remaining > 0 && monthlySurplus > 0) {
            val months = ceil(remaining / monthlySurplus).toInt()
            val yrs = months / 12
            val mos = months % 12
            val text = if (yrs != 0) Fa.digits(yrs) + " سال" + (if (mos != 0) " و " + Fa.digits(mos) + " ماه" else "") else Fa.digits(months) + " ماه"
            eta = "با این روند $text دیگه بهش می‌رسی"
        }
        GoalItem(g.id, g.title, gSaved, g.target, g.color, pct, completed, remaining, deadline, eta, g.spent, g.saved > 0)
    }
}

/** account-picker rows of a goal card: «بدون حساب» first, then every account, each with its «قابل خرج» */
fun Finance.goalAccountOptions(): List<Pair<String, String>> =
    listOf("" to "👛 بدون حساب — " + Fa.money(max(0.0, availableFor("")))) +
        data.accounts.map { it.id to (it.icon + " " + it.name + " — " + Fa.money(max(0.0, availableFor(it.id)))) }

// ───────────── loans ─────────────

data class LoanItem(
    val id: String, val title: String, val index: Int,
    val installment: Double, val totalCount: Double, val paidCount: Double, val dueDay: Int,
    val total: Double, val paid: Double, val remaining: Double, val pct: Int, val isDone: Boolean, val monthPays: Int,
    /** the loan has special installments: the first stat shows the next installment instead of «هر قسط» */
    val showNext: Boolean = false
) {
    val installmentLabel: String get() = if (showNext) "قسط بعدی" else "هر قسط"
    val statusBadge: String get() = if (isDone) "تسویه شد" else "قسط ${Fa.digits(jsNum(paidCount))} از ${Fa.digits(jsNum(totalCount))}"
    val dueBadge: String? get() = if (!isDone && dueDay in 1..31) "روز ${Fa.digits(dueDay)} هر ماه" else null
    val installmentText: String get() = Fa.compact(installment)
    val totalCountText: String get() = Fa.digits(jsNum(totalCount)) + " قسط"
    val totalText: String get() = Fa.compact(total)
    val pctText: String get() = Fa.digits(pct) + "٪"
    val paidText: String get() = "پرداخت شده: " + Fa.money(paid)
    val remainingText: String get() = if (isDone) "تسویه" else Fa.money(remaining)
    val counterText: String get() = Fa.digits(jsNum(paidCount)) + " / " + Fa.digits(jsNum(totalCount))
    val payButtonText: String get() = if (monthPays > 0) "این ماه ثبت شد" else "ثبت پرداخت بعدی"
    private fun jsNum(d: Double): String = if (d == floor(d) && !d.isInfinite()) d.toLong().toString() else d.toString()
}

fun Finance.loanItems(): List<LoanItem> {
    val key = Jalali.monthKey(nowParts.jy, nowParts.jm)
    return data.loans.mapIndexed { idx, loan ->
        val total = loan.totalAmount()
        val paid = loan.paidAmount()
        val remaining = total - paid
        val pct = if (loan.totalInstallments > 0) min(100L, Fa.roundHalfUp(loan.paidInstallments / loan.totalInstallments * 100)).toInt() else 0
        val isDone = pct >= 100
        val monthPays = if (isDone) 0 else loanMonthPayments(loan, key)
        val showNext = !isDone && loan.hasSpecial()
        LoanItem(
            loan.id, loan.title, idx, if (showNext) loan.nextInstallmentAmount() else loan.installmentAmount,
            loan.totalInstallments, loan.paidInstallments, loan.dueDay, total, paid, remaining, pct, isDone, monthPays, showNext
        )
    }
}

fun Finance.loanMonthPayments(loan: Loan, monthKey: String = Jalali.monthKey(nowParts.jy, nowParts.jm)): Int =
    data.transactions.count { t ->
        if (t.type != "expense") return@count false
        val p = jalaliParts(t.createdAt)
        if (Jalali.monthKey(p.jy, p.jm) != monthKey) return@count false
        if (t.loanId != null) return@count t.loanId == loan.id
        val m = Regex("^قسط وام: (.+)$").find(t.note)
        m != null && m.groupValues[1] == loan.title
    }

// ───────────── accounts + transfers ─────────────

data class AccountRow(
    val account: Account, val balance: Double, val bankId: String?,
    /** money set aside for goals inside this account (0 = no line is shown) */
    val reserved: Long = 0L
)

data class TransferRow(val id: String, val fromIcon: String, val fromName: String, val toIcon: String, val toName: String, val amountText: String, val dateText: String, val fromBankId: String?, val toBankId: String?)

fun Finance.accountRows(): List<AccountRow> {
    val ab = accountBalances()
    val res = goalReserves()
    return data.accounts.map { AccountRow(it, ab.map[it.id] ?: 0.0, Banks.detect(it.name)?.id, res[it.id] ?: 0L) }
}

fun Finance.recentTransfers(): List<TransferRow> {
    fun nameOf(id: String) = if (id.isNotEmpty()) (data.accounts.firstOrNull { it.id == id }?.name ?: "حساب حذف‌شده") else "بدون حساب"
    fun iconOf(id: String): String = if (id.isEmpty()) "👛" else (data.accounts.firstOrNull { it.id == id }?.let { it.icon } ?: "❔")
    fun bankOf(id: String): String? = if (id.isEmpty()) null else data.accounts.firstOrNull { it.id == id }?.let { Banks.detect(it.name)?.id }
    return data.accountTransfers.sortedByDescending { it.createdAt }.take(5).map { tr ->
        TransferRow(tr.id, iconOf(tr.from), nameOf(tr.from), iconOf(tr.to), nameOf(tr.to), Fa.money(tr.amount), formatTransactionDate(tr.createdAt, zone), bankOf(tr.from), bankOf(tr.to))
    }
}
