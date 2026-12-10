package com.finora.app.ui.analytics

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.finora.app.finance.Finance
import com.finora.app.finance.calendarMonth
import com.finora.app.ui.common.FText
import com.finora.app.ui.common.FaGlyph
import com.finora.app.ui.common.FaIcon
import com.finora.app.ui.common.GlassCard
import com.finora.app.ui.theme.Finora
import com.finora.app.ui.theme.rgba
import com.finora.app.util.Fa
import com.finora.app.util.Jalali
import kotlin.math.max

private val WEEK_LABELS = listOf("ش", "ی", "د", "س", "چ", "پ", "ج")

/** `.calendar-card` — «تقویم هزینه‌ها»: Jalali month grid, each day tinted by its share of the month's biggest day. */
@Composable
internal fun CalendarCard(fin: Finance, screenWidth: Float) {
    val c = Finora.colors
    var monthOffset by rememberSaveable { mutableStateOf(0) }
    val cal = remember(fin, monthOffset) { fin.calendarMonth(monthOffset) }
    val phone = screenWidth <= 520f
    val maxAmount = max(cal.amounts.maxOrNull() ?: 0.0, 1.0)
    val label = "${Jalali.monthNames[cal.jm - 1]} ${Fa.digits(cal.jy)}"

    GlassCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp)) {
            // ── head: title + nav tools (wrap onto their own row on phones) ──
            val tools: @Composable (Modifier) -> Unit = { m ->
                Row(m, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    NavButton(Modifier, { monthOffset -= 1 }) { FaIcon(FaGlyph.byName["chevron-right"] ?: "", 16f) }
                    FText(
                        label, 16f, Modifier.weight(1f).widthIn(min = if (phone) 0.dp else 138.dp), FontWeight.ExtraBold, c.text,
                        TextAlign.Center, maxLines = 1, softWrap = false
                    )
                    NavButton(Modifier, { monthOffset = 0 }) { FText(if (monthOffset == 0) "امروز" else "بازگشت", 16f, maxLines = 1, softWrap = false) }
                    NavButton(Modifier, { monthOffset += 1 }) { FaIcon(FaGlyph.byName["chevron-left"] ?: "", 16f) }
                }
            }
            if (phone) {
                Column(Modifier.fillMaxWidth().padding(bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    FText("تقویم هزینه‌ها", 14.4f, weight = FontWeight.Bold)
                    tools(Modifier.fillMaxWidth())
                }
            } else {
                Row(Modifier.fillMaxWidth().padding(bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    FText("تقویم هزینه‌ها", 14.4f, weight = FontWeight.Bold)
                    tools(Modifier.weight(1f))
                }
            }

            // ── legend ──
            Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                for ((col, text) in listOf(Color(0xFF18E6A6) to "کم", Color(0xFFFFB84D) to "متوسط", Color(0xFFFF5D7D) to "زیاد")) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(8.32.dp).clip(CircleShape).background(col))
                        FText(text, 13.76f, color = col)
                    }
                }
            }

            // ── grid ──
            val minH = if (phone) 66.dp else 72.dp
            val pad = if (phone) 7.dp else 6.dp
            val moneyFont = when {
                screenWidth <= 431f -> 5.12f
                screenWidth <= 550f -> 8.32f
                else -> 11.52f
            }
            val cells = ArrayList<@Composable (Modifier) -> Unit>()
            for (l in WEEK_LABELS) {
                cells.add { m ->
                    // the phone media rule gives the weekday cells the same 66px min-height as day cells
                    Box(m.heightIn(min = if (phone) 66.dp else 20.dp), contentAlignment = Alignment.TopCenter) {
                        FText(l, 11.52f, color = c.muted, align = TextAlign.Center, lineHeight = 11.52f)
                    }
                }
            }
            repeat(cal.offset) { cells.add { m -> Spacer(m.heightIn(min = minH)) } }
            for (day in 1..cal.days) {
                val amount = cal.amounts[day - 1]
                val intensity = (amount / maxAmount).toFloat()
                val alpha = if (amount > 0) 0.08f + intensity * 0.55f else 0.04f
                val level = if (intensity > 0.66f) Color(0xFFFF5D7D) else if (intensity > 0.33f) Color(0xFFFFB84D) else Color(0xFF18E6A6)
                cells.add { m ->
                    Column(
                        m
                            .heightIn(min = minH)
                            .clip(RoundedCornerShape(18.dp))
                            .background(rgba(106, 92, 255, alpha))
                            .padding(pad)
                    ) {
                        Row(Modifier.fillMaxWidth()) { FText(Fa.digits(day), 14.08f, weight = FontWeight.Bold, lineHeight = 14.08f) }
                        Column(
                            Modifier.fillMaxWidth().alpha(.85f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            FText(
                                if (amount > 0) Fa.plainMoney(amount) else "-", moneyFont, weight = FontWeight.Bold,
                                lineHeight = moneyFont * 1.1f, maxLines = 1, softWrap = false, align = TextAlign.Center
                            )
                            if (amount > 0) FText("تومان", 8.96f, color = c.muted, lineHeight = 8.96f * 1.1f, align = TextAlign.Center)
                        }
                        Spacer(Modifier.weight(1f)) // .day-dots { margin-top:auto }
                        if (amount > 0) {
                            Box(Modifier.size(8.dp).alpha(0.72f + intensity * 0.18f).clip(CircleShape).background(level))
                        } else {
                            FText("-", 10.88f, color = c.muted, modifier = Modifier.alpha(.88f))
                        }
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                cells.chunked(7).forEach { rowCells ->
                    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        rowCells.forEach { cell -> cell(Modifier.weight(1f).fillMaxHeight()) }
                        repeat(7 - rowCells.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

/** `.calendar-nav-btn` — min 42×38, radius 14, translucent fill. */
@Composable
private fun NavButton(modifier: Modifier, onClick: () -> Unit, content: @Composable () -> Unit) {
    val c = Finora.colors
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier
            .heightIn(min = 38.dp).height(38.dp)
            .widthIn(min = 42.dp)
            .clip(shape)
            .background(if (c.isLight) rgba(15, 23, 42, .06f) else rgba(255, 255, 255, .06f))
            .border(1.dp, if (c.isLight) rgba(15, 23, 42, .10f) else rgba(255, 255, 255, .06f), shape)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) { content() }
}
