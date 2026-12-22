package com.finora.app.ui.budget

import androidx.compose.foundation.background
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.finora.app.finance.AmountInput
import com.finora.app.finance.Finance
import com.finora.app.finance.GoalItem
import com.finora.app.finance.LoanItem
import com.finora.app.finance.goalAccountOptions
import com.finora.app.finance.goalItems
import com.finora.app.finance.goalReservedTotal
import com.finora.app.finance.loanItems
import com.finora.app.ui.common.FText
import com.finora.app.ui.common.FaGlyph
import com.finora.app.ui.common.FaIcon
import com.finora.app.ui.common.GlassCard
import com.finora.app.ui.common.GoalsSummaryBar
import com.finora.app.ui.common.boxShadow
import com.finora.app.ui.common.circleGlow
import com.finora.app.ui.common.cssLinearGradient
import com.finora.app.ui.common.parseHex
import com.finora.app.ui.sheets.AmountTransformation
import com.finora.app.ui.sheets.PickerDialog
import com.finora.app.ui.sheets.SelectBox
import com.finora.app.ui.sheets.TextInput
import com.finora.app.ui.theme.Finora
import com.finora.app.ui.theme.rgba

// ───────────────────────── goals ─────────────────────────

@Composable
fun GoalsSection(fin: Finance, a: BudgetActions, defaultAcc: String) {
    val c = Finora.colors
    val goals = remember(fin) { fin.goalItems() }
    val options = remember(fin) { fin.goalAccountOptions() }
    val reserved = remember(fin) { fin.goalReservedTotal() }
    SectionCard {
        SectionHead("هدف‌های مالی", "مثل خرید ماشین، سفر، لپ‌تاپ", "هدف جدید", a.onAddGoal)
        GoalsSummaryBar(reserved, fin.liveBalance() - reserved)
        if (goals.isEmpty()) {
            EmptyBlock("هنوز هدفی نداری", "یک هدف مالی تعریف کن و پیشرفتش رو دنبال کن.")
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { for (g in goals) GoalCard(g, a, options, defaultAcc) }
        }
    }
}

@Composable
private fun GoalCard(g: GoalItem, a: BudgetActions, accOptions: List<Pair<String, String>>, defaultAcc: String) {
    val c = Finora.colors
    val shape = RoundedCornerShape(28.dp)
    val good = c.good
    val barColor = Color(0xFF18E6A6)   // the web card always draws the progress bar in this green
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
            if (g.spent) {
                DoneBadge()
            } else if (g.completed) {
                DoneBadge()
                GoalButton("ثبت تراکنش هدف", Modifier.fillMaxWidth(), secondary = false) { a.onSpendGoal(g.id) }
            } else {
                GoalActions(g, a, accOptions, defaultAcc)
            }
        }
    }
    if (g.completed) Column(cardMod) { body() } else GlassCard(cardMod) { body() }
}

@Composable
private fun DoneBadge() {
    val c = Finora.colors
    val good = c.good
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(999.dp)).background(good.copy(alpha = .12f))
            .border(1.dp, good.copy(alpha = .22f), RoundedCornerShape(999.dp)).padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically
    ) {
        FaIcon(FaGlyph.CIRCLE_CHECK, 14.08f, color = good)
        FText("هدف تکمیل شد", 14.08f, color = good)
    }
}

/** `.add-btn` (primary gradient) / `.add-btn.secondary` (accent2 → accent1) */
@Composable
private fun GoalButton(text: String, modifier: Modifier, secondary: Boolean, onClick: () -> Unit) {
    val c = Finora.colors
    Box(
        modifier
            .height(47.dp)
            .boxShadow(rgba(106, 92, 255, .25f), offsetY = 12.dp, blur = 28.dp, radius = 18.dp)
            .clip(RoundedCornerShape(18.dp))
            .drawBehind {
                drawRect(
                    if (secondary) cssLinearGradient(135f, size.width, size.height, 0f to c.accent2, 1f to c.accent1)
                    else cssLinearGradient(
                        135f, size.width, size.height,
                        0f to (if (c.isLight) Color(0xFF5A49F2) else Color(0xFF6A5CFF)),
                        1f to (if (c.isLight) Color(0xFFD6247F) else Color(0xFFFF3CAC))
                    )
                )
            }
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) { FText(text, 14.4f, weight = FontWeight.Bold, color = Color.White, align = TextAlign.Center, maxLines = 1, softWrap = false) }
}

