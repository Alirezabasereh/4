package com.finora.app.ui.analytics

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import com.finora.app.ui.common.softwareBitmap
import com.finora.app.ui.common.dottedLine
import com.finora.app.ui.common.dashedLine
import com.finora.app.ui.common.blurPaint
import com.finora.app.ui.common.DismissOnOutsideTap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.geometry.Rect
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.TextUnitType
import androidx.compose.ui.unit.dp
import com.finora.app.finance.Finance
import com.finora.app.finance.MonthPace
import com.finora.app.finance.monthPace
import com.finora.app.finance.mpNiceStep
import com.finora.app.ui.common.FText
import com.finora.app.ui.common.FaGlyph
import com.finora.app.ui.common.FaIcon
import com.finora.app.ui.common.GlassCard
import com.finora.app.ui.common.boxShadow
import com.finora.app.ui.common.cssLinearGradient
import com.finora.app.ui.common.ellipseGlow
import com.finora.app.ui.theme.Finora
import com.finora.app.ui.theme.Vazir
import com.finora.app.ui.theme.rgba
import com.finora.app.util.Fa
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private val MP_GOOD = Color(0xFF18E6A6)
private val MP_WARN = Color(0xFFFFB84D)
private val MP_BAD = Color(0xFFFF5D7D)

private fun statusColor(status: String) = when (status) { "bad" -> MP_BAD; "warn" -> MP_WARN; else -> MP_GOOD }
private fun classColor(cls: String) = when (cls) { "c-bad" -> MP_BAD; "c-warn" -> MP_WARN; else -> MP_GOOD }
private fun glyphOf(name: String) = FaGlyph.byName[name] ?: FaGlyph.ROUTE

/** «مسیر ماه» — cumulative spend vs even-pace budget line + forecast fan, hero verdict and the chips (تراز امروز …). */
@Composable
internal fun MonthPaceCard(fin: Finance, screenWidth: Float) {
    val c = Finora.colors
    val m = remember(fin) { fin.monthPace() }
    val small = screenWidth < 420f
    val col = statusColor(m?.status ?: "good")

    val infinite = rememberInfiniteTransition(label = "mp")
    val t = infinite.animateFloat(0f, 1f, infiniteRepeatable(tween(2200, easing = LinearEasing), RepeatMode.Restart), label = "mpPulse")

    GlassCard(Modifier.fillMaxWidth()) {
        Box(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .drawBehind {
                    ellipseGlow(size.width * .92f, -size.height * .12f, 520.dp.toPx(), 200.dp.toPx(), col.copy(alpha = if (c.isLight) .14f else .17f), .70f)
                    ellipseGlow(size.width * .04f, size.height * 1.12f, 420.dp.toPx(), 180.dp.toPx(), if (c.isLight) col.copy(alpha = .08f) else rgba(106, 92, 255, .12f), .70f)
                }
        ) {
            Column(Modifier.padding(if (small) 16.dp else 20.dp)) {
                SectionHead("مسیر ماه", "تحلیل ماه بر اساس مصرف بودجه")
                if (m == null) {
                    Column(Modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, top = 22.dp, bottom = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        FaIcon(FaGlyph.ROUTE, 27.2f, color = c.accent2.copy(alpha = .8f))
                        FText("هنوز بودجه‌ای برای این ماه نداری", 16f, Modifier.padding(top = 8.dp, bottom = 4.dp), FontWeight.Bold, c.text, TextAlign.Center)
                        FText("بعد از ثبت درآمد یا موجودی اولیه، مسیر هزینه‌ها و پیش‌بینی پایان ماه اینجا ساخته می‌شه.", 13.12f, color = c.muted, align = TextAlign.Center, lineHeight = 13.12f * 1.8f)
                    }
                } else {
                    Hero(m, col, t)
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        ChartColumn(m, col, t, if (small) 210f else 230f)
                        Chips(fin, m, small)
                    }
                }
            }
        }
    }
}

// ───────────────────────── hero ─────────────────────────

