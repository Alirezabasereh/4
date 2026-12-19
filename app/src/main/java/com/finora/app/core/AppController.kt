package com.finora.app.core

import com.finora.app.Config
import com.finora.app.data.AppData
import com.finora.app.data.DataParser
import com.finora.app.data.Ledger
import com.finora.app.finance.BudgetService
import com.finora.app.finance.GoalService
import com.finora.app.finance.TransactionService
import com.finora.app.finance.TxFilters
import com.finora.app.finance.TxInput
import com.finora.app.finance.TxResult
import java.time.ZoneId
import com.finora.app.data.KeyValueStore
import com.finora.app.data.Keys
import com.finora.app.data.Profile
import com.finora.app.net.ApiException
import com.finora.app.net.RealtimeLink
import com.finora.app.net.Session
import com.finora.app.net.SupabaseApi
import com.finora.app.net.SyncManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

enum class Screen { SPLASH, AUTH, MAIN }
enum class AuthView { LOGIN, REGISTER, FORGOT, RECOVER }

data class AuthUi(
    val view: AuthView = AuthView.LOGIN,
    val busy: Boolean = false,
    val error: String? = null,
    val success: String? = null
)

data class UserInfo(val id: String, val email: String)

/** Android-free application brain: session, auth flows, cloud sync, parsed data and theme mode. */
class AppController(
    private val scope: CoroutineScope,
    private val store: KeyValueStore,
    private val api: SupabaseApi,
    private val io: kotlin.coroutines.CoroutineContext = Dispatchers.IO,
    private val splashMinMillis: Long = 500,
    val zone: ZoneId = ZoneId.systemDefault(),
    private val nowMillis: () -> Long = { System.currentTimeMillis() }
) {
    private val _screen = MutableStateFlow(Screen.SPLASH)
    val screen: StateFlow<Screen> = _screen

    private val _authUi = MutableStateFlow(AuthUi())
    val authUi: StateFlow<AuthUi> = _authUi

    private val _user = MutableStateFlow<UserInfo?>(null)
    val user: StateFlow<UserInfo?> = _user

    private val _data = MutableStateFlow(AppData())
    val data: StateFlow<AppData> = _data

    private val _themeMode = MutableStateFlow(loadThemeMode())
    /** "system" | "light" | "dark" */
    val themeMode: StateFlow<String> = _themeMode

    private var session: Session? = null
    private var recoveryMode = false
    private val sessionMutex = Mutex()
    private var started = false
    private var foreground = false
    private var realtime: RealtimeLink? = null

    /** installed by the Android layer (OkHttp websocket); absent in unit tests */
    fun attachRealtime(link: RealtimeLink) { realtime = link }

    val sync: SyncManager = SyncManager(
        scope = scope, store = store, api = api,
        sessionProvider = { ensureSession() },
        onRemoteApplied = { reloadData() },
        io = io
    )

    /** write side (month roll-over, archive, persistence); every synced write schedules a cloud save */
    val ledger: Ledger = Ledger(store, zone, nowMillis) { key -> sync.onLocalChange(key) }

    private val _notice = MutableStateFlow<String?>(null)
    /** a message to show once (the web's alert() after money was cut from the goals automatically) */
    val notice: StateFlow<String?> = _notice
    private fun postNotice(text: String) { _notice.value = _notice.value?.let { it + "\n" + text } ?: text }
    fun clearNotice() { _notice.value = null }

    /** goals as reserves inside accounts: add / withdraw / spend, automatic cuts when a balance drops */
    val goals: GoalService = GoalService(store, ledger, zone, nowMillis, { key -> sync.onLocalChange(key) }, ::postNotice)

    /** add / edit / delete transactions */
    val transactions: TransactionService = TransactionService(store, ledger, goals, zone, nowMillis) { key -> sync.onLocalChange(key) }

    /** category / budget / goal / loan / account / transfer actions of the budget page */
    val budget: BudgetService = BudgetService(store, ledger, goals, zone, nowMillis) { key -> sync.onLocalChange(key) }

    /** run an action of [budget], then refresh what the screens show */
    fun <T> mutate(block: BudgetService.() -> T): T {
        val r = budget.block()
        reloadData()
        _tick.value = _tick.value + 1
        return r
    }

    fun saveTransaction(input: TxInput, confirmedLowBalance: Boolean = false): TxResult {
        val r = transactions.save(input, confirmedLowBalance)
        if (r is TxResult.Ok) { reloadData(); _tick.value = _tick.value + 1 }
        return r
    }

    fun deleteTransaction(id: String) {
        transactions.delete(id)
        reloadData()
        _tick.value = _tick.value + 1
    }

    /** the account the sheet should pre-select (web: defaultTxAccount) */
    fun defaultTxAccount(): String {
        val last = store.get(Keys.LAST_ACCOUNT) ?: ""
        return if (_data.value.accounts.any { it.id == last }) last else ""
    }

    // ───────────── home state (device-local) ─────────────

    private val _txFilters = MutableStateFlow(TxFilters())
    val txFilters: StateFlow<TxFilters> = _txFilters
    fun setTxFilters(f: TxFilters) { _txFilters.value = f }

    private val _heroAccountId = MutableStateFlow<String?>(null)
    val heroAccountId: StateFlow<String?> = _heroAccountId
    fun setHeroAccount(id: String?) { _heroAccountId.value = id }

    private val _excludeLoans = MutableStateFlow(store.get(Keys.EXCLUDE_LOANS) == "1")
    val excludeLoans: StateFlow<Boolean> = _excludeLoans
    fun setExcludeLoans(v: Boolean) {
        _excludeLoans.value = v
        store.set(Keys.EXCLUDE_LOANS, if (v) "1" else "0")
    }

    private val _viewingMonthKey = MutableStateFlow<String?>(null)
    val viewingMonthKey: StateFlow<String?> = _viewingMonthKey
    /** switchToMonth(): picking the running month means «back to live» (the archive also lists the current month). */
    fun setViewingMonth(key: String?) {
        _viewingMonthKey.value = if (key != null && key == com.finora.app.util.Jalali.currentMonthKey()) null else key
    }

    private val _tick = MutableStateFlow(0)
    /** bumps when the clock-dependent numbers must be recomputed (resume / new day) */
    val tick: StateFlow<Int> = _tick

    /** month roll-over + archive upkeep (web: boot() / month watcher) */
    fun runBootTasks() {
        val crossed = ledger.bootTasks()
        goals.normalizeStored()
        reloadData()
        if (crossed) _viewingMonthKey.value = null
        _tick.value = _tick.value + 1
    }

    // ───────────── theme ─────────────

    private fun loadThemeMode(): String {
        val m = store.get(Keys.THEME_MODE)
        if (m == "light" || m == "dark" || m == "system") return m
        return if (store.get(Keys.THEME) == "light") "light" else "system"
    }

    /** mode: "light" | "dark" | "system" — mirrors persistThemeMode()+persistTheme() of the web app. */
    fun setThemeMode(mode: String) {
        if (mode != "light" && mode != "dark" && mode != "system") return
        _themeMode.value = mode
        store.set(Keys.THEME_MODE, mode)
        store.set(Keys.THEME, if (mode == "light") "light" else "dark")
        sync.onLocalChange(Keys.THEME)
        onDataChanged?.invoke()
    }

    // ───────────── data ─────────────

    fun reloadData() {
        _data.value = DataParser.parse(store)
        onDataChanged?.invoke()
    }

    /** Set by the Application: refreshes the home-screen widgets after the data / theme / session changed. */
    var onDataChanged: (() -> Unit)? = null

    // ───────────── deep links from the home-screen widgets ─────────────
    private val _pendingTarget = MutableStateFlow<String?>(null)
    val pendingTarget: StateFlow<String?> = _pendingTarget
    /** "home" | "analytics" | "analytics:pace" | "analytics:health" | "budget" | "ai" | "profile" | "add_expense" | "add_income" */
    fun openTarget(target: String?) { _pendingTarget.value = target }

    // ───────────── session plumbing ─────────────

    private fun setSession(s: Session?) {
        session = s
        onDataChanged?.invoke()
        if (s == null) {
            store.remove(Keys.SB_SESSION)
            _user.value = null
        } else {
            store.set(Keys.SB_SESSION, s.toJson())
            _user.value = UserInfo(s.userId, s.email)
        }
    }

    /** Returns a usable session, refreshing the access token when it is about to expire. */
    suspend fun ensureSession(): Session? = sessionMutex.withLock {
        var s = session ?: return@withLock null
        if (s.isExpiring()) {
            try {
                s = withContext(io) { api.refresh(s.refreshToken) }
                setSession(s)
            } catch (e: ApiException) {
                if (!e.offline && (e.status == 400 || e.status == 401 || e.status == 403)) {
                    // refresh token revoked/expired for good -> back to the login screen
                    forceSignOutLocally()
                    return@withLock null
                }
                // offline: keep the stale session, the calls will simply fail until we are back online
            }
        }
        s
    }

    private fun forceSignOutLocally() {
        realtime?.stop()
        sync.stop()
        for (k in Keys.SYNCED) store.remove(k)
        setSession(null)
        recoveryMode = false
        _data.value = AppData()
        _authUi.value = AuthUi()
        _screen.value = Screen.AUTH
    }

    // ───────────── start-up ─────────────

    fun start() {
        if (started) return
        started = true
        scope.launch {
            val minDelay = async { delay(splashMinMillis) }
            val stored = Session.fromJson(store.get(Keys.SB_SESSION))
            if (stored != null) setSession(stored)
            handleSession()
            minDelay.await()
            if (_screen.value == Screen.SPLASH) _screen.value = if (session != null) Screen.MAIN else Screen.AUTH
        }
    }

    private suspend fun handleSession() {
        if (recoveryMode) {
            if (session != null) {
                _authUi.value = AuthUi(view = AuthView.RECOVER)
                _screen.value = Screen.AUTH
                return
            }
            recoveryMode = false
        }
        val s = session
        if (s == null) {
            sync.stop()
            _screen.value = Screen.AUTH
            return
        }
        sync.enabled = true
        reloadData()                 // local copy first, so offline start works
        sync.loadFromServer()
        reloadData()
        runBootTasks()
        if (session != null) {
            _screen.value = Screen.MAIN
            if (foreground) { sync.startPolling(); realtime?.start() }
        }
    }

    // ───────────── foreground / background ─────────────

    fun onForeground() {
        foreground = true
        if (sync.enabled && _screen.value == Screen.MAIN) runBootTasks()
        if (!sync.enabled) return
        scope.launch { sync.syncFromServer(force = false) }
        sync.startPolling()
        realtime?.start()
    }

    fun onBackground() {
        foreground = false
        sync.stopPolling()
        realtime?.stop()
    }

    // ───────────── auth UI state ─────────────

    fun showAuthView(view: AuthView) {
        _authUi.value = AuthUi(view = view)
    }

    private fun setError(msg: String) {
        _authUi.value = _authUi.value.copy(busy = false, error = msg, success = null)
    }

    private fun setBusy() {
        _authUi.value = _authUi.value.copy(busy = true, error = null, success = null)
    }

    // ───────────── auth actions ─────────────

    fun login(emailRaw: String, password: String) {
        val email = emailRaw.trim()
        if (email.isEmpty() || password.isEmpty()) return setError("ایمیل و رمز عبور را وارد کنید.")
        setBusy()
        scope.launch {
            try {
                val s = withContext(io) { api.signIn(email, password) }
                onSignedIn(s)
            } catch (e: ApiException) {
                setError(translateAuthError(e))
            } catch (e: Exception) {
                setError(translateAuthError(ApiException(0, e.message ?: "", offline = true)))
            }
        }
    }

    private suspend fun onSignedIn(s: Session) {
        recoveryMode = false
        setSession(s)
        handleSession()
        _authUi.value = AuthUi()
    }

    fun register(emailRaw: String, password: String, confirm: String) {
        val email = emailRaw.trim()
        if (email.isEmpty() || password.isEmpty()) return setError("ایمیل و رمز عبور را وارد کنید.")
        if (password.length < 6) return setError("رمز عبور باید حداقل ۶ کاراکتر باشد.")
        if (password != confirm) return setError("رمز عبور و تکرار آن یکسان نیستند.")
        setBusy()
        scope.launch {
            try {
                val s = withContext(io) { api.signUp(email, password) }
                if (s != null) {
                    onSignedIn(s)          // project auto-confirms e-mails -> signed in straight away
                } else {
                    _authUi.value = _authUi.value.copy(busy = false, error = null, success = "✅ ثبت‌نام موفق! لطفا وارد حساب خود شوید.")
                    delay(1500)
                    if (_authUi.value.view == AuthView.REGISTER) showAuthView(AuthView.LOGIN)
                }
            } catch (e: ApiException) {
                setError(translateAuthError(e))
            } catch (e: Exception) {
                setError(translateAuthError(ApiException(0, e.message ?: "", offline = true)))
            }
        }
    }

    fun sendRecovery(emailRaw: String) {
        val email = emailRaw.trim()
        if (email.isEmpty()) return setError("ایمیل را وارد کنید.")
        setBusy()
        scope.launch {
            try {
                withContext(io) { api.recover(email, Config.RECOVERY_REDIRECT) }
                _authUi.value = _authUi.value.copy(
                    busy = false, error = null,
                    success = "✅ اگر این ایمیل ثبت‌نام شده باشد، لینک تعیین رمز جدید برایش ارسال شد. پوشه‌ی اسپم را هم بررسی کنید."
                )
            } catch (e: ApiException) {
                setError(translateAuthError(e))
            } catch (e: Exception) {
                setError(translateAuthError(ApiException(0, e.message ?: "", offline = true)))
            }
        }
    }

    fun saveRecoveredPassword(pw: String, pw2: String) {
        if (pw.isEmpty()) return setError("رمز جدید را وارد کنید.")
        if (pw.length < 6) return setError("رمز عبور باید حداقل ۶ کاراکتر باشد.")
        if (pw != pw2) return setError("رمز عبور و تکرار آن یکسان نیستند.")
        val s = session ?: return setError("نشست شما منقضی شده؛ دوباره وارد شوید.")
        setBusy()
        scope.launch {
            try {
                val fresh = ensureSession() ?: s
                withContext(io) { api.updatePassword(fresh.accessToken, pw) }
                recoveryMode = false
                _authUi.value = AuthUi()
                handleSession()
                sync.showSync("saved", "✅ رمز عبور تغییر کرد")
            } catch (e: ApiException) {
                setError(translateAuthError(e))
            } catch (e: Exception) {
                setError(translateAuthError(ApiException(0, e.message ?: "", offline = true)))
            }
        }
    }

    /** finora://auth-callback#access_token=...&refresh_token=...&type=recovery (or an error fragment). */
    fun onAuthCallback(fragment: Map<String, String>) {
        if (fragment.isEmpty()) return
        if (fragment.containsKey("error") || fragment.containsKey("error_code")) {
            _authUi.value = AuthUi(view = AuthView.FORGOT, error = "لینک بازیابی نامعتبر یا منقضی شده است. دوباره درخواست دهید.")
            if (_screen.value != Screen.MAIN) _screen.value = Screen.AUTH
            return
        }
        if (fragment["type"] != "recovery" || !fragment.containsKey("access_token")) return
        scope.launch {
            try {
                val s = withContext(io) { api.sessionFromFragment(fragment) }
                recoveryMode = true
                setSession(s)
                _authUi.value = AuthUi(view = AuthView.RECOVER)
                _screen.value = Screen.AUTH
            } catch (e: Exception) {
                _authUi.value = AuthUi(view = AuthView.FORGOT, error = "لینک بازیابی نامعتبر یا منقضی شده است. دوباره درخواست دهید.")
                _screen.value = Screen.AUTH
            }
        }
    }

    // ───────────── profile page actions ─────────────

    private fun putSynced(key: String, value: String) { store.set(key, value); sync.onLocalChange(key) }

    private fun writeProfile(p: Profile) {
        putSynced(
            Keys.PROFILE,
            org.json.JSONObject().put("name", p.name).put("avatar", p.avatar).put("avatarIndex", p.avatarIndex).put("avatarMode", p.avatarMode).toString()
        )
        reloadData()
    }

    /** «ذخیره نام» — an empty name falls back to «کاربر». */
    fun saveProfileName(raw: String) {
        writeProfile(_data.value.profile.copy(name = raw.trim().ifEmpty { "کاربر" }))
    }

    /** A compressed picture chosen by the user (data:image/jpeg;base64,…). */
    fun setUploadedAvatar(dataUrl: String) {
        writeProfile(_data.value.profile.copy(avatar = dataUrl, avatarIndex = -1, avatarMode = "upload"))
    }

    private fun categoryJson(c: com.finora.app.data.Category) = org.json.JSONObject()
        .put("key", c.key).put("name", c.name).put("emoji", c.emoji).put("color", c.color)
        .put("type", c.type).put("budgetLimit", c.budgetLimit).put("builtin", c.builtin)

    private fun profileJson(p: Profile) =
        org.json.JSONObject().put("name", p.name).put("avatar", p.avatar).put("avatarIndex", p.avatarIndex).put("avatarMode", p.avatarMode)

    /** The web's exportData() payload (version 2) plus the loans, which must be part of every backup. */
    fun exportBackupJson(): String {
        fun arr(key: String) = (DataParser.safeJson(store.get(key)) as? org.json.JSONArray) ?: org.json.JSONArray()
        val d = _data.value
        val o = org.json.JSONObject()
        o.put("version", 2)
        o.put("exportedAt", nowMillis())
        o.put("profile", profileJson(d.profile))
        o.put("categories", org.json.JSONArray().also { a -> d.categories.forEach { a.put(categoryJson(it)) } })
        o.put("goals", arr(Keys.GOALS))
        o.put("accounts", arr(Keys.ACCOUNTS))
        o.put("accountTransfers", arr(Keys.ACCOUNT_TRANSFERS))
        o.put("loans", arr(Keys.LOANS))
        o.put("initialBalance", ledger.initialBalance())
        o.put("transactions", arr(Keys.TRANSACTIONS))
        o.put("monthlyArchive", (DataParser.safeJson(store.get(Keys.MONTHLY_ARCHIVE)) as? org.json.JSONObject) ?: org.json.JSONObject())
        return o.toString(2)
    }

    /** Replaces the local data with a backup file's content (the caller already asked for confirmation). Returns an error text, or null on success. */
    fun importBackup(rawText: String): String? {
        val raw = DataParser.safeJson(rawText) as? org.json.JSONObject ?: return "خطا: فایل نامعتبر است."
        raw.optJSONArray("categories")?.let { putSynced(Keys.CATEGORIES, it.toString()) }
        raw.optJSONArray("goals")?.let { putSynced(Keys.GOALS, it.toString()) }
        raw.optJSONArray("accounts")?.let { putSynced(Keys.ACCOUNTS, it.toString()) }
        raw.optJSONArray("accountTransfers")?.let { putSynced(Keys.ACCOUNT_TRANSFERS, it.toString()) }
        raw.optJSONArray("loans")?.let { putSynced(Keys.LOANS, it.toString()) }
        if (raw.has("initialBalance")) ledger.persistInitialBalance(com.finora.app.util.Fa.parseMoney(raw.opt("initialBalance")))
        raw.optJSONObject("profile")?.let { putSynced(Keys.PROFILE, profileJson(DataParser.parseProfile(it.toString())).toString()) }
        raw.optJSONObject("monthlyArchive")?.let { putSynced(Keys.MONTHLY_ARCHIVE, it.toString()) }
        raw.optJSONArray("transactions")?.let {
            putSynced(Keys.TRANSACTIONS, it.toString())
            ledger.persistTransactions(ledger.liveTransactions())   // normalises + refreshes the current month's archive entry
        }
        goals.normalizeStored()   // an old backup's goals (plain «saved») become reserves
        _viewingMonthKey.value = null
        reloadData()
        _tick.value = _tick.value + 1
        return null
    }

    /** «شروع از نو» — hardResetData(): every synced list back to its default, device-local choices cleared too. */
    fun resetAllData() {
        store.set(Keys.EXCLUDE_LOANS, "0"); _excludeLoans.value = false
        store.remove(Keys.LAST_SEEN_MONTH)
        store.remove(Keys.LAST_ACCOUNT)
        putSynced(Keys.TRANSACTIONS, "[]")
        putSynced(Keys.CATEGORIES, org.json.JSONArray().also { a -> DataParser.defaultCategories.forEach { a.put(categoryJson(it)) } }.toString())
        putSynced(Keys.GOALS, "[]")
        putSynced(Keys.ACCOUNTS, "[]")
        putSynced(Keys.ACCOUNT_TRANSFERS, "[]")
        putSynced(Keys.LOANS, "[]")
        putSynced(Keys.INITIAL_BALANCE, "0")
        putSynced(Keys.PROFILE, profileJson(DataParser.defaultProfile).toString())
        putSynced(Keys.MONTHLY_ARCHIVE, "{}")
        setThemeMode("system")
        _viewingMonthKey.value = null
        _heroAccountId.value = null
        _txFilters.value = TxFilters()
        reloadData()
        _tick.value = _tick.value + 1
    }

    /** Verifies the current password with a throw-away sign-in, then sets the new one. [done] runs on the caller's scope. */
    fun changePassword(cur: String, next: String, next2: String, done: (ok: Boolean, message: String) -> Unit) {
        val email = _user.value?.email
        if (email.isNullOrEmpty()) return done(false, "ابتدا وارد حساب شوید.")
        if (cur.isEmpty() || next.isEmpty()) return done(false, "رمز فعلی و رمز جدید را وارد کنید.")
        if (next.length < 6) return done(false, "رمز جدید باید حداقل ۶ کاراکتر باشد.")
        if (next != next2) return done(false, "رمز جدید و تکرار آن یکسان نیستند.")
        if (next == cur) return done(false, "رمز جدید باید با رمز فعلی فرق داشته باشد.")
        scope.launch {
            val result: Pair<Boolean, String> = withContext(io) {
                try {
                    try {
                        api.signIn(email, cur)
                    } catch (e: ApiException) {
                        return@withContext false to (if ((e.message ?: "").contains("Invalid login")) "رمز فعلی اشتباه است." else translateAuthError(e))
                    }
                    val s = ensureSession() ?: return@withContext false to "نشست شما منقضی شده؛ دوباره وارد شوید."
                    api.updatePassword(s.accessToken, next)
                    true to "✅ رمز عبور تغییر کرد"
                } catch (e: ApiException) {
                    false to translateAuthError(e)
                }
            }
            done(result.first, result.second)
        }
    }

    fun logout() {
        val s = session
        forceSignOutLocally()
        if (s != null) scope.launch { withContext(io) { api.logout(s.accessToken) } }
    }

    companion object {
        /** Port of translateAuthError() (+ a friendly offline message the browser version did not have). */
        fun translateAuthError(e: ApiException): String {
            if (e.offline) return "اتصال به اینترنت برقرار نیست."
            val msg = e.message ?: ""
            return when {
                msg.contains("Invalid login") -> "ایمیل یا رمز عبور اشتباه است."
                msg.contains("Email not confirmed") -> "ایمیل شما تایید نشده."
                msg.contains("User already registered") -> "این ایمیل قبلا ثبت‌نام شده است."
                msg.contains("Password should be") -> "رمز عبور باید حداقل ۶ کاراکتر باشد."
                msg.contains("rate limit") -> "تعداد تلاش زیاد است. کمی صبر کنید."
                msg.contains("only request this after") -> "برای امنیت، چند ثانیه صبر کنید و دوباره تلاش کنید."
                msg.contains("different from the old password") -> "رمز جدید باید با رمز قبلی متفاوت باشد."
                msg.contains("Auth session missing") -> "نشست شما منقضی شده؛ دوباره وارد شوید."
                else -> msg
            }
        }
    }
}
