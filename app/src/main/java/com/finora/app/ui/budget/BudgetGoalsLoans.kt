package com.finora.app.ui.budget

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.finora.app.finance.AmountInput
import com.finora.app.finance.Finance
import com.finora.app.finance.GoalItem
import com.finora.app.finance.LoanItem
import com.finora.app.finance.goalItems
import com.finora.app.finance.loanItems
import com.finora.app.ui.common.FText
import com.finora.app.ui.common.FaGlyph
import com.finora.app.ui.common.FaIcon
import com.finora.app.ui.common.GlassCard
import com.finora.app.ui.common.boxShadow
import com.finora.app.ui.common.circleGlow
import com.finora.app.ui.common.cssLinearGradient
import com.finora.app.ui.common.parseHex
import com.finora.app.ui.sheets.AmountTransformation
import com.finora.app.ui.sheets.TextInput
import com.finora.app.ui.theme.Finora
import com.finora.app.ui.theme.rgba

// ───────────────────────── goals ─────────────────────────

@Composable
fun GoalsSection(fin: Finance, a: BudgetActions) {
    val c = Finora.colors
    val goals = remember(fin) { fin.goalItems() }
    SectionCard {
        SectionHead("هدف‌های مالی", "مثل خرید ماشین، سفر، لپ‌تاپ", "هدف جدید", a.onAddGoal)
        if (goals.isEmpty()) {
            EmptyBlock("هنوز هدفی نداری", "یک هدف مالی تعریف کن و پیشرفتش رو دنبال کن.")
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { for (g in goals) GoalCard(g, a) }
        }
    }
}

@Composable
private fun GoalCard(g: GoalItem, a: BudgetActions) {
    val c = Finora.colors
    val shape = RoundedCornerShape(28.dp)
    val good = c.good
    val barColor = parseHex(g.colorHex)
    val cardMod = if (g.completed) {
        Modifier
            .fillMaxWidth()
            .boxShadow(good.copy(alpha = .14f), offsetY = 14.dp, blur = 34.dp, radius = 28.dp)
            .clip(shape)
            .drawBehind {
                drawRect(cssLinearGradient(180f, size.width, size.height, 0f to good.copy(alpha = .12f), 1f to (if (c.isLight) Color.White else rgba(255, 255, 255, .05f))))
            }
            .border(1.dp, good.copy(alpha = .35f), shape)
    } else Modifier.fillMaxWidth()

    val body: @Composable () -> Unit = {
        Column(Modifier.padding(17.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    FText(g.title, 16.8f, weight = FontWeight.ExtraBold, lineHeight = 25.2f)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
                        FText(g.savedText, 15.2f, weight = FontWeight.ExtraBold, color = c.text, maxLines = 1, softWrap = false)
                        FText(g.ofText, 13.44f, color = c.muted, maxLines = 1, softWrap = false, modifier = Modifier.padding(bottom = 2.dp))
                    }
                }
                SquareIconButton(FaGlyph.TRASH, c.bad, 36, 12) { a.onDeleteGoal(g.id) }
            }
            if (g.deadline != null || g.eta != null) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.Start) {
                    val dl = g.deadline
                    if (dl != null) {
                        val col = when (dl.cls) { "is-late" -> c.bad; "is-soon" -> c.warn; else -> c.muted }
                        val tinted = dl.cls.isNotEmpty()
                        Chip(
                            FaGlyph.CALENDAR_DAY, col, tinted,
                            if (tinted) col.copy(alpha = if (dl.cls == "is-late") .08f else .08f) else (if (c.isLight) rgba(15, 23, 42, .05f) else rgba(255, 255, 255, .06f)),
                            if (tinted) col.copy(alpha = .25f) else (if (c.isLight) rgba(15, 23, 42, .10f) else rgba(255, 255, 255, .07f))
                        ) {
                            FText(dl.label, 12.48f, color = col, lineHeight = 18.72f, maxLines = 1, softWrap = false)
                            if (dl.left != null) {
                                Box(Modifier.size(width = 1.dp, height = 16.dp).background(col.copy(alpha = .4f)))
                                FText(dl.left, 12.48f, color = col.copy(alpha = .85f), lineHeight = 18.72f, maxLines = 1, softWrap = false)
                            }
                        }
                    }
                    val eta = g.eta
                    if (eta != null) {
                        Chip(FaGlyph.CLOCK_ROTATE_LEFT, c.accent2, true, c.accent2.copy(alpha = .08f), c.accent2.copy(alpha = .16f)) {
                            FText(eta, 12.48f, color = c.accent2, lineHeight = 18.72f)
                        }
                    }
                }
            }
            ProgressBar((g.pct / 100.0).toFloat(), barColor, 12)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    FText(g.pctText, 13.44f, weight = FontWeight.Bold, color = c.text, lineHeight = 21f)
                    FText("تکمیل", 13.44f, color = c.muted, lineHeight = 21f, softWrap = false)
                }
                if (!g.completed) FText(g.remainingText, 13.44f, color = c.muted, lineHeight = 21f, maxLines = 1, softWrap = false)
            }
            if (g.completed) {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(999.dp)).background(good.copy(alpha = .12f))
                        .border(1.dp, good.copy(alpha = .22f), RoundedCornerShape(999.dp)).padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically
                ) {
                    FaIcon(FaGlyph.CIRCLE_CHECK, 14.08f, color = good)
                    FText("هدف تکمیل شد", 14.08f, color = good)
                }
            } else {
                var amount by remember { mutableStateOf("") }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(2f)) {
                        TextInput(
                            amount, { amount = AmountInput.digitsOnly(it) }, "مبلغ اضافه کن", ltr = true, keyboardType = KeyboardType.Number,
                            transformation = AmountTransformation(), minHeight = 47.dp, fontSize = 14.4f, horizontalPad = 12.dp
                        )
                    }
                    Box(
                        Modifier
                            .weight(1f).height(47.dp)
                            .boxShadow(rgba(106, 92, 255, .25f), offsetY = 12.dp, blur = 28.dp, radius = 18.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .drawBehind {
                                drawRect(
                                    cssLinearGradient(
                                        135f, size.width, size.height,
                                        0f to (if (c.isLight) Color(0xFF5A49F2) else Color(0xFF6A5CFF)),
                                        1f to (if (c.isLight) Color(0xFFD6247F) else Color(0xFFFF3CAC))
                                    )
                                )
                            }
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                val v = amount.toLongOrNull() ?: 0L
                                if (v > 0) { a.onContributeGoal(g.id, v); amount = "" }
                            },
                        contentAlignment = Alignment.Center
                    ) { FText("اضافه کن", 14.4f, weight = FontWeight.Bold, color = Color.White, align = TextAlign.Center, maxLines = 1, softWrap = false) }
                }
            }
        }
    }
    if (g.completed) Column(cardMod) { body() } else GlassCard(cardMod) { body() }
}