@Composable
private fun Hero(m: MonthPace, col: Color, t: State<Float>) {
    val c = Finora.colors
    Column(Modifier.padding(bottom = 16.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            val orbShape = RoundedCornerShape(16.dp)
            Box(
                Modifier
                    .size(48.dp)
                    .boxShadow(col.copy(alpha = .20f), offsetY = 8.dp, blur = 22.dp, radius = 16.dp)
                    .clip(orbShape)
                    .drawBehind { drawRect(cssLinearGradient(145f, size.width, size.height, 0f to col.copy(alpha = .24f), 1f to col.copy(alpha = .07f))) }
                    .border(1.dp, col.copy(alpha = .32f), orbShape),
                contentAlignment = Alignment.Center
            ) { FaIcon(glyphOf(m.icon), 17.6f, color = col) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                FText(m.headline, 16.8f, weight = FontWeight.ExtraBold, color = c.text, lineHeight = 16.8f * 1.5f)
                FText(m.subline, 12.8f, color = c.muted, lineHeight = 12.8f * 1.7f)
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(
            Modifier
                .align(Alignment.Start)
                .clip(RoundedCornerShape(999.dp))
                .background(col.copy(alpha = .12f))
                .border(1.dp, col.copy(alpha = .34f), RoundedCornerShape(999.dp))
                .padding(horizontal = 13.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Canvas(Modifier.size(7.dp)) {
                val e = easeOut(min(1f, t.value / 0.7f))
                drawCircle(col.copy(alpha = .55f * (1f - e)), radius = 3.5.dp.toPx() + 8.dp.toPx() * e)
                drawCircle(col, radius = 3.5.dp.toPx())
            }
            FText(m.pill, 11.84f, weight = FontWeight.Bold, color = col, maxLines = 1, softWrap = false)
        }
    }
}

private fun easeOut(x: Float): Float { val k = 1f - x; return 1f - k * k }

// ───────────────────────── chart ─────────────────────────

private const val PAD_T = 26f
private const val PAD_R = 16f
private const val PAD_B = 30f
private const val PAD_L = 46f

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChartColumn(m: MonthPace, col: Color, t: State<Float>, heightDp: Float) {
    val c = Finora.colors
    Column {
        val shape = RoundedCornerShape(18.dp)
        var sel by remember(m) { mutableStateOf<Int?>(null) }
        var lastSel by remember(m) { mutableStateOf<Int?>(null) }          // keeps the box alive while it fades out
        LaunchedEffect(sel) { if (sel != null) lastSel = sel }
        val tipA by animateFloatAsState(if (sel != null) 1f else 0f, tween(180), label = "paceTip")
        var chartBounds by remember { mutableStateOf<Rect?>(null) }
        DismissOnOutsideTap(chartBounds, active = sel != null) { sel = null }   // tapping anywhere else closes it
        val dens = LocalDensity.current.density

        BoxWithConstraints(
            Modifier
                .fillMaxWidth()
                .height(heightDp.dp)
                .clip(shape)
                .background(
                    Brush.verticalGradient(
                        if (c.isLight) listOf(rgba(15, 23, 42, .035f), rgba(15, 23, 42, .01f)) else listOf(rgba(255, 255, 255, .035f), rgba(255, 255, 255, .012f))
                    )
                )
                .border(1.dp, c.border, shape)
                .onGloballyPositioned { chartBounds = it.boundsInRoot() }
        ) {
            BoxWithConstraints(Modifier.fillMaxSize().padding(1.dp)) {
                val w = maxWidth.value
                val h = maxHeight.value
                val cW = w - PAD_L - PAD_R
                val cH = h - PAD_T - PAD_B
                val md = m.md
                val rawMax = max(max(m.budget, m.projected), m.spent) * 1.04
                val step = mpNiceStep(rawMax / 4)
                val yMax = step * 4
                fun X(d: Int) = PAD_L + d.toFloat() / md * cW
                fun Y(v: Double) = (PAD_T + (1 - v / yMax) * cH).toFloat()
                fun dayAt(xDp: Float) = (((xDp - PAD_L) / cW) * md).roundToInt().coerceIn(1, md)

                // the soft glow under the actual line (canvas shadowBlur = 10 device px → sigma 5), a real blur rendered once
                val glowImg = remember(m, col, w, h, dens) {
                    softwareBitmap((w * dens).roundToInt(), (h * dens).roundToInt()) { cv ->
                        val path = android.graphics.Path()
                        for (d in 0..m.td) {
                            val px = X(d) * dens
                            val py = Y(m.cum[d]) * dens
                            if (d == 0) path.moveTo(px, py) else path.lineTo(px, py)
                        }
                        cv.drawPath(path, blurPaint(col.toArgb(), 5f, stroke = true, strokeWidthPx = 2.8f * dens, round = true))
                    }
                }

                Box(
                    Modifier
                        .fillMaxSize()
                        // touch: pressing picks a day; a mostly-horizontal drag keeps following the finger,
                        // a mostly-vertical one is left to the page scroll (CSS touch-action: pan-y)
                        .pointerInput(m, w) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                sel = dayAt(down.position.x / density)
                                val slop = viewConfiguration.touchSlop
                                var decided = false
                                var horizontal = false
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val ch = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if (!decided) {
                                        val dx = Math.abs(ch.position.x - down.position.x)
                                        val dy = Math.abs(ch.position.y - down.position.y)
                                        if (dx > slop || dy > slop) { decided = true; horizontal = dx > dy }
                                    }
                                    if (decided && horizontal) { sel = dayAt(ch.position.x / density); ch.consume() }
                                    if (!ch.pressed) break
                                }
                            }
                        }
                ) {
                    Canvas(Modifier.fillMaxSize()) {
                        drawPace(m, col, c.isLight, w, h, cW, cH, yMax, step, ::X, ::Y, sel ?: lastSel, tipA, glowImg)
                    }
                    // pulsing "today" dot
                    val tx = X(m.td)
                    val ty = Y(m.spent)
                    Box(
                        Modifier
                            .absoluteOffset(x = (tx - 6f).dp, y = (ty - 6f).dp)
                            .size(12.dp)
                            .drawBehind {
                                val e = easeOut(min(1f, t.value / 0.8f))
                                val ringR = 13.dp.toPx() * (.55f + .95f * e)
                                drawCircle(col.copy(alpha = .55f * .9f * (1f - e)), radius = ringR, style = Stroke(2.dp.toPx()))
                                drawCircle(col.copy(alpha = .22f), radius = 6.dp.toPx() + 7.dp.toPx())
                                drawCircle(col.copy(alpha = .30f), radius = 6.dp.toPx() + 3.5.dp.toPx())
                                drawCircle(Color(0xFF0B1020), radius = 6.dp.toPx())
                                drawCircle(col, radius = 4.dp.toPx())
                            }
                    )
                    // tooltip
                    val d = sel ?: lastSel
                    if (d != null && tipA > 0.01f) {
                        val isPast = d <= m.td
                        val v = if (isPast) m.cum[d] else m.forecastAt(d)
                        val idealV = m.ideal(d)
                        val diff = v - idealV
                        val gx = X(d)
                        Layout(
                            content = {
                                Column(
                                    Modifier
                                        .widthIn(min = 150.dp, max = 210.dp)
                                        .width(IntrinsicSize.Max)
                                        .boxShadow(rgba(0, 0, 0, .35f), offsetY = 10.dp, blur = 28.dp, radius = 12.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(rgba(11, 16, 32, .92f))
                                        .border(1.dp, rgba(255, 255, 255, .14f), RoundedCornerShape(12.dp))
                                        .padding(horizontal = 12.dp, vertical = 9.dp)
                                ) {
                                    val tipText = Color(0xFFF8FAFC)
                                    FText(
                                        "${Fa.digits(d)} ${m.monthName}${if (d == m.td) " · امروز" else ""}", 12.8f,
                                        Modifier.padding(bottom = 2.dp), FontWeight.Bold, tipText, lineHeight = 12.8f * 1.75f
                                    )
                                    TipRow(if (isPast) "هزینه تجمعی" else "پیش‌بینی", Fa.plainMoney(v), tipText.copy(alpha = .62f), tipText)
                                    TipRow("مسیر ایده‌آل", Fa.plainMoney(idealV), tipText.copy(alpha = .62f), tipText)
                                    TipRow(
                                        "اختلاف", (if (diff > 0) "+" else "−") + Fa.plainMoney(Math.abs(diff)),
                                        tipText.copy(alpha = .62f), if (diff > 0) MP_BAD else MP_GOOD
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxSize().graphicsLayer { alpha = tipA }
                        ) { measurables, cons ->
                            val p = measurables[0].measure(Constraints(0, cons.maxWidth, 0, cons.maxHeight))
                            layout(cons.maxWidth, cons.maxHeight) {
                                val gxPx = gx * density
                                var left = gxPx + 12.dp.toPx()
                                if (left + p.width > cons.maxWidth - 6.dp.toPx()) left = gxPx - p.width - 12.dp.toPx()
                                p.place(max(6.dp.toPx(), left).roundToInt(), 10.dp.toPx().roundToInt())
                            }
                        }
                    }
                }
            }
        }

        // legend (wraps on narrow screens)
        FlowRow(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            LegendItem("هزینه حقیقی") { Box(Modifier.size(width = 22.dp, height = 3.dp).clip(RoundedCornerShape(3.dp)).background(col)) }
            LegendItem("مسیر ایده‌آل") {
                val k = if (c.isLight) rgba(15, 23, 42, .45f) else rgba(255, 255, 255, .55f)
                Canvas(Modifier.size(width = 22.dp, height = 2.dp)) {
                    dashedLine(k, Offset(0f, 1.dp.toPx()), Offset(size.width, 1.dp.toPx()), 2.dp.toPx(), 4.dp.toPx(), 3.dp.toPx())
                }
            }
            LegendItem("پیش‌بینی") {
                Canvas(Modifier.size(width = 22.dp, height = 3.dp)) {
                    dottedLine(col, Offset(1.5.dp.toPx(), 1.5.dp.toPx()), Offset(size.width, 1.5.dp.toPx()), 3.dp.toPx(), 6.dp.toPx())
                }
            }
        }

        // how the forecast was built
        val noteShape = RoundedCornerShape(12.dp)
        Box(
            Modifier
                .padding(top = 10.dp)
                .fillMaxWidth()
                .clip(noteShape)
                .background(col.copy(alpha = .06f))
                .drawBehind {
                    drawRoundRect(col.copy(alpha = .25f), cornerRadius = CornerRadius(12.dp.toPx()), style = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx()))))
                }
                .padding(horizontal = 12.dp, vertical = 9.dp)
        ) { FText(m.note, 11.52f, color = c.muted, lineHeight = 11.52f * 1.9f) }
    }
}

@Composable
private fun LegendItem(text: String, key: @Composable () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        key()
        FText(text, 13.12f, color = Finora.colors.muted)
    }
}

