package com.finora.app.finance

import com.finora.app.data.Transaction
import java.time.Instant

data class WeekDay(val label: String, val shortLabel: String, val value: Long)
data class CatTotal(val key: String, val amount: Long)

/** Pure helpers of the analytics page (ports of renderWeeklyChart / renderMonthlyReport data parts). */
object AnalyticsLogic {
    // indexed by JS getDay(): 0 = Sunday … 6 = Saturday
    private val FULL = listOf("یکشنبه", "دوشنبه", "سه‌شنبه", "چهارشنبه", "پنجشنبه", "جمعه", "شنبه")
    private val SHORT = listOf("ی", "د", "س", "چ", "پ", "ج", "ش")

    /** Saturday → Friday of the current (Gregorian) week, expenses of every month (live + archive). */
    fun weekly(fin: Finance): List<WeekDay> {
        val zone = fin.zone
        val today = Instant.ofEpochMilli(fin.nowMillis).atZone(zone).toLocalDate()
        val jsToday = today.dayOfWeek.value % 7
        val start = today.minusDays(((jsToday + 1) % 7).toLong())
        val expenses = fin.allCombined.filter { it.type == "expense" }
        return (0..6).map { i ->
            val day = start.plusDays(i.toLong())
            val s = day.atStartOfDay(zone).toInstant().toEpochMilli()
            val e = day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            val js = day.dayOfWeek.value % 7
            WeekDay(FULL[js], SHORT[js], expenses.filter { it.createdAt >= s && it.createdAt < e }.sumOf { it.amount })
        }
    }

    /** Per-category totals (> 0), biggest first. */
    fun categoryTotals(list: List<Transaction>): List<CatTotal> =
        list.groupBy { it.category }
            .map { (k, v) -> CatTotal(k, v.sumOf { it.amount }) }
            .filter { it.amount > 0 }
            .sortedByDescending { it.amount }
}

// ───────────── loans summary ─────────────

data class LoanSummaryData(
    val count: Int, val activeCount: Int, val doneCount: Int,
    val monthlyTotal: Double, val paidThisMonth: Double, val remainingThisMonth: Double, val monthPct: Int,
    val totalPaid: Double, val totalRemaining: Double, val progressPct: Int
)

/** Port of renderLoanSummary (numbers only). */
fun Finance.loanSummary(): LoanSummaryData {
    val loans = data.loans
    val key = com.finora.app.util.Jalali.monthKey(nowParts.jy, nowParts.jm)
    val activeLoans = loans.filter { it.paidInstallments < it.totalInstallments }
    val doneLoans = loans.filter { it.paidInstallments >= it.totalInstallments }

    val paidByLoan = HashMap<String, Double>()
    for (t in data.transactions) {
        val p = jalaliParts(t.createdAt)
        if (com.finora.app.util.Jalali.monthKey(p.jy, p.jm) != key) continue
        var loanId = t.loanId
        if (loanId == null) {
            val m = Regex("^قسط وام: (.+)$").find(t.note)
            if (m != null) loanId = loans.firstOrNull { it.title == m.groupValues[1] }?.id
        }
        if (loanId == null) continue
        paidByLoan[loanId] = (paidByLoan[loanId] ?: 0.0) + t.amount.toDouble()
    }

    var monthlyTotal = 0.0
    var paidThisMonth = 0.0
    for (l in loans) {
        val installment = l.installmentAmount
        val isActive = l.paidInstallments < l.totalInstallments
        val paidForLoan = minOf(paidByLoan[l.id] ?: 0.0, installment)
        if (isActive || paidForLoan > 0) { monthlyTotal += installment; paidThisMonth += paidForLoan }
    }
    val remainingThisMonth = maxOf(0.0, monthlyTotal - paidThisMonth)
    val monthPct = if (monthlyTotal > 0) minOf(100L, com.finora.app.util.Fa.roundHalfUp(paidThisMonth / monthlyTotal * 100)).toInt() else 0
    val totalPaid = loans.sumOf { it.installmentAmount * it.paidInstallments }
    val totalDebt = loans.sumOf { it.installmentAmount * it.totalInstallments }
    val totalRemaining = maxOf(0.0, totalDebt - totalPaid)
    val progressPct = if (totalDebt > 0) minOf(100L, com.finora.app.util.Fa.roundHalfUp(totalPaid / totalDebt * 100)).toInt() else 0
    return LoanSummaryData(loans.size, activeLoans.size, doneLoans.size, monthlyTotal, paidThisMonth, remainingThisMonth, monthPct, totalPaid, totalRemaining, progressPct)
}