/** account picker (with «قابل خرج»), amount + «اضافه کن», and «برداشت» while the goal holds money */
@Composable
private fun GoalActions(g: GoalItem, a: BudgetActions, accOptions: List<Pair<String, String>>, defaultAcc: String) {
    var amount by remember { mutableStateOf("") }
    // the account used last stays selected for this goal (web: goal.lastAcc || defaultTxAccount())
    var acc by rememberSaveable(g.id) { mutableStateOf(defaultAcc) }
    var pick by remember { mutableStateOf(false) }
    val hasAccounts = accOptions.size > 1
    val accId = if (accOptions.any { it.first == acc }) acc else ""
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (hasAccounts) {
            SelectBox(accOptions.first { it.first == accId }.second, height = 45.dp, fontSize = 14.08f, horizontalPad = 12.dp) { pick = true }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(2f)) {
                TextInput(
                    amount, { amount = AmountInput.digitsOnly(it) }, "مبلغ اضافه کن", ltr = true, keyboardType = KeyboardType.Number,
                    transformation = AmountTransformation(), minHeight = 47.dp, fontSize = 14.4f, horizontalPad = 12.dp
                )
            }
            GoalButton("اضافه کن", Modifier.weight(1f), secondary = false) {
                if (a.onContributeGoal(g.id, amount.toLongOrNull() ?: 0L, accId)) { acc = accId; amount = "" }
            }
        }
        if (g.hasSaved) {
            GoalButton("برداشت", Modifier.fillMaxWidth(), secondary = true) {
                if (a.onWithdrawGoal(g.id, amount.toLongOrNull() ?: 0L)) amount = ""
            }
        }
    }
    if (pick) PickerDialog("حساب", accOptions, accId, { acc = it; pick = false }, { pick = false })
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

/**
 * `.loan-card` — follows the web's width tiers exactly (356–380 / 380–400 / 400–420 / 410–460 / ≥438 …):
 * badge sizes, stat / amount fonts, counter + pay-button widths.
 */