@Composable
private fun TipRow(label: String, value: String, labelColor: Color, valueColor: Color) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        FText(label, 11.84f, color = labelColor, lineHeight = 11.84f * 1.75f)
        Spacer(Modifier.width(12.dp))
        FText(value, 11.84f, color = valueColor, lineHeight = 11.84f * 1.75f)
    }
}

/** The canvas of the web chart, step by step (grid → budget zone → ideal → forecast → actual → today → x labels). */
private fun DrawScope.drawPace(
    m: MonthPace, col: Color, light: Boolean, w: Float, h: Float, cW: Float, cH: Float, yMax: Double, step: Double,
    X: (Int) -> Float, Y: (Double) -> Float, sel: Int?, selAlpha: Float, glow: ImageBitmap
) {
    val k = density
    val grid = if (light) rgba(15, 23, 42, .08f) else rgba(255, 255, 255, .07f)
    val textCol = if (light) rgba(15, 23, 42, .55f) else rgba(255, 255, 255, .45f)
    val idealCol = if (light) rgba(15, 23, 42, .42f) else rgba(255, 255, 255, .55f)
    val md = m.md
    val td = m.td

    fun paint(color: Color, bold: Boolean, align: Paint.Align) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = android.graphics.Color.argb((color.alpha * 255).roundToInt(), (color.red * 255).roundToInt(), (color.green * 255).roundToInt(), (color.blue * 255).roundToInt())
        textSize = 10.5f * k
        typeface = Typeface.create(Typeface.SANS_SERIF, if (bold) Typeface.BOLD else Typeface.NORMAL)
        textAlign = align
    }
    val nc = drawContext.canvas.nativeCanvas

    // grid + y labels
    val yPaint = paint(textCol, false, Paint.Align.RIGHT)
    for (i in 0..4) {
        val v = step * i
        val y = Y(v) * k
        drawLine(grid, Offset(PAD_L * k, y), Offset((w - PAD_R) * k, y), strokeWidth = 1.dp.toPx())
        nc.drawText(if (i == 0) "۰" else Fa.compact(v), (PAD_L - 8) * k, y - (yPaint.ascent() + yPaint.descent()) / 2f, yPaint)
    }

    // over-budget zone
    if (yMax > m.budget * 1.001) {
        val yb = Y(m.budget) * k
        val zoneA = when (m.status) { "bad" -> .14f; "warn" -> .08f; else -> .045f }
        drawRect(
            Brush.verticalGradient(0f to MP_BAD.copy(alpha = zoneA), 1f to MP_BAD.copy(alpha = zoneA * .15f), startY = PAD_T * k, endY = yb),
            topLeft = Offset(PAD_L * k, PAD_T * k), size = androidx.compose.ui.geometry.Size(cW * k, yb - PAD_T * k)
        )
        dashedLine(MP_BAD.copy(alpha = .55f), Offset(PAD_L * k, yb), Offset((w - PAD_R) * k, yb), 1.2f * k, 2 * k, 4 * k)
        val bp = paint(MP_BAD.copy(alpha = .9f), false, Paint.Align.LEFT)
        nc.drawText("سقف بودجه", (PAD_L + 6) * k, yb - 4 * k - bp.descent(), bp)
    }

    // ideal pace line
    run {
        val path = Path()
        for (d in 0..md) { val px = X(d) * k; val py = Y(m.ideal(d)) * k; if (d == 0) path.moveTo(px, py) else path.lineTo(px, py) }
        drawPath(path, idealCol, style = Stroke(1.6f * k, cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(7 * k, 6 * k))))
    }

    // forecast fan + dotted line
    if (td < md) {
        val hi = min(yMax, m.projHi)
        val lo = max(m.spent, m.projLo)
        val fan = Path().apply {
            moveTo(X(td) * k, Y(m.spent) * k); lineTo(X(md) * k, Y(hi) * k); lineTo(X(md) * k, Y(lo) * k); close()
        }
        drawPath(fan, Brush.horizontalGradient(0f to col.copy(alpha = .02f), 1f to col.copy(alpha = .20f), startX = X(td) * k, endX = X(md) * k))
        dottedLine(col, Offset(X(td) * k, Y(m.spent) * k), Offset(X(md) * k, Y(m.projected) * k), 2.6f * k, 7f * k)
        drawCircle(col, radius = 3.6f * k, center = Offset(X(md) * k, Y(m.projected) * k))
    }

    // actual cumulative area + glowing line
    val pts = (0..td).map { Offset(X(it) * k, Y(m.cum[it]) * k) }
    val baseY = Y(0.0) * k
    val area = Path().apply {
        moveTo(pts.first().x, baseY); pts.forEach { lineTo(it.x, it.y) }; lineTo(pts.last().x, baseY); close()
    }
    drawPath(area, Brush.verticalGradient(0f to col.copy(alpha = .36f), 1f to col.copy(alpha = .01f), startY = PAD_T * k, endY = (PAD_T + cH) * k))
    val line = Path().apply { pts.forEachIndexed { i, p -> if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) } }
    drawImage(glow)
    val sx = X(0) * k
    drawPath(
        line,
        Brush.horizontalGradient(0f to Color(0xFF00D2FF), 1f to col, startX = sx, endX = max(X(td) * k, sx + 1f)),
        style = Stroke(2.8f * k, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )

    // today guide + label
    dashedLine(grid, Offset(X(td) * k, (PAD_T - 4) * k), Offset(X(td) * k, (PAD_T + cH) * k), 1.dp.toPx(), 3 * k, 5 * k)
    val tp = paint(col, true, Paint.Align.CENTER)
    nc.drawText("امروز", X(td) * k, (PAD_T - 8) * k - tp.descent(), tp)

    // x labels
    val xp = paint(textCol, false, Paint.Align.CENTER)
    val xDays = listOf(1, 5, 10, 15, 20, 25).filter { it < md - 2 } + md
    for (d in xDays) nc.drawText(Fa.digits(d), X(d) * k, (h - 9) * k, xp)

    // hover / tap guide
    if (sel != null) {
        dashedLine(Color.White.copy(alpha = .34f * selAlpha), Offset(X(sel) * k, 0f), Offset(X(sel) * k, size.height), 1.dp.toPx(), 3 * k, 3 * k)
    }
}

