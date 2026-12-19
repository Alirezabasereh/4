package com.finora.app.ui.budget

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.finora.app.core.AppController
import com.finora.app.data.Category
import com.finora.app.finance.AccountRow
import com.finora.app.finance.BudgetItem
import com.finora.app.finance.Finance
import com.finora.app.finance.TransferRow
import com.finora.app.finance.accountRows
import com.finora.app.finance.goalReservedTotal
import com.finora.app.finance.goalReserves
import com.finora.app.finance.budgetItems
import com.finora.app.finance.recentTransfers
import com.finora.app.ui.common.AcctIcon
import com.finora.app.ui.common.BankLogos
import com.finora.app.ui.common.FText
import com.finora.app.ui.common.FaGlyph
import com.finora.app.ui.common.FaIcon
import com.finora.app.ui.common.GlassCard
import com.finora.app.ui.common.ProfileAvatar
import com.finora.app.ui.common.ReserveLine
import com.finora.app.ui.common.Wrap
import com.finora.app.ui.common.boxShadow
import com.finora.app.ui.common.cssLinearGradient
import com.finora.app.ui.common.parseHex
import com.finora.app.ui.theme.Finora
import com.finora.app.ui.theme.rgba
import com.finora.app.util.Fa

fun mixWhite(c: Color, a: Float): Color = Color(c.red * a + (1 - a), c.green * a + (1 - a), c.blue * a + (1 - a), 1f)

/** The budget page: accounts, categories, monthly budgets, goals and loans. */
@Composable
fun BudgetScreen(controller: AppController, actions: BudgetActions = BudgetActions(), scrollToTopTick: Int = 0) {
    val c = Finora.colors
    val data by controller.data.collectAsState()
    val tick by controller.tick.collectAsState()
    val fin = remember(data, tick) { Finance(data, controller.zone, System.currentTimeMillis()) }
    val scroll = rememberScrollState()
    val initialTick = androidx.compose.runtime.remember { scrollToTopTick }   // only react to taps made AFTER this page appeared
    androidx.compose.runtime.LaunchedEffect(scrollToTopTick) {
        if (scrollToTopTick != initialTick) scroll.animateScrollTo(0, androidx.compose.animation.core.tween(450, easing = androidx.compose.animation.core.FastOutSlowInEasing))
    }

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(scroll)
            .padding(start = 14.dp, top = 18.dp, end = 14.dp, bottom = 106.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // page head
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                FText("بودجه و هدف‌ها", 14.4f, Modifier.padding(bottom = 6.dp), FontWeight.Bold, c.text)
                FText("ساخت دسته، تعریف اهداف مالی، وام‌ها و اقساط", 14.4f, color = c.muted, lineHeight = 25f)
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
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = actions.onProfile),
                contentAlignment = Alignment.Center
            ) { FaIcon(FaGlyph.USER, 16f, color = c.text) }
        }

        AccountsSection(fin, actions)
        CategoriesSection(fin, actions)
        BudgetsSection(fin, actions)
        GoalsSection(fin, actions, controller.defaultTxAccount())
        LoansSection(fin, actions)
    }
}

/** Callbacks of the actions that arrive with the next part (add / edit / delete); all optional. */
class BudgetActions(
    val onProfile: () -> Unit = {},
    val onTransfer: () -> Unit = {},
    val onAddAccount: () -> Unit = {},
    val onEditAccount: (String) -> Unit = {},
    val onDeleteAccount: (String) -> Unit = {},
    val onDeleteTransfer: (String) -> Unit = {},
    val onAddCategory: () -> Unit = {},
    val onEditCategory: (String) -> Unit = {},
    val onSaveBudget: (String, String) -> Unit = { _, _ -> },
    val onAddGoal: () -> Unit = {},
    val onDeleteGoal: (String) -> Unit = {},
    /** goal id, amount, account id ("" = no account) */
    val onContributeGoal: (String, Long, String) -> Boolean = { _, _, _ -> true },
    val onWithdrawGoal: (String, Long) -> Boolean = { _, _ -> true },
    val onSpendGoal: (String) -> Unit = {},
    val onAddLoan: () -> Unit = {},
    val onEditLoan: (String) -> Unit = {},
    val onDeleteLoan: (String) -> Unit = {},
    val onPayLoan: (String) -> Unit = {},
    val onLoanCount: (String, Int) -> Unit = { _, _ -> }
)

