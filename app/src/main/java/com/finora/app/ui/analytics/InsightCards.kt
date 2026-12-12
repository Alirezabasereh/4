package com.finora.app.ui.analytics

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.TextUnitType
import androidx.compose.ui.unit.dp
import com.finora.app.finance.AnalyticsLogic
import com.finora.app.finance.Finance
import com.finora.app.finance.formatJalaliDate
import com.finora.app.finance.heatmap
import com.finora.app.finance.healthTips
import com.finora.app.finance.weekdayTotals
import com.finora.app.ui.common.FText
import com.finora.app.ui.common.FaGlyph
import com.finora.app.ui.common.FaIcon
import com.finora.app.ui.common.GlassCard
import com.finora.app.ui.common.parseHex
import com.finora.app.ui.home.LoanToggle
import com.finora.app.ui.theme.Finora
import com.finora.app.ui.theme.Vazir
import com.finora.app.ui.theme.rgba
import com.finora.app.util.Fa
import com.finora.app.util.Jalali
import kotlin.math.atan2
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

private fun paintOf(color: Color, sizeDp: Float, k: Float, bold: Boolean, align: Paint.Align) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    this.color = color.toArgb()
    textSize = sizeDp * k
    typeface = Typeface.create(Typeface.SANS_SERIF, if (bold) Typeface.BOLD else Typeface.NORMAL)
    textAlign = align
}

private fun easeOutCubic(p: Float) = 1f - (1f - p).pow(3)

@Composable
private fun Modifier.panel(radius: Int, darkFill: Float): Modifier {
    val c = Finora.colors
    val shape = RoundedCornerShape(radius.dp)
    return this
        .background(if (c.isLight) c.surface else rgba(255, 255, 255, darkFill), shape)
        .border(1.dp, if (c.isLight) rgba(15, 23, 42, .10f) else c.border, shape)
}

// ───────────────────────── «سلامت مالی» ─────────────────────────

