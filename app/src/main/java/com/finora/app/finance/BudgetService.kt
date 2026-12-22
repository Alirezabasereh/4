package com.finora.app.finance

import com.finora.app.data.Account
import com.finora.app.data.AccountTransfer
import com.finora.app.data.Category
import com.finora.app.data.DataParser
import com.finora.app.data.Goal
import com.finora.app.data.SpecialInstallment
import com.finora.app.data.Keys
import com.finora.app.data.KeyValueStore
import com.finora.app.data.Ledger
import com.finora.app.data.Transaction
import com.finora.app.util.Fa
import org.json.JSONArray
import org.json.JSONObject
import java.time.ZoneId
import kotlin.math.max
import kotlin.math.min

/** One-shot outcome of an action: done, rejected with the web app's alert text, or "ask the user first" (confirm). */
sealed class Act {
    object Ok : Act()
    data class Invalid(val message: String) : Act()
    data class Confirm(val message: String) : Act()
}

data class AccountForm(
    val editingId: String?, val name: String, val last4: String, val icon: String, val color: String,
    val loanDefault: Boolean, val opening: Long, val mode: String   // mode: "allocate" | "new"
)

data class LoanForm(
    val title: String, val installment: Long, val total: String, val paid: String, val due: String,
    /** installments whose amount differs from the regular one (optional) */
    val specials: List<SpecialInstallment> = emptyList()
)