// ───────────── calendar ─────────────

class CalendarMonth(
    val jy: Int, val jm: Int, val days: Int, val offset: Int,
    val amounts: DoubleArray, val counts: IntArray, val todayJd: Int?
)

/** Expense totals per Jalali day for any month (live + archive), shifted by [monthOffset] from the current month. */
fun Finance.calendarMonth(monthOffset: Int): CalendarMonth {
    val today = nowParts
    var jy = today.jy
    var jm = today.jm + monthOffset
    while (jm > 12) { jm -= 12; jy++ }
    while (jm < 1) { jm += 12; jy-- }
    val days = com.finora.app.util.Jalali.daysInMonth(jy, jm)
    val g = com.finora.app.util.Jalali.fromJalali(jy, jm, 1)
    val jsDow = java.time.LocalDate.of(g.y, g.m, g.d).dayOfWeek.value % 7
    val offset = (jsDow + 1) % 7
    val amounts = DoubleArray(days)
    val counts = IntArray(days)
    for (t in allCombined) {
        if (t.type != "expense") continue
        val p = jalaliParts(t.createdAt)
        if (p.jy != jy || p.jm != jm) continue
        val idx = p.jd - 1
        if (idx in 0 until days) { amounts[idx] += t.amount.toDouble(); counts[idx]++ }
    }
    return CalendarMonth(jy, jm, days, offset, amounts, counts, if (monthOffset == 0) today.jd else null)
}

// ───────────── month pace (مسیر ماه) ─────────────

class MonthPace(
    val budget: Double, val md: Int, val td: Int, val cum: DoubleArray,
    val spent: Double, val projected: Double, val projLo: Double, val projHi: Double,
    val fixedPlan: Double, val freeBudget: Double, val payDay: Int,
    val delta: Double, val remainingDays: Int, val runOutDay: Int?,
    val status: String,                     // good | warn | bad
    val headline: String, val subline: String, val pill: String, val icon: String,
    val deltaClass: String, val projClass: String, val projPct: Int,
    val note: String, val monthName: String,
    val sf: SmartForecast
) {
    fun ideal(d: Int): Double = fixedPlan * minOf(1.0, d.toDouble() / maxOf(1, payDay)) + freeBudget * d / md
    fun forecastAt(d: Int): Double = spent + (if (d >= sf.fixedRemainingDay) sf.fixedRemaining else 0.0) + sf.varRate * (d - td)
}

fun mpNiceStep(raw: Double): Double {
    val mag = Math.pow(10.0, Math.floor(Math.log10(maxOf(raw, 1.0))))
    for (m in doubleArrayOf(1.0, 1.25, 1.5, 2.0, 2.5, 3.0, 4.0, 5.0, 6.0, 8.0, 10.0)) if (m * mag >= raw) return m * mag
    return 10 * mag
}