@Composable
internal fun HealthCard(fin: Finance) {
    val c = Finora.colors
    val h = remember(fin) { fin.calcHealthScore() }
    val tips = remember(fin) { fin.healthTips(h) }
    val total = h.total
    val lbl = if (h.hasData && total != null) fin.healthLabel(total) else null
    val lblColor = lbl?.let { parseHex(it.color) } ?: c.muted
    val prog = remember(h) { Animatable(0f) }
    LaunchedEffect(h) { prog.snapTo(0f); if (h.hasData && total != null) prog.animateTo(1f, tween(1000, easing = LinearEasing)) }
    val eased = easeOutCubic(prog.value)
    val monthLabel = "${Jalali.monthNames[fin.nowParts.jm - 1]} ${Fa.digits(fin.nowParts.jy)}"

    GlassCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp)) {
            SectionHead("سلامت مالی", monthLabel)

            // gauge 220×126 (centred)
            Box(Modifier.align(Alignment.CenterHorizontally).size(width = 220.dp, height = 126.dp)) {
                Canvas(Modifier.fillMaxSize()) {
                    val k = density
                    val cx = 110f * k; val cy = (126f - 14f) * k
                    val r = 90f * k; val th = 18f * k
                    val arcTopLeft = Offset(cx - r, cy - r)
                    val arcSize = Size(r * 2, r * 2)
                    drawArc(if (c.isLight) rgba(15, 23, 42, .08f) else rgba(255, 255, 255, .08f), 180f, 180f, false, arcTopLeft, arcSize, style = Stroke(th, cap = StrokeCap.Round))
                    if (h.hasData && total != null) {
                        drawArc(lblColor, 180f, 180f * (total / 100f) * eased, false, arcTopLeft, arcSize, style = Stroke(th, cap = StrokeCap.Round))
                    }
                }
                Column(Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    FText(
                        if (h.hasData && total != null) Fa.digits((total * eased).roundToInt()) else "--", 32f,
                        weight = FontWeight.Black, lineHeight = 32f, align = TextAlign.Center
                    )
                    FText(lbl?.text ?: "محاسبه نشده", 12f, Modifier.padding(top = 3.dp), color = lblColor, align = TextAlign.Center, maxLines = 1, softWrap = false)
                }
            }

            // factor bars: the web grid is `1fr 1fr` (two columns, gap 8, margin-top 16) — the 3rd one sits alone in the 2nd row
            Column(Modifier.fillMaxWidth().padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Factor("نسبت پس‌انداز", h.savingsScore, 35, Color(0xFF18E6A6), false, Modifier.weight(1f).fillMaxHeight())
                    Factor("رعایت بودجه", h.budgetScore, 35, Color(0xFF6A5CFF), false, Modifier.weight(1f).fillMaxHeight())
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Factor("روند هزینه", h.trendScore, 30, Color(0xFF00D2FF), h.trendIsBaseline, Modifier.weight(1f))
                    Box(Modifier.weight(1f))
                }
            }

            if (tips.isNotEmpty()) {
                Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    for (tip in tips) {
                        val iconColor = when (tip.type) { "good" -> c.good; "warn" -> c.warn; else -> if (c.isLight) c.bad else Color(0xFFFF5D7D) }
                        Row(Modifier.fillMaxWidth().panel(12, .04f).padding(horizontal = 12.dp, vertical = 9.dp), horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.Top) {
                            Box(Modifier.padding(top = 1.dp)) { FaIcon(FaGlyph.byName[tip.icon] ?: FaGlyph.CIRCLE_INFO, 13.6f, color = iconColor) }
                            FText(tip.text, 13.12f, Modifier.weight(1f), color = c.muted, lineHeight = 13.12f * 1.5f)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Factor(name: String, score: Int?, max: Int, color: Color, baseline: Boolean, modifier: Modifier) {
    val c = Finora.colors
    val noData = score == null
    val pct = if (noData) 0f else score!!.toFloat() / max
    var go by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { go = true }
    val w by animateFloatAsState(if (go) pct else 0f, tween(1000, easing = CubicBezierEasing(.16f, 1f, .3f, 1f)), label = "factor")
    Column(modifier.panel(14, .05f).padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            FText(name, 12.48f, Modifier.weight(1f, fill = false), color = c.muted)
            when {
                noData -> FText("--/${Fa.digits(max)}", 12.48f, color = c.muted)
                baseline -> FText("اولین ماه", 12f, color = c.muted)
                else -> FText("${Fa.digits(score)}/${Fa.digits(max)}", 14.08f, weight = FontWeight.ExtraBold, color = color)
            }
        }
        Box(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(if (c.isLight) rgba(15, 23, 42, .08f) else rgba(255, 255, 255, .08f))) {
            if (w > 0f) Box(
                Modifier.fillMaxHeight().fillMaxWidth(w.coerceIn(0f, 1f)).alpha(if (baseline) .45f else 1f).background(if (noData) rgba(255, 255, 255, .15f) else color, CircleShape)
            )
        }
    }
}

// ───────────────────────── «پرخرج‌ترین روزهای هفته» ─────────────────────────

private val DAY_SHORT = listOf("ش", "ی", "د", "س", "چ", "پ", "ج")
private val DAY_FULL = listOf("شنبه", "یکشنبه", "دوشنبه", "سه‌شنبه", "چهارشنبه", "پنجشنبه", "جمعه")

@Composable
internal fun WeekdayCard(fin: Finance) {
    val c = Finora.colors
    val totals = remember(fin) { fin.weekdayTotals() }
    val maxV = max(totals.max(), 1.0)
    val peakIdx = totals.indices.maxByOrNull { totals[it] } ?: 0   // first day with the biggest total (DoubleArray has no indexOf)
    val prog = remember(totals.toList()) { Animatable(0f) }
    LaunchedEffect(totals.toList()) { prog.snapTo(0f); prog.animateTo(1f, tween(800, easing = LinearEasing)) }
    val eased = easeOutCubic(prog.value)
    val textCol = if (c.isLight) rgba(15, 23, 42, .55f) else rgba(255, 255, 255, .42f)
    val grid = if (c.isLight) rgba(15, 23, 42, .08f) else rgba(255, 255, 255, .07f)

    GlassCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp)) {
            SectionHead("پرخرج‌ترین روزهای هفته", "بر اساس تراکنش‌های ماه جاری")
            Canvas(Modifier.fillMaxWidth().height(160.dp)) {
                val k = density
                val w = size.width / k
                val hh = 160f
                val padL = 10f; val padR = 10f; val padT = 18f; val padB = 36f
                val cW = w - padL - padR
                val cH = hh - padT - padB
                val barW = cW / 7f * 0.52f
                val barGap = cW / 7f * 0.48f
                val nc = drawContext.canvas.nativeCanvas
                for (f in listOf(.25f, .5f, .75f, 1f)) {
                    val y = (padT + (1 - f) * cH) * k
                    drawLine(grid, Offset(padL * k, y), Offset((padL + cW) * k, y), strokeWidth = 1f * k)
                }
                totals.forEachIndexed { i, v ->
                    val barH = (v / maxV * cH * eased).toFloat()
                    val x = padL + i * (cW / 7f) + barGap / 2f
                    val y = padT + cH - barH
                    val isPeak = i == peakIdx && v > 0
                    val top = if (isPeak) Color(0xFFFFB84D) else Color(0xFF6A5CFF)
                    val rectH = max(barH, if (v > 0) 4f else 0f)
                    if (rectH > 0f) {
                        drawRoundRect(
                            Brush.verticalGradient(0f to top, 1f to top.copy(alpha = .25f), startY = y * k, endY = (padT + cH) * k),
                            Offset(x * k, y * k), Size(barW * k, rectH * k), CornerRadius(min(5f, min(barW, rectH) / 2f) * k)
                        )
                    }
                    nc.drawText(DAY_SHORT[i], (x + barW / 2f) * k, (hh - 10f) * k, paintOf(if (isPeak) Color(0xFFFFB84D) else textCol, 11f, k, isPeak, Paint.Align.CENTER))
                }
            }
            // insight (margin-top 10 → 8 chart margin collapsed into head's 14, so only the 10 below)
            Row(Modifier.padding(top = 10.dp).fillMaxWidth().panel(12, .04f).padding(horizontal = 12.dp, vertical = 9.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (totals.all { it == 0.0 }) {
                    FaIcon(FaGlyph.CIRCLE_INFO, 13.12f, color = c.accent2)
                    FText("هنوز تراکنشی ثبت نشده.", 13.12f, Modifier.weight(1f), color = c.muted, lineHeight = 13.12f * 1.6f)
                } else {
                    val peakAmt = totals[peakIdx]
                    val pct = Fa.roundHalfUp(peakAmt / totals.sum() * 100)
                    FaIcon(FaGlyph.FIRE, 13.12f, color = Color(0xFFFFB84D))
                    BasicText(
                        buildAnnotatedString {
                            append("بیشترین خرج رو ")
                            withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = c.text)) { append(DAY_FULL[peakIdx]) }
                            append(" داری — ${Fa.digits(pct)}٪ از کل هزینه‌های ماه (${Fa.compact(peakAmt)} تومان).")
                        },
                        Modifier.weight(1f),
                        style = TextStyle(color = c.muted, fontSize = TextUnit(13.12f, TextUnitType.Sp), fontFamily = Vazir, lineHeight = TextUnit(13.12f * 1.6f, TextUnitType.Sp))
                    )
                }
            }
        }
    }
}

