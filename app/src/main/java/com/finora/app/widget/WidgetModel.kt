package com.finora.app.widget

import android.content.Context
import android.content.res.Configuration
import com.finora.app.data.DataParser
import com.finora.app.data.Keys
import com.finora.app.data.PrefsStore
import com.finora.app.finance.AnalyticsLogic
import com.finora.app.finance.Finance
import com.finora.app.finance.MonthPace
import com.finora.app.finance.formatJalaliDate
import com.finora.app.finance.monthPace
import com.finora.app.finance.smartInsights
import com.finora.app.util.Fa
import com.finora.app.util.Jalali
import java.time.Instant
import java.time.ZoneId
import kotlin.math.max

class WTopCat(val name: String, val emoji: String, val color: Int, val amount: Double, val pct: Double)

/** Everything the widgets draw, computed once per refresh from the same Finance logic the app uses. */
class WidgetModel(
    val ok: Boolean,                 // signed in and data present
    val light: Boolean,
    val userName: String,
    val dateLabel: String,           // «۱۳ آذر ۱۴۰۴»
    val monthName: String,           // «آذر»
    val balance: Double,
    val income: Double,
    val expense: Double,
    val budgetBase: Double,
    val usagePct: Float,             // 0..∞
    val remaining: Double,
    val weekExpense: List<Double>,   // Saturday … Friday
    val weekIncomeTotal: Double,
    val weekExpenseTotal: Double,
    val todayIndex: Int,             // 0..6 position of today in the Saturday-first week
    val todayIncome: Double,
    val todayExpense: Double,
    val allowance: Double?,          // today's safe amount, null when there is no budget
    val balanceTrend: List<Double>,  // running balance per day of the month so far
    val expenseTrend: List<Double>,  // daily expense, last 7 days
    val topCats: List<WTopCat>,
    val topTotal: Double,
    val insightTitle: String,
    val insightText: String,
    val trendBetter: Boolean?,       // vs last month; null when unknown
    val trendPct: Double,
    val pace: MonthPace?,
    val healthScore: Int?,
    val healthLabel: String,
    val healthColor: Int
) {
    companion object {
        private fun parseColor(hex: String, fallback: Int): Int = try { android.graphics.Color.parseColor(hex) } catch (e: Exception) { fallback }

        fun empty(light: Boolean) = WidgetModel(
            false, light, "", "", "", 0.0, 0.0, 0.0, 0.0, 0f, 0.0, List(7) { 0.0 }, 0.0, 0.0, 0, 0.0, 0.0, null,
            emptyList(), emptyList(), emptyList(), 0.0, "", "", null, 0.0, null, null, "", 0
        )

        /** The app's own theme choice (light / dark / system) resolved for the widget. */
        fun isLight(ctx: Context, store: PrefsStore): Boolean {
            val mode = store.get(Keys.THEME_MODE) ?: "system"
            if (mode == "light") return true
            if (mode == "dark") return false
            val night = ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
            return night != Configuration.UI_MODE_NIGHT_YES
        }

        fun load(ctx: Context): WidgetModel {
            val store = PrefsStore(ctx)
            val light = isLight(ctx, store)
            if (store.get(Keys.SB_SESSION).isNullOrEmpty()) return empty(light)
            return try { build(store, light) } catch (e: Exception) { empty(light) }
        }

        private fun build(store: PrefsStore, light: Boolean): WidgetModel {
            val zone = ZoneId.systemDefault()
            val now = System.currentTimeMillis()
            val data = DataParser.parse(store)
            val exclude = store.get(Keys.EXCLUDE_LOANS) == "1"
            val fin = Finance(data, zone, now, exclude, null)
            val snap = fin.snapshot

            val income = fin.incomeTotal().toDouble()
            val expense = fin.expenseTotal().toDouble()
            val base = fin.budgetBase()
            val usage = fin.budgetUsagePct().toFloat()
            val remaining = max(0.0, base - expense)

            // week (Saturday first) — expenses per day + income/expense totals of the same days
            val week = AnalyticsLogic.weekly(fin)
            val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
            val todayIndex = (((today.dayOfWeek.value % 7) + 1) % 7)
            val weekStart = today.minusDays(todayIndex.toLong()).atStartOfDay(zone).toInstant().toEpochMilli()
            val weekEnd = today.minusDays(todayIndex.toLong()).plusDays(7).atStartOfDay(zone).toInstant().toEpochMilli()
            val all = fin.allCombined
            val weekIncome = all.filter { it.type == "income" && it.createdAt in weekStart until weekEnd }.sumOf { it.amount }.toDouble()

            // today
            val dayStart = today.atStartOfDay(zone).toInstant().toEpochMilli()
            val dayEnd = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            val todayTx = all.filter { it.createdAt in dayStart until dayEnd }
            val todayIn = todayTx.filter { it.type == "income" }.sumOf { it.amount }.toDouble()
            val todayOut = todayTx.filter { it.type == "expense" }.sumOf { it.amount }.toDouble()
            val allowance = try { fin.computeTodayBalance().allowance.takeIf { base > 0 } } catch (e: Exception) { null }

            // running balance through this month + last 7 days of expenses
            val md = fin.daysInCurrentJalaliMonth()
            val td = max(1, minOf(fin.nowParts.jd, md))
            val live = fin.activeTransactions()
            val perDayNet = DoubleArray(md + 1)
            for (t in live) {
                val p = fin.jalaliParts(t.createdAt)
                if (p.jy == fin.nowParts.jy && p.jm == fin.nowParts.jm && p.jd in 1..md) {
                    perDayNet[p.jd] += if (t.type == "income") t.amount.toDouble() else -t.amount.toDouble()
                }
            }
            var run = fin.activeInitialBalance()
            val bal = ArrayList<Double>()
            bal.add(run)
            for (d in 1..td) { run += perDayNet[d]; bal.add(run) }
            val last7 = (6 downTo 0).map { i ->
                val d = today.minusDays(i.toLong())
                val s = d.atStartOfDay(zone).toInstant().toEpochMilli()
                val e = d.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
                all.filter { it.type == "expense" && it.createdAt in s until e }.sumOf { it.amount }.toDouble()
            }

            // top categories (same split as the donut cards)
            val split = fin.splitExpenseEntries(fin.expenseBreakdown())
            val total = split.total.toDouble()
            val top = split.active.take(3).map {
                WTopCat(it.name, it.emoji, parseColor(it.color, 0xFF7DD3FC.toInt()), it.amount.toDouble(), if (total > 0) it.amount / total * 100 else 0.0)
            }

            val ins = fin.smartInsights()
            val first = ins.firstOrNull()
            val diff = snap.diffPct
            val hasPrev = snap.prevExpenseTotal > 0
            val health = try { fin.calcHealthScore() } catch (e: Exception) { null }
            val hl = health?.total?.let { fin.healthLabel(it) }

            val monthName = Jalali.monthNames[fin.nowParts.jm - 1]
            return WidgetModel(
                ok = true, light = light, userName = data.profile.name,
                dateLabel = formatJalaliDate(now, zone), monthName = monthName,
                balance = fin.balance(), income = income, expense = expense, budgetBase = base, usagePct = usage, remaining = remaining,
                weekExpense = week.map { it.value.toDouble() }, weekIncomeTotal = weekIncome, weekExpenseTotal = week.sumOf { it.value }.toDouble(),
                todayIndex = todayIndex, todayIncome = todayIn, todayExpense = todayOut, allowance = allowance,
                balanceTrend = bal, expenseTrend = last7, topCats = top, topTotal = total,
                insightTitle = first?.title ?: "بینش مالی", insightText = first?.text ?: "با ثبت تراکنش‌ها، تحلیل هوشمند اینجا نمایش داده می‌شه.",
                trendBetter = if (hasPrev) diff <= 0 else null, trendPct = Math.abs(diff),
                pace = try { fin.monthPace() } catch (e: Exception) { null },
                healthScore = health?.total, healthLabel = hl?.text ?: "محاسبه نشده",
                healthColor = hl?.let { parseColor(it.color, 0xFFFFB84D.toInt()) } ?: 0xFF94A3B8.toInt()
            )
        }
    }
}
