package com.finora.app.ui.sheets

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.finora.app.core.AppController
import com.finora.app.data.Account
import com.finora.app.data.Category
import com.finora.app.data.SpecialInstallment
import com.finora.app.finance.AccountForm
import com.finora.app.finance.Act
import com.finora.app.finance.AmountInput
import com.finora.app.finance.Banks
import com.finora.app.finance.Finance
import com.finora.app.finance.Jd
import com.finora.app.finance.LoanForm
import com.finora.app.ui.common.AcctIcon
import com.finora.app.ui.common.BankLogos
import com.finora.app.ui.common.FText
import com.finora.app.ui.common.FaGlyph
import com.finora.app.ui.common.FaIcon
import com.finora.app.ui.common.boxShadow
import com.finora.app.ui.common.parseHex
import com.finora.app.ui.theme.Finora
import com.finora.app.ui.theme.rgba
import com.finora.app.util.Fa

private val ACCOUNT_ICONS = listOf("🏦", "💳", "💰", "👛", "🪙", "🏧", "💵", "🏠")
private val ACCOUNT_COLORS = listOf("#6a5cff", "#00d2ff", "#18e6a6", "#ffb84d", "#ff5d7d", "#ff7ac6", "#a78bfa", "#94a3b8")
private val CATEGORY_COLORS = ACCOUNT_COLORS + listOf("#ff8a65", "#7dd3fc", "#87ff9d", "#fbbf24")

/** Bottom sheet used by the budget page forms: dim layer, rounded-top card, drag handle, head. */
@Composable
fun SheetOverlay(title: String, subtitle: String, onClose: () -> Unit, content: @Composable () -> Unit) {
    val c = Finora.colors
    val alpha = remember { Animatable(0f) }
    LaunchedEffect(Unit) { alpha.animateTo(1f, tween(180)) }
    BackHandler(onBack = onClose)
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .alpha(alpha.value)
            .background(if (c.isLight) rgba(15, 23, 42, .46f) else rgba(28, 26, 42, .80f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClose)
            .imePadding(),
        contentAlignment = Alignment.BottomCenter
    ) {
        val maxH = maxHeight - 24.dp
        val shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
        Column(
            Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .heightIn(max = maxH)
                .then(
                    if (c.isLight) Modifier.boxShadow(rgba(15, 23, 42, .35f), offsetY = (-12).dp, blur = 50.dp, spread = (-10).dp, radius = 32.dp)
                    else Modifier.boxShadow(rgba(0, 0, 0, .28f), offsetY = (-6).dp, blur = 50.dp, radius = 32.dp)
                )
                .clip(shape)
                .background(if (c.isLight) Color.White else Color(0xFF101027))
                .border(1.dp, if (c.isLight) rgba(15, 23, 42, .10f) else rgba(255, 255, 255, .10f), shape)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { }
                .navigationBarsPadding()
                .padding(start = 21.dp, top = 11.dp, end = 21.dp, bottom = 28.dp)
        ) {
            Box(Modifier.fillMaxWidth().padding(bottom = 10.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.size(width = 44.dp, height = 4.dp).clip(RoundedCornerShape(99.dp)).background(if (c.isLight) rgba(15, 23, 42, .16f) else rgba(255, 255, 255, .22f)))
            }
            Column(Modifier.verticalScroll(rememberScrollState())) {
                ModalHead(title = { FText(title, 18.4f, weight = FontWeight.ExtraBold, color = c.text) }, subtitle = subtitle, onClose = onClose)
                content()
            }
        }
    }
}

@Composable
private fun Labeled(label: String, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(bottom = 14.dp)) {
        FieldLabel(label, 6.dp)
        content()
    }
}

@Composable
private fun AmountField(value: String, onChange: (String) -> Unit, placeholder: String = "۰") {
    val c = Finora.colors
    TextInput(
        value, { onChange(AmountInput.digitsOnly(it)) }, placeholder, ltr = true, keyboardType = KeyboardType.Number,
        transformation = AmountTransformation(), horizontalPad = 16.dp
    )
    if (value.isNotEmpty()) FText(AmountInput.numberToWords(value) + " تومان", 12.8f, Modifier.fillMaxWidth().padding(top = 6.dp), FontWeight.SemiBold, c.muted, lineHeight = 20.48f)
}

