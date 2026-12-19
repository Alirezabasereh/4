package com.finora.app.finance

import com.finora.app.data.Category

/**
 * The web app's CATEGORY_KEYWORDS (note text → suggested category) with the later additions merged in
 * (the `.push()` lists and `_extraKeywords`, duplicates removed, group order kept), plus the matching helpers
 * normFa / kwScore / kwMatch / resolveKeywordCategory that both the note suggestion and the goal-spending
 * category guess use.
 */
object CategoryKeywords {
    private val base: LinkedHashMap<String, List<String>> = linkedMapOf(
        "food" to listOf("غذا", "رستوران", "کافه", "فست فود", "پيتزا", "پیتزا", "ساندویچ", "بستنی", "آب میوه", "نوشیدنی", "کافی شاپ", "سوشی", "کباب", "دیجیکالا food", "اسنپ فود", "snapp food", "snappfood", "zoodfoood", "zood food"),
        "transport" to listOf("اسنپ", "snapp", "تاکسی", "مترو", "اتوبوس", "بلیط", "پارکینگ", "بنزین", "سوخت", "جریمه", "uber", "lyft", "کرایه", "ایکس"),
        "health" to listOf("دارو", "داروخانه", "دکتر", "پزشک", "بیمارستان", "کلینیک", "دندانپزشک", "آزمایش", "ویزیت", "pharmacy", "hospital"),
        "entertainment" to listOf("سینما", "کنسرت", "تئاتر", "بازی", "گیم", "steam", "playstation", "netflix", "spotify", "یوتیوب", "اپل موزیک", "دیجی‌فای", "filimo", "فیلیمو", "aparat"),
        "education" to listOf("کتاب", "کتابخانه", "آموزش", "دوره", "مدرسه", "دانشگاه", "زبان", "مکالمه", "تدریس", "ielts", "toefl", "coursera", "udemy"),
        "shopping" to listOf("دیجیکالا", "دیجی کالا", "digikala", "ترب", "divar", "بازار", "مال", "خرید", "پوشاک", "لباس", "کفش", "موبایل", "لپ‌تاپ", "amazon", "zara", "شاپ", "shop", "store"),
        "home" to listOf("خانه", "اجاره", "قبض", "برق", "گاز", "آب", "تلفن", "اینترنت", "مبل", "لوازم", "تعمیر", "نظافت", "سرایدار"),
        "personal" to listOf("آرایشگاه", "سلمانی", "آرایشگر", "باشگاه", "ورزش", "gym", "ناخن", "میکاپ", "عطر", "لوازم آرایشی"),
        "income" to listOf("حقوق", "پورسانت", "فریلنس", "پروژه", "سود", "اجاره دریافتی", "کارمزد"),
    )

    // CATEGORY_KEYWORDS.<group>.push(...)
    private val pushed: Map<String, List<String>> = mapOf(
        "shopping" to listOf("ماشین", "خودرو", "گوشی", "لپ تاپ", "کامپیوتر", "ساعت", "طلا", "موتور", "دوچرخه", "تلویزیون", "یخچال", "ماشین لباسشویی"),
        "entertainment" to listOf("سفر", "مسافرت", "تور", "تعطیلات", "کیش", "شمال", "ترکیه", "دبی", "شمال", "ماه عسل"),
        "home" to listOf("رهن", "ودیعه", "جهیزیه", "وام مسکن", "بازسازی", "دکوراسیون"),
        "education" to listOf("کلاس", "کنکور", "دوره", "ارشد", "دکتری"),
        "health" to listOf("جراحی", "درمان", "ارتودنسی", "ایمپلنت")
    )

    private val extra: Map<String, List<String>> = mapOf(
        "food" to listOf("خوراکی", "ناهار", "نهار", "صبحانه", "شام خوری", "شام بیرون", "همبرگر", "برگر", "قهوه", "چای", "شیرینی", "میوه", "سوپرمارکت", "هایپر", "نوشابه", "جوجه", "چلوکباب", "کافه", "اسنپ فود", "ناهارخوری"),
        "transport" to listOf("تپسی", "tapsi", "tap30", "آژانس", "تاکسی اینترنتی", "قطار", "پرواز", "هواپیما", "عوارضی", "عوارض", "کارواش", "لاستیک", "روغن موتور", "بیمه بدنه", "بیمه شخص ثالث", "سرویس ماشین", "مترو", "کارت بلیط"),
        "health" to listOf("دوا", "قرص", "عینک", "سونوگرافی", "رادیولوژی", "فیزیوتراپی", "روانشناس", "واکسن", "درمانگاه", "بیمه تکمیلی", "لنز", "مکمل", "ویتامین"),
        "entertainment" to listOf("فیلم", "سریال", "پارک", "شهربازی", "پیک نیک", "گردش", "مهمانی", "تفریح", "هتل", "اقامتگاه", "کمپ", "ویلا", "پلی استیشن", "نت فلیکس", "تولد", "رستوران گردی", "کوهنوردی", "استخر", "سرگرمی"),
        "education" to listOf("دفتر", "خودکار", "لوازم تحریر", "شهریه", "ترم", "پایان نامه", "تحصیل", "آموزشگاه", "کارگاه", "ورکشاپ", "وبینار", "کلاس زبان", "اپلای", "آزمون"),
        "shopping" to listOf("خرید", "گوشی", "تلفن همراه", "لب تاپ", "تبلت", "هدفون", "هندزفری", "کتونی", "کیف", "مانتو", "پیراهن", "شلوار", "جواهر", "انگشتر", "گردنبند", "اتومبیل", "پراید", "پژو", "سمند", "کنسول", "دوربین", "مانیتور", "ماشین ظرفشویی", "جارو برقی", "مبلمان"),
        "home" to listOf("خانه", "منزل", "کرایه خانه", "پیش پرداخت", "شارژ ساختمان", "آشپزخانه", "فرش", "پرده", "کمد", "لوازم خانگی", "نظافتچی", "لوله کشی", "کولر", "بخاری", "پکیج", "آپارتمان", "مسکن", "ملک", "اتاق", "کابینت", "نقاشی ساختمان", "سرویس بهداشتی"),
        "personal" to listOf("سلمانی", "پیرایش", "اصلاح", "مانیکور", "ماساژ", "سالن", "شامپو", "ادکلن", "لیزر", "کاشت مو", "مدل مو", "رنگ مو", "ابرو", "پاکسازی پوست", "مربی", "کلاس ورزشی", "استخر شنا"),
        "income" to listOf("عیدی", "پاداش", "کمک هزینه", "بازگشت وجه", "دستمزد", "درآمد", "فروش", "سود سپرده", "کار اضافه", "اضافه کاری", "حق مأموریت", "حق ماموریت")
    )

