package com.finora.app.ui.analytics

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import com.finora.app.ui.common.dashedLine
import kotlin.math.roundToInt
import com.finora.app.ui.common.DismissOnOutsideTap
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.draw.alpha
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.finora.app.finance.AnalyticsLogic
import com.finora.app.finance.Finance
import com.finora.app.ui.common.FText
import com.finora.app.ui.common.GlassCard
import com.finora.app.ui.common.boxShadow
import com.finora.app.ui.theme.Finora
import com.finora.app.ui.theme.rgba
import com.finora.app.util.Fa
import kotlin.math.max
import kotlin.math.roundToLong

/**
 * «هزینه هفتگی» — Saturday→Friday bars. Mirrors the final CSS of the web page: the y-axis ticks, dashed grid and
 * bars share one plot box (tick N % sits at N % of the bar height), day labels live in a separate row below it.
 */
@Composable
internal fun WeeklyCard(fin: Finance, screenWidth: Float) {
    val c = Finora.colors
    val days = remember(fin) { AnalyticsLogic.weekly(fin) }
    val narrow = screenWidth <= 520f
    val plotH = if (narrow) 208f else 220f
    val labelH = if (narrow) 26f else 28f
    val axisW = if (narrow) 42f else 56f
    val axisGap = if (narrow) 8f else 12f
    val barGap = if (narrow) 6f else 10f
    val barMax = if (narrow) 28f else 38f
    val axisFont = if (narrow) 9.92f else 11.52f
    val labelFont = if (narrow) 11.52f else 12.8f
    val shortLabels = screenWidth < 420f

    val maxV = max(days.maxOf { it.value }, 1L)
    val ticks = listOf(maxV.toDouble(), maxV * 0.75, maxV * 0.5, maxV * 0.25, 0.0)
    val fractions = listOf(0f, .25f, .5f, .75f, 1f)
    var active by remember { mutableStateOf(-1) }
    var lastIdx by remember { mutableStateOf(-1) }          // keeps the pill alive while it fades out
    LaunchedEffect(active) { if (active >= 0) lastIdx = active }
    val tipAlpha by animateFloatAsState(if (active >= 0) 1f else 0f, tween(160), label = "weekTip")
    var plotBounds by remember { mutableStateOf<Rect?>(null) }
    val density = LocalDensity.current
    DismissOnOutsideTap(plotBounds, active = active >= 0) { active = -1 }

    GlassCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp)) {
            SectionHead("هزینه هفتگی", "۷ روز اخیر")

            Row(Modifier.fillMaxWidth().padding(top = 20.dp).height((plotH + labelH).dp)) { // top 20 + head 14 = the 34px margin that collapses with the head's 14px
                // y axis (first child → right side in RTL)
                Box(Modifier.width(axisW.dp).fillMaxHeight()) {
                    ticks.forEachIndexed { i, v ->
                        // zero-height anchor on the grid line; the label is centred on it (translateY(-50%))
                        Box(Modifier.fillMaxWidth().height(0.dp).offset(y = (plotH * fractions[i]).dp)) {
                            Column(
                                Modifier
                                    .wrapContentWidth(Alignment.Start, unbounded = true)
                                    .wrapContentHeight(Alignment.CenterVertically, unbounded = true),
                                horizontalAlignment = Alignment.Start
                            ) {
                                if (v <= 0.0) {
                                    FText(Fa.money(v), axisFont, color = c.muted, lineHeight = axisFont * 1.15f, softWrap = false, align = TextAlign.Right)
                                } else {
                                    FText(Fa.plainMoney(v), axisFont, color = c.muted, lineHeight = axisFont * 1.15f, softWrap = false, align = TextAlign.Right)
                                    FText("تومان", axisFont, color = c.muted, lineHeight = axisFont * 1.15f, softWrap = false, align = TextAlign.Right)
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.width(axisGap.dp))

                // plot + labels
                Column(Modifier.weight(1f).fillMaxHeight()) {
                    Box(
                        Modifier.fillMaxWidth().height(plotH.dp).onGloballyPositioned {
                            val r = it.boundsInRoot()
                            plotBounds = Rect(r.left, r.top - 56f * density.density, r.right, r.bottom)   // the pill may rise above the plot
                        }
                    ) {
                        val gridColor = if (c.isLight) rgba(15, 23, 42, .14f) else rgba(255, 255, 255, .14f)
                        Canvas(Modifier.fillMaxSize()) {
                            for (f in fractions) {
                                val y = (size.height - 1f) * f + 0.5f
                                dashedLine(gridColor, Offset(0f, y), Offset(size.width, y), 1.dp.toPx(), 3.dp.toPx(), 3.dp.toPx())
                            }
                        }
                        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(barGap.dp)) {
                            days.forEachIndexed { i, d ->
                                val pct = if (d.value > 0) d.value.toFloat() / maxV else 0f
                                val barH = if (d.value > 0) max(3f, plotH * pct) else 0f
                                Box(
                                    Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                            active = if (active == i) -1 else i
                                        }
                                ) {
                                    if (barH > 0f) {
                                        Box(
                                            Modifier
                                                .align(Alignment.BottomCenter)
                                                .widthIn(max = barMax.dp)
                                                .fillMaxWidth()
                                                .height(barH.dp)
                                                .boxShadow(rgba(106, 92, 255, .14f), offsetY = 10.dp, blur = 20.dp, radius = 8.dp)
                                                .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 8.dp, bottomEnd = 8.dp))
                                                .background(Brush.verticalGradient(listOf(c.accent2, c.accent1, c.accent3)))
                                        )
                                    }
                                }
                            }
                        }
                        // tooltip pill: its own layer ABOVE every bar, free to rise above the plot (tall bars touch the ceiling)
                        val shown = if (active >= 0) active else lastIdx
                        if (tipAlpha > 0.01f && shown in days.indices) {
                            val shownVal = days[shown].value
                            val shownBarH = if (shownVal > 0) max(3f, plotH * (shownVal.toFloat() / maxV)) else 0f
                            Layout(
                                content = {
                                    Box(
                                        Modifier
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(if (c.isLight) rgba(15, 23, 42, .88f) else rgba(0, 0, 0, .75f))
                                            .border(1.dp, if (c.isLight) rgba(15, 23, 42, .30f) else rgba(255, 255, 255, .12f), RoundedCornerShape(999.dp))
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        FText(
                                            Fa.money(shownVal), 11.52f,
                                            color = if (c.isLight) androidx.compose.ui.graphics.Color.White else c.text,
                                            maxLines = 1, softWrap = false
                                        )
                                    }
                                },
                                modifier = Modifier.fillMaxSize().graphicsLayer { alpha = tipAlpha }
                            ) { measurables, cons ->
                                val p = measurables[0].measure(Constraints())
                                layout(cons.maxWidth, cons.maxHeight) {
                                    val w = cons.maxWidth.toFloat()
                                    val gap = barGap.dp.toPx()
                                    val colW = (w - 6 * gap) / 7f
                                    val fromStart = shown * (colW + gap) + colW / 2f
                                    val cx = if (layoutDirection == LayoutDirection.Rtl) w - fromStart else fromStart
                                    val minX = -(axisW + axisGap).dp.toPx()                       // never leave the card's padding box
                                    val maxX = w - p.width
                                    val x = (cx - p.width / 2f).coerceIn(minX, max(minX, maxX))
                                    val y = plotH.dp.toPx() - shownBarH.dp.toPx() - 6.dp.toPx() - p.height
                                    p.place(x.roundToInt(), y.roundToInt())
                                }
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth().height(labelH.dp), horizontalArrangement = Arrangement.spacedBy(barGap.dp)) {
                        for (d in days) {
                            Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                                FText(if (shortLabels) d.shortLabel else d.label, labelFont, color = c.muted, maxLines = 1, softWrap = false, align = TextAlign.Center)
                            }
                        }
                    }
                }
            }

            // summary
            val totalWeek = days.sumOf { it.value }
            val avgWeek = (totalWeek / 7.0).roundToLong()
            Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SummaryItem("مجموع هفته", Fa.money(totalWeek), Modifier.weight(1f))
                SummaryItem("میانگین روزانه", Fa.money(avgWeek), Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun SummaryItem(label: String, value: String, modifier: Modifier) {
    val c = Finora.colors
    Column(
        modifier.nestedSurface(18.dp, .06f, .06f).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        FText(label, 13.76f, color = c.muted)
        FText(value, 16.32f, weight = FontWeight.ExtraBold, color = c.text, lineHeight = 16.32f * 1.3f)
    }
}