@Composable
private fun SwatchRow(colors: List<String>, selected: String, onPick: (String) -> Unit) {
    val c = Finora.colors
    com.finora.app.ui.common.Wrap(Modifier.fillMaxWidth(), hGap = 10, vGap = 10) {
        for (hex in colors) {
            val col = parseHex(hex)
            val active = hex.equals(selected, ignoreCase = true)
            Box(
                Modifier.size(34.dp).clip(CircleShape).background(col)
                    .then(if (active) Modifier.border(3.dp, if (c.isLight) Color(0xFF0F172A) else Color.White, CircleShape) else Modifier)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onPick(hex) }
            )
        }
    }
}

@Composable
private fun SwitchRow(title: String, hint: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val c = Finora.colors
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier.fillMaxWidth().padding(bottom = 14.dp).clip(shape).background(if (c.isLight) c.surface else rgba(255, 255, 255, .05f))
            .border(1.dp, if (c.isLight) rgba(15, 23, 42, .10f) else rgba(255, 255, 255, .08f), shape)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onChange(!checked) }.padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(width = 40.dp, height = 24.dp).clip(CircleShape)
                .background(if (checked) c.accent1 else (if (c.isLight) rgba(15, 23, 42, .22f) else rgba(127, 127, 127, .32f)))
        ) {
            Box(Modifier.align(if (checked) Alignment.CenterEnd else Alignment.CenterStart).padding(horizontal = 3.dp).size(18.dp).clip(CircleShape).background(Color.White))
        }
        Column(Modifier.weight(1f)) {
            FText(title, 14.4f, weight = FontWeight.Bold)
            FText(hint, 12f, Modifier.padding(top = 2.dp), color = c.muted, lineHeight = 12f * 1.6f)
        }
    }
}

// ───────────────────────── category ─────────────────────────

@Composable
fun CategorySheet(controller: AppController, editingKey: String?, onClose: () -> Unit) {
    val data by controller.data.collectAsState()
    val editing = data.categories.firstOrNull { it.key == editingKey }
    var name by rememberSaveable { mutableStateOf(editing?.name ?: "") }
    var emoji by rememberSaveable { mutableStateOf(editing?.emoji ?: "") }
    var type by rememberSaveable { mutableStateOf(editing?.type ?: "expense") }
    var limit by rememberSaveable { mutableStateOf(editing?.budgetLimit?.takeIf { it > 0 }?.toString() ?: "") }
    var color by rememberSaveable { mutableStateOf(editing?.color ?: "#6a5cff") }
    var alert by remember { mutableStateOf<String?>(null) }
    var pickType by remember { mutableStateOf(false) }
    val isEdit = editingKey != null

    SheetOverlay(if (isEdit) "ویرایش دسته‌بندی" else "دسته‌بندی جدید", if (isEdit) "نام، رنگ و نوع دسته رو تغییر بده" else "برای تراکنش، بودجه و نمودار", onClose) {
        Labeled("نام دسته‌بندی") { TextInput(name, { name = it }, "خوراک، حمل‌ونقل...", horizontalPad = 16.dp) }
        Labeled("آیکون / ایموجی") { TextInput(emoji, { emoji = it.take(8) }, "🏷️", horizontalPad = 16.dp) }
        Labeled("نوع") { SelectBox(if (type == "income") "درآمد" else "هزینه") { pickType = true } }
        Labeled("سقف بودجه (اختیاری)") { AmountField(limit, { limit = it }) }
        Labeled("رنگ") { SwatchRow(CATEGORY_COLORS, color) { color = it } }
        GradientButton(if (isEdit) "ذخیره تغییرات" else "افزودن دسته") {
            when (val r = controller.mutate { saveCategory(editingKey, name, emoji, type, limit, color) }) {
                is Act.Invalid -> alert = r.message
                else -> onClose()
            }
        }
        if (isEdit) {
            Spacer(Modifier.height(10.dp))
            FooterButton("حذف دسته", Modifier.fillMaxWidth()) { controller.mutate { removeCategory(editingKey!!) }; onClose() }
        }
        if (pickType) PickerDialog("نوع", listOf("expense" to "هزینه", "income" to "درآمد"), type, { type = it; pickType = false }, { pickType = false })
        alert?.let { MessageDialog(it, onConfirm = { alert = null }, onDismiss = { alert = null }) }
    }
}

// ───────────────────────── account ─────────────────────────