@Composable
private fun Chip(glyph: String, iconColor: Color, tinted: Boolean, bg: Color, border: Color, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    Row(
        Modifier.clip(shape).background(bg).border(1.dp, border, shape).padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically
    ) {
        FaIcon(glyph, 12.8f, color = iconColor)
        content()
    }
}

// ───────────────────────── loans ─────────────────────────

private val LOAN_ACCENTS = listOf(
    Triple(Color(0xFF6A5CFF), Color(0xFFA78BFA), rgba(106, 92, 255, .35f)),
    Triple(Color(0xFF00D2FF), Color(0xFF38BDF8), rgba(0, 210, 255, .32f)),
    Triple(Color(0xFFFF3CAC), Color(0xFFFB7185), rgba(255, 60, 172, .30f)),
    Triple(Color(0xFF18E6A6), Color(0xFF34D399), rgba(24, 230, 166, .30f)),
    Triple(Color(0xFFF59E0B), Color(0xFFFBBF24), rgba(245, 158, 11, .28f))
)

@Composable
fun LoansSection(fin: Finance, a: BudgetActions) {
    val loans = remember(fin) { fin.loanItems() }
    SectionCard {
        SectionHead("وام‌ها و اقساط", "پیگیری بازپرداخت وام‌ها و اقساط", "وام جدید", a.onAddLoan)
        if (loans.isEmpty()) {
            EmptyBlock("وامی ثبت نشده", "وام‌ها و اقساطت رو اضافه کن تا پرداخت‌ها رو دنبال کنیم.")
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) { for (l in loans) LoanCard(l, a) }
        }
    }
}

