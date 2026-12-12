package com.finora.app.ui.ai

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.TextUnitType
import androidx.compose.ui.unit.dp
import com.finora.app.core.AppController
import com.finora.app.finance.Finance
import com.finora.app.finance.SmartInsight
import com.finora.app.finance.analysisInsight
import com.finora.app.finance.smartInsights
import com.finora.app.ui.analytics.SectionHead
import com.finora.app.ui.common.FText
import com.finora.app.ui.common.FaGlyph
import com.finora.app.ui.common.FaIcon
import com.finora.app.ui.common.boxShadow
import com.finora.app.ui.common.cssLinearGradient
import com.finora.app.ui.theme.Finora
import com.finora.app.ui.theme.FaSolid
import com.finora.app.ui.theme.Vazir
import com.finora.app.ui.theme.rgba
import kotlin.math.max
import kotlin.math.sqrt

/** «دستیار مالی AI» — Smart Insights list, the «تحلیل هوشمند» card and the chat teaser. */
@Composable
fun AiScreen(controller: AppController, onProfile: () -> Unit, scrollToTopTick: Int = 0) {
    val c = Finora.colors
    val data by controller.data.collectAsState()
    val exclude by controller.excludeLoans.collectAsState()
    val viewing by controller.viewingMonthKey.collectAsState()
    val tick by controller.tick.collectAsState()
    val fin = remember(data, exclude, viewing, tick) { Finance(data, controller.zone, System.currentTimeMillis(), exclude, viewing) }
    val insights = remember(fin) { fin.smartInsights() }
    val analysis = remember(fin) { fin.analysisInsight() }

    val scroll = rememberScrollState()
    val initialTick = androidx.compose.runtime.remember { scrollToTopTick }   // only react to taps made AFTER this page appeared
    LaunchedEffect(scrollToTopTick) {
        if (scrollToTopTick != initialTick) scroll.animateScrollTo(0, tween(450, easing = androidx.compose.animation.core.FastOutSlowInEasing))
    }

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(scroll)
            .padding(start = 14.dp, top = 18.dp, end = 14.dp, bottom = 106.dp)
    ) {
        // page head (same as the other pages)
        Row(Modifier.fillMaxWidth().padding(bottom = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                FText("دستیار مالی AI", 14.4f, Modifier.padding(bottom = 6.dp), FontWeight.Bold, c.text)
                FText("نتیجه‌های تحلیلی و پیشنهادهای هوشمند", 14.4f, color = c.muted, lineHeight = 25f)
            }
            val shape = RoundedCornerShape(18.dp)
            Box(
                Modifier
                    .size(width = 52.dp, height = 54.dp)
                    .then(
                        if (c.isLight) Modifier.boxShadow(rgba(15, 23, 42, .18f), offsetY = 8.dp, blur = 22.dp, spread = (-8).dp, radius = 18.dp)
                        else Modifier.boxShadow(rgba(0, 0, 0, .28f), offsetY = 18.dp, blur = 50.dp, radius = 18.dp)
                    )
                    .clip(shape)
                    .background(if (c.isLight) Color.White else rgba(255, 255, 255, .07f))
                    .border(1.dp, if (c.isLight) rgba(15, 23, 42, .10f) else rgba(255, 255, 255, .10f), shape)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onProfile),
                contentAlignment = Alignment.Center
            ) { FaIcon(FaGlyph.USER, 16f, color = c.text) }
        }

        // .ai-card.ai-placeholder
        val cardShape = RoundedCornerShape(28.dp)
        Box(
            Modifier
                .fillMaxWidth()
                .then(
                    if (c.isLight) Modifier.boxShadow(rgba(15, 23, 42, .14f), offsetY = 12.dp, blur = 32.dp, spread = (-8).dp, radius = 28.dp)
                    else Modifier.boxShadow(rgba(0, 0, 0, .24f), offsetY = 24.dp, blur = 60.dp, radius = 28.dp)
                )
                .clip(cardShape)
                .drawBehind {
                    if (c.isLight) {
                        drawRect(Color.White)
                        pctGlow(.12f, .18f, rgba(10, 136, 173, .14f), .22f)
                        pctGlow(.88f, .18f, rgba(214, 36, 127, .10f), .20f)
                        pctGlow(.18f, .82f, rgba(14, 159, 110, .10f), .22f)
                    } else {
                        drawRect(cssLinearGradient(135f, size.width, size.height, 0f to rgba(7, 11, 23, .92f), .5f to rgba(16, 19, 34, .94f), 1f to rgba(7, 11, 23, .92f)))
                        pctGlow(.12f, .18f, rgba(0, 210, 255, .18f), .20f)
                        pctGlow(.88f, .18f, rgba(255, 60, 172, .16f), .18f)
                        pctGlow(.18f, .82f, rgba(24, 230, 166, .13f), .20f)
                        pctGlow(.82f, .78f, rgba(106, 92, 255, .18f), .24f)
                    }
                }
                .border(1.dp, if (c.isLight) rgba(15, 23, 42, .12f) else rgba(255, 255, 255, .10f), cardShape)
        ) {
            Column(Modifier.padding(20.dp)) {
                SectionHead("Smart Insights", "تحلیل هوشمند بر پایه داده‌های تو")
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    insights.forEachIndexed { i, ins -> InsightCard(ins, i) }
                }
                AnalysisCard(analysis)
                ChatTeaser()
            }
        }
    }
}

