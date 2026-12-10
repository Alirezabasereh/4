package com.finora.app.ui.analytics

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.TextUnitType
import androidx.compose.ui.unit.dp
import com.finora.app.finance.Finance
import com.finora.app.finance.loanSummary
import com.finora.app.ui.common.FText
import com.finora.app.ui.common.FaGlyph
import com.finora.app.ui.common.FaIcon
import com.finora.app.ui.common.GlassCard
import com.finora.app.ui.common.boxShadow
import com.finora.app.ui.common.circleGlow
import com.finora.app.ui.common.cssLinearGradient
import com.finora.app.ui.theme.Finora
import com.finora.app.ui.theme.Vazir
import com.finora.app.ui.theme.rgba
import com.finora.app.util.Fa
import kotlin.math.floor

/** `.loan-summary-card` — «خلاصه وضعیت وام‌ها»: remaining-this-month hero + repayment ring, four chips, footer sentence. */
@Composable
internal fun LoanSummaryCard(fin: Finance) {
    val c = Finora.colors
    val s = remember(fin) { fin.loanSummary() }

    GlassCard(Modifier.fillMaxWidth()) {
        Box(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .drawBehind {
                    // ::before  top-left 220px (-60/-60) pink · ::after bottom-right 200px (-60/-60) amber
                    circleGlow(-60.dp.toPx() + 110.dp.toPx(), -60.dp.toPx() + 110.dp.toPx(), 110.dp.toPx(), rgba(255, 60, 172, .20f), .65f)
                    circleGlow(size.width + 60.dp.toPx() - 100.dp.toPx(), size.height + 60.dp.toPx() - 100.dp.toPx(), 100.dp.toPx(), rgba(245, 158, 11, .16f), .65f)
                }
        ) {
            Column(Modifier.padding(18.dp)) {
                SectionHead("خلاصه وضعیت وام‌ها", "بر اساس وام‌ها و اقساط ثبت‌شده")

                // ── hero (stacked + centred on phones) ──
                val heroShape = RoundedCornerShape(22.dp)
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(heroShape)
                        .drawBehind {
                            drawRect(cssLinearGradient(160f, size.width, size.height, 0f to rgba(255, 60, 172, .10f), .6f to rgba(245, 158, 11, .05f), 1f to Color.Transparent))
                        }
                        .border(1.dp, if (c.isLight) rgba(15, 23, 42, .10f) else rgba(255, 255, 255, .07f), heroShape)
                        .padding(horizontal = 16.dp, vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        FText("باقی‌مانده این ماه", 13.12f, color = c.muted, align = TextAlign.Center)
                        BasicText(
                            Fa.money(s.remainingThisMonth),
                            Modifier.fillMaxWidth(),
                            style = TextStyle(
                                brush = Brush.horizontalGradient(listOf(Color(0xFFFF9A44), Color(0xFFFF3CAC))),
                                fontSize = TextUnit(30.4f, TextUnitType.Sp), fontWeight = FontWeight.Black, fontFamily = Vazir,
                                lineHeight = TextUnit(30.4f * 1.2f, TextUnitType.Sp), textAlign = TextAlign.Center
                            )
                        )
                        val sub = when {
                            s.activeCount == 0 -> "همه‌ی وام‌ها تسویه شده‌اند"
                            s.paidThisMonth > 0 -> "${Fa.money(s.paidThisMonth)} از این ماه پرداخت شده"
                            else -> "هنوز پرداختی برای این ماه ثبت نشده"
                        }
                        FText(sub, 12.8f, color = c.muted, align = TextAlign.Center, lineHeight = 12.8f * 1.5f)
                        // .loan-month-bar (margin-top 6)
                        Box(
                            Modifier
                                .padding(top = 6.dp)
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(CircleShape)
                                .background(if (c.isLight) rgba(15, 23, 42, .08f) else rgba(255, 255, 255, .08f))
                                .border(1.dp, if (c.isLight) rgba(15, 23, 42, .06f) else rgba(255, 255, 255, .05f), CircleShape)
                        ) {
                            if (s.monthPct > 0) Box(
                                Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(s.monthPct / 100f)
                                    .background(Brush.horizontalGradient(listOf(Color(0xFFFF3CAC), Color(0xFFFF9A44))), CircleShape)
                            )
                        }
                        FText(
                            if (s.monthlyTotal > 0) "${Fa.digits(s.monthPct)}٪ از اقساط این ماه ثبت شده" else "هنوز اقساطی برای این ماه ثبت نشده",
                            11.84f, Modifier.padding(top = 6.dp), color = c.muted, align = TextAlign.Center
                        )
                    }
                    LoanRing(s.progressPct)
                }

                // ── chips: flex-wrap, each flex 1 1 150px / min 140px, gap 10 ──
                BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 16.dp)) {
                    val perRow = floor((maxWidth.value + 10f) / 160f).toInt().coerceIn(1, 4)
                    val chips: List<@Composable (Modifier) -> Unit> = listOf(
                        { m -> LoanChip(FaGlyph.HAND_HOLDING_DOLLAR, Fa.digits(s.count), "تعداد وام‌ها", Color(0xFF6A5CFF), Color(0xFFA78BFA), rgba(106, 92, 255, .10f), m) },
                        { m -> LoanChip(FaGlyph.byName["calendar-days"] ?: FaGlyph.CIRCLE_CHECK, Fa.money(s.monthlyTotal), "مجموع اقساط ماهانه", Color(0xFF00D2FF), Color(0xFF38BDF8), rgba(0, 210, 255, .10f), m) },
                        { m -> LoanChip(FaGlyph.CIRCLE_CHECK, Fa.money(s.totalPaid), "پرداخت‌شده تاکنون", Color(0xFF18E6A6), Color(0xFF34D399), rgba(24, 230, 166, .10f), m) },
                        { m -> LoanChip(FaGlyph.byName["scale-balanced"] ?: FaGlyph.WALLET, Fa.money(s.totalRemaining), "مانده کل بدهی", Color(0xFFF59E0B), Color(0xFFFBBF24), rgba(245, 158, 11, .10f), m) }
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        chips.chunked(perRow).forEach { rowChips ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                rowChips.forEach { ch -> ch(Modifier.weight(1f)) }
                            }
                        }
                    }
                }

                // ── footer ──
                val bold = SpanStyle(fontWeight = FontWeight.Bold, color = c.text)
                val footer = buildAnnotatedString {
                    when {
                        s.count == 0 -> append("وقتی اولین وامت رو از بخش «وام‌ها و اقساط» اضافه کنی، خلاصه وضعیتش اینجا نمایش داده میشه.")
                        s.activeCount == 0 -> append("🎉 تبریک! همه‌ی وام‌هات به‌طور کامل تسویه شده‌اند.")
                        s.remainingThisMonth <= 0 -> append("✅ اقساط این ماه رو کامل ثبت کردی، آفرین!")
                        else -> {
                            append("از ${Fa.digits(s.count)} وام ثبت‌شده، "); withStyle(bold) { append(Fa.digits(s.activeCount)) }
                            append(" فعال و "); withStyle(bold) { append(Fa.digits(s.doneCount)) }
                            append(" تسویه‌شده‌اند. این ماه هنوز "); withStyle(bold) { append(Fa.money(s.remainingThisMonth)) }
                            append(" از اقساطت باقی مونده.")
                        }
                    }
                }
                Box(Modifier.padding(top = 16.dp).fillMaxWidth().nestedSurface(16.dp, .04f, .06f).padding(horizontal = 14.dp, vertical = 12.dp)) {
                    BasicText(
                        footer,
                        style = TextStyle(color = c.muted, fontSize = TextUnit(13.76f, TextUnitType.Sp), fontFamily = Vazir, lineHeight = TextUnit(13.76f * 1.6f, TextUnitType.Sp))
                    )
                }
            }
        }
    }
}

