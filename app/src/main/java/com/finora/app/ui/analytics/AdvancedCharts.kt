package com.finora.app.ui.analytics

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import com.finora.app.ui.common.DismissOnOutsideTap
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.geometry.Rect
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.finora.app.finance.AnalyticsLogic
import com.finora.app.finance.Finance
import com.finora.app.finance.compare6
import com.finora.app.finance.last30
import com.finora.app.finance.peakMonths
import com.finora.app.ui.common.FText
import com.finora.app.ui.common.GlassCard
import com.finora.app.ui.theme.Finora
import com.finora.app.ui.theme.rgba
import com.finora.app.util.Fa
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

private val GREEN = Color(0xFF18E6A6)
private val RED = Color(0xFFFF5D7D)

private fun chartPaint(color: Color, sizeDp: Float, k: Float, bold: Boolean, align: Paint.Align) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    this.color = color.toArgb()
    textSize = sizeDp * k
    typeface = Typeface.create(Typeface.SANS_SERIF, if (bold) Typeface.BOLD else Typeface.NORMAL)
    textAlign = align
}

/** Canvas `roundRect(ctx, x, y, w, h, r)` of the web charts (all four corners, radius clamped to the box). */
private fun DrawScope.roundRectPx(color: Color, x: Float, y: Float, w: Float, h: Float, r: Float) {
    if (w <= 0f || h <= 0f) return
    val rr = min(r, min(w, h) / 2f)
    drawRoundRect(color, Offset(x, y), Size(w, h), CornerRadius(rr))
}

private fun DrawScope.roundRectBrushPx(brush: Brush, x: Float, y: Float, w: Float, h: Float, r: Float) {
    if (w <= 0f || h <= 0f) return
    val rr = min(r, min(w, h) / 2f)
    drawRoundRect(brush, Offset(x, y), Size(w, h), CornerRadius(rr))
}

// ───────────────────────── «روند ۳۰ روز اخیر» ─────────────────────────

@Composable
internal fun TrendCard(fin: Finance) {
    val c = Finora.colors
    val days = remember(fin) { fin.last30() }
    var sel by remember(days) { mutableStateOf<Int?>(null) }
    val textCol = if (c.isLight) rgba(15, 23, 42, .55f) else rgba(255, 255, 255, .42f)
    val tipBg = if (c.isLight) rgba(15, 23, 42, .82f) else rgba(0, 0, 0, .78f)

    GlassCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp)) {
            SectionHead("روند ۳۰ روز اخیر", "هزینه روزانه")
            Canvas(
                Modifier
                    .fillMaxWidth()
                    .height(190.dp)
                    .pointerInput(days) {
                        detectTapGestures { o ->
                            val k = density
                            val cW = size.width / k - 28f
                            val mx = o.x / k
                            var best = 0
                            var bestD = Float.MAX_VALUE
                            for (i in days.indices) {
                                val d = Math.abs(14f + i / 29f * cW - mx)
                                if (d < bestD) { bestD = d; best = i }
                            }
                            sel = best
                        }
                    }
            ) {
                val k = density
                val w = size.width / k
                val h = 190f
                val maxV = max(days.maxOf { it.value }, 1.0)
                val padL = 14f; val padR = 14f; val padT = 22f; val padB = 32f
                val cW = w - padL - padR
                val cH = h - padT - padB
                val pts = days.mapIndexed { i, d -> Offset((padL + i / 29f * cW) * k, (padT + ((1 - d.value / maxV) * cH).toFloat()) * k) }

                fun smooth(p: Path) {
                    p.moveTo(pts[0].x, pts[0].y)
                    for (i in 1 until pts.size) {
                        val cx = (pts[i - 1].x + pts[i].x) / 2f
                        p.cubicTo(cx, pts[i - 1].y, cx, pts[i].y, pts[i].x, pts[i].y)
                    }
                }
                val area = Path().apply {
                    smooth(this)
                    lineTo(pts.last().x, (padT + cH) * k); lineTo(pts[0].x, (padT + cH) * k); close()
                }
                drawPath(area, Brush.verticalGradient(0f to GREEN.copy(alpha = .35f), 1f to GREEN.copy(alpha = .01f), startY = padT * k, endY = (padT + cH) * k))
                val line = Path().apply { smooth(this) }
                drawPath(line, GREEN, style = Stroke(2.2f * k, cap = StrokeCap.Butt, join = StrokeJoin.Miter))
                pts.forEachIndexed { i, p -> if (days[i].value != 0.0) drawCircle(GREEN, radius = 3.5f * k, center = p) }

                val nc = drawContext.canvas.nativeCanvas
                val lp = chartPaint(textCol, 10f, k, false, Paint.Align.CENTER)
                var i = 0
                while (i < 30) { nc.drawText(Fa.digits(days[i].jd), pts[i].x, (h - 8) * k, lp); i += 5 }

                val s = sel
                if (s != null) {
                    val p = pts[s]
                    drawCircle(Color.White, radius = 5f * k, center = p)
                    val label = Fa.compact(days[s].value)
                    val tp = chartPaint(Color.White, 11f, k, true, Paint.Align.CENTER)
                    val tw = tp.measureText(label) / k + 16f
                    val tx = max(4f, min(p.x / k - tw / 2f, w - tw - 4f))
                    val ty = max(4f, p.y / k - 30f)
                    roundRectPx(tipBg, tx * k, ty * k, tw * k, 22f * k, 6f * k)
                    nc.drawText(label, (tx + tw / 2f) * k, (ty + 15f) * k, tp)
                }
            }
        }
    }
}