/** null = no budget this month (the web shows the «بودجه‌ای نداری» empty state). */
fun Finance.monthPace(): MonthPace? {
    val snap = snapshot
    val budget = maxOf(0.0, data.initialBalance.toDouble() + snap.currentIncomeTotal)
    if (budget <= 0) return null
    val md = snap.monthDays
    val td = minOf(snap.daysPassed, md)
    val perDay = DoubleArray(md + 2)
    for (t in snap.currentExpenses) {
        val jd = jalaliParts(t.createdAt).jd
        if (jd in 1..md) perDay[jd] += t.amount.toDouble()
    }
    val cum = DoubleArray(md + 1)
    for (d in 1..md) cum[d] = cum[d - 1] + perDay[d]
    val spent = cum[td]
    val sf = snap.smartForecast
    val projected = snap.projectedExpense
    val projLo = spent + sf.lo
    val projHi = spent + sf.hi
    val fixedPlan = minOf(sf.fixedPlan, budget)
    val freeBudget = maxOf(0.0, budget - fixedPlan)
    fun ideal(d: Int) = fixedPlan * minOf(1.0, d.toDouble() / maxOf(1, sf.payDay)) + freeBudget * d / md
    fun forecastAt(d: Int) = spent + (if (d >= sf.fixedRemainingDay) sf.fixedRemaining else 0.0) + sf.varRate * (d - td)
    val idealToday = ideal(td)
    val delta = spent - idealToday
    val remainingDays = md - td

    var runOutDay: Int? = null
    if (spent < budget && (sf.varRate > 0 || sf.fixedRemaining > 0)) {
        for (d in td + 1..md) if (forecastAt(d) >= budget) { runOutDay = d; break }
    }
    var status = "good"
    if (spent >= budget || projected > budget * 1.05) status = "bad"
    else if (projected > budget * 0.95) status = "warn"

    val fa = com.finora.app.util.Fa
    fun fmt(v: Double) = fa.plainMoney(v) + " تومان"
    val monthName = com.finora.app.util.Jalali.monthNames[snap.currentMonth.jMonth - 1]

    val headline: String; val subline: String; val pill: String; val icon: String
    if (spent >= budget) {
        headline = "بودجه‌ی این ماه تموم شده"
        subline = "${fmt(spent - budget)} بیشتر از بودجه خرج کردی · ${fa.digits(remainingDays)} روز تا پایان ماه"
        pill = "بودجه تمام"; icon = "triangle-exclamation"
    } else if (status == "bad") {
        val left = if (runOutDay != null) runOutDay - td else remainingDays
        headline = "با این روند بودجه‌ات ${fa.digits(left)} روز دیگه تموم می‌شه"
        subline = "حدود ${fa.digits(runOutDay ?: md)} $monthName · ${fmt(maxOf(0.0, projected - budget))} کسری تا پایان ماه"
        pill = "خارج از مسیر"; icon = "triangle-exclamation"
    } else if (status == "warn") {
        headline = "نزدیک مرز بودجه‌ای؛ مراقب باش"
        subline = "پیش‌بینی پایان ماه ${fmt(projected)} از ${fmt(budget)} · فقط ${fmt(maxOf(0.0, budget - projected))} فاصله"
        pill = "نزدیک مرز"; icon = "gauge-high"
    } else {
        headline = "روی مسیر درستی هستی"
        subline = "با این روند حدود ${fmt(maxOf(0.0, budget - projected))} از بودجه‌ات تا آخر ماه می‌مونه"
        pill = "روی مسیر"; icon = "route"
    }

    val deltaClass = if (delta <= 0) "c-good" else if (status == "good") "c-warn" else if (delta <= budget * 0.05) "c-warn" else "c-bad"
    val projPct = fa.roundHalfUp(projected / budget * 100).toInt()
    val projClass = if (status == "bad") "c-bad" else if (status == "warn") "c-warn" else "c-good"

    val parts = ArrayList<String>()
    if (sf.fixedPlan > 0) {
        parts.add("اقساط جدا حساب می‌شن: ${fmt(sf.fixedPaid)} پرداخت‌شده" + (if (sf.fixedRemaining > 0) " · ${fmt(sf.fixedRemaining)} باقی‌مونده" else " · چیزی باقی نمونده"))
    }
    parts.add(
        if (sf.method == "history") "خرج روزمره حدود ${fa.plainMoney(sf.varRate)} تومان در روز (میانه‌ی ${fa.digits(sf.monthsUsed)} ماه اخیر، بدون تراکنش‌های بزرگ یک‌باره)"
        else "خرج روزمره از روند همین ماه تخمین زده شده (سابقه‌ی ماه قبل کافی نیست)"
    )
    if (sf.bigReserve > 0) parts.add("در بدترین حالت یک خرید بزرگ حدود ${fa.compact(sf.bigReserve)} هم اضافه می‌شه")

    return MonthPace(budget, md, td, cum, spent, projected, projLo, projHi, fixedPlan, freeBudget, sf.payDay, delta, remainingDays, runOutDay,
        status, headline, subline, pill, icon, deltaClass, projClass, projPct, parts.joinToString(" · "), monthName, sf)
}