@Composable
fun AccountSheet(controller: AppController, editingId: String?, onClose: () -> Unit) {
    val c = Finora.colors
    val data by controller.data.collectAsState()
    val editing = data.accounts.firstOrNull { it.id == editingId }
    val fin = remember(data) { Finance(data, controller.zone, System.currentTimeMillis()) }
    val free = remember(data) { fin.accountBalances().free }
    var name by rememberSaveable { mutableStateOf(editing?.name ?: "") }
    var last4 by rememberSaveable { mutableStateOf(editing?.last4 ?: "") }
    var icon by rememberSaveable { mutableStateOf(editing?.icon ?: ACCOUNT_ICONS[data.accounts.size % 8]) }
    var color by rememberSaveable { mutableStateOf(editing?.color ?: ACCOUNT_COLORS[data.accounts.size % 8]) }
    var loanDefault by rememberSaveable { mutableStateOf(editing?.loanDefault ?: false) }
    var opening by rememberSaveable { mutableStateOf("") }
    var mode by rememberSaveable { mutableStateOf(if (free > 0) "allocate" else "new") }
    var alert by remember { mutableStateOf<String?>(null) }
    val bank = Banks.detect(name)
    val isEdit = editing != null

    SheetOverlay(if (isEdit) "ویرایش حساب" else "حساب / کارت جدید", if (isEdit) "نام، آیکون و رنگ رو عوض کن" else "اتصال تراکنش‌ها به حساب دلخواه", onClose) {
        // preview
        Row(Modifier.fillMaxWidth().padding(bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            com.finora.app.ui.budget.AcctBigIcon(icon, parseHex(color), bank?.id)
            if (bank != null) FText("لوگوی «${bank.name}» به‌جای آیکون استفاده می‌شه", 12f, color = c.muted, modifier = Modifier.weight(1f))
        }
        Labeled("نام کارت / بانک") { TextInput(name, { name = it }, "ملی، سامان، تجارت...", horizontalPad = 16.dp) }
        Labeled("۴ رقم آخر کارت (اختیاری)") {
            TextInput(last4, { last4 = Fa.normalizeDigits(it).filter { ch -> ch in '0'..'9' }.take(4) }, "۱۲۳۴", ltr = true, keyboardType = KeyboardType.Number, horizontalPad = 16.dp)
        }
        if (bank == null) {
            Labeled("آیکون") {
                com.finora.app.ui.common.Wrap(Modifier.fillMaxWidth(), hGap = 10, vGap = 10) {
                    for (i in ACCOUNT_ICONS) {
                        val active = i == icon
                        val sh = RoundedCornerShape(14.dp)
                        Box(
                            Modifier.size(46.dp).clip(sh)
                                .background(if (active) (if (c.isLight) rgba(90, 73, 242, .12f) else rgba(106, 92, 255, .25f)) else (if (c.isLight) Color(0xFFF5F7FC) else rgba(255, 255, 255, .06f)))
                                .border(1.dp, if (active) c.accent1.copy(alpha = .6f) else (if (c.isLight) rgba(15, 23, 42, .10f) else rgba(255, 255, 255, .10f)), sh)
                                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { icon = i },
                            contentAlignment = Alignment.Center
                        ) { FText(i, 20f, lineHeight = 20f, align = TextAlign.Center) }
                    }
                }
            }
        }
        Labeled("رنگ") { SwatchRow(ACCOUNT_COLORS, color) { color = it } }
        SwitchRow("حساب پیش‌فرض پرداخت اقساط وام", "با «ثبت پرداخت بعدی» روی هر وام، مبلغ قسط خودکار از همین حساب کم میشه.", loanDefault) { loanDefault = it }
        if (!isEdit) {
            Labeled("موجودی این کارت (تومان)") { AmountField(opening, { opening = it }) }
            Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ModeButton("از موجودی فعلی‌ام است", mode == "allocate", Modifier.weight(1f)) { mode = "allocate" }
                ModeButton("پول جدید است", mode == "new", Modifier.weight(1f)) { mode = "new" }
            }
            FText(
                if (mode == "allocate") {
                    if (free > 0) "از موجودی بدون حساب (${Fa.money(free)}) برداشته میشه موجودی کل تغییری نمی‌کنه."
                    else "موجودی بدون حساب‌ات صفره، پس این گزینه فعلا ممکن نیست."
                } else "به موجودی کل اضافه و یک تراکنش درآمد با توضیح «موجودی کارت …» ثبت میشه.",
                12f, Modifier.fillMaxWidth().padding(bottom = 14.dp), color = c.muted, lineHeight = 12f * 1.6f
            )
        }
        GradientButton(if (isEdit) "ذخیره تغییرات" else "افزودن حساب") {
            val r = controller.mutate { saveAccount(AccountForm(editingId, name, last4, icon, color, loanDefault, Fa.parseMoney(opening), mode)) }
            if (r is Act.Invalid) alert = r.message else onClose()
        }
        alert?.let { MessageDialog(it, onConfirm = { alert = null }, onDismiss = { alert = null }) }
    }
}

