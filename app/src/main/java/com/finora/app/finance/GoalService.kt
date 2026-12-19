package com.finora.app.finance

import com.finora.app.data.Category
import com.finora.app.data.DataParser
import com.finora.app.data.Goal
import com.finora.app.data.GoalContrib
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

// ───────────── reserve maths (web: goalAccKey / getGoalReserves / getAvailable / goalNet) ─────────────

/** a contribution to a deleted account counts as «بدون حساب» */
fun Finance.goalAccKey(id: String): String = if (id.isNotEmpty() && data.accounts.any { it.id == id }) id else ""

/** account id ("" = no account) → money set aside there for goals */
fun Finance.goalReserves(): Map<String, Long> {
    val m = HashMap<String, Long>()
    for (g in data.goals) for (c in g.contribs) {
        val k = goalAccKey(c.accountId)
        m[k] = (m[k] ?: 0L) + c.amount
    }
    return m
}

fun Finance.goalReservedTotal(): Long = goalReserves().values.sum()

fun Finance.goalNet(g: Goal, accId: String): Long = g.contribs.filter { goalAccKey(it.accountId) == accId }.sumOf { it.amount }

/** «قابل خرج»: the account's balance (or the free balance for "") minus what is reserved for goals there */
fun Finance.availableFor(accId: String): Double {
    val ab = accountBalances()
    val bal = if (accId.isNotEmpty()) ab.map[accId] ?: 0.0 else ab.free
    return bal - (goalReserves()[accId] ?: 0L)
}

/**
 * Goals are «reserves»: the money stays inside its account (balances never change), it is only set aside.
 * Port of addToGoal / withdrawFromGoal / spendGoal / deleteGoal / settleGoalShortfall / undoGoalTx of the web app.
 * [onNotice] receives the texts the web shows with alert() after an automatic cut.
 */