/** Category / budget / goal / loan / account / transfer actions of the budget page, ported 1:1 from the web code. */
class BudgetService(
    private val store: KeyValueStore,
    private val ledger: Ledger,
    private val goals: GoalService,
    private val zone: ZoneId = ZoneId.systemDefault(),
    private val nowMillis: () -> Long = { System.currentTimeMillis() },
    private val onChange: (String) -> Unit = {}
) {
    private fun put(key: String, value: String) { store.set(key, value); onChange(key) }
    private fun finance(): Finance = Finance(DataParser.parse(store), zone, nowMillis())

    // ───────────── persistence of normalized lists ─────────────

    private fun catJson(c: Category) = JSONObject().put("key", c.key).put("name", c.name).put("emoji", c.emoji)
        .put("color", c.color).put("type", c.type).put("budgetLimit", c.budgetLimit).put("builtin", c.builtin)

    private fun persistCategories(list: List<Category>) {
        val a = JSONArray(); for (c in list) a.put(catJson(c)); put(Keys.CATEGORIES, a.toString())
    }

    private fun num(d: Double): Any = if (d == Math.floor(d) && !d.isInfinite()) d.toLong() else d

    private fun persistAccounts(list: List<Account>) {
        val a = JSONArray()
        for (x in list) a.put(JSONObject().put("id", x.id).put("name", x.name).put("icon", x.icon).put("color", x.color).put("last4", x.last4)
            .put("opening", num(x.opening)).put("loanDefault", x.loanDefault).put("createdAt", x.createdAt))
        put(Keys.ACCOUNTS, a.toString())
    }

    private fun persistTransfers(list: List<AccountTransfer>) {
        val a = JSONArray()
        for (t in list) a.put(JSONObject().put("id", t.id).put("from", t.from).put("to", t.to).put("amount", num(t.amount)).put("createdAt", t.createdAt))
        put(Keys.ACCOUNT_TRANSFERS, a.toString())
    }

    private fun fallbackKey(type: String, cats: List<Category>): String =
        (cats.firstOrNull { it.builtin && it.type == type } ?: cats.firstOrNull { it.type == type } ?: cats.firstOrNull { it.type == "expense" })?.key ?: "other"

    // ───────────── categories + budgets ─────────────

    fun saveCategory(editingKey: String?, nameRaw: String, emojiRaw: String, type: String, limitText: String, colorRaw: String): Act {
        val name = nameRaw.trim()
        val emoji = (emojiRaw.ifEmpty { "🏷️" }).trim().take(4).ifEmpty { "🏷️" }
        val t = if (type == "income") "income" else "expense"
        val limit = max(0L, Fa.parseMoney(limitText))
        val color = if (Regex("^#[0-9a-fA-F]{6}$").matches(colorRaw)) colorRaw else "#6a5cff"
        if (name.isEmpty()) return Act.Invalid("نام دسته رو وارد کن.")
        val cats = DataParser.parseCategories(store.get(Keys.CATEGORIES)).toMutableList()
        if (editingKey != null) {
            val idx = cats.indexOfFirst { it.key == editingKey }
            if (idx == -1 || cats[idx].builtin) return Act.Ok
            if (cats.any { it.key != editingKey && it.name.trim() == name }) return Act.Invalid("دسته‌ای با این نام از قبل وجود داره. نام دیگری انتخاب کن.")
            cats[idx] = cats[idx].copy(name = name, emoji = emoji, color = color, type = t, budgetLimit = limit)
            persistCategories(cats)
            return Act.Ok
        }
        val key = DataParser.slugKey(name, nowMillis())
        if (cats.any { it.key == key }) return Act.Invalid("این دسته از قبل وجود داره. نام دیگری انتخاب کن.")
        cats.add(Category(key, name, emoji, color, t, limit, false))
        persistCategories(cats)
        return Act.Ok
    }

    fun removeCategory(key: String) {
        val cats = DataParser.parseCategories(store.get(Keys.CATEGORIES))
        val cat = cats.firstOrNull { it.key == key } ?: return
        if (cat.builtin) return
        val fallback = fallbackKey(cat.type, cats)
        val live = ledger.liveTransactions().map { if (it.category == key) it.copy(category = fallback) else it }
        ledger.persistTransactions(live)
        persistCategories(cats.filter { it.key != key })
    }

    fun updateBudgetLimit(key: String, text: String) {
        val cats = DataParser.parseCategories(store.get(Keys.CATEGORIES)).toMutableList()
        val idx = cats.indexOfFirst { it.key == key }
        if (idx == -1) return
        cats[idx] = cats[idx].copy(budgetLimit = max(0L, Fa.parseMoney(text)))
        persistCategories(cats)
    }

    // ───────────── goals ─────────────

    fun addGoal(titleRaw: String, targetText: String, deadlineIso: String): Act {
        val title = titleRaw.trim()
        val target = max(0L, Fa.parseMoney(targetText))
        if (title.isEmpty() || target == 0L) return Act.Invalid("عنوان و مبلغ هدف رو وارد کن.")
        val list = DataParser.parseGoals(store.get(Keys.GOALS)).toMutableList()
        val colors = listOf("#6a5cff", "#00d2ff", "#ff3cac", "#18e6a6")
        list.add(0, Goal(DataParser.newId(), title, target, deadlineIso, nowMillis(), colors[list.size % 4]))
        goals.persist(list)
        return Act.Ok
    }

    /** «اضافه کن»: reserves [amount] inside account [accId] ("" = no account); needs that account's «قابل خرج». */
    fun addToGoal(goalId: String, amount: Long, accId: String): Act = goals.addTo(goalId, amount, accId)

    fun withdrawFromGoal(goalId: String, amount: Long): Act = goals.withdraw(goalId, amount)

    /** «ثبت تراکنش هدف» — registers directly, no question */
    fun spendGoal(goalId: String): Act = goals.spend(goalId)

    fun deleteGoal(id: String, confirmed: Boolean = false): Act = goals.delete(id, confirmed)

    // ───────────── loans (raw JSON so unknown fields survive) ─────────────

    private fun loansArray(): JSONArray = (DataParser.safeJson(store.get(Keys.LOANS)) as? JSONArray) ?: JSONArray()
    private fun persistLoans(a: JSONArray) { put(Keys.LOANS, a.toString()) }
    private fun jsParseInt(s: String): Int? = Regex("^\\s*[+-]?\\d+").find(s)?.value?.trim()?.toIntOrNull()

    fun addLoan(f: LoanForm): Act {
        val title = f.title.trim()
        val total = jsParseInt(f.total) ?: 0
        val paid = max(0, jsParseInt(f.paid) ?: 0)
        val due = jsParseInt(f.due) ?: 0
        if (title.isEmpty()) return Act.Invalid("لطفا نام وام رو وارد کن.")
        if (f.installment == 0L) return Act.Invalid("مبلغ هر قسط رو وارد کن.")
        if (total < 1) return Act.Invalid("تعداد اقساط رو وارد کن.")
        if (paid > total) return Act.Invalid("تعداد پرداخت‌شده نمی‌تونه از کل بیشتر باشه.")
        if (due !in 1..31) return Act.Invalid("روز موعد پرداخت قسط در هر ماه رو (بین ۱ تا ۳۱) وارد کن.")
        val specials = DataParser.sanitizeSpecialInstallments(f.specials.map { it.n to it.amount }, total.toDouble())
        if (specials.size != f.specials.size) return Act.Invalid("شماره‌ی قسط‌های متفاوت باید بین ۱ و تعداد کل اقساط باشه.")
        val arr = loansArray()
        val out = JSONArray()
        val created = JSONObject().put("id", DataParser.newId()).put("title", title).put("installmentAmount", f.installment)
            .put("totalInstallments", total).put("paidInstallments", paid).put("dueDay", due)
        if (specials.isNotEmpty()) created.put("specialInstallments", specialsJson(specials))
        out.put(created.put("createdAt", nowMillis()))
        for (i in 0 until arr.length()) out.put(arr.get(i))
        persistLoans(out)
        return Act.Ok
    }

    fun saveLoanEdit(loanId: String, f: LoanForm): Act {
        val arr = loansArray()
        val idx = (0 until arr.length()).firstOrNull { arr.optJSONObject(it)?.optString("id") == loanId } ?: return Act.Ok
        val title = f.title.trim()
        val total = jsParseInt(f.total) ?: 0
        val paid = max(0, jsParseInt(f.paid) ?: 0)
        val dueRaw = f.due.trim()
        val due = jsParseInt(dueRaw)
        if (title.isEmpty()) return Act.Invalid("نام وام رو وارد کن.")
        if (f.installment == 0L) return Act.Invalid("مبلغ هر قسط رو وارد کن.")
        if (total < 1) return Act.Invalid("تعداد اقساط رو وارد کن.")
        if (paid > total) return Act.Invalid("تعداد پرداخت‌شده از کل بیشتره.")
        if (dueRaw.isNotEmpty() && !(due != null && due in 1..31)) return Act.Invalid("روز موعد پرداخت باید بین ۱ تا ۳۱ باشه.")
        val specials = DataParser.sanitizeSpecialInstallments(f.specials.map { it.n to it.amount }, total.toDouble())
        if (specials.size != f.specials.size) return Act.Invalid("شماره‌ی قسط‌های متفاوت باید بین ۱ و ${Fa.digits(total)} باشه. قسط‌های خارج از این بازه رو حذف کن.")
        val o = arr.getJSONObject(idx)
        o.put("title", title); o.put("installmentAmount", f.installment); o.put("totalInstallments", total); o.put("paidInstallments", paid)
        if (dueRaw.isNotEmpty()) o.put("dueDay", due) else o.remove("dueDay")
        if (specials.isNotEmpty()) o.put("specialInstallments", specialsJson(specials)) else o.remove("specialInstallments")
        persistLoans(arr)
        return Act.Ok
    }

    private fun specialsJson(list: List<SpecialInstallment>): JSONArray {
        val a = JSONArray()
        for (x in list) a.put(JSONObject().put("n", x.n).put("amount", x.amount))
        return a
    }

    /** type: inc | dec | pay | delete. `confirmed` answers the "this month is already paid" question. */
    fun loanAction(type: String, loanId: String, confirmed: Boolean = false): Act {
        val arr = loansArray()
        val idx = (0 until arr.length()).firstOrNull { arr.optJSONObject(it)?.optString("id") == loanId } ?: return Act.Ok
        val o = arr.getJSONObject(idx)
        val paid = o.optDouble("paidInstallments", 0.0)
        val total = o.optDouble("totalInstallments", 0.0)
        when (type) {
            "inc" -> if (paid < total) o.put("paidInstallments", (paid + 1).toLong())
            "dec" -> if (paid > 0) o.put("paidInstallments", (paid - 1).toLong())
            "pay" -> if (paid < total) {
                val fin = finance()
                val loan = fin.data.loans.firstOrNull { it.id == loanId }
                if (loan != null && fin.loanMonthPayments(loan) > 0 && !confirmed) return Act.Confirm("قسط این ماه قبلا ثبت شده. قسط دیگری هم برای این ماه ثبت بشه؟")
                o.put("paidInstallments", (paid + 1).toLong())
                recordInstallment(o, paid + 1)
            }
            "delete" -> {
                val out = JSONArray(); for (i in 0 until arr.length()) if (i != idx) out.put(arr.get(i)); persistLoans(out); return Act.Ok
            }
        }
        persistLoans(arr)
        return Act.Ok
    }

    /** [n] = number of the installment just paid; its amount is that installment's (special or regular) */
    private fun recordInstallment(loan: JSONObject, n: Double) {
        val parsed = DataParser.parseLoans(JSONArray().put(loan).toString()).firstOrNull()
        val amount = max(0.0, parsed?.installmentAt(n) ?: loan.optDouble("installmentAmount", 0.0))
        if (amount == 0.0) return
        val cats = DataParser.parseCategories(store.get(Keys.CATEGORIES))
        val category = if (cats.any { it.key == "loanes" }) "loanes" else fallbackKey("expense", cats)
        val defaultAcc = DataParser.parse(store).accounts.firstOrNull { it.loanDefault }
        val tx = Transaction(
            id = DataParser.newId(), amount = Fa.roundHalfUp(amount), note = "قسط وام: ${loan.optString("title")}", category = category,
            type = "expense", createdAt = nowMillis(), accountId = defaultAcc?.id, loanId = loan.optString("id")
        )
        ledger.persistTransactions(listOf(tx) + ledger.liveTransactions())
        goals.settleShortfall(defaultAcc?.id ?: "", "", "بابت قسط وام")
    }

    // ───────────── accounts + transfers ─────────────

    fun saveAccount(f: AccountForm): Act {
        val name = f.name.trim()
        val last4 = Fa.normalizeDigits(f.last4).filter { it in '0'..'9' }.take(4)
        if (name.isEmpty()) return Act.Invalid("نام کارت یا بانک رو بنویس.")
        val accounts = DataParser.parseAccounts(store.get(Keys.ACCOUNTS)).toMutableList()
        if (accounts.any { it.id != f.editingId && it.name.lowercase() == name.lowercase() }) return Act.Invalid("یه حساب با همین نام وجود داره.")
        if (f.editingId != null) {
            val idx = accounts.indexOfFirst { it.id == f.editingId }
            if (idx != -1) {
                accounts[idx] = accounts[idx].copy(name = name, last4 = last4, icon = f.icon, color = f.color)
                if (f.loanDefault) for (i in accounts.indices) accounts[i] = accounts[i].copy(loanDefault = accounts[i].id == f.editingId)
                else accounts[idx] = accounts[idx].copy(loanDefault = false)
            }
            persistAccounts(accounts)
            return Act.Ok
        }
        val amount = f.opening
        if (amount > 0 && f.mode == "allocate") {
            val free = finance().accountBalances().free
            if (amount > free) return Act.Invalid("این مبلغ از موجودی بدون حساب (${Fa.money(max(0.0, free))}) بیشتره. اگه این پول جدیده، گزینه «پول جدید است» رو بزن.")
        }
        val acc = Account(DataParser.newId(), name, f.icon, f.color, last4, if (amount > 0 && f.mode == "allocate") amount.toDouble() else 0.0, false, nowMillis())
        accounts.add(acc)
        if (f.loanDefault) for (i in accounts.indices) accounts[i] = accounts[i].copy(loanDefault = accounts[i].id == acc.id)
        persistAccounts(accounts)
        if (amount > 0 && f.mode == "new") {
            val cats = DataParser.parseCategories(store.get(Keys.CATEGORIES))
            val tx = Transaction(DataParser.newId(), amount, "موجودی کارت $name", fallbackKey("income", cats), "income", nowMillis(), acc.id)
            ledger.persistTransactions((listOf(tx) + ledger.liveTransactions()).sortedByDescending { it.createdAt })
        }
        return Act.Ok
    }

    fun deleteAccountConfirmText(id: String): String? {
        val fin = finance()
        val a = fin.data.accounts.firstOrNull { it.id == id } ?: return null
        val bal = fin.accountBalances().map[id] ?: 0.0
        return "حساب «${a.name}» حذف بشه؟\nموجودیش (${Fa.money(bal)}) به «بدون حساب» برمی‌گرده و تراکنش‌ها سر جاشون می‌مونن."
    }

    fun deleteAccount(id: String) {
        val accounts = DataParser.parseAccounts(store.get(Keys.ACCOUNTS))
        if (accounts.none { it.id == id }) return
        persistAccounts(accounts.filter { it.id != id })
        goals.settleShortfall("", "", "بابت حذف حساب")
        if ((store.get(Keys.LAST_ACCOUNT) ?: "") == id) store.set(Keys.LAST_ACCOUNT, "")
    }

    /**
     * Deletes one account transfer. Account balances are always derived from the transfer list, so removing the
     * record gives the amount back to the source account and takes it off the destination in one step.
     */
    fun deleteTransfer(id: String) {
        val list = DataParser.parseTransfers(store.get(Keys.ACCOUNT_TRANSFERS))
        val removed = list.firstOrNull { it.id == id } ?: return
        persistTransfers(list.filter { it.id != id })
        goals.settleShortfall(removed.to, "", "بابت حذف انتقال")
    }

    fun saveTransfer(from: String, to: String, amountText: String): Act {
        val amount = Fa.parseMoney(amountText)
        if (from == to) return Act.Invalid("مبدأ و مقصد باید فرق داشته باشن.")
        if (!(amount > 0)) return Act.Invalid("مبلغ انتقال رو وارد کن.")
        val available = finance().availableFor(from)
        if (amount > available) return Act.Invalid("قابل خرج مبدأ (${Fa.money(max(0.0, available))}) برای این مبلغ کافی نیست. پول رزروشده برای هدف‌ها قابل انتقال نیست.")
        persistTransfers(listOf(AccountTransfer(DataParser.newId(), from, to, amount.toDouble(), nowMillis())) + DataParser.parseTransfers(store.get(Keys.ACCOUNT_TRANSFERS)))
        return Act.Ok
    }
}