// ───────────────────────── chips ─────────────────────────

@Composable
private fun Chips(fin: Finance, m: MonthPace, small: Boolean) {
    val tb = remember(fin) { fin.computeTodayBalance() }
    val tbv = remember(tb) { fin.todayBalanceView(tb) }
    val pct = min(100, Fa.roundHalfUp(tb.useRatio * 100).toInt())
    val valueSize = if (small) 16f else 17.92f
    val safeSize = if (small) 20.8f else 24f

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        PaceChip(
            Modifier.fillMaxWidth(), classColor(tb.safeClass), glyphOf(tbv.icon), "تراز امروز", "سقف امروز ${Fa.compact(tb.allowance)}",
            tbv.value, tbv.unit, tbv.note, safeSize, true, pct / 100f, "خرج امروز: ${Fa.compact(tb.todaySpent)}" to "${Fa.digits(pct)}٪ از سقف"
        )
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PaceChip(
                Modifier.weight(1f).fillMaxHeight(), classColor(m.deltaClass),
                if (m.delta > 0) FaGlyph.ARROW_TREND_UP else FaGlyph.ARROW_TREND_DOWN, "فاصله با مسیر", null,
                Fa.plainMoney(Math.abs(m.delta)), "تومان",
                (if (m.delta > 0) "بالاتر از" else "پایین‌تر از") + " مسیر ایده‌آل تا امروز" + (if (m.delta > 0 && m.status == "good") " · ولی پیش‌بینی هنوز داخل بودجه‌ست" else ""),
                valueSize, false, null, null
            )
            PaceChip(
                Modifier.weight(1f).fillMaxHeight(), classColor(m.projClass), FaGlyph.FLAG_CHECKERED, "پیش‌بینی آخر ماه", null,
                Fa.plainMoney(m.projected), "تومان",
                "${Fa.digits(m.projPct)}٪ از بودجه · بازه‌ی محتمل ${Fa.compact(m.projLo)} تا ${Fa.compact(m.projHi)}",
                valueSize, false, null, null
            )
        }
    }
}