// ───────────────────────── «مقایسه ۶ ماه» ─────────────────────────

@Composable
internal fun CompareCard(fin: Finance) {
    val c = Finora.colors
    val data = remember(fin) { fin.compare6() }
    var sel by remember(data) { mutableStateOf<Int?>(null) }
    var lastSel by remember(data) { mutableStateOf<Int?>(null) }          // kept while the tooltip fades out
    LaunchedEffect(sel) { if (sel != null) lastSel = sel }
    val tipA by animateFloatAsState(if (sel != null) 1f else 0f, tween(180), label = "cmpTip")
    var chartBounds by remember { mutableStateOf<Rect?>(null) }
    DismissOnOutsideTap(chartBounds, active = sel != null) { sel = null }   // a tap anywhere else closes it
    val textCol = if (c.isLight) rgba(15, 23, 42, .55f) else rgba(255, 255, 255, .42f)
    val grid = if (c.isLight) rgba(15, 23, 42, .08f) else rgba(255, 255, 255, .07f)
    val tipBg = if (c.isLight) rgba(15, 23, 42, .82f) else rgba(0, 0, 0, .78f)

    GlassCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp)) {
            SectionHead("مقایسه ۶ ماه", "درآمد در برابر هزینه")
            Canvas(
                Modifier
                    .fillMaxWidth()
                    .height(190.dp)
                    .onGloballyPositioned { chartBounds = it.boundsInRoot() }
                    .pointerInput(data) {
                        detectTapGestures { o ->
                            val k = density
                            val cW = size.width / k - 20f
                            sel = floor((o.x / k - 10f) / (cW / 6f)).toInt().coerceIn(0, 5)
                        }
                    }
            ) {
                val k = density
                val w = size.width / k
                val h = 190f
                val maxV = max(data.maxOf { max(it.expense, it.income) }, 1.0)
                val padL = 10f; val padR = 10f; val padT = 18f; val padB = 38f
                val cW = w - padL - padR
                val cH = h - padT - padB
                val groupW = cW / 6f
                val barW = groupW * 0.28f
                val gap = groupW * 0.08f
                val nc = drawContext.canvas.nativeCanvas

                for (i in 0..3) {
                    val y = (padT + i / 3f * cH) * k
                    drawLine(grid, Offset(padL * k, y), Offset((padL + cW) * k, y), strokeWidth = 1f * k)
                }
                val lp = chartPaint(textCol, 10f, k, false, Paint.Align.CENTER)
                data.forEachIndexed { i, d ->
                    val cx = padL + (i + 0.5f) * groupW
                    val iX = cx - gap / 2f - barW
                    val eX = cx + gap / 2f
                    val iH = (d.income / maxV * cH).toFloat()
                    roundRectBrushPx(
                        Brush.verticalGradient(0f to GREEN, 1f to GREEN.copy(alpha = .3f), startY = (padT + cH - iH) * k, endY = (padT + cH) * k),
                        iX * k, (padT + cH - iH) * k, barW * k, iH * k, 4f * k
                    )
                    val eH = (d.expense / maxV * cH).toFloat()
                    roundRectBrushPx(
                        Brush.verticalGradient(0f to RED, 1f to RED.copy(alpha = .3f), startY = (padT + cH - eH) * k, endY = (padT + cH) * k),
                        eX * k, (padT + cH - eH) * k, barW * k, eH * k, 4f * k
                    )
                    nc.drawText(d.label, cx * k, (h - 10f) * k, lp)
                }
                val s = sel ?: lastSel
                if (s != null && tipA > 0.01f) {
                    val d = data[s]
                    val cx = padL + (s + 0.5f) * groupW
                    val label = "د: ${Fa.compact(d.income)} | ه: ${Fa.compact(d.expense)}"
                    val tp = chartPaint(Color.White, 10f, k, true, Paint.Align.CENTER).apply { alpha = (255 * tipA).toInt() }
                    val tw = tp.measureText(label) / k + 16f
                    val tx = max(4f, min(cx - tw / 2f, w - tw - 4f))
                    roundRectPx(tipBg.copy(alpha = tipBg.alpha * tipA), tx * k, 2f * k, tw * k, 22f * k, 5f * k)
                    nc.drawText(label, (tx + tw / 2f) * k, 16f * k, tp)
                }
            }
            // .adv-legend (margin-top 14, gap 14)
            Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                for ((col, text) in listOf(GREEN to "درآمد", RED to "هزینه")) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(10.dp).clip(CircleShape).background(col))
                        FText(text, 13.12f, color = c.muted)
                    }
                }
            }
        }
    }
}

