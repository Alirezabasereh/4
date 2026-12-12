package com.finora.app.ui.profile

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.finora.app.core.AppController
import com.finora.app.data.ArchiveEntry
import com.finora.app.ui.budget.SectionHead
import com.finora.app.ui.common.FText
import com.finora.app.ui.common.FaGlyph
import com.finora.app.ui.common.FaIcon
import com.finora.app.ui.common.GlassCard
import com.finora.app.ui.common.ProfileAvatar
import com.finora.app.ui.common.boxShadow
import com.finora.app.ui.common.cssLinearGradient
import com.finora.app.ui.sheets.DialogHost
import com.finora.app.ui.sheets.FieldLabel
import com.finora.app.ui.sheets.FooterButton
import com.finora.app.ui.sheets.MessageDialog
import com.finora.app.ui.sheets.TextInput
import com.finora.app.ui.theme.Finora
import com.finora.app.ui.theme.rgba
import com.finora.app.util.Fa
import com.finora.app.util.Jalali
import kotlinx.coroutines.delay

private enum class Pending { NONE, LOGOUT, IMPORT, RESET }

/**
 * «پروفایل کاربر» — identity (avatar + name), monthly archive, backup, account.
 * On phones the web stacks the four cards in exactly this order.
 */
@Composable
fun ProfileScreen(controller: AppController, onViewMonth: (String?) -> Unit) {
    val c = Finora.colors
    val ctx = LocalContext.current
    val data by controller.data.collectAsState()
    val user by controller.user.collectAsState()
    val viewing by controller.viewingMonthKey.collectAsState()
    val profile = data.profile

    var pending by remember { mutableStateOf(Pending.NONE) }
    var importText by remember { mutableStateOf<String?>(null) }

    // ── system pickers ──
    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            val url = ProfileMedia.compressAvatar(ctx.contentResolver, uri)
            if (url != null) controller.setUploadedAvatar(url)
            else Toast.makeText(ctx, "این عکس قابل استفاده نبود. لطفا عکس دیگری انتخاب کنید.", Toast.LENGTH_LONG).show()
        }
    }
    val saveBackup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            val ok = ProfileMedia.writeText(ctx.contentResolver, uri, controller.exportBackupJson())
            Toast.makeText(ctx, if (ok) "پشتیبان ذخیره شد." else "ذخیره‌ی فایل انجام نشد.", Toast.LENGTH_SHORT).show()
        }
    }
    val openBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val text = ProfileMedia.readText(ctx.contentResolver, uri)
            if (text == null) Toast.makeText(ctx, "خطا: فایل خوانده نشد.", Toast.LENGTH_LONG).show()
            else { importText = text; pending = Pending.IMPORT }
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val narrow = maxWidth.value <= 416f
        val tiny = maxWidth.value <= 340f
        val cardPad = if (narrow) 17.dp else 19.dp   // 16/18 + 1px border

        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(start = 14.dp, top = 18.dp, end = 14.dp, bottom = 106.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // ── page head ──
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    FText("پروفایل کاربر", 14.4f, Modifier.padding(bottom = 6.dp), FontWeight.Bold, c.text)
                    FText("ویرایش اطلاعات و تنظیمات برنامه", 14.4f, color = c.muted, lineHeight = 25f)
                }
                RoundIconButton(if (c.isLight) FaGlyph.SUN else FaGlyph.MOON) { controller.setThemeMode(if (c.isLight) "dark" else "light") }
            }

            // ── اطلاعات کاربری ──
            GlassCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(cardPad)) {
                    SectionHead("اطلاعات کاربری", "نام و عکس نمایشی شما در برنامه", null) {}
                    Column(verticalArrangement = Arrangement.spacedBy(if (narrow) 16.dp else 18.dp)) {
                        val avatarBlock: @Composable () -> Unit = {
                            Box(Modifier.size(92.dp)) {
                                ProfileAvatar(
                                    profile, 92.dp, 26.dp,
                                    if (c.isLight) Modifier.boxShadow(rgba(15, 23, 42, .18f), offsetY = 8.dp, blur = 22.dp, spread = (-8).dp, radius = 26.dp)
                                    else Modifier.boxShadow(rgba(0, 0, 0, .28f), offsetY = 18.dp, blur = 50.dp, radius = 26.dp)
                                )
                                // camera: left:-6px; bottom:-6px (physical left → End in RTL)
                                Box(
                                    Modifier
                                        .align(Alignment.BottomEnd)
                                        .offset(x = (-6).dp, y = 6.dp)
                                        .size(34.dp)
                                        .boxShadow(
                                            if (c.isLight) rgba(90, 73, 242, .40f) else rgba(106, 92, 255, .60f),
                                            offsetY = 8.dp, blur = 18.dp, spread = (-8).dp, radius = 12.dp
                                        )
                                        .then(if (c.isLight) Modifier.border(1.dp, Color.White, RoundedCornerShape(12.dp)) else Modifier)
                                        .clip(RoundedCornerShape(12.dp))
                                        .drawBehind { drawRect(cssLinearGradient(135f, size.width, size.height, 0f to c.accent1, 1f to c.accent3)) }
                                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { pickImage.launch("image/*") },
                                    contentAlignment = Alignment.Center
                                ) { FaIcon(FaGlyph.CAMERA, 13.12f, color = Color.White) }
                            }
                        }
                        if (narrow) {
                            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                avatarBlock()
                                EmailChip(user?.email ?: "در حال بارگذاری...", center = true)
                            }
                        } else {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                avatarBlock()
                                Box(Modifier.weight(1f)) { EmailChip(user?.email ?: "در حال بارگذاری...", center = false) }
                            }
                        }

                        // name field
                        var name by remember(profile.name) { mutableStateOf(profile.name) }
                        var justSaved by remember { mutableStateOf(false) }
                        LaunchedEffect(justSaved) { if (justSaved) { delay(3000); justSaved = false } }
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            FieldLabel("نام کاربر", bottom = 0.dp)
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                TextInput(name, { name = it.take(30) }, "کاربر", Modifier.weight(1f))
                                PfButton(
                                    if (justSaved) "ذخیره شد" else "ذخیره نام", PfStyle.Primary,
                                    Modifier.height(57.dp), enabled = !justSaved, radius = 18.dp,
                                    hPad = if (narrow) 16.dp else 20.dp, fontSize = 14.08f
                                ) { controller.saveProfileName(name); justSaved = true }
                            }
                        }
                    }
                }
            }

            // ── آرشیو ماهانه ──
            GlassCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(cardPad)) {
                    SectionHead("آرشیو ماهانه", "مرور ماه‌های گذشته", null) {}
                    val keys = remember(data.archive) { data.archive.keys.sorted().reversed() }
                    if (keys.isEmpty()) {
                        FText("هنوز ماهی آرشیو نشده.", 14.4f, Modifier.fillMaxWidth().padding(vertical = 14.dp), color = c.muted, align = TextAlign.Center)
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            for (key in keys) ArchiveRow(key, data.archive.getValue(key), viewing == key) { onViewMonth(if (viewing == key) null else key) }
                        }
                    }
                }
            }

            // ── پشتیبان‌گیری ──
            GlassCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(cardPad)) {
                    SectionHead("پشتیبان‌گیری", "خروجی JSON و بازیابی دیتا", null) {}
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        PfRow(FaGlyph.DOWNLOAD, "دانلود پشتیبان", "ذخیره همه داده‌ها در یک فایل JSON", false, narrow, tiny) {
                            PfButton("دانلود", PfStyle.Primary, icon = if (narrow) null else FaGlyph.DOWNLOAD, narrow = narrow) {
                                val p = Jalali.parts(System.currentTimeMillis(), controller.zone)
                                saveBackup.launch("finora_backup_${p.y}_${"%02d".format(p.m)}_${"%02d".format(p.d)}.json")
                            }
                        }
                        PfRow(FaGlyph.UPLOAD, "بازیابی اطلاعات", "بارگذاری فایل پشتیبان قبلی", false, narrow, tiny) {
                            PfButton("انتخاب فایل", PfStyle.Soft, icon = if (narrow) null else FaGlyph.FOLDER_OPEN, narrow = narrow) { openBackup.launch(arrayOf("*/*")) }
                        }
                    }
                }
            }

            // ── حساب و داده‌ها ──
            GlassCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(cardPad)) {
                    SectionHead("حساب و داده‌ها", "خروج از حساب و پاک‌سازی اطلاعات", null) {}
                    var pwOpen by remember { mutableStateOf(false) }
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        PfRow(FaGlyph.KEY, "تغییر رمز عبور", "رمز ورود به حساب را عوض کن", false, narrow, tiny) {
                            PfButton("تغییر", PfStyle.Soft, narrow = narrow) { pwOpen = !pwOpen }
                        }
                        if (pwOpen) PasswordForm(controller) { pwOpen = false }
                        PfRow(FaGlyph.RIGHT_FROM_BRACKET, "خروج از حساب", "از این حساب کاربری خارج میشی", false, narrow, tiny) {
                            PfButton("خروج", PfStyle.Soft, narrow = narrow) { pending = Pending.LOGOUT }
                        }
                        PfRow(FaGlyph.ROTATE_LEFT, "شروع از نو", "حذف داده‌ها و ریست کامل", true, narrow, tiny) {
                            PfButton("ریست", PfStyle.Danger, narrow = narrow) { pending = Pending.RESET }
                        }
                    }
                }
            }
        }
    }

    // ── dialogs ──
    when (pending) {
        Pending.LOGOUT -> MessageDialog("از حساب کاربری خارج می‌شوید؟", "خروج", "انصراف", onConfirm = { pending = Pending.NONE; controller.logout() }, onDismiss = { pending = Pending.NONE })
        Pending.IMPORT -> MessageDialog(
            "دیتای فعلی با فایل پشتیبان جایگزین میشه. ادامه میدی؟", "ادامه", "انصراف",
            onConfirm = {
                val err = importText?.let { controller.importBackup(it) }
                pending = Pending.NONE; importText = null
                Toast.makeText(ctx, err ?: "پشتیبان با موفقیت بازیابی شد.", Toast.LENGTH_LONG).show()
            },
            onDismiss = { pending = Pending.NONE; importText = null }
        )
        Pending.RESET -> ResetDialog(onConfirm = { pending = Pending.NONE; controller.resetAllData(); onViewMonth(null) }, onDismiss = { pending = Pending.NONE })
        Pending.NONE -> {}
    }
}

