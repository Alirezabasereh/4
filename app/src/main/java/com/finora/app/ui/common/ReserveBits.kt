package com.finora.app.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.TextUnitType
import androidx.compose.ui.unit.dp
import com.finora.app.ui.theme.Finora
import com.finora.app.ui.theme.Vazir
import com.finora.app.ui.theme.normalLineHeight
import com.finora.app.ui.theme.rgba
import com.finora.app.util.Fa

/** «label: **value**» — the value in bold and in the text colour (web: `<span>label <b>value</b></span>`). */
@Composable
fun LabelBold(label: String, value: String, size: Float, modifier: Modifier = Modifier, labelColor: Color = Finora.colors.muted, valueColor: Color = Finora.colors.text) {
    BasicText(
        buildAnnotatedString {
            append("$label: ")
            withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = valueColor)) { append(value) }
        },
        modifier,
        style = TextStyle(
            color = labelColor, fontSize = TextUnit(size, TextUnitType.Sp), fontFamily = Vazir,
            lineHeight = TextUnit(normalLineHeight(size), TextUnitType.Sp)
        )
    )
}

/**
 * `.acct-res` — the full-width line under an account («برای هدف» / «قابل خرج»), a faint dashed line on top;
 * the two texts break onto separate lines when they don't fit side by side. Nothing when [reserved] is 0.
 */
@Composable
fun ReserveLine(reserved: Long, balance: Double) {
    if (reserved <= 0L) return
    val line = rgba(128, 128, 128, .25f)
    JustifyWrap(
        Modifier
            .fillMaxWidth()
            .drawBehind {
                val w = 1.dp.toPx()
                dashedLine(line, Offset(0f, w / 2), Offset(size.width, w / 2), w, 3.dp.toPx(), 3.dp.toPx())
            }
            .padding(top = 8.dp),
        hGap = 12, vGap = 2
    ) {
        LabelBold("برای هدف", Fa.money(reserved), 12.16f)
        LabelBold("قابل خرج", Fa.money(balance - reserved), 12.16f)
    }
}

/** `.goals-summary` — «کنار گذاشته‌شده» and «قابل خرج» above the goal cards (only while something is reserved). */
@Composable
fun GoalsSummaryBar(reserved: Long, spendable: Double) {
    if (reserved <= 0L) return
    val shape = RoundedCornerShape(12.dp)
    JustifyWrap(
        Modifier
            .padding(bottom = 12.dp)
            .fillMaxWidth()
            .clip(shape)
            .background(rgba(24, 230, 166, .07f))
            .border(1.dp, rgba(24, 230, 166, .18f), shape)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        hGap = 14, vGap = 6
    ) {
        LabelBold("کنار گذاشته‌شده", Fa.money(reserved), 13.44f)
        LabelBold("قابل خرج", Fa.money(spendable), 13.44f)
    }
}