@Composable
private fun LoanCard(l: LoanItem, a: BudgetActions) {
    val c = Finora.colors
    val accent = LOAN_ACCENTS[l.index % LOAN_ACCENTS.size]
    val shape = RoundedCornerShape(26.dp)
    val done = l.isDone
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (c.isLight) Color.White else rgba(255, 255, 255, .04f))
            .drawBehind { circleGlow(size.width - 20.dp.toPx(), 40.dp.toPx(), 65.dp.toPx(), accent.third.copy(alpha = accent.third.alpha * .55f), .9f) }
            .border(1.dp, if (done) c.good.copy(alpha = .35f) else (if (c.isLight) rgba(15, 23, 42, .10f) else rgba(255, 255, 255, .08f)), shape)
            .padding(21.dp)
    ) {
        Row(Modifier.fillMaxWidth().padding(bottom = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FText(l.title, 16.8f, weight = FontWeight.Black, lineHeight = 20.16f, maxLines = 1)
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                    val badgeCol = if (done) c.good else c.warn
                    Pill(l.statusBadge, badgeCol, if (done) FaGlyph.CIRCLE_CHECK else FaGlyph.CIRCLE_HALF_STROKE, false)
                    val due = l.dueBadge
                    if (due != null) Pill(due, c.accent2, FaGlyph.CALENDAR, true)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SquareIconButton(FaGlyph.PEN_TO_SQUARE, c.accent2, 34, 10, border = true) { a.onEditLoan(l.id) }
                SquareIconButton(FaGlyph.TRASH, c.bad, 36, 12) { a.onDeleteLoan(l.id) }
            }
        }
        // stats
        Row(Modifier.fillMaxWidth().padding(bottom = 18.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Stat("هر قسط", l.installmentText, Modifier.weight(1f))
            Stat("تعداد کل", l.totalCountText, Modifier.weight(1f))
            Stat("مبلغ کل", l.totalText, Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            FText("پیشرفت بازپرداخت", 13.12f, color = c.muted)
            FText(l.pctText, 15.2f, weight = FontWeight.ExtraBold, color = c.accent2)
        }
        Box(Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
            ProgressBar(l.pct / 100f, accent.first, 10, colorEnd = accent.second)
        }
        Row(Modifier.fillMaxWidth().padding(bottom = 16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                FText("پرداخت شده:", 11f, color = c.muted, lineHeight = 17f)
                FText(com.finora.app.util.Fa.money(l.paid), 11f, weight = FontWeight.Bold, color = c.text, lineHeight = 17f)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                FText("باقی‌مانده:", 11f, color = c.muted, lineHeight = 17f)
                FText(if (done) "تسویه" else com.finora.app.util.Fa.money(l.remaining), 11f, weight = FontWeight.Bold, color = if (done) c.good else c.bad, lineHeight = 17f)
            }
        }
        if (!done) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                val paidMonth = l.monthPays > 0
                // pay-next (first child → right in RTL)
                val shapeBtn = RoundedCornerShape(14.dp)
                val btnCol = if (paidMonth) c.good else c.text
                Row(
                    Modifier
                        .height(38.dp).clip(shapeBtn)
                        .background(if (paidMonth) c.good.copy(alpha = .12f) else (if (c.isLight) rgba(15, 23, 42, .06f) else rgba(255, 255, 255, .08f)))
                        .then(if (paidMonth) Modifier.border(1.dp, c.good.copy(alpha = .32f), shapeBtn) else Modifier)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { a.onPayLoan(l.id) }
                        .padding(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically
                ) {
                    if (paidMonth) FaIcon(FaGlyph.CHECK, 12f, color = c.good)
                    FText(l.payButtonText, 12f, weight = FontWeight.Bold, color = btnCol, maxLines = 1, softWrap = false)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    CountBtn("−") { a.onLoanCount(l.id, -1) }
                    val sh = RoundedCornerShape(10.dp)
                    Box(
                        Modifier.size(width = 70.dp, height = 37.dp).clip(sh).background(if (c.isLight) rgba(15, 23, 42, .05f) else rgba(255, 255, 255, .06f))
                            .border(1.dp, if (c.isLight) rgba(15, 23, 42, .10f) else rgba(255, 255, 255, .08f), sh),
                        contentAlignment = Alignment.Center
                    ) { FText(l.counterText, 14.4f, weight = FontWeight.ExtraBold, align = TextAlign.Center, maxLines = 1, softWrap = false) }
                    CountBtn("+") { a.onLoanCount(l.id, 1) }
                }
            }
        }
    }
}

@Composable
private fun CountBtn(label: String, onClick: () -> Unit) {
    val c = Finora.colors
    val sh = RoundedCornerShape(11.dp)
    Box(
        Modifier.size(width = 29.5.dp, height = 34.dp).clip(sh).background(if (c.isLight) rgba(15, 23, 42, .06f) else rgba(255, 255, 255, .08f))
            .border(1.dp, if (c.isLight) rgba(15, 23, 42, .12f) else rgba(255, 255, 255, .10f), sh)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) { FText(label, 16f, weight = FontWeight.Bold, align = TextAlign.Center) }
}

@Composable
private fun Pill(text: String, color: Color, glyph: String, regular: Boolean) {
    val shape = RoundedCornerShape(99.dp)
    Row(
        Modifier.clip(shape).background(color.copy(alpha = if (regular) .12f else .14f)).border(1.dp, color.copy(alpha = .22f), shape).padding(horizontal = 7.dp, vertical = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically
    ) {
        FaIcon(glyph, 10.88f, color = color, regular = regular)
        FText(text, 10.88f, weight = FontWeight.Bold, color = color, lineHeight = 17f, maxLines = 1, softWrap = false)
    }
}

@Composable
private fun Stat(label: String, value: String, modifier: Modifier) {
    val c = Finora.colors
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier.clip(shape).background(if (c.isLight) c.surface else rgba(255, 255, 255, .05f))
            .border(1.dp, if (c.isLight) rgba(15, 23, 42, .10f) else rgba(255, 255, 255, .07f), shape).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        FText(label, 11.52f, color = c.muted, lineHeight = 11.52f, maxLines = 1)
        FText(value, 12f, weight = FontWeight.ExtraBold, lineHeight = 14.4f, maxLines = 1, softWrap = false)
    }
}
