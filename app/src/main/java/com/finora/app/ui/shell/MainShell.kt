package com.finora.app.ui.shell

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.finora.app.core.AppController
import com.finora.app.ui.common.FText
import com.finora.app.ui.common.FaGlyph
import com.finora.app.ui.common.FaIcon
import com.finora.app.ui.common.appBackdrop
import com.finora.app.ui.home.HomeScreen
import com.finora.app.ui.sheets.AccountSheet
import com.finora.app.ui.sheets.CategorySheet
import com.finora.app.ui.sheets.FilterSheet
import com.finora.app.ui.sheets.GoalSheet
import com.finora.app.ui.sheets.LoanSheet
import com.finora.app.ui.sheets.MessageDialog
import com.finora.app.ui.sheets.TransferSheet
import com.finora.app.ui.sheets.TransactionSheet
import com.finora.app.ui.theme.Finora

/**
 * Signed-in shell: app background, the active page and the floating bottom navigation.
 * Home is real since stage 2; the other pages are filled in by the next stages.
 */
@Composable
fun MainShell(controller: AppController) {
    val c = Finora.colors
    // a NavPage name, or "PROFILE" (the profile page is reached from the avatar buttons, not from the bottom bar)
    var pageName by rememberSaveable { mutableStateOf(NavPage.HOME.name) }
    var backPage by rememberSaveable { mutableStateOf(NavPage.HOME.name) }
    val page: NavPage? = NavPage.values().firstOrNull { it.name == pageName }
    val openProfile = { if (pageName != "PROFILE") backPage = pageName; pageName = "PROFILE" }
    androidx.activity.compose.BackHandler(enabled = pageName == "PROFILE") { pageName = backPage }
    // which modal is open: "" | "add" | "edit:<id>" | "filter"
    var sheet by rememberSaveable { mutableStateOf("") }
    val data by controller.data.collectAsState()
    var confirm by remember { mutableStateOf<Confirm?>(null) }
    // tapping the already-active tab bumps this → that page scrolls smoothly back to its top
    var topTick by remember { mutableStateOf(0) }
    // a section of the analytics page to scroll to after switching to it: "", "pace" or "health"
    var analyticsTarget by remember { mutableStateOf("") }
    var sheetPreset by remember { mutableStateOf<String?>(null) }
    // a tap on a home-screen widget: jump to the page / open the add sheet it points at
    val widgetTarget by controller.pendingTarget.collectAsState()
    LaunchedEffect(widgetTarget) {
        val t = widgetTarget ?: return@LaunchedEffect
        when (t) {
            "home" -> pageName = NavPage.HOME.name
            "analytics" -> pageName = NavPage.ANALYTICS.name
            "analytics:pace" -> { analyticsTarget = "pace"; pageName = NavPage.ANALYTICS.name }
            "analytics:health" -> { analyticsTarget = "health"; pageName = NavPage.ANALYTICS.name }
            "budget" -> pageName = NavPage.BUDGET.name
            "ai" -> pageName = NavPage.AI.name
            "profile" -> { if (pageName != "PROFILE") backPage = pageName; pageName = "PROFILE" }
            "add_expense", "add" -> { sheetPreset = "expense"; sheet = "add" }
            "add_income" -> { sheetPreset = "income"; sheet = "add" }
        }
        controller.openTarget(null)
    }

    Box(Modifier.fillMaxSize().appBackdrop(c.isLight)) {
        when (page) {
            null -> com.finora.app.ui.profile.ProfileScreen(
                controller,
                onViewMonth = { key ->
                    controller.setViewingMonth(key)
                    if (key != null) pageName = NavPage.HOME.name
                }
            )
            NavPage.HOME, NavPage.ADD -> HomeScreen(
                controller = controller,
                onOpenFilter = { sheet = "filter" },
                onEditTransaction = { t -> sheet = "edit:" + t.id },
                onDeleteTransaction = { t -> controller.deleteTransaction(t.id) },
                onAddAccount = {},
                onOpenProfile = openProfile,
                onFullReport = { pageName = NavPage.ANALYTICS.name },
                onGoPace = { analyticsTarget = "pace"; pageName = NavPage.ANALYTICS.name },
                onGoHealth = { analyticsTarget = "health"; pageName = NavPage.ANALYTICS.name },
                scrollToTopTick = topTick
            )
            NavPage.ANALYTICS -> com.finora.app.ui.analytics.AnalyticsScreen(
                controller, onProfile = openProfile, scrollToTopTick = topTick,
                jumpTarget = analyticsTarget, onJumpDone = { analyticsTarget = "" }
            )
            NavPage.BUDGET -> com.finora.app.ui.budget.BudgetScreen(
                controller,
                scrollToTopTick = topTick,
                actions = com.finora.app.ui.budget.BudgetActions(
                    onProfile = openProfile,
                    onTransfer = { if (data.accounts.isEmpty()) confirm = Confirm("اول یک حساب بساز.", "باشه", null) {} else sheet = "transfer" },
                    onAddAccount = { sheet = "acc:new" },
                    onEditAccount = { id -> sheet = "acc:edit:" + id },
                    onDeleteAccount = { id ->
                        controller.budget.deleteAccountConfirmText(id)?.let { text ->
                            confirm = Confirm(text, "حذف", "انصراف") { controller.mutate { deleteAccount(id) } }
                        }
                    },
                    onDeleteTransfer = { id -> controller.mutate { deleteTransfer(id) } },
                    onAddCategory = { sheet = "cat:new" },
                    onEditCategory = { key -> sheet = "cat:edit:" + key },
                    onSaveBudget = { key, text -> controller.mutate { updateBudgetLimit(key, text) } },
                    onAddGoal = { sheet = "goal" },
                    onDeleteGoal = { id ->
                        val r = controller.mutate { deleteGoal(id) }
                        if (r is com.finora.app.finance.Act.Confirm) {
                            confirm = Confirm(r.message, "حذف", "انصراف") { controller.mutate { deleteGoal(id, true) } }
                        }
                    },
                    onContributeGoal = { id, amount, acc ->
                        val r = controller.mutate { addToGoal(id, amount, acc) }
                        if (r is com.finora.app.finance.Act.Invalid) { confirm = Confirm(r.message, "باشه", null) {}; false } else true
                    },
                    onWithdrawGoal = { id, amount ->
                        val r = controller.mutate { withdrawFromGoal(id, amount) }
                        if (r is com.finora.app.finance.Act.Invalid) { confirm = Confirm(r.message, "باشه", null) {}; false } else true
                    },
                    onSpendGoal = { id -> controller.mutate { spendGoal(id) } },
                    onAddLoan = { sheet = "loan:new" },
                    onEditLoan = { id -> sheet = "loan:edit:" + id },
                    onDeleteLoan = { id -> controller.mutate { loanAction("delete", id) } },
                    onPayLoan = { id ->
                        val r = controller.mutate { loanAction("pay", id) }
                        if (r is com.finora.app.finance.Act.Confirm) {
                            confirm = Confirm(r.message, "بله، ثبت کن", "انصراف") { controller.mutate { loanAction("pay", id, true) } }
                        }
                    },
                    onLoanCount = { id, delta -> controller.mutate { loanAction(if (delta > 0) "inc" else "dec", id) } }
                )
            )
            NavPage.AI -> com.finora.app.ui.ai.AiScreen(controller, onProfile = openProfile, scrollToTopTick = topTick)
        }

        BottomNav(
            current = page,
            onSelect = { selected ->
                if (selected == NavPage.ADD) sheet = "add"
                else if (selected == page) topTick += 1
                else pageName = selected.name
            },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(start = 8.dp, end = 8.dp, bottom = 14.dp)
        )

        if (sheet == "add") {
            TransactionSheet(controller, null, presetType = sheetPreset) { sheet = ""; sheetPreset = null }
        } else if (sheet.startsWith("edit:")) {
            val id = sheet.removePrefix("edit:")
            val t = data.transactions.firstOrNull { it.id == id }
            if (t != null) TransactionSheet(controller, t) { sheet = "" }
            else LaunchedEffect(sheet) { sheet = "" }
        } else if (sheet == "filter") {
            FilterSheet(controller) { sheet = "" }
        } else if (sheet == "transfer") {
            TransferSheet(controller) { sheet = "" }
        } else if (sheet == "acc:new") {
            AccountSheet(controller, null) { sheet = "" }
        } else if (sheet.startsWith("acc:edit:")) {
            AccountSheet(controller, sheet.removePrefix("acc:edit:")) { sheet = "" }
        } else if (sheet == "cat:new") {
            CategorySheet(controller, null) { sheet = "" }
        } else if (sheet.startsWith("cat:edit:")) {
            CategorySheet(controller, sheet.removePrefix("cat:edit:")) { sheet = "" }
        } else if (sheet == "goal") {
            GoalSheet(controller) { sheet = "" }
        } else if (sheet == "loan:new") {
            LoanSheet(controller, null) { sheet = "" }
        } else if (sheet.startsWith("loan:edit:")) {
            LoanSheet(controller, sheet.removePrefix("loan:edit:")) { sheet = "" }
        }
        confirm?.let { cf ->
            MessageDialog(
                cf.text, confirmText = cf.ok, cancelText = cf.cancel,
                onConfirm = { confirm = null; cf.action() }, onDismiss = { confirm = null }
            )
        }
        // «… از هدف‌ها کم شد، چون موجودی حساب برای رزرو کافی نبود.» (the web shows it with alert())
        val notice by controller.notice.collectAsState()
        notice?.let { text ->
            MessageDialog(text, onConfirm = { controller.clearNotice() }, onDismiss = { controller.clearNotice() })
        }
    }
}

private class Confirm(val text: String, val ok: String, val cancel: String?, val action: () -> Unit)

@Composable
private fun ComingSoon(title: String, glyph: String) {
    val c = Finora.colors
    Column(
        Modifier.fillMaxSize().statusBarsPadding().padding(bottom = 90.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        FaIcon(glyph, 40f, color = c.accent2)
        Spacer(Modifier.height(14.dp))
        FText(title, 20.8f, weight = FontWeight.ExtraBold, align = TextAlign.Center)
        FText("در مرحله‌های بعد ساخته می‌شود", 14.08f, Modifier.padding(top = 6.dp), color = c.muted, align = TextAlign.Center)
    }
}