@Composable
private fun PaceChip(
    modifier: Modifier, accent: Color, glyph: String, label: String, tag: String?,
    value: String, unit: String, note: String, valueSize: Float, safe: Boolean,
    meter: Float?, foot: Pair<String, String>?
) {
    val c = Finora.colors
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier
            .boxShadow(if (c.isLight) rgba(15, 23, 42, .12f) else rgba(0, 0, 0, .14f), offsetY = 8.dp, blur = 22.dp, radius = 18.dp)
            .clip(shape)
            .background(c.card)
            .drawBehind {
                val second = if (c.isLight) Color.White else rgba(255, 255, 255, .02f)
                drawRect(cssLinearGradient(160f, size.width, size.height, 0f to accent.copy(alpha = .10f), .7f to second, 1f to second))
            }
            .border(1.dp, accent.copy(alpha = .22f), shape)
            .padding(horizontal = if (safe) 16.dp else 14.dp, vertical = if (safe) 15.dp else 13.dp),
        verticalArrangement = Arrangement.spacedBy(if (safe) 9.dp else 7.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(32.dp).clip(RoundedCornerShape(11.dp)).background(accent.copy(alpha = .16f)), contentAlignment = Alignment.Center) {
                FaIcon(glyph, 13.76f, color = accent)
            }
            FText(label, 12.48f, Modifier.weight(1f), FontWeight.Bold, c.muted)
            if (tag != null) {
                FText(
                    tag, 10.56f,
                    Modifier.clip(RoundedCornerShape(999.dp)).background(accent.copy(alpha = .12f)).padding(horizontal = 8.dp, vertical = 2.dp),
                    FontWeight.Bold, accent, maxLines = 1, softWrap = false
                )
            }
        }
        BasicText(
            buildAnnotatedString {
                withStyle(SpanStyle(fontSize = TextUnit(valueSize, TextUnitType.Sp), fontWeight = FontWeight.ExtraBold, color = c.text)) { append(value) }
                withStyle(SpanStyle(fontSize = TextUnit(11.2f, TextUnitType.Sp), fontWeight = FontWeight.SemiBold, color = c.muted)) { append(" $unit") }
            },
            style = TextStyle(fontFamily = Vazir, lineHeight = TextUnit(valueSize * 1.35f, TextUnitType.Sp))
        )
        FText(note, 11.52f, color = c.muted, lineHeight = 11.52f * 1.6f)
        if (meter != null) {
            Box(Modifier.fillMaxWidth().height(7.dp).clip(CircleShape).background(if (c.isLight) rgba(15, 23, 42, .08f) else rgba(255, 255, 255, .09f))) {
                if (meter > 0f) Box(
                    Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(meter.coerceIn(0f, 1f))
                        .background(Brush.horizontalGradient(listOf(accent.copy(alpha = .55f), accent)), CircleShape)
                )
            }
        }
        if (foot != null) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                FText(foot.first, 10.88f, color = c.muted)
                FText(foot.second, 10.88f, color = c.muted)
            }
        }
    }
}