// ───────────── advanced charts: 30-day trend, 6-month compare, peak months ─────────────

class TrendDay(val value: Double, val jd: Int)

/** Last 30 local days (oldest first), expenses of every month (live + archive). */
fun Finance.last30(): List<TrendDay> {
    val today = java.time.Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
    val expenses = allCombined.filter { it.type == "expense" }
    return (29 downTo 0).map { i ->
        val day = today.minusDays(i.toLong())
        val s = day.atStartOfDay(zone).toInstant().toEpochMilli()
        val e = day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        TrendDay(expenses.filter { it.createdAt >= s && it.createdAt < e }.sumOf { it.amount }.toDouble(), jalaliParts(s).jd)
    }
}

class MonthSum(val label: String, val income: Double, val expense: Double)

/** Current + 5 previous Jalali months, oldest first. The current month always reads the live transactions. */
fun Finance.compare6(): List<MonthSum> {
    val cy = nowParts.jy
    val cm = nowParts.jm
    return (5 downTo 0).map { i ->
        var y = cy
        var m = cm - i
        while (m <= 0) { m += 12; y-- }
        val txs = if (y == cy && m == cm) data.transactions else data.archive[com.finora.app.util.Jalali.monthKey(y, m)]?.transactions ?: emptyList()
        MonthSum(
            com.finora.app.util.Jalali.monthNames[m - 1],
            txs.filter { it.type == "income" }.sumOf { it.amount }.toDouble(),
            txs.filter { it.type == "expense" }.sumOf { it.amount }.toDouble()
        )
    }
}

class PeakRow(val label: String, val expense: Double, val isCurrent: Boolean)

/** Months ranked by total expense (top 6), the running month listed once from the live transactions. */
fun Finance.peakMonths(): List<PeakRow> {
    val cy = nowParts.jy
    val cm = nowParts.jm
    val fa = com.finora.app.util.Fa
    val names = com.finora.app.util.Jalali.monthNames
    val rows = ArrayList<PeakRow>()
    rows.add(PeakRow("${names[cm - 1]} ${fa.digits(cy)}", data.transactions.filter { it.type == "expense" }.sumOf { it.amount }.toDouble(), true))
    for ((_, e) in data.archive) {
        if (e.jy == cy && e.jm == cm) continue
        rows.add(PeakRow("${names[e.jm - 1]} ${fa.digits(e.jy)}", e.transactions.filter { it.type == "expense" }.sumOf { it.amount }.toDouble(), false))
    }
    return rows.sortedByDescending { it.expense }.take(6)
}

// ───────────── health / weekday / heat-map ─────────────

class HealthTip(val type: String, val icon: String, val text: String)