@Composable
private fun ModeButton(text: String, active: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = Finora.colors
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier.height(46.dp).clip(shape)
            .background(if (active) (if (c.isLight) rgba(90, 73, 242, .12f) else rgba(106, 92, 255, .25f)) else (if (c.isLight) Color(0xFFF5F7FC) else rgba(255, 255, 255, .06f)))
            .border(1.dp, if (active) c.accent1.copy(alpha = .6f) else (if (c.isLight) rgba(15, 23, 42, .10f) else rgba(255, 255, 255, .10f)), shape)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) { FText(text, 13.2f, weight = FontWeight.Bold, align = TextAlign.Center, maxLines = 1) }
}

// ───────────────────────── transfer ─────────────────────────

@Composable
fun TransferSheet(controller: AppController, onClose: () -> Unit) {
    val data by controller.data.collectAsState()
    val fin = remember(data) { Finance(data, controller.zone, System.currentTimeMillis()) }
    val ab = remember(data) { fin.accountBalances() }
    val options = remember(data) {
        listOf("" to "👛 بدون حساب — ${Fa.money(ab.free)}") + data.accounts.map { it.id to "${it.icon} ${it.name} — ${Fa.money(ab.map[it.id] ?: 0.0)}" }
    }
    val firstFunded = data.accounts.firstOrNull { (ab.map[it.id] ?: 0.0) > 0 }
    var from by rememberSaveable { mutableStateOf(firstFunded?.id ?: "") }
    var to by rememberSaveable { mutableStateOf((listOf("") + data.accounts.map { it.id }).firstOrNull { it != (firstFunded?.id ?: "") } ?: "") }
    var amount by rememberSaveable { mutableStateOf("") }
    var pick by remember { mutableStateOf(0) }
    var alert by remember { mutableStateOf<String?>(null) }

    SheetOverlay("انتقال بین حساب‌ها", "موجودی کل تغییری نمی‌کنه", onClose) {
        Labeled("از") { SelectBox(options.firstOrNull { it.first == from }?.second ?: "") { pick = 1 } }
        Labeled("به") { SelectBox(options.firstOrNull { it.first == to }?.second ?: "") { pick = 2 } }
        Labeled("مبلغ (تومان)") { AmountField(amount, { amount = it }) }
        GradientButton("ثبت انتقال") {
            val r = controller.mutate { saveTransfer(from, to, amount) }
            if (r is Act.Invalid) alert = r.message else onClose()
        }
        if (pick == 1) PickerDialog("از", options, from, { from = it; pick = 0 }, { pick = 0 })
        if (pick == 2) PickerDialog("به", options, to, { to = it; pick = 0 }, { pick = 0 })
        alert?.let { MessageDialog(it, onConfirm = { alert = null }, onDismiss = { alert = null }) }
    }
}

// ───────────────────────── goal ─────────────────────────

@Composable
fun GoalSheet(controller: AppController, onClose: () -> Unit) {
    val today = remember { controller.transactions.todayIso() }
    var title by rememberSaveable { mutableStateOf("") }
    var target by rememberSaveable { mutableStateOf("") }
    var deadline by rememberSaveable { mutableStateOf("") }
    var pickDate by remember { mutableStateOf(false) }
    var alert by remember { mutableStateOf<String?>(null) }

    SheetOverlay("هدف مالی جدید", "مثل خرید ماشین، سفر، لپ‌تاپ", onClose) {
        Labeled("عنوان هدف") { TextInput(title, { title = it }, "خرید ماشین", horizontalPad = 16.dp) }
        Labeled("مبلغ هدف (تومان)") { AmountField(target, { target = it }) }
        Labeled("تاریخ هدف (اختیاری)") { DateFieldButton(if (deadline.isNotEmpty()) Jd.label(deadline) else "انتخاب تاریخ", deadline.isNotEmpty()) { pickDate = true } }
        GradientButton("افزودن هدف") {
            val r = controller.mutate { addGoal(title, target, deadline) }
            if (r is Act.Invalid) alert = r.message else onClose()
        }
        if (pickDate) JalaliPickerDialog("تاریخ هدف", deadline, null, null, today, true, 10,
            onPick = { deadline = it; pickDate = false }, onClear = { deadline = ""; pickDate = false }, onDismiss = { pickDate = false })
        alert?.let { MessageDialog(it, onConfirm = { alert = null }, onDismiss = { alert = null }) }
    }
}