// ───────────────────────── «پرهزینه‌ترین ماه‌ها» ─────────────────────────

@Composable
internal fun PeakMonthsCard(fin: Finance) {
    val c = Finora.colors
    val rows = remember(fin) { fin.peakMonths() }
    val maxExp = max(rows.maxOfOrNull { it.expense } ?: 0.0, 1.0)
    var go by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { go = true }

    GlassCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp)) {
            SectionHead("پرهزینه‌ترین ماه‌ها", "رتبه‌بندی بر اساس هزینه کل")
            if (rows.isEmpty() || rows.all { it.expense == 0.0 }) {
                FText("هنوز داده‌ای برای مقایسه وجود نداره.", 14.4f, Modifier.fillMaxWidth().padding(vertical = 14.dp), color = c.muted, align = TextAlign.Center)
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    rows.forEachIndexed { i, r ->
                        val frac by animateFloatAsState(
                            if (go) (r.expense / maxExp).toFloat() else 0f,
                            tween(900, easing = CubicBezierEasing(.16f, 1f, .3f, 1f)), label = "peak$i"
                        )
                        val barColor = when (i) { 0 -> Color(0xFFFFB84D); 1 -> Color(0xFF6A5CFF); 2 -> Color(0xFF00D2FF); else -> rgba(255, 255, 255, .4f) }
                        val (rankBg, rankFg) = when (i) {
                            0 -> rgba(255, 184, 77, .22f) to c.warn
                            1 -> rgba(106, 92, 255, .18f) to c.accent1
                            2 -> rgba(0, 210, 255, .16f) to c.accent2
                            else -> (if (c.isLight) rgba(15, 23, 42, .07f) else rgba(255, 255, 255, .07f)) to c.muted
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(32.dp).clip(RoundedCornerShape(10.dp)).background(rankBg), contentAlignment = Alignment.Center) {
                                FText(Fa.digits(i + 1), 13.12f, weight = FontWeight.ExtraBold, color = rankFg)
                            }
                            Box(
                                Modifier
                                    .weight(1f)
                                    .height(30.dp)
                                    .clip(CircleShape)
                                    .background(if (c.isLight) rgba(15, 23, 42, .06f) else rgba(255, 255, 255, .06f))
                            ) {
                                // the bar grows from the PHYSICAL left edge (`left:0`), the label sits at the start (right)
                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                    Box(Modifier.fillMaxHeight().fillMaxWidth(frac).clip(CircleShape).background(barColor))
                                }
                                Row(Modifier.matchParentSize().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    FText(r.label, 12.8f, weight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                    if (r.isCurrent) FText("(جاری)", 11.2f, color = c.text.copy(alpha = .6f), maxLines = 1, softWrap = false)
                                }
                            }
                            FText(Fa.compact(r.expense), 13.12f, weight = FontWeight.Bold, color = c.muted, maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }
    }
}