// ───────────────────────── pieces ─────────────────────────

@Composable
private fun RoundIconButton(glyph: String, onClick: () -> Unit) {
    val c = Finora.colors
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
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) { FaIcon(glyph, 16f, color = c.text) }
}

@Composable
private fun EmailChip(email: String, center: Boolean) {
    val c = Finora.colors
    val shape = RoundedCornerShape(14.dp)
    Row(
        Modifier
            .then(if (center) Modifier.fillMaxWidth() else Modifier)
            .background(if (c.isLight) c.surface else rgba(255, 255, 255, .05f), shape)
            .border(1.dp, if (c.isLight) rgba(15, 23, 42, .10f) else c.border, shape)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        horizontalArrangement = if (center) Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally) else Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FaIcon(FaGlyph.CIRCLE_USER, 15.2f, color = c.accent2)
        FText(email, 13.12f, color = c.muted, align = TextAlign.Center)
    }
}

private enum class PfStyle { Primary, Soft, Danger }

@Composable
private fun PfButton(
    text: String, style: PfStyle, modifier: Modifier = Modifier, enabled: Boolean = true, radius: Dp = 999.dp,
    hPad: Dp? = null, fontSize: Float? = null, icon: String? = null, narrow: Boolean = true, onClick: () -> Unit
) {
    val c = Finora.colors
    val shape = RoundedCornerShape(radius)
    val fs = fontSize ?: if (narrow) 12.48f else 12.8f
    val fill: Modifier = when (style) {
        PfStyle.Primary -> Modifier
            .boxShadow(if (c.isLight) rgba(90, 73, 242, .40f) else rgba(106, 92, 255, .55f), offsetY = 8.dp, blur = 18.dp, spread = (-8).dp, radius = 18.dp)
            .clip(shape)
            .drawBehind { drawRect(cssLinearGradient(135f, size.width, size.height, 0f to c.accent1, 1f to c.accent3)) }
        PfStyle.Soft -> Modifier.clip(shape)
            .background(if (c.isLight) rgba(90, 73, 242, .10f) else rgba(106, 92, 255, .14f))
            .border(1.dp, if (c.isLight) rgba(90, 73, 242, .24f) else rgba(106, 92, 255, .26f), shape)
        PfStyle.Danger -> Modifier.clip(shape)
            .background(if (c.isLight) rgba(217, 45, 82, .09f) else rgba(255, 93, 125, .12f))
            .border(1.dp, if (c.isLight) rgba(217, 45, 82, .22f) else rgba(255, 93, 125, .24f), shape)
    }
    Row(
        modifier
            .alpha(if (enabled) 1f else .65f)
            .then(fill)
            .clickable(enabled = enabled, interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .padding(horizontal = hPad ?: (if (narrow) 13.dp else 16.dp), vertical = if (hPad != null) 0.dp else (if (narrow) 9.dp else 10.dp)),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) FaIcon(icon, fs, color = if (style == PfStyle.Primary) Color.White else if (style == PfStyle.Danger) c.bad else c.text)
        FText(
            text, fs, weight = FontWeight.Bold,
            color = when (style) { PfStyle.Primary -> Color.White; PfStyle.Danger -> if (c.isLight) c.bad else Color(0xFFFF5D7D); else -> c.text },
            maxLines = 1, softWrap = false
        )
    }
}