// ───────────────────────── shared bits ─────────────────────────

@Composable
fun SectionCard(content: @Composable () -> Unit) {
    GlassCard(Modifier.fillMaxWidth()) { Column(Modifier.padding(19.dp)) { content() } }
}

@Composable
fun SectionHead(title: String, subtitle: String, addLabel: String?, onAdd: () -> Unit) {
    val c = Finora.colors
    Row(Modifier.fillMaxWidth().padding(bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            FText(title, 14.4f, weight = FontWeight.Bold)
            FText(subtitle, 12f, color = c.muted, lineHeight = 18f)
        }
        if (addLabel != null) AddPill(addLabel, onAdd)
    }
}

@Composable
fun AddPill(label: String, onClick: () -> Unit) {
    val c = Finora.colors
    Row(
        Modifier
            .height(36.dp)
            .then(
                if (c.isLight) Modifier.boxShadow(rgba(90, 73, 242, .45f), offsetY = 8.dp, blur = 18.dp, spread = (-8).dp, radius = 18.dp)
                else Modifier.boxShadow(rgba(106, 92, 255, .55f), offsetY = 8.dp, blur = 18.dp, spread = (-8).dp, radius = 18.dp)
            )
            .clip(RoundedCornerShape(999.dp))
            .drawBehind {
                drawRect(
                    cssLinearGradient(
                        135f, size.width, size.height,
                        0f to (if (c.isLight) Color(0xFF5A49F2) else Color(0xFF6A5CFF)),
                        1f to (if (c.isLight) Color(0xFFD6247F) else Color(0xFFFF3CAC))
                    )
                )
            }
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .padding(horizontal = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically
    ) {
        FaIcon(FaGlyph.PLUS, 11.52f, color = Color.White)
        FText(label, 12f, weight = FontWeight.Bold, color = Color.White, maxLines = 1, softWrap = false)
    }
}

@Composable
fun SquareIconButton(glyph: String, color: Color, size: Int, radius: Int, bgAlpha: Float = .12f, border: Boolean = false, onClick: () -> Unit) {
    val shape = RoundedCornerShape(radius.dp)
    Box(
        Modifier
            .size(size.dp)
            .clip(shape)
            .background(color.copy(alpha = bgAlpha))
            .then(if (border) Modifier.border(1.dp, color.copy(alpha = .16f), shape) else Modifier)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) { FaIcon(glyph, 16f, color = color) }
}

@Composable
private fun innerBg(): Color = Finora.colors.let { if (it.isLight) it.surface else rgba(255, 255, 255, .05f) }

@Composable
private fun innerBorder(): Color = Finora.colors.let { if (it.isLight) rgba(15, 23, 42, .10f) else rgba(255, 255, 255, .08f) }

// ───────────────────────── accounts ─────────────────────────

@Composable
private fun AccountsSection(fin: Finance, a: BudgetActions) {
    val c = Finora.colors
    val rows = remember(fin) { fin.accountRows() }
    val ab = remember(fin) { fin.accountBalances() }
    val transfers = remember(fin) { fin.recentTransfers() }
    val freeReserved = remember(fin) { fin.goalReserves()[""] ?: 0L }
    val goalsTotal = remember(fin) { fin.goalReservedTotal() }
    SectionCard {
        Column(Modifier.fillMaxWidth().padding(bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column {
                FText("حساب‌ها و کارت‌ها", 14.4f, weight = FontWeight.Bold)
                FText("موجودی کل = مجموع حساب‌ها + موجودی بدون حساب", 12f, color = c.muted, lineHeight = 18f)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val shape = RoundedCornerShape(14.dp)
                Row(
                    Modifier
                        .weight(1f).height(43.dp).clip(shape)
                        .background(if (c.isLight) Color(0xFFF5F7FC) else rgba(255, 255, 255, .08f))
                        .then(if (c.isLight) Modifier.border(1.dp, rgba(15, 23, 42, .12f), shape) else Modifier)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = a.onTransfer),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically
                ) {
                    FaIcon(FaGlyph.RIGHT_LEFT, 11.52f, color = c.text)
                    FText("انتقال", 13.6f, weight = FontWeight.Bold, color = c.text)
                }
                Row(
                    Modifier
                        .weight(1f).height(43.dp)
                        .boxShadow(if (c.isLight) rgba(90, 73, 242, .45f) else rgba(106, 92, 255, .55f), offsetY = 8.dp, blur = 18.dp, spread = (-8).dp, radius = 14.dp)
                        .clip(shape)
                        .drawBehind {
                            drawRect(
                                cssLinearGradient(
                                    135f, size.width, size.height,
                                    0f to (if (c.isLight) Color(0xFF5A49F2) else Color(0xFF6A5CFF)),
                                    1f to (if (c.isLight) Color(0xFFD6247F) else Color(0xFFFF3CAC))
                                )
                            )
                        }
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = a.onAddAccount),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically
                ) {
                    FaIcon(FaGlyph.PLUS, 11.52f, color = Color.White)
                    FText("حساب جدید", 13.6f, weight = FontWeight.Bold, color = Color.White)
                }
            }
        }

        if (rows.isEmpty()) {
            EmptyBlock("هنوز حسابی نساختی", "کارت‌ها و حساب‌هات رو اضافه کن تا موجودی هر کدوم جدا دیده بشه.")
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                for (r in rows) AccountCard(r, a)
                FreeAccountCard(ab.free, freeReserved)
            }
            Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                FText("موجودی کل", 14.4f, color = c.muted)
                FText(Fa.money(ab.total), 16f, weight = FontWeight.ExtraBold)
            }
            if (goalsTotal > 0L) {
                // the two extra totals only appear while money is set aside for goals
                Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    FText("کنار گذاشته برای هدف‌ها", 14.4f, color = c.muted)
                    FText(Fa.money(goalsTotal), 16f, weight = FontWeight.ExtraBold)
                }
                Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    FText("قابل خرج", 14.4f, color = c.muted)
                    FText(Fa.money(ab.total - goalsTotal), 16f, weight = FontWeight.ExtraBold)
                }
            }
        }
        if (transfers.isNotEmpty()) {
            FText("آخرین انتقال‌ها", 13.6f, Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 10.dp), FontWeight.Bold, c.muted)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { for (t in transfers) TransferCard(t, a.onDeleteTransfer) }
        }
    }
}