// ───────────────────────── «نقشه حرارتی ماه» ─────────────────────────

private fun heatColor(v: Double, maxV: Double): Color? {
    if (v == 0.0) return null
    val ratio = min(v / maxV, 1.0)
    return if (ratio < 0.5) {
        val t = ratio * 2
        Color(
            Math.round(24 + (255 - 24) * t).toInt(), Math.round(230 + (184 - 230) * t).toInt(), Math.round(166 + (77 - 166) * t).toInt(),
            (255 * (0.55 + ratio * 0.45)).roundToInt()
        )
    } else {
        val t = (ratio - 0.5) * 2
        Color(255, Math.round(184 + (93 - 184) * t).toInt(), Math.round(77 + (125 - 77) * t).toInt(), (255 * (0.7 + ratio * 0.3)).roundToInt())
    }
}

@Composable
internal fun HeatmapCard(fin: Finance) {
    val c = Finora.colors
    val hm = remember(fin) { fin.heatmap() }
    val maxV = max(hm.amounts.max(), 1.0)
    val base = if (c.isLight) rgba(15, 23, 42, .06f) else rgba(255, 255, 255, .06f)
    val zero = if (c.isLight) rgba(15, 23, 42, .04f) else rgba(255, 255, 255, .05f)

    GlassCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp)) {
            SectionHead("نقشه حرارتی ماه", "شدت هزینه هر روز")
            // day-of-week header (gap 4, margin-bottom 4)
            Row(Modifier.fillMaxWidth().padding(bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for (l in DAY_SHORT) Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { FText(l, 11.52f, color = c.muted, align = TextAlign.Center) }
            }
            val cells = ArrayList<@Composable (Modifier) -> Unit>()
            repeat(hm.offset) { cells.add { m -> Box(m.aspectRatio(1f).alpha(.15f).clip(RoundedCornerShape(5.dp)).background(base)) } }
            for (d in 1..hm.days) {
                val v = hm.amounts[d - 1]
                val col = heatColor(v, maxV)
                cells.add { m ->
                    Box(m.aspectRatio(1f).clip(RoundedCornerShape(5.dp)).background(col ?: if (v == 0.0) zero else base), contentAlignment = Alignment.Center) {
                        FText(Fa.digits(d), 9.6f, color = Color.White.copy(alpha = .55f), align = TextAlign.Center)
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                cells.chunked(7).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        row.forEach { cell -> cell(Modifier.weight(1f)) }
                        repeat(7 - row.size) { Box(Modifier.weight(1f)) }
                    }
                }
            }
            // legend: «زیاد» [gradient bar] «کم»
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                FText("زیاد", 12.16f, color = c.muted, maxLines = 1, softWrap = false)
                val stops = if (c.isLight) listOf(Color(0xFFD92D52), Color(0xFFE6951A), Color(0xFF0E9F6E), rgba(15, 23, 42, .08f))
                else listOf(Color(0xFFFF5D7D), Color(0xFFFFB84D), Color(0xFF18E6A6), rgba(255, 255, 255, .08f))
                // `linear-gradient(to left, …)` starts at the right edge, which is the start edge in RTL
                Box(Modifier.weight(1f).height(8.dp).clip(CircleShape).background(Brush.horizontalGradient(stops.reversed())))
                FText("کم", 12.16f, color = c.muted, maxLines = 1, softWrap = false)
            }
        }
    }
}