/** The tip list under the health gauge (port of the `tips` block in renderHealthScore, health score v2). */
fun Finance.healthTips(h: HealthScore): List<HealthTip> {
    val fa = com.finora.app.util.Fa
    fun pct(x: Double) = fa.digits(fa.roundHalfUp(x * 100))
    val tips = ArrayList<HealthTip>()
    if (!h.hasTx) {
        tips.add(HealthTip("warn", "circle-info", "هنوز تراکنشی ثبت نشده. برای محاسبه دقیق‌تر، درآمد و هزینه‌هات رو ثبت کن."))
        return tips
    }
    if (!h.hasData) {
        tips.add(
            HealthTip(
                "warn", "circle-info",
                if (h.incomeRef > 0) "برای پیش‌بینی آخر ماه چند روز ثبت هزینه لازمه. بعد از ۵ روز امتیاز کامل میشه."
                else "برای محاسبه سلامت مالی، درآمدت رو هم ثبت کن."
            )
        )
        return tips
    }
    val (fSav, fFlex, fBurden, fTrend) = h.factors
    val sav = fSav.score
    val r = h.savingsRate
    if (sav != null && r != null) {
        if (r < 0) tips.add(HealthTip("bad", "circle-exclamation", "با روند فعلی، آخر ماه حدود ${fa.money(fa.roundHalfUp(-r * h.incomeRef))} بیشتر از درآمدت خرج میشه."))
        else if (sav >= 28) tips.add(HealthTip("good", "circle-check", "طبق پیش‌بینی آخر ماه حدود ${pct(r)}٪ از درآمدت پس‌انداز میشه. ادامه بده!"))
        else tips.add(HealthTip("warn", "triangle-exclamation", "پس‌انداز پیش‌بینی‌شده‌ی این ماه ${pct(r)}٪ درآمدته. هدف خوب حدود ${pct(HsCfg.SAVINGS_FULL)}٪ هست."))
    }
    val fx = fFlex.score
    if (fx != null) {
        val disp = h.disposable ?: 0.0
        if (disp <= 0) tips.add(HealthTip("bad", "circle-exclamation", "اقساط ماهانه‌ت از درآمدت کمتر نیست؛ پولی برای هزینه‌های جاری نمی‌مونه."))
        else if (fx >= 24) tips.add(HealthTip("good", "circle-check", "هزینه‌های روزمره‌ت رو خوب کنترل کردی."))
        else tips.add(HealthTip("warn", "triangle-exclamation", "هزینه‌های جاری (بدون اقساط) حدود ${pct(h.flexShare ?: 0.0)}٪ پولِ بعد از اقساط رو مصرف می‌کنه."))
    }
    val bu = h.burden
    if (fBurden.score != null && bu != null) {
        if (bu > HsCfg.BURDEN_FULL + 0.1) tips.add(HealthTip(if (bu >= HsCfg.BURDEN_ZERO) "bad" else "warn", "hand-holding-dollar", "اقساط ${pct(bu)}٪ درآمدته. حد مطمئن حدود ${pct(HsCfg.BURDEN_FULL)}٪ هست."))
        else tips.add(HealthTip("good", "circle-check", "بار اقساطت نسبت به درآمد سبکه."))
    }
    val td = h.trendDelta
    if (fTrend.score != null && td != null) {
        if (td > 20) tips.add(HealthTip("bad", "arrow-trend-up", "خرج روزانه‌ت ${fa.digits(fa.roundHalfUp(td))}٪ بیشتر از معمول ماه‌های قبله."))
        else if (td <= -10) tips.add(HealthTip("good", "arrow-trend-down", "خرج روزانه‌ت از معمول ماه‌های قبل کمتره. عالی!"))
    }
    return tips
}

/** Expense totals per weekday, index 0 = Saturday … 6 = Friday (every month, live + archive). */
fun Finance.weekdayTotals(): DoubleArray {
    val totals = DoubleArray(7)
    for (t in allCombined) {
        if (t.type != "expense") continue
        val js = java.time.Instant.ofEpochMilli(t.createdAt).atZone(zone).dayOfWeek.value % 7
        totals[(js + 1) % 7] += t.amount.toDouble()
    }
    return totals
}

class Heatmap(val days: Int, val offset: Int, val amounts: DoubleArray)

/** Daily expenses of the month being viewed (archive month when viewing one, else the current month). */
fun Finance.heatmap(): Heatmap {
    val jy: Int
    val jm: Int
    if (viewingMonthKey != null) {
        val p = viewingMonthKey.split("_")
        jy = p[0].toInt(); jm = p[1].toInt()
    } else { jy = nowParts.jy; jm = nowParts.jm }
    val days = com.finora.app.util.Jalali.daysInMonth(jy, jm)
    val g = com.finora.app.util.Jalali.fromJalali(jy, jm, 1)
    val offset = (java.time.LocalDate.of(g.y, g.m, g.d).dayOfWeek.value % 7 + 1) % 7
    val amounts = DoubleArray(days)
    for (t in activeTransactions()) {
        if (t.type != "expense") continue
        val p = jalaliParts(t.createdAt)
        if (p.jy == jy && p.jm == jm && p.jd in 1..days) amounts[p.jd - 1] += t.amount.toDouble()
    }
    return Heatmap(days, offset, amounts)
}