@Composable
private fun PfRow(glyph: String, title: String, sub: String, danger: Boolean, narrow: Boolean, tiny: Boolean, trailing: @Composable () -> Unit) {
    val c = Finora.colors
    val shape = RoundedCornerShape(20.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (c.isLight) c.surface else rgba(255, 255, 255, .05f), shape)
            .border(1.dp, if (c.isLight) rgba(15, 23, 42, .10f) else c.border, shape)
            .padding(horizontal = if (narrow) 12.dp else 14.dp, vertical = if (narrow) 10.dp else 12.dp),
        horizontalArrangement = Arrangement.spacedBy(if (narrow) 10.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (!tiny) {
            val s = if (narrow) 38.dp else 44.dp
            val r = if (narrow) 12.dp else 14.dp
            val bg = when {
                danger -> if (c.isLight) rgba(217, 45, 82, .10f) else rgba(255, 93, 125, .12f)
                c.isLight -> rgba(90, 73, 242, .10f)
                else -> rgba(255, 255, 255, .08f)
            }
            Box(Modifier.size(s).clip(RoundedCornerShape(r)).background(bg), contentAlignment = Alignment.Center) {
                FaIcon(glyph, if (narrow) 13.6f else 15.2f, color = if (danger) c.bad else if (c.isLight) c.accent1 else c.accent2)
            }
        }
        Column(Modifier.weight(1f)) {
            FText(title, if (narrow) 14.4f else 15.2f, Modifier.padding(bottom = 2.dp), FontWeight.Bold)
            FText(sub, if (narrow) 12.16f else 12.8f, color = c.muted, lineHeight = (if (narrow) 12.16f else 12.8f) * 1.55f)
        }
        trailing()
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun ArchiveRow(key: String, entry: ArchiveEntry, viewing: Boolean, onToggle: () -> Unit) {
    val c = Finora.colors
    val shape = RoundedCornerShape(18.dp)
    val txs = entry.transactions
    val expenses = txs.filter { it.type == "expense" }.sumOf { it.amount }
    val incomes = txs.filter { it.type == "income" }.sumOf { it.amount }
    val label = "${Jalali.monthNames[entry.jm - 1]} ${Fa.digits(entry.jy)}"
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .then(
                if (viewing) Modifier.drawBehind {
                    if (c.isLight) drawRect(rgba(90, 73, 242, .10f))
                    else drawRect(cssLinearGradient(135f, size.width, size.height, 0f to rgba(106, 92, 255, .12f), 1f to rgba(0, 210, 255, .05f)))
                } else Modifier.background(if (c.isLight) c.surface else rgba(255, 255, 255, .05f))
            )
            .border(
                1.dp,
                if (viewing) (if (c.isLight) rgba(90, 73, 242, .32f) else rgba(106, 92, 255, .45f)) else (if (c.isLight) rgba(15, 23, 42, .10f) else rgba(255, 255, 255, .07f)),
                shape
            )
            .padding(horizontal = 15.dp, vertical = 13.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Row(Modifier.padding(bottom = 5.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                FaIcon(FaGlyph.CALENDAR, 13.12f, color = c.accent2, regular = true)
                FText(label, 15.04f, weight = FontWeight.Bold)
            }
            // .archive-month-stats { display:flex; flex-wrap:wrap; gap:8px } — wraps onto a second line when narrow
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FText("درآمد: ${Fa.compact(incomes.toDouble())}", 12.32f, color = c.good, maxLines = 1, softWrap = false)
                FText("هزینه: ${Fa.compact(expenses.toDouble())}", 12.32f, color = c.bad, maxLines = 1, softWrap = false)
                FText("${Fa.digits(txs.size)} تراکنش", 12.32f, color = c.muted, maxLines = 1, softWrap = false)
            }
        }
        val btnShape = RoundedCornerShape(14.dp)
        Row(
            Modifier
                .then(if (viewing) Modifier.boxShadow(rgba(106, 92, 255, .28f), offsetY = 6.dp, blur = 18.dp, radius = 14.dp) else Modifier)
                .clip(btnShape)
                .then(
                    if (viewing) Modifier.drawBehind { drawRect(cssLinearGradient(135f, size.width, size.height, 0f to c.accent1, 1f to c.accent2)) }
                    else Modifier
                        .background(if (c.isLight) rgba(90, 73, 242, .10f) else rgba(106, 92, 255, .14f))
                        .border(1.dp, if (c.isLight) rgba(90, 73, 242, .24f) else rgba(106, 92, 255, .26f), btnShape)
                )
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onToggle)
                .padding(horizontal = 13.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FaIcon(FaGlyph.EYE, 12.64f, color = if (viewing) Color.White else c.text, regular = !viewing)
            FText(if (viewing) "در حال مشاهده" else "مشاهده", 12.64f, weight = FontWeight.SemiBold, color = if (viewing) Color.White else c.text, maxLines = 1, softWrap = false)
        }
    }
}

@Composable
private fun PasswordForm(controller: AppController, onClose: () -> Unit) {
    val c = Finora.colors
    val ctx = LocalContext.current
    var cur by remember { mutableStateOf("") }
    var next by remember { mutableStateOf("") }
    var next2 by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    val shape = RoundedCornerShape(20.dp)
    fun submit() {
        if (busy) return
        busy = true
        msg = true to "در حال بررسی..."
        controller.changePassword(cur, next, next2) { ok, text ->
            busy = false
            if (ok) { Toast.makeText(ctx, text, Toast.LENGTH_SHORT).show(); onClose() } else msg = false to text
        }
    }
    Column(
        Modifier
            .fillMaxWidth()
            .background(if (c.isLight) c.surface else rgba(255, 255, 255, .05f), shape)
            .border(1.dp, if (c.isLight) rgba(15, 23, 42, .10f) else c.border, shape)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FieldLabel("رمز فعلی", bottom = 0.dp)
        TextInput(cur, { cur = it }, "", ltr = true, keyboardType = KeyboardType.Password, transformation = PasswordVisualTransformation())
        FieldLabel("رمز جدید (حداقل ۶ کاراکتر)", bottom = 0.dp)
        TextInput(next, { next = it }, "", ltr = true, keyboardType = KeyboardType.Password, transformation = PasswordVisualTransformation())
        FieldLabel("تکرار رمز جدید", bottom = 0.dp)
        TextInput(next2, { next2 = it }, "", ltr = true, keyboardType = KeyboardType.Password, transformation = PasswordVisualTransformation(), onAction = { submit() })
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)) {
            PfButton("انصراف", PfStyle.Soft) { onClose() }
            PfButton("ذخیره رمز", PfStyle.Primary, enabled = !busy) { submit() }
        }
        msg?.let { (ok, text) -> FText(text, 13.12f, color = if (ok) c.good else c.bad, lineHeight = 13.12f * 1.7f) }
    }
}

