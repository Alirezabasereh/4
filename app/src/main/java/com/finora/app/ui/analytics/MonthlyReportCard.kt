package com.finora.app.ui.analytics

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.TextUnitType
import androidx.compose.ui.unit.dp
import com.finora.app.finance.AnalyticsLogic
import com.finora.app.finance.Finance
import com.finora.app.finance.MonthRange
import com.finora.app.ui.common.FText
import com.finora.app.ui.common.circleGlow
import com.finora.app.ui.theme.Finora
import com.finora.app.ui.theme.Vazir
import com.finora.app.ui.theme.normalLineHeight
import com.finora.app.ui.theme.rgba
import com.finora.app.util.Fa
import com.finora.app.util.Jalali

private fun monthLabel(m: MonthRange) = "${Jalali.monthNames[m.jMonth - 1]} ${Fa.digits(m.jYear)}"

private enum class Tone { Plain, Peak, High, Low }

/** `.monthly-report-card` — 2-column grid of ten boxes + two summary sentences, over two soft glows. */
@Composable
internal fun MonthlyReportCard(fin: Finance) {
    val c = Finora.colors
    val s = remember(fin) { fin.snapshot }

    val cur = Fa.money(s.currentExpenseTotal)
    val delta = (if (s.diffPct >= 0) "+" else "-") + Fa.percent(Math.abs(s.diffPct), 1)

    val peak = s.peakExpenseTransaction
    val peakCat = peak?.let { fin.categoryByKey(it.category) }
    val peakName = peak?.let { "${peakCat?.emoji ?: "💸"} ${peakCat?.name ?: fin.categoryLabel(it.category)} — ${it.note.takeIf { n -> n.isNotBlank() } ?: "بدون توضیح"}" }

    val cats = remember(s) { AnalyticsLogic.categoryTotals(s.currentExpenses) }
    fun catText(k: String): String = fin.categoryByKey(k)?.let { "${it.emoji} ${it.name}" } ?: k

    val curLabel = monthLabel(s.currentMonth)
    val prevLabel = monthLabel(s.prevMonth)

    com.finora.app.ui.common.GlassCard(Modifier.fillMaxWidth()) {
        Box(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .drawBehind {
                    // ::before top-right bubble (200px, right/top -40px), ::after bottom-left (180px, left/bottom -40px)
                    circleGlow(size.width + 40.dp.toPx() - 100.dp.toPx(), -40.dp.toPx() + 100.dp.toPx(), 100.dp.toPx(), rgba(106, 92, 255, .28f), .65f)
                    circleGlow(-40.dp.toPx() + 90.dp.toPx(), size.height + 40.dp.toPx() - 90.dp.toPx(), 90.dp.toPx(), rgba(0, 210, 255, .22f), .65f)
                }
        ) {
            Column(Modifier.padding(20.dp)) {
                SectionHead("گزارش ماهانه", "این ماه در برابر ماه قبل")

                val boxes: List<@Composable (Modifier) -> Unit> = listOf(
                    { m -> ReportBox("این ماه", Fa.money(s.currentExpenseTotal), "جمع هزینه‌ها", m) },
                    { m -> ReportBox("ماه قبل", Fa.money(s.prevExpenseTotal), "مقایسه", m) },
                    { m -> ReportBox("اختلاف", delta, "افزایش/کاهش", m) },
                    { m -> ReportBox("میانگین روزانه تا امروز", Fa.money(s.averageDailyExpense), "بر اساس روزهای سپری‌شده", m) },
                    { m -> ReportBox("میانگین روزهای دارای خرج", Fa.money(s.averageExpenseOnActiveDays), "فقط روزهای دارای هزینه", m) },
                    { m -> ReportBox("میانگین ۳۰ روز اخیر", Fa.money(s.rolling30ExpenseAvg), "هزینه روزانه در بازه‌ی ۳۰ روزه", m) },
                    { m ->
                        ReportBox(
                            "میانگین تفکیکی درآمد / هزینه", null, "روزانه در ماه جاری", m, emphasis = true,
                            custom = {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    FText("درآمد: ${Fa.money(s.averageDailyIncome)}", 16.32f, weight = FontWeight.ExtraBold, color = c.text, lineHeight = 16.32f * 1.3f)
                                    FText("هزینه: ${Fa.money(s.averageDailyExpenseInMonth)}", 16.32f, weight = FontWeight.ExtraBold, color = c.text, lineHeight = 16.32f * 1.3f)
                                }
                            }
                        )
                    },
                    { m ->
                        ReportBox(
                            "پرخرج‌ترین هزینه", null, "بزرگ‌ترین تراکنش این ماه", m, emphasis = true, tone = Tone.Peak,
                            custom = {
                                if (peak != null) Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    FText(peakName!!, 16f, weight = FontWeight.ExtraBold, color = c.text)
                                    FText(Fa.money(peak.amount), 13.12f, color = c.muted)
                                } else FText("—", 16f, weight = FontWeight.ExtraBold, color = c.text)
                            }
                        )
                    },
                    { m ->
                        ReportBox(
                            "پرهزینه‌ترین دسته‌بندی", null, "بیشترین هزینه این ماه", m, emphasis = true, tone = Tone.High,
                            custom = { CatLine(cats.firstOrNull()?.let { catText(it.key) to it.amount }) }
                        )
                    },
                    { m ->
                        ReportBox(
                            "کم‌هزینه‌ترین دسته‌بندی", null, "کمترین هزینه این ماه", m, emphasis = true, tone = Tone.Low,
                            custom = { CatLine(cats.lastOrNull()?.let { catText(it.key) to it.amount }) }
                        )
                    }
                )
                // two columns, gap 10; each row as tall as its tallest box (CSS grid rows stretch)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { // grid margin-top 10 collapses with the head's 14
                    boxes.chunked(2).forEach { pair ->
                        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            pair.forEach { b -> b(Modifier.weight(1f).fillMaxHeight()) }
                        }
                    }
                }

                // footer: two sentences with bold parts, 12px above, 6px apart
                val bold = SpanStyle(fontWeight = FontWeight.Bold, color = c.text)
                val comparison: AnnotatedString = buildAnnotatedString {
                    if (s.currentExpenseTotal == 0.0 && s.prevExpenseTotal == 0.0) {
                        append("هنوز در "); withStyle(bold) { append(curLabel) }; append(" و "); withStyle(bold) { append(prevLabel) }
                        append(" هزینه‌ای برای مقایسه ثبت نشده.")
                    } else if (s.prevExpenseTotal == 0.0) {
                        append("در "); withStyle(bold) { append(curLabel) }; append(" تا الان "); withStyle(bold) { append(cur) }
                        append(" هزینه ثبت شده و در "); withStyle(bold) { append(prevLabel) }; append(" داده‌ای وجود نداشت.")
                    } else {
                        append("در "); withStyle(bold) { append(curLabel) }; append(" تا الان "); withStyle(bold) { append(cur) }
                        append(" ثبت شده که "); withStyle(bold) { append(Fa.money(Math.abs(s.diff))) }
                        append(if (s.diff >= 0) " بیشتر از " else " کمتر از "); withStyle(bold) { append(prevLabel) }; append(" هست.")
                    }
                }
                val top = s.currentTop.category
                val topText: AnnotatedString = buildAnnotatedString {
                    if (top != null) {
                        append("بیشترین هزینه‌ی این ماه مربوط به دسته‌بندی "); withStyle(bold) { append("${top.emoji} ${top.name}") }; append(" بوده.")
                    } else append("هنوز دسته‌بندی پرهزینه‌ای در این ماه ثبت نشده.")
                }
                Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    FooterText(comparison)
                    FooterText(topText)
                }
            }
        }
    }
}