/** `radial-gradient(circle at X% Y%, color, transparent S%)` — S is a share of the farthest-corner distance. */
private fun DrawScope.pctGlow(cx: Float, cy: Float, color: Color, stop: Float) {
    val center = Offset(size.width * cx, size.height * cy)
    val dx = max(center.x, size.width - center.x)
    val dy = max(center.y, size.height - center.y)
    val r = sqrt(dx * dx + dy * dy) * stop
    drawCircle(Brush.radialGradient(listOf(color, color.copy(alpha = 0f)), center = center, radius = r), radius = r, center = center)
}

private fun typeColor(type: String, light: Boolean): Color = when (type) {
    "good" -> if (light) Color(0xFF0E9F6E) else Color(0xFF18E6A6)
    "warn" -> if (light) Color(0xFFC2700A) else Color(0xFFFFB84D)
    "bad" -> if (light) Color(0xFFD92D52) else Color(0xFFFF5D7D)
    else -> if (light) Color(0xFF0A88AD) else Color(0xFF00D2FF)
}

/** `.smart-insight` — fades / slides in with a 90ms stagger. */
@Composable
private fun InsightCard(ins: SmartInsight, index: Int) {
    val c = Finora.colors
    val anim = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(index * 90L)
        anim.animateTo(1f, tween(420, easing = CubicBezierEasing(.2f, .8f, .2f, 1f)))
    }
    val col = typeColor(ins.type, c.isLight)
    val shape = RoundedCornerShape(22.dp)
    val base: Color = when (ins.type) { "good" -> Color(0xFF18E6A6); "warn" -> Color(0xFFFFB84D); "bad" -> Color(0xFFFF5D7D); else -> Color(0xFF6A5CFF) }
    Row(
        Modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = anim.value
                translationY = (1f - anim.value) * 14.dp.toPx()
                val s = .985f + .015f * anim.value
                scaleX = s; scaleY = s
            }
            .heightIn(min = 124.dp)
            .clip(shape)
            .drawBehind {
                val first: Color
                val second: Color
                if (c.isLight) {
                    first = when (ins.type) { "good" -> rgba(14, 159, 110, .10f); "warn" -> rgba(194, 112, 10, .10f); "bad" -> rgba(217, 45, 82, .09f); else -> rgba(90, 73, 242, .06f) }
                    second = c.surface
                } else {
                    first = when (ins.type) { "good" -> rgba(24, 230, 166, .08f); "warn" -> rgba(255, 184, 77, .08f); "bad" -> rgba(255, 93, 125, .08f); else -> rgba(255, 255, 255, .08f) }
                    second = rgba(255, 255, 255, .04f)
                }
                drawRect(Brush.verticalGradient(listOf(first, second)))
            }
            .border(
                1.dp,
                if (c.isLight) when (ins.type) { "good" -> rgba(14, 159, 110, .24f); "warn" -> rgba(194, 112, 10, .26f); "bad" -> rgba(217, 45, 82, .24f); else -> rgba(15, 23, 42, .12f) }
                else when (ins.type) { "good" -> rgba(24, 230, 166, .18f); "warn" -> rgba(255, 184, 77, .20f); "bad" -> rgba(255, 93, 125, .18f); else -> rgba(255, 255, 255, .08f) },
                shape
            )
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.Top
    ) {
        // the inline style of the web sets the icon bubble to rgba(type, .14)
        Box(
            Modifier
                .size(50.dp)
                .boxShadow(base.copy(alpha = .14f), offsetY = 8.dp, blur = 20.dp, radius = 18.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(base.copy(alpha = .14f)),
            contentAlignment = Alignment.Center
        ) { FaIcon(FaGlyph.byName[ins.icon] ?: FaGlyph.CIRCLE_INFO, 16.8f, color = col) }
        Column(Modifier.weight(1f)) {
            FText(ins.title, 16f, Modifier.padding(bottom = 6.dp), FontWeight.Bold, c.text)
            FText(ins.text, 14.56f, color = c.muted, lineHeight = 14.56f * 1.8f)
        }
        Box(Modifier.padding(top = 2.dp).size(22.dp).clip(CircleShape).background(base.copy(alpha = .14f)), contentAlignment = Alignment.Center) {
            FaIcon(FaGlyph.CIRCLE_CHECK, 10.4f, color = col)
        }
    }
}