// ───────────────────────── loan (add + edit) ─────────────────────────

@Composable
fun LoanSheet(controller: AppController, editingId: String?, onClose: () -> Unit) {
    val data by controller.data.collectAsState()
    val loan = data.loans.firstOrNull { it.id == editingId }
    fun n(d: Double) = if (d == Math.floor(d)) d.toLong().toString() else d.toString()
    var title by rememberSaveable { mutableStateOf(loan?.title ?: "") }
    var inst by rememberSaveable { mutableStateOf(loan?.installmentAmount?.let { n(it) } ?: "") }
    var total by rememberSaveable { mutableStateOf(loan?.totalInstallments?.let { n(it) } ?: "") }
    var paid by rememberSaveable { mutableStateOf(loan?.paidInstallments?.let { n(it) } ?: "") }
    var due by rememberSaveable { mutableStateOf(loan?.dueDay?.takeIf { it > 0 }?.toString() ?: "") }
    // installments whose amount differs from the regular one, kept as "n:amount;n:amount" so it survives rotation
    var specialsRaw by rememberSaveable { mutableStateOf(loan?.specialInstallments?.joinToString(";") { "${it.n}:${it.amount}" } ?: "") }
    var spN by rememberSaveable { mutableStateOf("") }
    var spAmount by rememberSaveable { mutableStateOf("") }
    var alert by remember { mutableStateOf<String?>(null) }
    val isEdit = loan != null
    val specials = specialsRaw.split(";").filter { it.contains(":") }
        .mapNotNull { e -> val p = e.split(":"); val a = p[0].toIntOrNull(); val b = p[1].toLongOrNull(); if (a != null && b != null) SpecialInstallment(a, b) else null }
        .sortedBy { it.n }

    SheetOverlay(if (isEdit) "ویرایش وام" else "وام جدید", if (isEdit) "مبلغ، تعداد و موعد اقساط رو اصلاح کن" else "پیگیری بازپرداخت وام یا قسط", onClose) {
        Labeled("نام وام") { TextInput(title, { title = it }, "مثلا بانک ملت", horizontalPad = 16.dp) }
        Labeled("مبلغ هر قسط (تومان)") { AmountField(inst, { inst = it }) }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.weight(1f)) { Labeled("تعداد اقساط کل") { DigitsField(total, { total = it }, "۰") } }
            Column(Modifier.weight(1f)) { Labeled("قسط‌های پرداخت‌شده (اختیاری)") { DigitsField(paid, { paid = it }, "۰") } }
        }
        SpecialInstallmentsEditor(
            specials, spN, { spN = it }, spAmount, { spAmount = it },
            onDelete = { n -> specialsRaw = specials.filter { it.n != n }.joinToString(";") { "${it.n}:${it.amount}" } },
            onAdd = {
                val totalN = Fa.normalizeDigits(total).toIntOrNull() ?: 0
                val n = Fa.normalizeDigits(spN).toIntOrNull()
                val amount = Fa.parseMoney(spAmount)
                if (totalN < 1) alert = "اول تعداد کل اقساط رو وارد کن."
                else if (n == null || n < 1 || n > totalN) alert = "شماره‌ی قسط باید بین ۱ و ${Fa.digits(totalN)} باشه."
                else if (amount <= 0L) alert = "مبلغ قسط باید یه عدد صحیح و بزرگ‌تر از صفر باشه."
                else if (specials.any { it.n == n }) alert = "برای این شماره قسط قبلاً مبلغ ثبت شده. اول حذفش کن."
                else {
                    specialsRaw = (specials + SpecialInstallment(n, amount)).joinToString(";") { "${it.n}:${it.amount}" }
                    spN = ""; spAmount = ""
                }
            }
        )
        Labeled("موعد پرداخت (روز ماه)") { DigitsField(due, { due = it }, "مثلا ۲۴") }
        GradientButton(if (isEdit) "ذخیره تغییرات" else "افزودن وام") {
            val f = LoanForm(title, Fa.parseMoney(inst), total, paid, due, specials)
            val r = if (isEdit) controller.mutate { saveLoanEdit(editingId!!, f) } else controller.mutate { addLoan(f) }
            if (r is Act.Invalid) alert = r.message else onClose()
        }
        alert?.let { MessageDialog(it, onConfirm = { alert = null }, onDismiss = { alert = null }) }
    }
}