@Composable
private fun FooterText(text: AnnotatedString) {
    val c = Finora.colors
    androidx.compose.foundation.text.BasicText(
        text,
        style = TextStyle(
            color = c.muted, fontSize = TextUnit(14.72f, TextUnitType.Sp), fontFamily = Vazir,
            lineHeight = TextUnit(14.72f * 1.7f, TextUnitType.Sp)
        )
    )
}

@Composable
private fun CatLine(item: Pair<String, Long>?) {
    val c = Finora.colors
    if (item == null) {
        FText("—", 16f, weight = FontWeight.ExtraBold, color = c.text)
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            FText(item.first, 16f, weight = FontWeight.ExtraBold, color = c.text)
            FText(Fa.money(item.second), 13.12f, color = c.muted)
        }
    }
}

@Composable
private fun ReportBox(
    label: String,
    value: String?,
    caption: String,
    modifier: Modifier,
    emphasis: Boolean = false,
    tone: Tone = Tone.Plain,
    custom: (@Composable () -> Unit)? = null
) {
    val c = Finora.colors
    val barBrush = when (tone) {
        Tone.High -> Brush.verticalGradient(listOf(c.bad, Color(0xFFFF8A65)))
        Tone.Low -> Brush.verticalGradient(listOf(c.good, c.accent2))
        Tone.Peak -> Brush.verticalGradient(listOf(c.accent1, c.accent3))
        Tone.Plain -> Brush.verticalGradient(listOf(c.accent1, c.accent2))
    }
    Box(
        modifier
            .nestedSurface(18.dp, .05f, .06f)
            .clip(RoundedCornerShape(18.dp))
    ) {
        // 3px accent bar on the physical left edge
        Box(
            Modifier
                .align(Alignment.CenterStart)
                .fillMaxHeight()
                .width(3.dp)
                .alpha(.6f)
                .background(barBrush, RoundedCornerShape(topEnd = 3.dp, bottomEnd = 3.dp))
        )
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            FText(label, 13.76f, color = c.muted)
            if (custom != null) custom()
            else FText(value ?: "", 18.4f, weight = if (emphasis) FontWeight.ExtraBold else FontWeight.Bold, color = c.text, lineHeight = 18.4f * 1.2f)
            FText(caption, 13.76f, color = c.muted)
        }
    }
}