@Composable
private fun LoanCard(l: LoanItem, a: BudgetActions) {
    val c = Finora.colors
    val w = LocalConfiguration.current.screenWidthDp
    val accent = LOAN_ACCENTS[l.index % LOAN_ACCENTS.size]
    val shape = RoundedCornerShape(26.dp)
    val done = l.isDone
    // CSS tiers (viewport width)
    val statValueSize = if (w < 400) 12f else if (w < 420) 14f else 16f
    val amountsSize = if (w < 380) 10f else if (w < 400) 11f else if (w < 420) 12f else 12.8f
    val payFont = if (w < 380) 10f else if (w < 410) 12f else if (w < 460) 12.5f else if (w < 480) 14f else 15f
    val payFrac = if (w < 410) .5f else if (w < 480) .45f else .4f
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (c.isLight) Color.White else rgba(255, 255, 255, .04f))
            // .loan-glow: 130px blob at top:-30 / right:-30
            .drawBehind { circleGlow(size.width - 35.dp.toPx(), 35.dp.toPx(), 65.dp.toPx(), accent.third.copy(alpha = accent.third.alpha * .55f), .9f) }
            .border(1.dp, if (done) c.good.copy(alpha = .35f) else (if (c.isLight) rgba(15, 23, 42, .10f) else rgba(255, 255, 255, .08f)), shape)
            .padding(21.dp)
    ) {
        Row(Modifier.fillMaxWidth().padding(bottom = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FText(l.title, 16.8f, weight = FontWeight.Black, lineHeight = 20.16f)          // long titles wrap
                Row(horizontalArrangement = Arrangement.spacedBy(if (w >= 438) 6.dp else 5.dp), verticalAlignment = Alignment.CenterVertically) {
                    val badgeCol = if (done) c.good else c.warn
                    Pill(l.statusBadge, badgeCol, if (done) FaGlyph.CIRCLE_CHECK else FaGlyph.CIRCLE_HALF_STROKE, false, w)
                    val due = l.dueBadge
                    if (due != null) Pill(due, c.accent2, FaGlyph.CALENDAR, true, w)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (!done) SquareIconButton(FaGlyph.PEN_TO_SQUARE, c.accent2, 34, 10, border = true) { a.onEditLoan(l.id) }
                SquareIconButton(FaGlyph.TRASH, c.bad, 36, 12) { a.onDeleteLoan(l.id) }
            }
        }
        // stats
        Row(Modifier.fillMaxWidth().padding(bottom = 18.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Stat(l.installmentLabel, l.installmentText, Modifier.weight(1f), statValueSize)
            Stat("تعداد کل", l.totalCountText, Modifier.weight(1f), statValueSize)
            Stat("مبلغ کل", l.totalText, Modifier.weight(1f), statValueSize)
        }
        Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            FText("پیشرفت بازپرداخت", 13.12f, color = c.muted)
            FText(l.pctText, 15.2f, weight = FontWeight.ExtraBold, color = if (done) c.good else c.accent2)
        }
        Box(Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
            ProgressBar(l.pct / 100f, accent.first, 10, colorEnd = accent.second)
        }
        // paid / remaining: two flex items that wrap instead of running into each other
        Row(Modifier.fillMaxWidth().padding(bottom = 16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            AmountSpan("پرداخت شده: ", com.finora.app.util.Fa.money(l.paid), c.text, amountsSize, Modifier.weight(1f, fill = false))
            AmountSpan(
                "باقی‌مانده: ", if (done) "تسویه" else com.finora.app.util.Fa.money(l.remaining), if (done) c.good else c.bad, amountsSize,
                Modifier.weight(1f, fill = false).padding(start = 8.dp)
            )
        }
        if (done) {
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.Center) {
                FText("🎉 این وام کاملا پرداخت شده!", 15.2f, weight = FontWeight.ExtraBold, color = c.good, align = TextAlign.Center)
            }
        } else {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val total = maxWidth
                val gap = 8.dp
                val btnW = minOf(total * payFrac, (total - gap) / 2)
                val counterW = minOf(total * 0.5f, total - gap - btnW)
                val side = ((counterW.value - 12f - 70f) / 2f).coerceIn(26f, 34f)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    // first child → right side in RTL: the counter  (− · paid / total · +)
                    Row(Modifier.width(counterW), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        CountBtn("−", side, l.paidCount <= 0) { a.onLoanCount(l.id, -1) }
                        val sh = RoundedCornerShape(10.dp)
                        Box(
                            Modifier.widthIn(min = 70.dp).clip(sh).background(if (c.isLight) rgba(15, 23, 42, .05f) else rgba(255, 255, 255, .06f))
                                .border(1.dp, if (c.isLight) rgba(15, 23, 42, .10f) else rgba(255, 255, 255, .08f), sh).padding(horizontal = 10.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) { FText(l.counterText, 14.4f, weight = FontWeight.ExtraBold, align = TextAlign.Center, maxLines = 1, softWrap = false) }
                        CountBtn("+", side, l.paidCount >= l.totalCount) { a.onLoanCount(l.id, 1) }
                    }
                    // pay next (last child → left side in RTL)
                    val paidMonth = l.monthPays > 0
                    val shapeBtn = RoundedCornerShape(14.dp)
                    Row(
                        Modifier
                            .width(btnW)
                            .clip(shapeBtn)
                            .then(
                                if (paidMonth) Modifier.background(c.good.copy(alpha = .12f)).border(1.dp, c.good.copy(alpha = .32f), shapeBtn)
                                else Modifier.drawBehind { drawRect(cssLinearGradient(135f, size.width, size.height, 0f to accent.first, 1f to accent.second)) }
                            )
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { a.onPayLoan(l.id) }
                            .padding(horizontal = 6.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically
                    ) {
                        FaIcon(FaGlyph.CHECK, payFont, color = if (paidMonth) c.good else Color.White)
                        FText(l.payButtonText, payFont, weight = FontWeight.Bold, color = if (paidMonth) c.good else Color.White, align = TextAlign.Center, lineHeight = payFont * 1.3f)
                    }
                }
            }
        }
    }
}