@Composable
private fun AccountCard(r: AccountRow, a: BudgetActions) {
    val c = Finora.colors
    val shape = RoundedCornerShape(18.dp)
    val acc = r.account
    Column(
        Modifier.fillMaxWidth().clip(shape).background(innerBg()).border(1.dp, innerBorder(), shape).padding(13.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            AcctBigIcon(acc.icon, parseHex(acc.color), r.bankId)
            Column(Modifier.weight(1f)) {
                FText(acc.name, 15.2f, weight = FontWeight.ExtraBold, lineHeight = 22f, maxLines = 2)   // long names wrap onto a 2nd line
                if (acc.last4.isNotEmpty()) FText("•••• " + Fa.digits(acc.last4), 12.16f, Modifier.padding(top = 2.dp), color = c.muted, lineHeight = 18f)
                FText(Fa.money(r.balance), 14.4f, Modifier.padding(top = 6.dp), FontWeight.ExtraBold, if (r.balance < 0) c.bad else c.text, lineHeight = 21f, maxLines = 1, softWrap = false)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                SquareIconButton(FaGlyph.PEN_TO_SQUARE, c.accent2, 34, 10, border = true) { a.onEditAccount(acc.id) }
                SquareIconButton(FaGlyph.TRASH, c.bad, 36, 12) { a.onDeleteAccount(acc.id) }
            }
        }
        ReserveLine(r.reserved, r.balance)
        if (acc.loanDefault) {
            Row(
                Modifier.clip(RoundedCornerShape(99.dp)).background(c.accent2.copy(alpha = .14f)).padding(horizontal = 12.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically
            ) {
                FaIcon(FaGlyph.HAND_HOLDING_DOLLAR, 12f, color = c.accent2)
                FText("پیش‌فرض پرداخت اقساط وام", 12f, weight = FontWeight.Bold, color = c.accent2, maxLines = 1, softWrap = false)
            }
        }
    }
}

@Composable
fun AcctBigIcon(icon: String, color: Color, bankId: String?) {
    val c = Finora.colors
    val logo = bankId?.let { BankLogos.byId[it] }
    if (logo != null) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(Color.White).border(1.dp, rgba(15, 23, 42, .10f), CircleShape).padding(3.dp)) {
            Image(painterResource(logo), null, Modifier.fillMaxSize().clip(CircleShape), contentScale = ContentScale.Fit)
        }
    } else {
        Box(Modifier.size(40.dp).clip(CircleShape).background(if (c.isLight) mixWhite(color, .18f) else color.copy(alpha = .28f)), contentAlignment = Alignment.Center) {
            FText(icon, 18.4f, lineHeight = 18.4f, align = TextAlign.Center)
        }
    }
}