class GoalService(
    private val store: KeyValueStore,
    private val ledger: Ledger,
    private val zone: ZoneId = ZoneId.systemDefault(),
    private val nowMillis: () -> Long = { System.currentTimeMillis() },
    private val onChange: (String) -> Unit = {},
    private val onNotice: (String) -> Unit = {}
) {
    private fun finance(): Finance = Finance(DataParser.parse(store), zone, nowMillis())
    private fun list(): List<Goal> = DataParser.parseGoals(store.get(Keys.GOALS))

    private fun contribJson(c: GoalContrib) = JSONObject().put("id", c.id).put("amount", c.amount).put("accountId", c.accountId)
        .put("createdAt", c.createdAt).put("txId", c.txId).put("note", c.note)

    fun goalJson(g: Goal): JSONObject = JSONObject().put("id", g.id).put("title", g.title).put("target", g.target).put("saved", g.saved)
        .put("contribs", JSONArray().also { a -> g.contribs.forEach { a.put(contribJson(it)) } })
        .put("spent", g.spent).put("spentTxs", JSONArray().also { a -> g.spentTxs.forEach { a.put(it) } })
        .put("deadline", g.deadline).put("createdAt", g.createdAt).put("color", g.color)

    fun persist(goals: List<Goal>) {
        val a = JSONArray()
        for (g in goals) a.put(goalJson(g))
        store.set(Keys.GOALS, a.toString())
        onChange(Keys.GOALS)
    }

    /**
     * Old goals (a plain `saved` number, no contribs) are rewritten once in the new format, so the stored list —
     * and the cloud copy the web app reads — always has contribs / spent / spentTxs.
     */
    fun normalizeStored() {
        val arr = DataParser.safeJson(store.get(Keys.GOALS)) as? JSONArray ?: return
        var needs = false
        for (i in 0 until arr.length()) {
            val o = arr.opt(i) as? JSONObject
            if (o == null || o.opt("contribs") !is JSONArray) { needs = true; break }
        }
        if (needs) persist(list())
    }

    private fun newId() = DataParser.newId()

    private fun fallbackExpenseKey(cats: List<Category>): String =
        (cats.firstOrNull { it.builtin && it.type == "expense" } ?: cats.firstOrNull { it.type == "expense" })?.key ?: "other"

    // ───────────── automatic cuts ─────────────

    /**
     * A reserve can't exceed what is really in the account: when a balance drops, the shortfall is cut from the
     * goals (the goal funded most recently first) with negative entries tied to [txId]. Returns the cut amount.
     */
    fun settleShortfall(accIdRaw: String?, txId: String, note: String): Long {
        val accId = accIdRaw ?: ""
        val fin = finance()
        val ab = fin.accountBalances()
        val bal = if (accId.isNotEmpty()) ab.map[accId] ?: 0.0 else ab.free
        var cut = Fa.roundHalfUp((fin.goalReserves()[accId] ?: 0L) - max(0.0, bal))
        if (cut <= 0L) return 0L
        val goals = list().toMutableList()
        fun lastFunded(g: Goal): Long =
            max(0L, g.contribs.filter { fin.goalAccKey(it.accountId) == accId && it.amount > 0 }.maxOfOrNull { it.createdAt } ?: 0L)
        var total = 0L
        val order = goals.filter { fin.goalNet(it, accId) > 0 }.sortedByDescending { lastFunded(it) }
        for (g in order) {
            if (cut <= 0L) break
            val take = min(cut, fin.goalNet(g, accId))
            val idx = goals.indexOfFirst { it.id == g.id }
            goals[idx] = goals[idx].copy(contribs = goals[idx].contribs + GoalContrib(newId(), -take, accId, nowMillis(), txId, note))
            cut -= take; total += take
        }
        if (total > 0L) {
            persist(goals)
            onNotice("${Fa.money(total)} از هدف‌ها کم شد، چون موجودی حساب برای رزرو کافی نبود.")
        }
        return total
    }

    /** deleting / editing a transaction gives back what was cut automatically because of it (and un-spends a goal it paid) */
    fun undoTx(txId: String) {
        if (txId.isEmpty()) return
        val goals = list()
        var changed = false
        val out = goals.map { g ->
            var ng = g
            val kept = g.contribs.filter { it.txId != txId }
            if (kept.size != g.contribs.size) { ng = ng.copy(contribs = kept); changed = true }
            if (txId in g.spentTxs) { ng = ng.copy(spent = false, spentTxs = emptyList()); changed = true }
            ng
        }
        if (changed) persist(out)
    }

    // ───────────── goal actions ─────────────

    /** «اضافه کن»: the amount is capped at what is still missing; it must fit the chosen account's «قابل خرج». */
    fun addTo(goalId: String, amount: Long, accIdRaw: String): Act {
        var value = max(0L, amount)
        if (value == 0L) return Act.Invalid("مبلغ معتبر وارد کن.")
        val goals = list().toMutableList()
        val idx = goals.indexOfFirst { it.id == goalId }
        if (idx == -1 || goals[idx].spent) return Act.Ok
        val fin = finance()
        val accId = if (fin.data.accounts.any { it.id == accIdRaw }) accIdRaw else ""
        val g = goals[idx]
        value = min(value, g.target - g.saved)
        if (value <= 0L) return Act.Ok
        val avail = fin.availableFor(accId)
        if (value > avail) {
            val name = if (accId.isNotEmpty()) fin.data.accounts.first { it.id == accId }.name else "بدون حساب"
            return Act.Invalid("قابل خرج $name (${Fa.money(max(0.0, avail))}) برای این مبلغ کافی نیست.")
        }
        goals[idx] = g.copy(contribs = g.contribs + GoalContrib(newId(), value, accId, nowMillis()))
        persist(goals)
        return Act.Ok
    }

    /** «برداشت»: taken back from the accounts of the goal, the most recently used account first. */
    fun withdraw(goalId: String, amount: Long): Act {
        val goals = list().toMutableList()
        val idx = goals.indexOfFirst { it.id == goalId }
        if (idx == -1 || goals[idx].spent) return Act.Ok
        val fin = finance()
        val g = goals[idx]
        val v = max(0L, amount)
        if (v == 0L) return Act.Invalid("مبلغ معتبر وارد کن.")
        if (v > g.saved) return Act.Invalid("فقط ${Fa.money(g.saved)} توی این هدف هست.")
        var left = v
        val keys = g.contribs.map { fin.goalAccKey(it.accountId) }.distinct().reversed()
        val added = ArrayList<GoalContrib>()
        for (k in keys) {
            val take = min(left, fin.goalNet(g, k))
            if (take > 0) { added.add(GoalContrib(newId(), -take, k, nowMillis(), "", "برداشت")); left -= take }
        }
        goals[idx] = g.copy(contribs = g.contribs + added)
        persist(goals)
        return Act.Ok
    }

    /**
     * «ثبت تراکنش هدف» (completed goal, no confirm): one expense per account that holds money for the goal, titled
     * with the goal, plus a matching negative entry tied to the transaction. Deleting the transaction undoes it.
     */
    fun spend(goalId: String): Act {
        val goals = list().toMutableList()
        val idx = goals.indexOfFirst { it.id == goalId }
        if (idx == -1) return Act.Ok
        val g = goals[idx]
        if (g.spent || g.saved <= 0) return Act.Ok
        val fin = finance()
        val cats = fin.data.categories
        val cat = CategoryKeywords.guessGoalCategoryKey(g.title, cats, fallbackExpenseKey(cats))
        val live = ledger.liveTransactions().toMutableList()
        val added = ArrayList<GoalContrib>()
        val txIds = ArrayList<String>()
        for (k in g.contribs.map { fin.goalAccKey(it.accountId) }.distinct()) {
            val amt = fin.goalNet(g, k)
            if (amt <= 0) continue
            val tx = Transaction(newId(), amt, g.title, cat, "expense", nowMillis(), if (k.isNotEmpty()) k else null)
            live.add(0, tx)
            added.add(GoalContrib(newId(), -amt, k, nowMillis(), tx.id, "خرج هدف"))
            txIds.add(tx.id)
        }
        goals[idx] = g.copy(contribs = g.contribs + added, spent = true, spentTxs = txIds)
        live.sortWith { a, b -> b.createdAt.compareTo(a.createdAt) }
        ledger.persistTransactions(live)
        persist(goals)
        return Act.Ok
    }

    /** a goal that holds money asks first («پول کنار گذاشته‌شده … آزاد میشه») */
    fun delete(id: String, confirmed: Boolean = false): Act {
        val goals = list()
        val g = goals.firstOrNull { it.id == id } ?: return Act.Ok
        if (g.saved > 0 && !confirmed) return Act.Confirm("پول کنار گذاشته‌شده برای این هدف آزاد میشه. حذف بشه؟")
        persist(goals.filter { it.id != id })
        return Act.Ok
    }
}