/** `section.insight-card#analyticsInsight` (margin-top 16). */
@Composable
private fun AnalysisCard(a: com.finora.app.finance.AnalysisInsight) {
    val c = Finora.colors
    val shape = RoundedCornerShape(24.dp)
    Row(
        Modifier
            .padding(top = 16.dp)
            .fillMaxWidth()
            .boxShadow(if (c.isLight) rgba(15, 23, 42, .10f) else rgba(0, 0, 0, .12f), offsetY = 18.dp, blur = 44.dp, radius = 24.dp)
            .clip(shape)
            .drawBehind {
                if (c.isLight) {
                    drawRect(Color.White)
                    pctGlow(1f, 0f, rgba(90, 73, 242, .10f), .36f)
                } else {
                    drawRect(Brush.verticalGradient(listOf(rgba(255, 255, 255, .09f), rgba(255, 255, 255, .05f))))
                    pctGlow(1f, 0f, rgba(106, 92, 255, .14f), .32f)
                }
            }
            .border(1.dp, if (c.isLight) rgba(15, 23, 42, .10f) else rgba(255, 255, 255, .08f), shape)
            .padding(20.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            Modifier
                .size(60.dp)
                .boxShadow(rgba(106, 92, 255, .24f), offsetY = 14.dp, blur = 30.dp, radius = 20.dp)
                .clip(RoundedCornerShape(20.dp))
                .drawBehind { drawRect(cssLinearGradient(135f, size.width, size.height, 0f to c.accent1, 1f to c.accent3)) },
            contentAlignment = Alignment.Center
        ) { FaIcon(FaGlyph.BRAIN, 20f, color = Color.White) }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            FText("تحلیل هوشمند", 17.92f, Modifier.padding(bottom = 4.dp), FontWeight.Bold, c.text)
            val bold = SpanStyle(fontWeight = FontWeight.Bold, color = c.text)
            val summary = buildAnnotatedString {
                if (a.summaryAmount != null) {
                    append("این ماه تا امروز "); withStyle(bold) { append(a.summaryAmount) }
                    append(" هزینه ثبت شده. پیش‌بینی پایان ماه با توجه به هزینه‌های ثبت‌شده و الگوی ماه‌های اخیر محاسبه میشه.")
                } else append("هنوز داده‌ای برای تحلیل هوشمند ثبت نشده، بعد از ثبت تراکنش، جمع‌بندی و پیشنهادها اینجا نمایش داده میشن.")
            }
            BasicText(summary, style = TextStyle(color = c.muted, fontSize = TextUnit(15.2f, TextUnitType.Sp), fontFamily = Vazir, lineHeight = TextUnit(15.2f * 1.9f, TextUnitType.Sp)))
            Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                for ((label, value) in a.chips) {
                    val chipShape = RoundedCornerShape(999.dp)
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .then(if (c.isLight) Modifier else Modifier.boxShadow(rgba(0, 0, 0, .08f), offsetY = 10.dp, blur = 22.dp, radius = 24.dp))
                            .clip(chipShape)
                            .background(if (c.isLight) c.surface else rgba(255, 255, 255, .07f))
                            .border(1.dp, if (c.isLight) rgba(15, 23, 42, .10f) else rgba(255, 255, 255, .08f), chipShape)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        BasicText(
                            buildAnnotatedString { append("$label: "); withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(value) } },
                            style = TextStyle(color = c.text, fontSize = TextUnit(14.4f, TextUnitType.Sp), fontFamily = Vazir, textAlign = TextAlign.Center)
                        )
                    }
                }
            }
        }
    }
}

