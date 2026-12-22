package com.finora.app.data

data class Transaction(
    val id: String,
    val amount: Long,
    val note: String,
    val category: String,
    val type: String,          // "income" | "expense"
    val createdAt: Long,       // epoch millis
    val accountId: String? = null,
    val loanId: String? = null
)

data class Category(
    val key: String,
    val name: String,
    val emoji: String,
    val color: String,         // "#rrggbb"
    val type: String,          // "income" | "expense"
    val budgetLimit: Long,
    val builtin: Boolean
)

/**
 * One deposit (+) or withdrawal / automatic cut / spending (−) of a goal. Money set aside for a goal stays inside its
 * account: the total balance never changes, the account's «قابل خرج» is its balance minus the reserve.
 * [accountId] "" = no account; [txId] only for automatic cuts and goal spending (links the entry to a transaction).
 */
data class GoalContrib(
    val id: String,
    val amount: Long,
    val accountId: String,
    val createdAt: Long,
    val txId: String = "",
    val note: String = ""
)

data class Goal(
    val id: String,
    val title: String,
    val target: Long,
    val deadline: String,      // Gregorian ISO day "yyyy-MM-dd" or ""
    val createdAt: Long,
    val color: String,
    val contribs: List<GoalContrib> = emptyList(),
    val spent: Boolean = false,
    val spentTxs: List<String> = emptyList()
) {
    /** never stored as a source of truth: always the sum of [contribs] (at least 0) */
    val saved: Long get() = maxOf(0L, contribs.sumOf { it.amount })
}

data class Account(
    val id: String,
    val name: String,
    val icon: String,
    val color: String,
    val last4: String,
    val opening: Double,
    val loanDefault: Boolean,
    val createdAt: Long
)

data class AccountTransfer(
    val id: String,
    val from: String,
    val to: String,
    val amount: Double,
    val createdAt: Long
)

data class Profile(
    val name: String,
    val avatar: String,        // data: URL (SVG preset or uploaded image) or ""
    val avatarIndex: Int,
    val avatarMode: String     // "upload" | "preset"
)

/** One installment whose amount differs from the regular one (e.g. a bank fee): [n] starts at 1, [amount] in toman. */
data class SpecialInstallment(val n: Int, val amount: Long)

data class Loan(
    val id: String,
    val title: String,
    val installmentAmount: Double,
    val totalInstallments: Double,
    val paidInstallments: Double,
    val dueDay: Int,
    val createdAt: Long,
    /** optional `specialInstallments`; every installment not listed costs [installmentAmount] */
    val specialInstallments: List<SpecialInstallment> = emptyList()
)

/** One archived Jalali month (`finora_monthly_archive[<jy>_<mm>]`). */
data class ArchiveEntry(
    val key: String,
    val jy: Int,
    val jm: Int,
    val initialBalance: Double,
    val transactions: List<Transaction>
)

/** Everything the screens read. Parsed from the raw key/value blobs (same format as the web app). */
data class AppData(
    val initialBalance: Long = 0,
    val transactions: List<Transaction> = emptyList(),
    val categories: List<Category> = DataParser.defaultCategories,
    val goals: List<Goal> = emptyList(),
    val accounts: List<Account> = emptyList(),
    val accountTransfers: List<AccountTransfer> = emptyList(),
    val profile: Profile = DataParser.defaultProfile,
    val loansJson: String = "[]",
    val loans: List<Loan> = emptyList(),
    val archive: Map<String, ArchiveEntry> = emptyMap()
)