/** `.special-inst` — the optional list of installments with a different amount (e.g. bank fees) + the add row */
@Composable
private fun SpecialInstallmentsEditor(
    specials: List<SpecialInstallment>,
    n: String, onN: (String) -> Unit, amount: String, onAmount: (String) -> Unit,
    onDelete: (Int) -> Unit, onAdd: () -> Unit
) {
    val c = Finora.colors
    Labeled("قسط‌های متفاوت (مثلاً کارمزد) — اختیاری") {
        Column(Modifier.fillMaxWidth()) {
            if (specials.isNotEmpty()) {
                Column(Modifier.padding(bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (x in specials) {
                        val shape = RoundedCornerShape(10.dp)
                        Row(
                            Modifier.fillMaxWidth().clip(shape)
                                .background(if (c.isLight) rgba(15, 23, 42, .05f) else rgba(255, 255, 255, .06f))
                                .border(1.dp, if (c.isLight) rgba(15, 23, 42, .08f) else rgba(255, 255, 255, .08f), shape)
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically
                        ) {
                            androidx.compose.foundation.text.BasicText(
                                buildAnnotatedString {
                                    append("قسط ${Fa.digits(x.n)} — ")
                                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(Fa.money(x.amount)) }
                                },
                                Modifier.weight(1f),
                                style = androidx.compose.ui.text.TextStyle(
                                    color = c.text, fontSize = androidx.compose.ui.unit.TextUnit(13.44f, androidx.compose.ui.unit.TextUnitType.Sp),
                                    fontFamily = com.finora.app.ui.theme.Vazir
                                )
                            )
                            Box(
                                Modifier.size(28.dp).clip(RoundedCornerShape(9.dp)).background(rgba(255, 92, 122, .14f))
                                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onDelete(x.n) },
                                contentAlignment = Alignment.Center
                            ) { FaIcon(FaGlyph.XMARK, 12.8f, color = Color(0xFFFF5C7A)) }
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    TextInput(
                        Fa.digits(n), { onN(Fa.normalizeDigits(it).filter { ch -> ch in '0'..'9' }.take(3)) }, "شماره قسط", ltr = true,
                        keyboardType = KeyboardType.Number, minHeight = 51.dp, fontSize = 14.4f, horizontalPad = 12.dp
                    )
                }
                Box(Modifier.weight(1.4f)) {
                    TextInput(
                        amount, { onAmount(AmountInput.digitsOnly(it)) }, "مبلغ (تومان)", ltr = true, keyboardType = KeyboardType.Number,
                        transformation = AmountTransformation(), minHeight = 51.dp, fontSize = 14.4f, horizontalPad = 12.dp
                    )
                }
                val btnShape = RoundedCornerShape(12.dp)
                Box(
                    Modifier.height(51.dp).clip(btnShape)
                        .background(if (c.isLight) rgba(15, 23, 42, .06f) else rgba(255, 255, 255, .10f))
                        .border(1.dp, if (c.isLight) rgba(15, 23, 42, .12f) else rgba(255, 255, 255, .14f), btnShape)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onAdd)
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center
                ) { FText("افزودن", 13.6f, weight = FontWeight.Bold, maxLines = 1, softWrap = false) }
            }
        }
    }
}

@Composable
private fun DigitsField(value: String, onChange: (String) -> Unit, placeholder: String) {
    TextInput(
        Fa.digits(value), { onChange(Fa.normalizeDigits(it).filter { ch -> ch in '0'..'9' }.take(3)) }, placeholder, ltr = true,
        keyboardType = KeyboardType.Number, horizontalPad = 16.dp
    )
}
