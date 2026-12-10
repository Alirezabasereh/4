package com.finora.app.ui.analytics

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.finora.app.finance.Finance
import com.finora.app.ui.common.FText
import com.finora.app.ui.common.FaGlyph
import com.finora.app.ui.common.FaIcon
import com.finora.app.ui.common.GlassCard
import com.finora.app.ui.common.parseHex
import com.finora.app.ui.home.LoanToggle
import com.finora.app.ui.theme.Finora
import com.finora.app.ui.theme.rgba
import com.finora.app.util.Fa

/** `.pie-card` — «تقسیم هزینه‌ها»: loan switch, 240/210px donut with the total, full legend with amounts. */
@Composable
internal fun PieCard(fin: Finance, excludeLoans: Boolean, onToggleLoans: (Boolean) -> Unit, screenWidth: Float) {
    val c = Finora.colors
    val split = remember(fin) { fin.splitExpenseEntries(fin.expenseBreakdown()) }
    val total = split.total
    val narrow = screenWidth <= 480f
    val pie = if (narrow) 210f else 240f

    GlassCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp)) {
            SectionHead("تقسیم هزینه‌ها", "درصد و مبلغ")
            LoanToggle(excludeLoans, onToggleLoans)

            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                PieChart(split.active.map { parseHex(it.color) to it.amount }, total, pie, narrow)
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (total == 0L) {
                        Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            FaIcon(FaGlyph.CHART_PIE, 32f, color = c.accent1)
                            FText("هنوز هزینه‌ای ثبت نشده", 16.8f, Modifier.padding(top = 12.dp, bottom = 8.dp), FontWeight.Bold, c.text, TextAlign.Center)
                            FText("بعد از ثبت هزینه، نمودار و درصدها به صورت حقیقی ساخته میشن.", 14.72f, color = c.muted, align = TextAlign.Center, lineHeight = 14.72f * 1.8f)
                        }
                    } else {
                        for (e in split.active) {
                            LegendItem(e.color, "${e.emoji} ${e.name}", "${Fa.percent(e.amount.toDouble() / total * 100, 1)} از کل هزینه", Fa.money(e.amount), false)
                        }
                    }
                    for (e in split.excluded) {
                        LegendItem(e.color, "${e.emoji} ${e.name}", "خارج از محاسبه", Fa.money(e.amount), true)
                    }
                }
            }
        }
    }
}

/** CSS `filter: grayscale(1)` on a flat colour. */
private fun grayscale(col: Color): Color {
    val l = 0.2126f * col.red + 0.7152f * col.green + 0.0722f * col.blue
    return Color(l, l, l, col.alpha)
}

@Composable
private fun LegendItem(colorHex: String, name: String, sub: String, amount: String, excluded: Boolean) {
    val c = Finora.colors
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (excluded) Modifier.alpha(.45f) else Modifier)
            .nestedSurface(16.dp, .04f, .04f)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.width(16.dp), contentAlignment = Alignment.CenterStart) {
            Box(Modifier.size(12.dp).clip(CircleShape).background(parseHex(colorHex).let { if (excluded) grayscale(it) else it }))
        }
        Column(Modifier.weight(1f)) {
            androidx.compose.foundation.text.BasicText(
                text = name,
                style = androidx.compose.ui.text.TextStyle(
                    color = c.text, fontSize = androidx.compose.ui.unit.TextUnit(16f, androidx.compose.ui.unit.TextUnitType.Sp),
                    fontWeight = FontWeight.Bold, fontFamily = com.finora.app.ui.theme.Vazir,
                    lineHeight = androidx.compose.ui.unit.TextUnit(com.finora.app.ui.theme.normalLineHeight(16f), androidx.compose.ui.unit.TextUnitType.Sp),
                    textDecoration = if (excluded) TextDecoration.LineThrough else null
                )
            )
            FText(sub, 14.08f, color = c.muted)
        }
        FText(amount, 14.08f, color = c.muted, maxLines = 1, softWrap = false)
    }
}

/** `.pie-chart` — conic donut from 6 o'clock, 26px ring, total in the centre. */
@Composable
private fun PieChart(slices: List<Pair<Color, Long>>, total: Long, sizeDp: Float, narrow: Boolean) {
    val c = Finora.colors
    Box(Modifier.size(sizeDp.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(sizeDp.dp)) {
            val d = size.width
            if (total <= 0L) {
                drawCircle(rgba(255, 255, 255, .10f), radius = d / 2f)
            } else {
                var cursor = 0f
                for ((col, amount) in slices) {
                    val sweep = amount.toFloat() / total * 360f
                    drawArc(col, startAngle = 90f + cursor, sweepAngle = sweep + 0.4f, useCenter = true, topLeft = Offset.Zero, size = Size(d, d))
                    cursor += sweep
                }
            }
            drawCircle(if (c.isLight) rgba(15, 23, 42, .16f) else rgba(255, 255, 255, .06f), radius = d / 2f - 0.5f, style = Stroke(1.dp.toPx()))
            val inner = d / 2f - 26.dp.toPx()
            drawCircle(
                Brush.verticalGradient(
                    0f to (if (c.isLight) Color.White else Color(0xFF111827)), 1f to (if (c.isLight) Color(0xFFF3F5FB) else Color(0xFF0B1022)),
                    startY = d / 2f - inner, endY = d / 2f + inner
                ),
                radius = inner, center = Offset(d / 2f, d / 2f)
            )
            drawCircle(if (c.isLight) rgba(15, 23, 42, .06f) else rgba(255, 255, 255, .06f), radius = inner - 0.5f, center = Offset(d / 2f, d / 2f), style = Stroke(1.dp.toPx()))
        }
        Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            val big = if (narrow) 19.2f else 32f
            FText(Fa.money(total), big, weight = FontWeight.Black, align = TextAlign.Center, lineHeight = big)
            FText("مجموع هزینه", 14.08f, Modifier.padding(top = 8.dp), color = c.muted, align = TextAlign.Center)
        }
    }
}
