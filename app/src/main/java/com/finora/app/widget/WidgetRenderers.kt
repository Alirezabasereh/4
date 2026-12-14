package com.finora.app.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.finora.app.R
import com.finora.app.ui.common.FaGlyph
import com.finora.app.util.Fa
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

enum class WKind { OVERVIEW, BALANCE, RING, WEEK, BUDGET_BAR, TODAY, TOP_CATS, INSIGHT, QUICK, PACE, HEALTH }

private fun g(name: String): String = FaGlyph.byName[name] ?: FaGlyph.BRAIN

/** Draws every widget with the app's own design language: Vazirmatn, the same palette, rings and glass tiles. */
object WidgetRenderer {
    @Volatile private var fontsCache: WFonts? = null
    @Volatile private var logoCache: Bitmap? = null

    private fun fonts(ctx: Context): WFonts = fontsCache ?: WFonts(ctx).also { fontsCache = it }
    private fun logo(ctx: Context): Bitmap? = logoCache ?: BitmapFactory.decodeResource(ctx.resources, R.drawable.finora_logo)?.also { logoCache = it }

    fun render(ctx: Context, kind: WKind, wDp: Float, hDp: Float, m: WidgetModel): Bitmap {
        val dm = ctx.resources.displayMetrics
        // keep the bitmap well inside the RemoteViews transaction budget
        val k = min(min(dm.density, 3f), sqrt(900_000f / (wDp * hDp)))
        val bmp = Bitmap.createBitmap((wDp * k).roundToInt().coerceAtLeast(1), (hDp * k).roundToInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        val cv = Cv(bmp, k, WPal(m.light), fonts(ctx))
        if (!m.ok) signedOut(cv, logo(ctx))
        else when (kind) {
            WKind.OVERVIEW -> overview(cv, m, logo(ctx))
            WKind.BALANCE -> balance(cv, m, logo(ctx))
            WKind.RING -> ringWidget(cv, m)
            WKind.WEEK -> week(cv, m)
            WKind.BUDGET_BAR -> budgetBar(cv, m)
            WKind.TODAY -> today(cv, m)
            WKind.TOP_CATS -> topCats(cv, m)
            WKind.INSIGHT -> insight(cv, m)
            WKind.QUICK -> quick(cv)
            WKind.PACE -> pace(cv, m)
            WKind.HEALTH -> health(cv, m)
        }
        return bmp
    }

    // ───────────────────────── shared pieces ─────────────────────────

    private fun Cv.drawLogo(logo: Bitmap?, x: Float, y: Float, size: Float) {
        if (logo == null) return
        val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        c.drawBitmap(logo, null, RectF(px(x), px(y), px(x + size), px(y + size)), p)
    }

    private fun ringColors(pal: WPal, pct: Float): Triple<Int, Int, Int> = when {
        pct >= 90f -> Triple(0xFFFF9A5C.toInt(), 0xFFFF5D7D.toInt(), 0xFFFF2D6F.toInt())
        pct >= 70f -> Triple(0xFFFFD36B.toInt(), 0xFFFFB84D.toInt(), 0xFFFF8A3D.toInt())
        else -> Triple(pal.accent2, pal.accent1, pal.accent3)
    }

    private fun levelColor(pal: WPal, pct: Float) = if (pct >= 90f) pal.bad else if (pct >= 70f) pal.warn else pal.good

    /** The number in the largest font that still fits [maxW]. */
    private fun Cv.bigNumber(s: String, x: Float, y: Float, maxW: Float, size: Float, minSize: Float, color: Int, tf: android.graphics.Typeface, align: Paint.Align = Paint.Align.RIGHT): Float {
        val sz = fitSize(s, maxW, size, minSize, tf)
        text(s, x, y, sz, color, tf, align)
        return sz
    }

    private fun Cv.button(x: Float, y: Float, w: Float, h: Float, glyph: String, label: String, primary: Boolean, tone: Int) {
        val r = min(h / 2f, 16f)
        if (primary) {
            c.save()
            gradRR(x, y, w, h, r, intArrayOf(pal.accent1, pal.accent3), null, 135f)
            c.restore()
            c.drawCircle(px(x + w * .8f), px(y - h * .2f), px(h * .9f), blurPaintLocal(Color.WHITE.withAlpha(.10f), px(h * .35f)))
        } else {
            fillRR(x, y, w, h, r, tone.withAlpha(if (pal.light) .10f else .13f))
            strokeRR(x, y, w, h, r, tone.withAlpha(.26f), 1f)
        }
        val fg = if (primary) Color.WHITE else pal.text
        val size = fitSize(label, w - 30f, 10.5f, 8f, fonts.bold)
        val tw = measure(label, size, fonts.bold)
        val total = 12f + 5f + tw
        val cx = x + w / 2f
        icon(glyph, cx + total / 2f - 6f, y + h / 2f, 11.5f, if (primary) Color.WHITE else tone)
        text(label, cx + total / 2f - 17f, baseline(y + h / 2f, size, fonts.bold), size, fg, fonts.bold)
    }

    private fun blurPaintLocal(color: Int, sigmaPx: Float) = com.finora.app.ui.common.blurPaint(color, sigmaPx)

    private fun signedOut(cv: Cv, logo: Bitmap?) {
        cv.card()
        val cx = cv.w / 2f
        val s = min(34f, cv.h * .34f)
        cv.drawLogo(logo, cx - s / 2f, cv.h / 2f - s - 2f, s)
        val msg = "برای دیدن اطلاعات وارد فینورا شو"
        val sz = cv.fitSize(msg, cv.w - 28f, 11.5f, 8f, cv.fonts.semibold)
        cv.textC(msg, cx, cv.h / 2f + 14f, sz, cv.pal.muted, cv.fonts.semibold)
    }

    // ───────────────────────── 1. جامع (4×3) ─────────────────────────

    private fun overview(cv: Cv, m: WidgetModel, logo: Bitmap?) {
        val p = cv.pal; val f = cv.fonts
        val w = cv.w; val h = cv.h; val pad = 14f
        cv.card()

        // header: logo + title (right), date (left)
        cv.drawLogo(logo, w - pad - 22f, 10f, 22f)
        cv.text("فینورا", w - pad - 22f - 7f, cv.baseline(21f, 14f, f.extrabold), 14f, p.text, f.extrabold)
        cv.icon(g("calendar-days"), pad + 6f, 21f, 11f, p.accent2)
        cv.text(m.dateLabel, pad + 16f, cv.baseline(21f, 10.5f, f.medium), 10.5f, p.muted, f.medium, Paint.Align.LEFT)

        val bottomH = h * .22f
        val mainTop = 38f
        val mainBottom = h - bottomH - 2f
        val mainH = mainBottom - mainTop

        // ring
        val d = min(mainH, w * .34f)
        val cx = pad + d / 2f + 2f
        val cy = mainTop + mainH / 2f
        val (g1, g2, g3) = ringColors(p, m.usagePct)
        val thick = d / 2f * .17f
        cv.ring(cx, cy, d / 2f, thick, m.usagePct / 100f, g1, g2, g3)
        cv.disc(cx, cy, d / 2f - thick - 2.5f, g2)
        cv.textC("٪" + Fa.digits(m.usagePct.roundToInt()), cx, cy - d * .05f, d * .2f, p.text, f.black)
        cv.textC("پیشرفت ماه", cx, cy + d * .15f, d * .085f, p.muted, f.medium)

        // income / expense tiles
        val x0 = pad + d + 14f
        val rw = w - pad - x0
        val tilesH = mainH * .52f
        val tw = (rw - 8f) / 2f
        tileStat(cv, x0 + tw + 8f, mainTop, tw, tilesH, "درآمد ماهانه", m.income, p.good, g("arrow-trend-up"), m.balanceTrend)
        tileStat(cv, x0, mainTop, tw, tilesH, "هزینه ماهانه", m.expense, p.bad, g("arrow-trend-down"), m.expenseTrend)

        // last-7-days line with the latest value on a pill
        val ly = mainTop + tilesH + 14f
        val lh = mainBottom - ly - 10f
        if (lh > 14f) {
            cv.spark(m.expenseTrend, x0 + 2f, ly, rw - 6f, lh, p.accent2, p.accent1)
            val last = Fa.compact(m.expenseTrend.lastOrNull() ?: 0.0) + " تومان"
            val pw = cv.measure(last, 9f, f.bold) + 12f
            cv.fillRR(x0 + rw - pw - 2f, ly - 12f, pw, 15f, 7.5f, if (p.light) argb(.10f, 15, 23, 42) else argb(.45f, 0, 0, 0))
            cv.strokeRR(x0 + rw - pw - 2f, ly - 12f, pw, 15f, 7.5f, p.border, 1f)
            cv.textC(last, x0 + rw - pw / 2f - 2f, ly - 4.5f, 9f, p.text, f.bold)
        }

        // actions (the matching click areas are the bottom 22% in three equal cells)
        val gap = 8f
        val bw = (w - 2f * pad - 2f * gap) / 3f
        val bh = bottomH - 10f
        val by = h - bottomH + 1f
        cv.button(pad, by, bw, bh, g("receipt"), "تراکنش‌ها", false, p.accent2)
        cv.button(pad + bw + gap, by, bw, bh, g("chart-pie"), "گزارش‌ها", false, p.accent1)
        cv.button(pad + 2 * (bw + gap), by, bw, bh, g("plus"), "ثبت هزینه", true, p.accent3)
    }

    private fun tileStat(cv: Cv, x: Float, y: Float, w: Float, h: Float, label: String, value: Double, tone: Int, glyph: String, wave: List<Double>) {
        val p = cv.pal; val f = cv.fonts
        cv.tile(x, y, w, h, 14f, tone.withAlpha(if (p.light) .08f else .10f), tone.withAlpha(.22f))
        val ic = min(18f, h * .34f)
        cv.fillRR(x + w - 6f - ic, y + 6f, ic, ic, ic * .34f, tone.withAlpha(.20f))
        cv.icon(glyph, x + w - 6f - ic / 2f, y + 6f + ic / 2f, ic * .5f, tone)
        val ls = cv.fitSize(label, w - ic - 16f, 9f, 7f, f.medium)
        cv.text(label, x + w - 6f - ic - 4f, cv.baseline(y + 6f + ic / 2f, ls, f.medium), ls, p.muted, f.medium)
        val vs = cv.fitSize(Fa.plainMoney(value), w - 10f, 13.5f, 8f, f.extrabold)
        cv.textC(Fa.plainMoney(value), x + w / 2f, y + h * .58f, vs, p.text, f.extrabold)
        cv.textC("تومان", x + w / 2f, y + h * .58f + vs * .85f, 7.5f, p.muted, f.regular)
        if (h >= 66f && wave.size > 1) cv.spark(wave, x + 6f, y + h - 13f, w - 12f, 7f, tone.withAlpha(.5f), tone, true, false, 1.4f)
    }

    // ───────────────────────── 2. موجودی کل (4×2) ─────────────────────────

    private fun balance(cv: Cv, m: WidgetModel, logo: Bitmap?) {
        val p = cv.pal; val f = cv.fonts
        val w = cv.w; val h = cv.h; val pad = 14f
        cv.card()
        cv.drawLogo(logo, w - pad - 18f, 8f, 18f)
        cv.text("فینورا", w - pad - 18f - 6f, cv.baseline(17f, 12.5f, f.extrabold), 12.5f, p.text, f.extrabold)
        cv.text(m.dateLabel, pad, cv.baseline(17f, 10f, f.medium), 10f, p.muted, f.medium, Paint.Align.LEFT)

        val chipH = 28f
        val chipTop = h - 10f - chipH
        // balance block (right) + month trend (left)
        cv.text("موجودی کل", w - pad, cv.baseline(chipTop - 34f, 10f, f.medium), 10f, p.muted, f.medium)
        val num = Fa.plainMoney(m.balance)
        val sz = cv.fitSize(num, w * .5f - 36f, 24f, 13f, f.black)
        val nw = cv.measure(num, sz, f.black)
        val by = chipTop - 8f
        cv.text(num, w - pad, by, sz, p.text, f.black)
        cv.text("تومان", w - pad - nw - 5f, by - 1f, 10f, p.muted, f.medium)
        if (m.balanceTrend.size > 1) cv.spark(m.balanceTrend, pad + 4f, 30f, w * .34f, chipTop - 42f, p.accent1, p.accent2)

        val cw = (w - 3f * pad) / 2f
        chip(cv, pad + cw + pad, chipTop, cw, chipH, "درآمد ماهانه", m.income, p.good, g("arrow-trend-up"))
        chip(cv, pad, chipTop, cw, chipH, "هزینه ماهانه", m.expense, p.bad, g("arrow-trend-down"))
    }

    private fun chip(cv: Cv, x: Float, y: Float, w: Float, h: Float, label: String, value: Double, tone: Int, glyph: String) {
        val p = cv.pal; val f = cv.fonts
        cv.tile(x, y, w, h, 12f)
        cv.icon(glyph, x + w - 14f, y + h / 2f, 12f, tone)
        cv.text(label, x + w - 26f, cv.baseline(y + h * .32f, 8.5f, f.medium), 8.5f, p.muted, f.medium)
        val s = Fa.plainMoney(value)
        val sz = cv.fitSize(s, w - 70f, 12f, 8f, f.extrabold)
        val vw = cv.measure(s, sz, f.extrabold)
        cv.text(s, x + w - 26f, cv.baseline(y + h * .72f, sz, f.extrabold), sz, p.text, f.extrabold)
        cv.text("تومان", x + w - 26f - vw - 4f, cv.baseline(y + h * .72f, 8f, f.regular), 8f, p.muted, f.regular)
    }

    // ───────────────────────── 3. پیشرفت ماه (2×2) ─────────────────────────

    private fun ringWidget(cv: Cv, m: WidgetModel) {
        val p = cv.pal; val f = cv.fonts
        val w = cv.w; val h = cv.h
        cv.card()
        cv.text("پیشرفت ماه", w - 12f, cv.baseline(17f, 10.5f, f.extrabold), 10.5f, p.text, f.extrabold)
        cv.icon(g("calendar-days"), 16f, 17f, 10f, p.accent2)
        val cx = w / 2f
        val r = min(w / 2f - 14f, (h - 52f) / 2f).coerceAtLeast(18f)
        val cy = 28f + (h - 28f - 22f) / 2f
        val (g1, g2, g3) = ringColors(p, m.usagePct)
        val thick = r * .17f
        cv.ring(cx, cy, r, thick, m.usagePct / 100f, g1, g2, g3)
        cv.disc(cx, cy, r - thick - 2f, g2)
        cv.textC("٪" + Fa.digits(m.usagePct.roundToInt()), cx, cy - r * .1f, r * .46f, p.text, f.black)
        cv.textC("از بودجه ماه", cx, cy + r * .36f, r * .19f, p.muted, f.medium)
        val rem = "باقی‌مانده " + Fa.compact(m.remaining)
        cv.textC(rem, cx, h - 10f, cv.fitSize(rem, w - 20f, 9.5f, 7f, f.semibold), p.muted, f.semibold)
    }

    // ───────────────────────── 4. هفته جاری (4×2) ─────────────────────────

    private fun week(cv: Cv, m: WidgetModel) {
        val p = cv.pal; val f = cv.fonts
        val w = cv.w; val h = cv.h; val pad = 14f
        cv.card()
        cv.fillRR(w - pad - 24f, 10f, 24f, 24f, 9f, p.accent2.withAlpha(.16f))
        cv.icon(g("chart-simple"), w - pad - 12f, 22f, 11f, p.accent2)
        cv.text("هفته جاری", w - pad - 30f, cv.baseline(22f, 13f, f.extrabold), 13f, p.text, f.extrabold)

        // totals (right column)
        val tx = w - pad
        var ty = 52f
        for ((label, value, col) in listOf(Triple("درآمد", m.weekIncomeTotal, p.good), Triple("هزینه", m.weekExpenseTotal, p.bad))) {
            cv.circle(tx - 4f, ty - 1f, 3.5f, col)
            cv.text(label, tx - 12f, cv.baseline(ty - 1f, 9.5f, f.medium), 9.5f, p.muted, f.medium)
            val s = Fa.plainMoney(value)
            val sz = cv.fitSize(s, 78f, 12f, 8f, f.extrabold)
            val vw = cv.measure(s, sz, f.extrabold)
            cv.text(s, tx - 46f, cv.baseline(ty - 1f, sz, f.extrabold), sz, p.text, f.extrabold)
            cv.text("تومان", tx - 46f - vw - 4f, cv.baseline(ty - 1f, 7.5f, f.regular), 7.5f, p.muted, f.regular)
            ty += 24f
        }
        // bars (left): Saturday is the right-most bar
        val bx = pad
        val bw = w - 2f * pad - 150f
        val top = 20f
        val bottom = h - 24f
        val maxV = max(m.weekExpense.maxOrNull() ?: 0.0, 1.0)
        val slot = bw / 7f
        val barW = slot * .56f
        val labels = listOf("ش", "ی", "د", "س", "چ", "پ", "ج")
        cv.fillRR(bx, bottom + 0.5f, bw, 1f, .5f, p.track)
        for (i in 0..6) {
            val x = bx + bw - (i + 1) * slot + (slot - barW) / 2f
            val v = m.weekExpense[i]
            val bh = if (v > 0) max(4f, ((bottom - top) * v / maxV).toFloat()) else 3f
            val isToday = i == m.todayIndex
            val c1 = if (isToday) p.accent3 else p.accent2
            val c2 = if (isToday) p.accent1 else p.accent1
            if (v > 0) {
                cv.c.drawCircle(cv.px(x + barW / 2f), cv.px(bottom - bh / 2f), cv.px(barW * .9f), blurPaintLocal(c2.withAlpha(.30f), cv.px(4f)))
                cv.gradRR(x, bottom - bh, barW, bh, barW / 2.4f, intArrayOf(c1, c2), null, 180f)
            } else cv.fillRR(x, bottom - bh, barW, bh, barW / 2.4f, p.track)
            cv.textC(labels[i], x + barW / 2f, bottom + 11f, 9f, if (isToday) p.text else p.muted, if (isToday) f.bold else f.medium)
        }
    }

    // ───────────────────────── 5. بودجه ماه (4×1) ─────────────────────────

    private fun budgetBar(cv: Cv, m: WidgetModel) {
        val p = cv.pal; val f = cv.fonts
        val w = cv.w; val h = cv.h; val pad = 14f
        cv.card(22f)
        val col = levelColor(p, m.usagePct)
        cv.fillRR(w - pad - 20f, 9f, 20f, 20f, 7f, p.accent1.withAlpha(.18f))
        cv.icon(g("bullseye"), w - pad - 10f, 19f, 10f, p.accent2)
        cv.text("بودجه ماه ${m.monthName}", w - pad - 26f, cv.baseline(19f, 12f, f.extrabold), 12f, p.text, f.extrabold)
        cv.text("٪" + Fa.digits(m.usagePct.roundToInt()) + " مصرف شده", pad, cv.baseline(19f, 10f, f.bold), 10f, col, f.bold, Paint.Align.LEFT)
        val (c1, c2) = if (m.usagePct >= 90f) p.bad to 0xFFFF9A5C.toInt() else if (m.usagePct >= 70f) p.warn to 0xFFFFD36B.toInt() else p.accent1 to p.accent2
        cv.progress(pad, 32f, w - 2f * pad, 7f, m.usagePct / 100f, c1, c2)
        val spent = Fa.plainMoney(m.expense) + " تومان"
        cv.text(spent, w - pad, cv.baseline(h - 11f, 10f, f.bold), 10f, p.text, f.bold)
        cv.text("از " + Fa.plainMoney(m.budgetBase) + " تومان", pad, cv.baseline(h - 11f, 9.5f, f.medium), 9.5f, p.muted, f.medium, Paint.Align.LEFT)
    }

    // ───────────────────────── 6. خلاصه امروز (3×2) ─────────────────────────

    private fun today(cv: Cv, m: WidgetModel) {
        val p = cv.pal; val f = cv.fonts
        val w = cv.w; val h = cv.h; val pad = 14f
        cv.card()
        cv.fillRR(w - pad - 22f, 10f, 22f, 22f, 8f, p.accent2.withAlpha(.16f))
        cv.icon(g("calendar-days"), w - pad - 11f, 21f, 10f, p.accent2)
        cv.text("خلاصه امروز", w - pad - 28f, cv.baseline(21f, 12.5f, f.extrabold), 12.5f, p.text, f.extrabold)
        cv.fillRR(pad, 38f, w - 2f * pad, 1f, .5f, p.border)

        val colW = (w - 2f * pad) / 2f
        val items = listOf(Triple("درآمد امروز", m.todayIncome, p.good) to g("arrow-trend-up"), Triple("هزینه امروز", m.todayExpense, p.bad) to g("arrow-trend-down"))
        items.forEachIndexed { i, (t, glyph) ->
            val (label, value, col) = t
            val rx = w - pad - i * colW - (if (i == 0) 4f else 10f)
            cv.icon(glyph, rx - 6f, 52f, 12f, col)
            cv.text(label, rx - 16f, cv.baseline(52f, 9.5f, f.medium), 9.5f, p.muted, f.medium)
            val s = Fa.plainMoney(value)
            val sz = cv.fitSize(s, colW - 18f, 15f, 9f, f.black)
            cv.text(s, rx, cv.baseline(72f, sz, f.black), sz, p.text, f.black)
            cv.text("تومان", rx, cv.baseline(84f, 8f, f.regular), 8f, p.muted, f.regular)
        }
        cv.fillRR(w / 2f, 46f, 1f, 42f, .5f, p.border)
        val a = m.allowance
        if (a != null && h >= 104f) {
            val s = "سقف امروز " + Fa.compact(a)
            cv.textC(s, w / 2f, h - 11f, 9f, p.muted, f.semibold)
        }
    }

    // ───────────────────────── 7. بیشترین هزینه‌ها (3×2 / 4×2) ─────────────────────────

    private fun topCats(cv: Cv, m: WidgetModel) {
        val p = cv.pal; val f = cv.fonts
        val w = cv.w; val h = cv.h; val pad = 14f
        cv.card()
        cv.text("بیشترین هزینه‌ها", w - pad, cv.baseline(20f, 12.5f, f.extrabold), 12.5f, p.text, f.extrabold)
        val d = min(h - 34f, w * .42f)
        val cx = pad + d / 2f + 2f
        val cy = 26f + (h - 26f) / 2f - 2f
        val thick = d * .17f
        val parts = m.topCats.map { it.amount to it.color } + (
            if (m.topTotal - m.topCats.sumOf { it.amount } > 0.5) listOf((m.topTotal - m.topCats.sumOf { it.amount }) to p.muted) else emptyList()
        )
        cv.donut(cx, cy, d / 2f, thick, parts, m.topTotal)
        cv.textC(Fa.compact(m.topTotal), cx, cy - 4f, cv.fitSize(Fa.compact(m.topTotal), d - thick * 2f - 6f, 12f, 8f, f.black), p.text, f.black)
        cv.textC("تومان", cx, cy + 8f, 7.5f, p.muted, f.regular)

        if (m.topCats.isEmpty()) {
            cv.textC("هنوز هزینه‌ای ثبت نشده", (pad + d + 8f + w - pad) / 2f, h / 2f + 6f, 10f, p.muted, f.medium)
            return
        }
        val lx = pad + d + 16f
        var y = 44f
        val step = min(22f, (h - 52f) / 3f)
        for (cat in m.topCats) {
            cv.circle(w - pad - 3.5f, y - 1f, 3.5f, cat.color)
            val name = cat.name
            val nsz = cv.fitSize(name, w - pad - 14f - lx - 32f, 10.5f, 8f, f.semibold)
            cv.text(name, w - pad - 12f, cv.baseline(y - 1f, nsz, f.semibold), nsz, p.text, f.semibold)
            cv.text("٪" + Fa.digits(cat.pct.roundToInt()), lx, cv.baseline(y - 1f, 10f, f.bold), 10f, p.muted, f.bold, Paint.Align.LEFT)
            y += step
        }
    }

    // ───────────────────────── 8. بینش مالی (3×2 / 4×2) ─────────────────────────

    private fun insight(cv: Cv, m: WidgetModel) {
        val p = cv.pal; val f = cv.fonts
        val w = cv.w; val h = cv.h; val pad = 14f
        cv.card(tint = p.accent3)
        cv.fillRR(w - pad - 24f, 10f, 24f, 24f, 9f, p.accent1.withAlpha(.20f))
        cv.icon(g("wand-magic-sparkles"), w - pad - 12f, 22f, 11f, p.accent2)
        cv.text("بینش مالی", w - pad - 30f, cv.baseline(22f, 13f, f.extrabold), 13f, p.text, f.extrabold)
        val lines = if (h >= 130f) 5 else 3
        cv.paragraph(m.insightText, w - pad, 40f, w - 2f * pad, if (w >= 250f) 11f else 10.5f, p.text, f.medium, lines, 1.3f)
        val better = m.trendBetter
        if (better != null) {
            val col = if (better) p.good else p.bad
            val s = "روند کلی: " + (if (better) "بهتر از ماه قبل" else "بدتر از ماه قبل")
            cv.icon(g(if (better) "arrow-trend-down" else "arrow-trend-up"), w - pad - 5f, h - 12f, 10f, col)
            cv.text(s, w - pad - 14f, cv.baseline(h - 12f, 9.5f, f.semibold), 9.5f, col, f.semibold)
        }
    }

    // ───────────────────────── 9. دسترسی سریع (4×1) ─────────────────────────

    private fun quick(cv: Cv) {
        val p = cv.pal; val f = cv.fonts
        val w = cv.w; val h = cv.h
        cv.card(22f)
        val pad = 10f; val gap = 7f
        val bw = (w - 2f * pad - 3f * gap) / 4f
        val by = 9f; val bh = h - 18f
        // physical left → right (the right-most is the main action in RTL)
        val defs = listOf(
            Triple("بودجه", g("wallet"), p.accent1), Triple("گزارش‌ها", g("chart-pie"), p.accent2),
            Triple("ثبت درآمد", g("arrow-trend-up"), p.good), Triple("ثبت هزینه", g("plus"), p.accent3)
        )
        defs.forEachIndexed { i, (label, glyph, tone) ->
            val x = pad + i * (bw + gap)
            val primary = i == 3
            val r = 14f
            if (primary) {
                cv.gradRR(x, by, bw, bh, r, intArrayOf(p.accent1, p.accent3), null, 135f)
            } else {
                cv.fillRR(x, by, bw, bh, r, tone.withAlpha(if (p.light) .10f else .13f))
                cv.strokeRR(x, by, bw, bh, r, tone.withAlpha(.26f), 1f)
            }
            cv.icon(glyph, x + bw / 2f, by + bh * .36f, 13f, if (primary) Color.WHITE else tone)
            cv.textC(label, x + bw / 2f, by + bh * .74f, cv.fitSize(label, bw - 8f, 9.5f, 7f, f.bold), if (primary) Color.WHITE else p.text, f.bold)
        }
    }

    // ───────────────────────── 10. مسیر ماه (4×2) ─────────────────────────

    private fun pace(cv: Cv, m: WidgetModel) {
        val p = cv.pal; val f = cv.fonts
        val w = cv.w; val h = cv.h; val pad = 14f
        val pc = m.pace
        cv.card()
        cv.fillRR(w - pad - 24f, 10f, 24f, 24f, 9f, p.accent2.withAlpha(.16f))
        cv.icon(g("route"), w - pad - 12f, 22f, 11f, p.accent2)
        cv.text("مسیر ماه", w - pad - 30f, cv.baseline(22f, 13f, f.extrabold), 13f, p.text, f.extrabold)
        if (pc == null) {
            cv.paragraph("برای این ماه هنوز بودجه‌ای نداری. بعد از ثبت درآمد یا موجودی اولیه، مسیر هزینه‌ها اینجا ساخته می‌شه.", w - pad, 44f, w - 2f * pad, 10.5f, p.muted, f.medium, 3)
            return
        }
        val col = when (pc.status) { "bad" -> p.bad; "warn" -> p.warn; else -> p.good }
        // pill
        val pw = cv.measure(pc.pill, 9f, f.bold) + 22f
        cv.fillRR(pad, 12f, pw, 20f, 10f, col.withAlpha(.14f))
        cv.strokeRR(pad, 12f, pw, 20f, 10f, col.withAlpha(.34f), 1f)
        cv.circle(pad + pw - 9f, 22f, 2.6f, col)
        cv.text(pc.pill, pad + pw - 15f, cv.baseline(22f, 9f, f.bold), 9f, col, f.bold)

        // chart (left)
        val cx0 = pad; val cw = w * .44f; val cy0 = 44f; val ch = h - 44f - 14f
        val yMax = max(max(pc.budget, pc.projected), pc.spent) * 1.04
        fun X(d: Int) = cx0 + cw * d / pc.md
        fun Y(v: Double) = cy0 + ch - (v / yMax * ch).toFloat()
        cv.fillRR(cx0, cy0 + ch, cw, 1f, .5f, p.track)
        // ideal (dashed)
        val ideal = Path()
        for (d in 0..pc.md) { val px = cv.px(X(d)); val py = cv.px(Y(pc.ideal(d))); if (d == 0) ideal.moveTo(px, py) else ideal.lineTo(px, py) }
        val dash = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = cv.px(1.2f); color = if (p.light) argb(.42f, 15, 23, 42) else argb(.55f, 255, 255, 255)
            pathEffect = android.graphics.DashPathEffect(floatArrayOf(cv.px(4f), cv.px(3.5f)), 0f)
        }
        cv.c.drawPath(ideal, dash)
        // actual
        val vals = (0..pc.td).map { pc.cum[it] }
        val actual = Path()
        val area = Path()
        for (d in 0..pc.td) { val px = cv.px(X(d)); val py = cv.px(Y(pc.cum[d])); if (d == 0) { actual.moveTo(px, py); area.moveTo(px, cv.px(cy0 + ch)); area.lineTo(px, py) } else { actual.lineTo(px, py); area.lineTo(px, py) } }
        area.lineTo(cv.px(X(pc.td)), cv.px(cy0 + ch)); area.close()
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = android.graphics.LinearGradient(0f, cv.px(cy0), 0f, cv.px(cy0 + ch), col.withAlpha(.30f), col.withAlpha(0f), android.graphics.Shader.TileMode.CLAMP) }
        cv.c.drawPath(area, fill)
        cv.c.drawPath(actual, com.finora.app.ui.common.blurPaint(col.withAlpha(.6f), cv.px(2.6f), true, cv.px(2.2f), true))
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = cv.px(2.2f); strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
            shader = android.graphics.LinearGradient(cv.px(cx0), 0f, cv.px(max(X(pc.td), cx0 + 1f)), 0f, p.accent2, col, android.graphics.Shader.TileMode.CLAMP)
        }
        cv.c.drawPath(actual, line)
        // forecast dots + today dot
        val ax = X(pc.td); val ay = Y(pc.spent); val bx = X(pc.md); val by = Y(pc.projected)
        val steps = max(1, ((bx - ax) / 5f).toInt())
        for (i in 0..steps) cv.circle(ax + (bx - ax) * i / steps, ay + (by - ay) * i / steps, 1.1f, col)
        cv.circle(bx, by, 2.4f, col)
        cv.c.drawCircle(cv.px(ax), cv.px(ay), cv.px(7f), com.finora.app.ui.common.blurPaint(col.withAlpha(.55f), cv.px(3f)))
        cv.circle(ax, ay, 4f, 0xFF0B1020.toInt())
        cv.circle(ax, ay, 2.6f, col)

        // text (right)
        val tx = w - pad
        val tw = w - pad - (cx0 + cw + 12f)
        val usedH = cv.paragraph(pc.headline, tx, 44f, tw, 11f, p.text, f.extrabold, 2, 1.25f)
        cv.paragraph("پیش‌بینی پایان ماه: " + Fa.compact(pc.projected) + " از " + Fa.compact(pc.budget), tx, 44f + usedH + 4f, tw, 9.5f, p.muted, f.medium, 2, 1.3f)
    }

    // ───────────────────────── 11. سلامت مالی (2×2) ─────────────────────────

    private fun health(cv: Cv, m: WidgetModel) {
        val p = cv.pal; val f = cv.fonts
        val w = cv.w; val h = cv.h
        cv.card()
        cv.text("سلامت مالی", w - 12f, cv.baseline(17f, 10.5f, f.extrabold), 10.5f, p.text, f.extrabold)
        cv.icon(g("heart-pulse"), 16f, 17f, 10f, p.warn)
        val cx = w / 2f
        val r = min(w / 2f - 16f, (h - 40f) * .8f).coerceAtLeast(20f)
        val cy = h - 26f
        val thick = r * .2f
        val rect = RectF(cv.px(cx - r + thick / 2f), cv.px(cy - r + thick / 2f), cv.px(cx + r - thick / 2f), cv.px(cy + r - thick / 2f))
        val arcP = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = cv.px(thick); strokeCap = Paint.Cap.ROUND; color = p.track }
        cv.c.drawArc(rect, 180f, 180f, false, arcP)
        val sc = m.healthScore
        if (sc != null) {
            cv.c.drawArc(rect, 180f, 180f * sc / 100f, false, com.finora.app.ui.common.blurPaint(m.healthColor.withAlpha(.6f), cv.px(thick * .3f), true, cv.px(thick), true))
            arcP.color = m.healthColor
            cv.c.drawArc(rect, 180f, 180f * sc / 100f, false, arcP)
        }
        cv.textC(sc?.let { Fa.digits(it) } ?: "--", cx, cy - r * .32f, r * .62f, p.text, f.black)
        cv.textC(m.healthLabel, cx, cy + 12f, cv.fitSize(m.healthLabel, w - 20f, 10f, 7f, f.bold), if (sc != null) m.healthColor else p.muted, f.bold)
    }
}