    /** group → keywords, merged and de-duplicated (same order as the web object) */
    val map: LinkedHashMap<String, List<String>> by lazy {
        val out = LinkedHashMap<String, List<String>>()
        for ((group, kws) in base) out[group] = LinkedHashSet(kws + (pushed[group] ?: emptyList()) + (extra[group] ?: emptyList())).toList()
        out
    }

    private data class GroupCat(val keys: List<String>, val names: List<String>)

    // keyword groups don't always match the app's real category keys (fun / salary) or may have no category at all
    private val groupCat: Map<String, GroupCat> = mapOf(
        "entertainment" to GroupCat(listOf("fun", "entertainment"), listOf("سرگرمی", "تفریح")),
        "income" to GroupCat(listOf("salary", "income"), listOf("حقوق", "درآمد")),
        "home" to GroupCat(listOf("home"), listOf("خانه", "منزل", "مسکن")),
        "health" to GroupCat(listOf("health"), listOf("سلامت", "درمان", "بهداشت")),
        "education" to GroupCat(listOf("education"), listOf("آموزش", "تحصیل")),
        "personal" to GroupCat(listOf("personal"), listOf("شخصی", "زیبایی"))
    )

    private val genericWords = setOf("خرید", "شاپ", "shop", "store", "مال", "بازار")

    /** normalizes Persian/Arabic letters, half-spaces and common spoken forms so «خونه» matches «خانه» */
    fun normFa(t: String?): String = (t ?: "").lowercase()
        .replace('ي', 'ی').replace('ك', 'ک').replace("ـ", "").replace('\u200c', ' ')
        .replace("خونه", "خانه").replace("دندون", "دندان").replace("مهمونی", "مهمانی").replace("سلمونی", "سلمانی")
        .replace(Regex("\\s+"), " ").trim()

    /** generic words («خرید») rank below specific ones («خانه») on ties */
    fun kwScore(kw: String): Int = normFa(kw).length - (if (kw in genericWords) 3 else 0)

    /** [text] is already normFa'ed; «لپتاپ» also matches «لپ تاپ» */
    fun kwMatch(text: String, kw: String): Boolean {
        val k = normFa(kw)
        if (text.contains(k)) return true
        val ks = k.replace(" ", "")
        return ks.length >= 4 && text.replace(" ", "").contains(ks)
    }

    fun resolveKeywordCategory(group: String, cats: List<Category>): Category? {
        val g = groupCat[group] ?: GroupCat(listOf(group), emptyList())
        for (k in g.keys) cats.firstOrNull { it.key == k }?.let { return it }
        return cats.firstOrNull { c -> g.names.any { n -> normFa(c.name).contains(normFa(n)) } }
    }

    /** suggestCategoryFromNote(): the best keyword over all groups; only a category that exists in [cats] is suggested. */
    fun suggest(note: String, cats: List<Category>): Category? {
        if (note.trim().length < 2) return null
        val lower = normFa(note)
        var best: String? = null
        var bestScore = 0
        for ((group, words) in map) {
            for (kw in words) {
                if (kwMatch(lower, kw)) {
                    val score = kwScore(kw)
                    if (score > bestScore) { bestScore = score; best = group }
                }
            }
        }
        return best?.let { resolveKeywordCategory(it, cats) }
    }

    /** guessGoalCategoryKey(): the expense category whose (best-scoring) keyword appears in the goal title. */
    fun guessGoalCategoryKey(title: String, cats: List<Category>, fallbackKey: String): String {
        val text = normFa(title)
        var best: String? = null
        var bestLen = 0
        for ((group, kws) in map) {
            val c = resolveKeywordCategory(group, cats)?.takeIf { it.type == "expense" } ?: continue
            for (kw in kws) {
                val len = kwScore(kw)
                if (len > bestLen && kwMatch(text, kw)) { best = c.key; bestLen = len }
            }
        }
        return best ?: cats.firstOrNull { it.key == "shopping" && it.type == "expense" }?.key ?: fallbackKey
    }
}