@Composable
private fun FreeAccountCard(free: Double, reserved: Long) {
    val c = Finora.colors
    val shape = RoundedCornerShape(22.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .drawBehind {
                val sw = 1.dp.toPx()
                drawRoundRect(
                    color = if (c.isLight) rgba(15, 23, 42, .22f) else rgba(255, 255, 255, .16f),
                    topLeft = Offset(sw / 2, sw / 2), size = Size(size.width - sw, size.height - sw), cornerRadius = CornerRadius(22.dp.toPx()),
                    style = Stroke(sw, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx())))
                )
            }
            .padding(13.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).clip(CircleShape).background(if (c.isLight) rgba(15, 23, 42, .08f) else rgba(255, 255, 255, .10f)), contentAlignment = Alignment.Center) {
                FText("👛", 18.4f, lineHeight = 18.4f)
            }
            Column(Modifier.weight(1f)) {
                FText("بدون حساب", 17f, weight = FontWeight.ExtraBold, lineHeight = 24f)
                FText("به هیچ کارتی اختصاص داده نشده", 13.44f, Modifier.padding(top = 2.dp), color = c.muted, lineHeight = 22f)
                FText(Fa.money(free), 15.5f, Modifier.padding(top = 8.dp), FontWeight.ExtraBold, if (free < 0) c.bad else c.text, lineHeight = 23f, maxLines = 1, softWrap = false)
            }
        }
        ReserveLine(reserved, free)
    }
}

/** `.acct-transfer` — «from → to» with the bank logos, amount · date, and a delete button (grid 1fr auto). */
@Composable
private fun TransferCard(t: TransferRow, onDelete: (String) -> Unit) {
    val c = Finora.colors
    val shape = RoundedCornerShape(14.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (c.isLight) c.surface else rgba(255, 255, 255, .04f))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                MiniAcctIcon(t.fromIcon, t.fromBankId)
                FText(t.fromName, 13.6f, Modifier.weight(1f, fill = false), FontWeight.Bold, maxLines = 1)
                FaIcon(FaGlyph.ARROW_LEFT, 11.2f, Modifier.padding(horizontal = 4.dp), color = c.muted)
                MiniAcctIcon(t.toIcon, t.toBankId)
                FText(t.toName, 13.6f, Modifier.weight(1f, fill = false), FontWeight.Bold, maxLines = 1)
            }
            FText(t.amountText + " · " + t.dateText, 11.84f, color = c.muted, lineHeight = 17f)
        }
        SquareIconButton(FaGlyph.TRASH, c.bad, 36, 12) { onDelete(t.id) }
    }
}

