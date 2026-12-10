package com.finora.app.finance

import com.finora.app.util.Fa

class SmartInsight(val type: String, val icon: String, val title: String, val text: String)

class AnalysisInsight(val summary: String, val summaryAmount: String?, val chips: List<Pair<String, String>>)

private val WEEKDAYS = listOf("یکشنبه", "دوشنبه", "سه‌شنبه", "چهارشنبه", "پنجشنبه", "جمعه", "شنبه")

private fun Finance.weekdayName(ms: Long): String =
    WEEKDAYS[java.time.Instant.ofEpochMilli(ms).atZone(zone).dayOfWeek.value % 7]

/** Port of renderSmartInsights(): the cards of the AI page. */
fun Finance.smartInsights(): List<SmartInsight> {
    val snap = snapshot
    val out = ArrayList<SmartInsight>()

    // same category month-over-month
    val topCat = snap.currentTop.category
    val topKey = snap.currentTop.key
    val topAmount = snap.currentTop.amount
    val prevSame = if (topKey != null) snap.prevExpenses.filter { it.category == topKey }.sumOf { it.amount }.toDouble() else 0.0
    val topChangePct = if (prevSame > 0) (topAmount - prevSame) / prevSame * 100 else if (topAmount > 0) 100.0 else 0.0
    out.add(
        SmartInsight(
            if (topChangePct >= 0) "warn" else "good", "chart-line", "تغییر دسته‌ی پرخرج",
            if (topCat != null) "هزینه‌ی ${topCat.emoji} ${topCat.name} این ماه ${Fa.percent(Math.abs(topChangePct), 1)} ${if (topChangePct >= 0) "بیشتر" else "کمتر"} از ماه قبل شده است."
            else "هنوز هزینه‌ی کافی برای مقایسه‌ی دسته‌ها وجود نداره."
        )
    )

    out.add(
        SmartInsight(
            if (snap.weekDelta >= 0) "warn" else "good", "calendar-week", "روند هفتگی",
            "این هفته نسبت به ۷ روز قبل ${Fa.percent(Math.abs(snap.weekDelta), 1)} ${if (snap.weekDelta >= 0) "بیشتر" else "کمتر"} خرج کردی."
        )
    )

    out.add(
        SmartInsight(
            "good", "chart-simple", "پیش‌بینی پایان ماه",
            "با توجه به هزینه‌های ثبت‌شده تا امروز و الگوی هزینه‌کرد ماه‌های اخیر، برآورد هزینه‌ی پایان ماه حدود ${Fa.money(snap.projectedExpense)} میشه."
        )
    )

    val ratio = snap.expenseVsIncomePct
    if (snap.currentIncomeTotal > 0 && ratio != null) {
        out.add(
            SmartInsight(
                if (ratio > 100) "warn" else "good", "scale-balanced", "نسبت هزینه به درآمد",
                "هزینه‌های این ماه حدود ${Fa.percent(ratio, 0)} از درآمد ثبت‌شده رو تشکیل دادند."
            )
        )
    }

    snap.peakDay?.let { pd ->
        out.add(
            SmartInsight(
                "warn", "fire-flame-curved", "روز اوج هزینه",
                "بیشترین خرج این ماه در روز ${weekdayName(pd.dateMillis)}، ${formatJalaliDate(pd.dateMillis, zone)} رخ داده و مجموع اون به ${Fa.money(pd.amount)} رسیده."
            )
        )
    }

    // closest category budget ceiling (live month only, like the web)
    val hottest = data.categories
        .filter { it.type == "expense" && it.budgetLimit > 0 }
        .map { cat ->
            val spent = data.transactions.filter { it.type == "expense" && it.category == cat.key }.sumOf { it.amount }.toDouble()
            Triple(cat, spent, spent / cat.budgetLimit * 100)
        }
        .filter { it.second > 0 }
        .sortedByDescending { it.third }
        .firstOrNull()
    if (hottest != null) {
        out.add(
            SmartInsight(
                if (hottest.third >= 90) "warn" else "good", "wallet", "نزدیک‌ترین سقف بودجه",
                "دسته‌ی ${hottest.first.emoji} ${hottest.first.name} تا الان ${Fa.percent(hottest.third, 0)} از سقف خودش رو مصرف کرده."
            )
        )
    }
    return out
}

/** Port of renderAnalysisInsight(): the «تحلیل هوشمند» card. */
fun Finance.analysisInsight(): AnalysisInsight {
    val snap = snapshot
    val chips = ArrayList<Pair<String, String>>()
    chips.add("میانگین روزانه" to Fa.money(snap.averageDailyExpense))
    chips.add("پیش‌بینی ماه" to Fa.money(snap.projectedExpense))
    snap.expenseVsIncomePct?.let { chips.add("هزینه / درآمد" to Fa.percent(it, 0)) }
    snap.peakDay?.let { chips.add("روز اوج" to "${weekdayName(it.dateMillis)}، ${formatJalaliDate(it.dateMillis, zone)}") }
    return if (snap.currentExpenseTotal != 0.0)
        AnalysisInsight("این ماه تا امروز ", Fa.money(snap.currentExpenseTotal), chips)
    else AnalysisInsight("", null, chips)
}