@Composable
private fun AmountSpan(label: String, value: String, valueColor: Color, size: Float, modifier: Modifier) {
    val c = Finora.colors
    androidx.compose.foundation.text.BasicText(
        androidx.compose.ui.text.buildAnnotatedString {
            append(label)
            withStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.Bold, color = valueColor)) { append(value) }
        },
        modifier,
        style = androidx.compose.ui.text.TextStyle(
            color = c.muted, fontSize = androidx.compose.ui.unit.TextUnit(size, androidx.compose.ui.unit.TextUnitType.Sp),
            fontFamily = com.finora.app.ui.theme.Vazir, lineHeight = androidx.compose.ui.unit.TextUnit(size * 1.5f, androidx.compose.ui.unit.TextUnitType.Sp)
        )
    )
}

@Composable
private fun CountBtn(label: String, sideDp: Float, disabled: Boolean, onClick: () -> Unit) {
    val c = Finora.colors
    val sh = RoundedCornerShape(11.dp)
    Box(
        Modifier.size(width = sideDp.dp, height = 34.dp).alpha(if (disabled) .3f else 1f).clip(sh).background(if (c.isLight) rgba(15, 23, 42, .06f) else rgba(255, 255, 255, .08f))
            .border(1.dp, if (c.isLight) rgba(15, 23, 42, .12f) else rgba(255, 255, 255, .10f), sh)
            .clickable(enabled = !disabled, interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) { FText(label, 16f, weight = FontWeight.Bold, align = TextAlign.Center) }
}

@Composable
private fun Pill(text: String, color: Color, glyph: String, regular: Boolean, w: Int) {
    val shape = RoundedCornerShape(99.dp)
    // .loan-status-badge / .loan-due-badge: < 390 → .64rem · 390–437 → .68rem · ≥ 438 → .75rem at a fixed 120px width
    val size = if (w < 390) 10.24f else if (w < 438) 10.88f else 12f
    val padH = if (w < 390) 6.dp else if (w < 438) 7.dp else 9.dp
    val gap = if (w < 390) 3.dp else if (w < 438) 4.dp else 5.dp
    Row(
        Modifier
            .then(if (w >= 438) Modifier.width(120.dp) else Modifier)
            .clip(shape).background(color.copy(alpha = if (regular) .12f else .14f)).border(1.dp, color.copy(alpha = .22f), shape)
            .padding(horizontal = padH, vertical = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(gap, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically
    ) {
        FaIcon(glyph, size, color = color, regular = regular)
        FText(text, size, weight = FontWeight.Bold, color = color, lineHeight = size * 1.5f, maxLines = 1, softWrap = false)
    }
}

@Composable
private fun Stat(label: String, value: String, modifier: Modifier, valueSize: Float = 12f) {
    val c = Finora.colors
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier.clip(shape).background(if (c.isLight) c.surface else rgba(255, 255, 255, .05f))
            .border(1.dp, if (c.isLight) rgba(15, 23, 42, .10f) else rgba(255, 255, 255, .07f), shape).padding(horizontal = 12.dp, vertical = 11.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        FText(label, 11.52f, color = c.muted, lineHeight = 11.52f, maxLines = 1)
        FText(value, valueSize, weight = FontWeight.ExtraBold, lineHeight = valueSize * 1.2f, maxLines = 1, softWrap = false)
    }
}