/** Inline account badge of the transfer rows: the bank logo when the name is a known bank, else the emoji. */
@Composable
private fun MiniAcctIcon(icon: String, bankId: String?) {
    val logo = bankId?.let { BankLogos.byId[it] }
    if (logo != null) {
        Box(Modifier.size(22.dp).clip(CircleShape).background(Color.White).border(1.dp, rgba(15, 23, 42, .10f), CircleShape).padding(2.dp)) {
            Image(painterResource(logo), null, Modifier.fillMaxSize().clip(CircleShape), contentScale = ContentScale.Fit)
        }
    } else FText(icon, 14.4f, lineHeight = 20f)
}

@Composable
fun EmptyBlock(title: String, text: String) {
    val c = Finora.colors
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        FaIcon(FaGlyph.WALLET, 32f, color = c.accent1)
        FText(title, 16.8f, Modifier.padding(top = 12.dp, bottom = 8.dp), FontWeight.Bold, c.text, TextAlign.Center)
        FText(text, 14.72f, color = c.muted, align = TextAlign.Center, lineHeight = 14.72f * 1.8f)
    }
}

// ───────────────────────── categories ─────────────────────────

@Composable
private fun CategoriesSection(fin: Finance, a: BudgetActions) {
    val c = Finora.colors
    SectionCard {
        SectionHead("افزودن دسته جدید", "برای تراکنش، بودجه و نمودار", "دسته جدید", a.onAddCategory)
        Wrap(Modifier.fillMaxWidth(), hGap = 10, vGap = 10) {
            for (cat in fin.data.categories) CategoryChip(cat) { a.onEditCategory(cat.key) }
        }
    }
}