@Composable
private fun ResetDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val c = Finora.colors
    DialogHost(onDismiss) {
        Column(Modifier.fillMaxWidth().padding(vertical = 5.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.size(58.dp).clip(RoundedCornerShape(18.dp)).background(rgba(255, 93, 125, .14f)),
                contentAlignment = Alignment.Center
            ) { FaIcon(FaGlyph.TRIANGLE_EXCLAMATION, 17.6f, color = if (c.isLight) c.bad else Color(0xFFFF5D7D)) }
            FText("ریست کامل دیتا", 18.4f, Modifier.padding(top = 14.dp, bottom = 10.dp), FontWeight.Bold, align = TextAlign.Center)
            FText(
                "همه تراکنش‌ها، بودجه‌ها، دسته‌بندی‌های اضافه‌شده، هدف‌ها، نام، عکس و موجودی اولیه پاک میشن. ادامه میدی؟",
                15.2f, Modifier.padding(bottom = 18.dp), color = c.muted, align = TextAlign.Center, lineHeight = 15.2f * 1.9f
            )
            Row(Modifier.fillMaxWidth().height(50.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FooterButton("لغو", Modifier.weight(1f).height(50.dp), onClick = onDismiss)
                val shape = RoundedCornerShape(18.dp)
                Box(
                    Modifier
                        .weight(1f).height(50.dp)
                        .clip(shape)
                        .drawBehind { drawRect(cssLinearGradient(135f, size.width, size.height, 0f to Color(0xFFFF5D7D), 1f to Color(0xFFFF8A65))) }
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onConfirm),
                    contentAlignment = Alignment.Center
                ) { FText("حذف و ریست", 16f, weight = FontWeight.Bold, color = Color.White, maxLines = 1, softWrap = false) }
            }
        }
    }
}