/** `.coming-soon` — «چت با دستیار هوش مصنوعی» teaser, gradient icon + title over soft colour clouds. */
@Composable
private fun ChatTeaser() {
    val c = Finora.colors
    val shape = RoundedCornerShape(24.dp)
    Column(
        Modifier
            .padding(top = 14.dp)
            .fillMaxWidth()
            .then(if (c.isLight) Modifier.boxShadow(rgba(15, 23, 42, .12f), offsetY = 12.dp, blur = 30.dp, spread = (-8).dp, radius = 24.dp) else Modifier.boxShadow(rgba(0, 0, 0, .16f), offsetY = 18.dp, blur = 40.dp, radius = 24.dp))
            .clip(shape)
            .drawBehind {
                if (c.isLight) {
                    drawRect(Color.White)
                    drawRect(cssLinearGradient(135f, size.width, size.height, 0f to rgba(10, 136, 173, .07f), .5f to rgba(214, 36, 127, .06f), 1f to rgba(14, 159, 110, .06f)))
                } else {
                    drawRect(cssLinearGradient(135f, size.width, size.height, 0f to rgba(10, 14, 32, .72f), 1f to rgba(20, 28, 52, .78f)))
                    drawRect(cssLinearGradient(135f, size.width, size.height, 0f to rgba(0, 210, 255, .12f), .5f to rgba(255, 60, 172, .10f), 1f to rgba(24, 230, 166, .08f)))
                }
                // ::before — inset:-30% (so a box 1.6× the card), four colour clouds, opacity .8 (.35 in light)
                val k = if (c.isLight) .35f else .8f
                val bw = size.width * 1.6f
                val bh = size.height * 1.6f
                val ox = -size.width * .3f
                val oy = -size.height * .3f
                fun cloud(px: Float, py: Float, col: Color, stop: Float) {
                    val center = Offset(ox + bw * px, oy + bh * py)
                    val dx = max(bw * px, bw * (1 - px))
                    val dy = max(bh * py, bh * (1 - py))
                    val r = sqrt(dx * dx + dy * dy) * stop
                    drawCircle(Brush.radialGradient(listOf(col.copy(alpha = col.alpha * k), col.copy(alpha = 0f)), center = center, radius = r), radius = r, center = center)
                }
                cloud(.25f, .35f, rgba(0, 210, 255, .35f), .18f)
                cloud(.72f, .28f, rgba(255, 60, 172, .30f), .19f)
                cloud(.56f, .78f, rgba(24, 230, 166, .24f), .20f)
                cloud(.18f, .78f, rgba(106, 92, 255, .24f), .18f)
            }
            .border(1.dp, if (c.isLight) rgba(15, 23, 42, .16f) else rgba(255, 255, 255, .10f), shape)
            .padding(start = 18.dp, end = 18.dp, top = 28.dp, bottom = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        GradientText(
            FaGlyph.BRAIN, 38.4f, FaSolid, FontWeight.Normal,
            listOf(Color(0xFF00D2FF), Color(0xFF6A5CFF), Color(0xFFFF3CAC), Color(0xFF18E6A6)), Modifier.padding(bottom = 10.dp), lineHeight = 38.4f
        )
        GradientText(
            "چت با دستیار هوش مصنوعی", 18.72f, Vazir, FontWeight.ExtraBold,
            if (c.isLight) listOf(Color(0xFF0F172A), Color(0xFF4A3FD6), Color(0xFFC026A3)) else listOf(Color(0xFFF8FAFC), Color(0xFF7DD3FC), Color(0xFFC4B5FD), Color(0xFFF9A8D4)),
            Modifier.padding(bottom = 10.dp).fillMaxWidth(), lineHeight = 18.72f * 1.2f
        )
        FText(
            "در نسخه‌های بعدی این بخش به گفت‌وگوی هوشمند و پیشنهادهای عمیق‌تر ارتقا پیدا میکنه.", 16f,
            color = if (c.isLight) c.muted else rgba(248, 250, 252, .74f), align = TextAlign.Center, lineHeight = 16f * 1.9f
        )
    }
}

/** `background-clip:text` — the brush spans the text box, 135° in the web (approximated left→right here). */
@Composable
private fun GradientText(
    text: String, size: Float, family: androidx.compose.ui.text.font.FontFamily, weight: FontWeight, colors: List<Color>,
    modifier: Modifier = Modifier, lineHeight: Float
) {
    BasicText(
        text, modifier,
        style = TextStyle(
            brush = Brush.horizontalGradient(colors), fontSize = TextUnit(size, TextUnitType.Sp), fontFamily = family, fontWeight = weight,
            lineHeight = TextUnit(lineHeight, TextUnitType.Sp), textAlign = TextAlign.Center
        ),
        softWrap = family == Vazir
    )
}