@Composable
private fun CategoryChip(cat: Category, onClick: () -> Unit) {
    val c = Finora.colors
    val col = parseHex(cat.color)
    val shape = RoundedCornerShape(999.dp)
    Row(
        Modifier
            .clip(shape)
            .background(if (c.isLight) mixWhite(col, .14f) else mixWhite(col, .76f).copy(alpha = .158f))
            .border(1.dp, col.copy(alpha = if (c.isLight) .35f else .30f), shape)
            .clickable(enabled = !cat.builtin, interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .padding(start = 12.dp, top = 9.dp, end = 9.dp, bottom = 9.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(8.dp).background(col))
        FText(cat.emoji + " " + cat.name, 15.2f, color = c.text, maxLines = 1, softWrap = false)
        Box(
            Modifier.clip(shape).background(if (c.isLight) rgba(15, 23, 42, .06f) else rgba(255, 255, 255, .08f)).padding(horizontal = 10.dp, vertical = 4.dp)
        ) { FText(if (cat.type == "income") "درآمد" else "هزینه", 12f, color = c.muted, maxLines = 1, softWrap = false) }
    }
}

// ───────────────────────── monthly budgets ─────────────────────────

@Composable
private fun BudgetsSection(fin: Finance, a: BudgetActions) {
    val c = Finora.colors
    val items = remember(fin) { fin.budgetItems() }
    SectionCard {
        Row(Modifier.fillMaxWidth().padding(bottom = 14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            FText("بودجه‌های ماهانه", 14.4f, weight = FontWeight.Bold)
            FText("بر اساس تراکنش‌های ثبت شده", 12f, color = c.muted)
        }
        if (items.isEmpty()) {
            EmptyBlock("بودجه‌ای تعریف نشده", "برای هر دسته‌ی هزینه یک سقف ماهانه تعیین کن.")
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { for (b in items) BudgetCard(b, a) }
        }
    }
}

@Composable
private fun BudgetCard(b: BudgetItem, a: BudgetActions) {
    val c = Finora.colors
    val col = parseHex(b.colorHex)
    var editing by remember { mutableStateOf(false) }
    var limitText by remember(b.limit) { mutableStateOf(if (b.limit > 0) b.limit.toString() else "") }
    GlassCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(17.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(46.dp).clip(RoundedCornerShape(16.dp)).background(col), contentAlignment = Alignment.Center) {
                    FText(b.emoji, 20f, lineHeight = 20f, color = Color.White, align = TextAlign.Center)
                }
                Column(Modifier.weight(1f)) {
                    FText(b.name, 15.2f, weight = FontWeight.ExtraBold, lineHeight = 23f, maxLines = 2)
                    FText(b.limitText, 13.12f, Modifier.padding(top = 3.dp), color = c.muted, lineHeight = 20f)
                    FText(b.pctText, 13.12f, Modifier.padding(top = 3.dp), color = c.muted, lineHeight = 20f)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                // wraps onto a second line when the amounts are long (CSS: plain flex item, no nowrap/ellipsis)
                FText(b.amountText, 14.4f, Modifier.weight(1f), FontWeight.ExtraBold, lineHeight = 22f)
                SquareIconButton(FaGlyph.PEN, c.text, 40, 14, bgAlpha = .08f) { editing = !editing }
            }
            ProgressBar(b.fillPct.toFloat() / 100f, col, 12)
            val st = when (b.statusClass) { "bad" -> c.bad; "warn" -> c.warn; else -> c.good }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                FText(b.statusText, 13.12f, Modifier.weight(1f, fill = false), color = st, lineHeight = 21f)
                FText(b.remainingText, 13.12f, Modifier.weight(1f, fill = false).padding(start = 10.dp), color = c.muted, lineHeight = 21f)
            }
            if (editing) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(2f)) {
                        com.finora.app.ui.sheets.TextInput(
                            limitText, { limitText = com.finora.app.finance.AmountInput.digitsOnly(it) }, "سقف جدید", ltr = true,
                            keyboardType = androidx.compose.ui.text.input.KeyboardType.Number,
                            transformation = com.finora.app.ui.sheets.AmountTransformation(), minHeight = 47.dp, fontSize = 14.4f, horizontalPad = 12.dp
                        )
                    }
                    Box(Modifier.weight(1f)) {
                        com.finora.app.ui.sheets.GradientButton("ذخیره سقف", height = 47.dp, radius = 18.dp, fontSize = 13.6f) {
                            a.onSaveBudget(b.key, limitText); editing = false
                        }
                    }
                }
            }
        }
    }
}

/** `.progress` — height 12 track with a 10dp fill; the fill grows from the START (right in RTL). */
@Composable
fun ProgressBar(fraction: Float, color: Color, height: Int, colorEnd: Color? = null) {
    val c = Finora.colors
    val shape = RoundedCornerShape(999.dp)
    Box(
        Modifier
            .fillMaxWidth().height(height.dp).clip(shape)
            .background(if (c.isLight) rgba(15, 23, 42, .08f) else rgba(255, 255, 255, .08f))
            .border(1.dp, if (c.isLight) rgba(15, 23, 42, .06f) else rgba(255, 255, 255, .05f), shape)
            .padding(1.dp)
    ) {
        val f = fraction.coerceIn(0f, 1f)
        if (f > 0f) {
            Box(
                Modifier
                    .fillMaxWidth(f).fillMaxHeight().clip(shape)
                    .then(
                        if (colorEnd != null) Modifier.drawBehind { drawRect(cssLinearGradient(90f, size.width, size.height, 0f to color, 1f to colorEnd)) }
                        else Modifier.background(color)
                    )
            )
        }
    }
}