@Composable
private fun LoanChip(glyph: String, value: String, caption: String, g1: Color, g2: Color, tint: Color, modifier: Modifier) {
    val c = Finora.colors
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier
            .background(tint, shape)
            .border(1.dp, if (c.isLight) rgba(15, 23, 42, .10f) else rgba(255, 255, 255, .08f), shape)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(34.dp)
                .boxShadow(rgba(0, 0, 0, .18f), offsetY = 6.dp, blur = 14.dp, radius = 10.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Brush.linearGradient(listOf(g1, g2))),
            contentAlignment = Alignment.Center
        ) { FaIcon(glyph, 15.04f, color = Color.White) }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            FText(value, 15.68f, weight = FontWeight.Black, color = c.text, lineHeight = 15.68f * 1.3f)
            FText(caption, 11.52f, color = c.muted)
        }
    }
}

/** `.loan-ring` — 118px conic ring (green arc from 12 o'clock), inner disc, percent + caption. */
@Composable
private fun LoanRing(pct: Int) {
    val c = Finora.colors
    Box(Modifier.size(118.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(118.dp)) {
            val d = size.width
            val track = if (c.isLight) rgba(15, 23, 42, .10f) else rgba(255, 255, 255, .10f)
            val arc = if (c.isLight) Color(0xFF0E9F6E) else Color(0xFF18E6A6)
            drawCircle(track, radius = d / 2f)
            if (pct > 0) drawArc(arc, startAngle = -90f, sweepAngle = 360f * pct / 100f, useCenter = true, topLeft = Offset.Zero, size = Size(d, d))
            drawCircle(if (c.isLight) rgba(15, 23, 42, .08f) else rgba(255, 255, 255, .08f), radius = d / 2f - 0.5f, style = Stroke(1.dp.toPx()))
            val inner = d / 2f - 10.dp.toPx()
            drawCircle(
                Brush.verticalGradient(
                    0f to (if (c.isLight) Color.White else Color(0xFF111827)), 1f to (if (c.isLight) Color(0xFFF3F5FB) else Color(0xFF0B1022)),
                    startY = d / 2f - inner, endY = d / 2f + inner
                ),
                radius = inner, center = Offset(d / 2f, d / 2f)
            )
            drawCircle(if (c.isLight) rgba(15, 23, 42, .06f) else rgba(255, 255, 255, .06f), radius = inner - 0.5f, center = Offset(d / 2f, d / 2f), style = Stroke(1.dp.toPx()))
        }
        Column(Modifier.padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            FText("${Fa.digits(pct)}٪", 20.8f, weight = FontWeight.Black, lineHeight = 20.8f, align = TextAlign.Center)
            FText("پیشرفت کل بازپرداخت", 10.88f, Modifier.widthIn(max = 80.dp), color = c.muted, align = TextAlign.Center, lineHeight = 10.88f * 1.3f)
        }
    }
}