// ───────────────────────── «تفکیک تراکنش‌ها» (دونات) ─────────────────────────

@Composable
internal fun DonutCard(fin: Finance, excludeLoans: Boolean, onToggleLoans: (Boolean) -> Unit) {
    val c = Finora.colors
    val split = remember(fin) { fin.splitExpenseEntries(fin.expenseBreakdown()) }
    val total = split.total
    val slices = split.active
    var sel by remember(fin) { mutableStateOf<Int?>(null) }
    var drill by remember(fin) { mutableStateOf<Int?>(null) }
    val prog = remember(fin) { Animatable(0f) }
    LaunchedEffect(fin) { prog.snapTo(0f); prog.animateTo(1f, tween(850, easing = LinearEasing)) }
    val eased = easeOutCubic(prog.value)
    val track = if (c.isLight) rgba(15, 23, 42, .07f) else rgba(255, 255, 255, .07f)

    GlassCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp)) {
            SectionHead("تفکیک تراکنش‌ها", "کلیک روی هر بخش برای جزئیات")
            LoanToggle(excludeLoans, onToggleLoans)

            // 200×200 donut, centred; margin-top 14 collapses with the toggle row's 12 → +6 over the toggle's own 8
            Box(Modifier.padding(top = 6.dp).align(Alignment.CenterHorizontally).size(200.dp), contentAlignment = Alignment.Center) {
                Canvas(
                    Modifier
                        .fillMaxSize()
                        .pointerInput(slices, total) {
                            detectTapGestures { o ->
                                val k = density
                                val dx = o.x / k - 100f
                                val dy = o.y / k - 100f
                                val dist = sqrt(dx * dx + dy * dy)
                                val r = 86f
                                if (total == 0L || dist < r - 15f || dist > r + 15f) { sel = null; return@detectTapGestures }
                                val a = atan2(dy, dx)
                                val norm = (((a + Math.PI / 2) % (Math.PI * 2)) + Math.PI * 2) % (Math.PI * 2)
                                var cum = 0.0
                                var idx = slices.size - 1
                                for (i in slices.indices) {
                                    cum += slices[i].amount.toDouble() / total * Math.PI * 2
                                    if (norm < cum) { idx = i; break }
                                }
                                sel = idx; drill = idx
                            }
                        }
                ) {
                    val k = density
                    val cx = 100f * k; val cy = 100f * k
                    if (total == 0L || slices.isEmpty()) {
                        drawCircle(rgba(255, 255, 255, .08f), radius = 84f * k, center = Offset(cx, cy), style = Stroke(28f * k))
                    } else {
                        val r = 86f * k
                        drawCircle(track, radius = r, center = Offset(cx, cy), style = Stroke(30f * k))
                        var angle = -90f
                        slices.forEachIndexed { i, e ->
                            val sweep = (e.amount.toDouble() / total * 360.0 * (if (sel == null) eased else 1f)).toFloat()
                            val col = parseHex(e.color)
                            val active = sel == null || sel == i
                            val th = if (sel == i) 34f else 30f
                            drawArc(
                                if (active) col else col.copy(alpha = col.alpha * 0x55 / 255f), angle, sweep, false,
                                Offset(cx - r, cy - r), Size(r * 2, r * 2), style = Stroke(th * k, cap = StrokeCap.Butt)
                            )
                            angle += sweep
                        }
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    val s = sel
                    val centerVal = if (total == 0L) "—" else if (s != null) Fa.compact(slices[s].amount.toDouble()) else Fa.compact(total.toDouble())
                    val centerLbl = if (total == 0L) "بدون داده" else if (s != null) slices[s].name else "هزینه کل"
                    FText(centerVal, 16f, weight = FontWeight.ExtraBold, lineHeight = 16f * 1.2f, align = TextAlign.Center)
                    FText(centerLbl, 11.52f, Modifier.padding(top = 2.dp), color = c.muted, align = TextAlign.Center)
                }
            }

            // legend (gap 8, margin-top 16)
            Column(Modifier.padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (total == 0L || slices.isEmpty()) {
                    if (split.excluded.isEmpty()) FText("هنوز هزینه‌ای ثبت نشده.", 13.44f, Modifier.fillMaxWidth().padding(vertical = 8.dp), color = c.muted, align = TextAlign.Center)
                } else {
                    slices.forEachIndexed { i, e ->
                        DonutLegendRow(e.color, e.name, "${Fa.digits(Fa.roundHalfUp(e.amount.toDouble() / total * 100))}٪", Fa.compact(e.amount.toDouble()), false) { drill = i }
                    }
                }
                for (e in split.excluded) DonutLegendRow(e.color, e.name, "—", Fa.compact(e.amount.toDouble()), true) {}
            }

            // drill-down panel
            val d = drill
            if (d != null && d in slices.indices) {
                val sl = slices[d]
                val txs = remember(fin, d) { fin.activeTransactions().filter { it.type == "expense" && it.category == sl.key }.sortedByDescending { it.createdAt } }
                Column(Modifier.padding(top = 14.dp)) {
                    Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
                    Row(Modifier.padding(top = 14.dp, bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        val shape = RoundedCornerShape(10.dp)
                        Row(
                            Modifier
                                .clip(shape)
                                .background(if (c.isLight) rgba(15, 23, 42, .06f) else rgba(255, 255, 255, .08f))
                                .border(1.dp, if (c.isLight) rgba(15, 23, 42, .10f) else c.border, shape)
                                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { drill = null; sel = null }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically
                        ) {
                            FaIcon(FaGlyph.byName["chevron-right"] ?: "", 12.8f)
                            FText("بازگشت", 12.8f)
                        }
                        FText(sl.name, 16f, weight = FontWeight.Bold)
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (txs.isEmpty()) {
                            FText("تراکنشی یافت نشد.", 13.44f, Modifier.fillMaxWidth().padding(vertical = 8.dp), color = c.muted, align = TextAlign.Center)
                        } else for (t in txs) {
                            Row(Modifier.fillMaxWidth().panel(12, .05f).padding(horizontal = 12.dp, vertical = 9.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    FText(t.note.ifBlank { sl.name.ifBlank { fin.categoryLabel(t.category) } }, 13.12f, weight = FontWeight.SemiBold)
                                    FText(formatJalaliDate(t.createdAt, fin.zone), 12f, color = c.muted)
                                }
                                FText(Fa.money(t.amount), 13.12f, weight = FontWeight.Bold, color = if (c.isLight) c.bad else Color(0xFFFF5D7D), maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DonutLegendRow(colorHex: String, name: String, pct: String, amount: String, excluded: Boolean, onClick: () -> Unit) {
    val c = Finora.colors
    val dot = parseHex(colorHex).let { col ->
        if (excluded) { val l = 0.2126f * col.red + 0.7152f * col.green + 0.0722f * col.blue; Color(l, l, l, col.alpha) } else col
    }
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (excluded) Modifier.alpha(.45f) else Modifier)
            .panel(14, .05f)
            .then(if (excluded) Modifier else Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(12.dp).clip(CircleShape).background(dot))
        BasicText(
            name, Modifier.weight(1f),
            style = TextStyle(
                color = c.text, fontSize = TextUnit(14.08f, TextUnitType.Sp), fontWeight = FontWeight.SemiBold, fontFamily = Vazir,
                textDecoration = if (excluded) TextDecoration.LineThrough else null
            )
        )
        FText(pct, 12.8f, color = c.muted)
        FText(amount, 13.12f, weight = FontWeight.Bold)
    }
}
