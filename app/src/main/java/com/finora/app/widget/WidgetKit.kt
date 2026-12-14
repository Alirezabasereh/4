package com.finora.app.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.res.ResourcesCompat
import com.finora.app.R
import com.finora.app.ui.common.blurPaint
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

fun argb(a: Float, r: Int, g: Int, b: Int): Int = Color.argb((a * 255).roundToInt().coerceIn(0, 255), r, g, b)
fun Int.withAlpha(a: Float): Int = Color.argb((a * 255).roundToInt().coerceIn(0, 255), Color.red(this), Color.green(this), Color.blue(this))
fun mix(a: Int, pct: Float, b: Int): Int = Color.rgb(
    (Color.red(a) * pct + Color.red(b) * (1 - pct)).roundToInt(), (Color.green(a) * pct + Color.green(b) * (1 - pct)).roundToInt(),
    (Color.blue(a) * pct + Color.blue(b) * (1 - pct)).roundToInt()
)

/** The app's design tokens (Theme.kt) as plain ARGB ints for Canvas drawing. */
class WPal(val light: Boolean) {
    val text = if (light) 0xFF0F172A.toInt() else 0xFFF8FAFC.toInt()
    val muted = if (light) 0xFF566074.toInt() else argb(.70f, 248, 250, 252)
    val accent1 = if (light) 0xFF5A49F2.toInt() else 0xFF6A5CFF.toInt()
    val accent2 = if (light) 0xFF0A88AD.toInt() else 0xFF00D2FF.toInt()
    val accent3 = if (light) 0xFFD6247F.toInt() else 0xFFFF3CAC.toInt()
    val good = if (light) 0xFF0E9F6E.toInt() else 0xFF18E6A6.toInt()
    val warn = if (light) 0xFFC2700A.toInt() else 0xFFFFB84D.toInt()
    val bad = if (light) 0xFFD92D52.toInt() else 0xFFFF5D7D.toInt()
    val cardTop = if (light) 0xFFFFFFFF.toInt() else 0xFF191640.toInt()
    val cardBottom = if (light) 0xFFEDF0FA.toInt() else 0xFF0A0F21.toInt()
    val border = if (light) argb(.11f, 15, 23, 42) else argb(.13f, 255, 255, 255)
    val tile = if (light) 0xFFF3F5FB.toInt() else argb(.06f, 255, 255, 255)
    val tileBorder = if (light) argb(.08f, 15, 23, 42) else argb(.08f, 255, 255, 255)
    val track = if (light) argb(.10f, 15, 23, 42) else argb(.10f, 248, 250, 252)
    val discTop = if (light) 0xFFFFFFFF.toInt() else 0xFF111827.toInt()
    val discBottom = if (light) 0xFFEDF0FA.toInt() else 0xFF070B17.toInt()
}

class WFonts(ctx: Context) {
    private val c = ctx.applicationContext
    private fun f(id: Int): Typeface = ResourcesCompat.getFont(c, id) ?: Typeface.DEFAULT
    val regular = f(R.font.vazirmatn_regular)
    val medium = f(R.font.vazirmatn_medium)
    val semibold = f(R.font.vazirmatn_semibold)
    val bold = f(R.font.vazirmatn_bold)
    val extrabold = f(R.font.vazirmatn_extrabold)
    val black = f(R.font.vazirmatn_black)
    val fa = f(R.font.fa_solid)
}

private const val RLM = "\u200F"   // right-to-left mark: makes Persian + number strings lay out right-to-left

/**
 * A tiny Canvas toolkit. Every coordinate / size is in dp; [k] converts to the bitmap's pixels, so a widget
 * is laid out once and stays sharp at any density.
 */
class Cv(val bmp: Bitmap, val k: Float, val pal: WPal, val fonts: WFonts) {
    val c = Canvas(bmp)
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    val w: Float get() = bmp.width / k
    val h: Float get() = bmp.height / k
    fun px(v: Float) = v * k

    // ───── shapes ─────
    fun fillRR(x: Float, y: Float, w: Float, h: Float, r: Float, color: Int) {
        p.reset(); p.isAntiAlias = true; p.color = color
        c.drawRoundRect(RectF(px(x), px(y), px(x + w), px(y + h)), px(r), px(r), p)
    }

    /** CSS `linear-gradient(angle, …)` filling a rounded rect (angle: 180 = top→bottom, 90 = left→right, 135 = diagonal). */
    fun gradRR(x: Float, y: Float, w: Float, h: Float, r: Float, colors: IntArray, pos: FloatArray? = null, angle: Float = 180f) {
        p.reset(); p.isAntiAlias = true
        p.shader = linear(x, y, w, h, colors, pos, angle)
        c.drawRoundRect(RectF(px(x), px(y), px(x + w), px(y + h)), px(r), px(r), p)
        p.shader = null
    }

    fun linear(x: Float, y: Float, w: Float, h: Float, colors: IntArray, pos: FloatArray?, angle: Float): Shader {
        val a = Math.toRadians(angle.toDouble())
        val dx = sin(a).toFloat(); val dy = -cos(a).toFloat()
        val len = abs(w * dx) + abs(h * dy)
        val cx = x + w / 2f; val cy = y + h / 2f
        return LinearGradient(px(cx - dx * len / 2f), px(cy - dy * len / 2f), px(cx + dx * len / 2f), px(cy + dy * len / 2f), colors, pos, Shader.TileMode.CLAMP)
    }

    fun strokeRR(x: Float, y: Float, w: Float, h: Float, r: Float, color: Int, width: Float = 1f) {
        p.reset(); p.isAntiAlias = true; p.style = Paint.Style.STROKE; p.strokeWidth = px(width); p.color = color
        val half = px(width) / 2f
        c.drawRoundRect(RectF(px(x) + half, px(y) + half, px(x + w) - half, px(y + h) - half), px(r), px(r), p)
    }

    fun circle(cx: Float, cy: Float, r: Float, color: Int) {
        p.reset(); p.isAntiAlias = true; p.color = color
        c.drawCircle(px(cx), px(cy), px(r), p)
    }

    fun ringStroke(cx: Float, cy: Float, r: Float, width: Float, color: Int) {
        p.reset(); p.isAntiAlias = true; p.style = Paint.Style.STROKE; p.strokeWidth = px(width); p.color = color
        c.drawCircle(px(cx), px(cy), px(r), p)
    }

    /** Soft coloured light (CSS radial-gradient glow). */
    fun glow(cx: Float, cy: Float, r: Float, color: Int) {
        p.reset(); p.isAntiAlias = true
        p.shader = RadialGradient(px(cx), px(cy), px(r), color, color.withAlpha(0f), Shader.TileMode.CLAMP)
        c.drawCircle(px(cx), px(cy), px(r), p)
        p.shader = null
    }

    /** A genuinely blurred circle (needs the software canvas of a Bitmap — which is what this is). */
    fun blurDot(cx: Float, cy: Float, r: Float, color: Int, sigma: Float) {
        c.drawCircle(px(cx), px(cy), px(r), blurPaint(color, sigma * k))
    }

    /** The widget's glass card: indigo gradient body, soft colour clouds, hairline border. */
    fun card(r: Float = 26f, tint: Int? = null) {
        val cardPath = Path().apply { addRoundRect(RectF(0f, 0f, bmp.width.toFloat(), bmp.height.toFloat()), px(r), px(r), Path.Direction.CW) }
        c.save()
        c.clipPath(cardPath)
        gradRR(0f, 0f, w, h, r, intArrayOf(pal.cardTop, pal.cardBottom), null, 160f)
        val t = tint ?: pal.accent1
        glow(w * .92f, -h * .08f, max(w, h) * .62f, t.withAlpha(if (pal.light) .16f else .34f))
        glow(w * .06f, h * 1.05f, max(w, h) * .55f, pal.accent2.withAlpha(if (pal.light) .12f else .20f))
        c.restore()
        strokeRR(0f, 0f, w, h, r, pal.border, 1f)
    }

    fun tile(x: Float, y: Float, w: Float, h: Float, r: Float = 16f, fill: Int = pal.tile, border: Int = pal.tileBorder) {
        fillRR(x, y, w, h, r, fill)
        strokeRR(x, y, w, h, r, border, 1f)
    }

    // ───── text ─────
    private fun setText(size: Float, color: Int, tf: Typeface, align: Paint.Align) {
        p.reset(); p.isAntiAlias = true; p.typeface = tf; p.textSize = px(size); p.color = color; p.textAlign = align
    }

    /** Draws [s] with its baseline at [y]; with the default RIGHT alignment [x] is the right edge (RTL start). Returns the width (dp). */
    fun text(s: String, x: Float, y: Float, size: Float, color: Int, tf: Typeface, align: Paint.Align = Paint.Align.RIGHT): Float {
        setText(size, color, tf, align)
        val str = RLM + s
        c.drawText(str, px(x), px(y), p)
        return p.measureText(str) / k
    }

    fun measure(s: String, size: Float, tf: Typeface): Float { setText(size, 0, tf, Paint.Align.LEFT); return p.measureText(RLM + s) / k }

    /** Baseline that vertically centres text of [size] on [cy]. */
    fun baseline(cy: Float, size: Float, tf: Typeface): Float {
        setText(size, 0, tf, Paint.Align.LEFT)
        val fm = p.fontMetrics
        return cy - (fm.ascent + fm.descent) / 2f / k
    }

    fun textC(s: String, cx: Float, cy: Float, size: Float, color: Int, tf: Typeface): Float =
        text(s, cx, baseline(cy, size, tf), size, color, tf, Paint.Align.CENTER)

    /** Shrinks the font until [s] fits in [maxW] (never below [minSize]); returns the size used. */
    fun fitSize(s: String, maxW: Float, size: Float, minSize: Float, tf: Typeface): Float {
        var sz = size
        while (sz > minSize && measure(s, sz, tf) > maxW) sz -= 0.5f
        return sz
    }

    /** Wrapped paragraph (RTL, start-aligned = right); returns the height used (dp). */
    fun paragraph(s: String, rightX: Float, topY: Float, width: Float, size: Float, color: Int, tf: Typeface, maxLines: Int, lineMult: Float = 1.25f): Float {
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = tf; textSize = px(size); this.color = color }
        val layout = StaticLayout.Builder.obtain(s, 0, s.length, tp, px(width).toInt())
            .setAlignment(Layout.Alignment.ALIGN_NORMAL).setTextDirection(TextDirectionHeuristics.RTL)
            .setMaxLines(maxLines).setEllipsize(TextUtils.TruncateAt.END).setLineSpacing(0f, lineMult).build()
        c.save()
        c.translate(px(rightX - width), px(topY))
        layout.draw(c)
        c.restore()
        return layout.height / k
    }

    /** A Font Awesome glyph centred on ([cx], [cy]). */
    fun icon(glyph: String, cx: Float, cy: Float, size: Float, color: Int) {
        setText(size, color, fonts.fa, Paint.Align.CENTER)
        val fm = p.fontMetrics
        c.drawText(glyph, px(cx), px(cy) - (fm.ascent + fm.descent) / 2f, p)
    }

    // ───── charts ─────

    /** Budget ring: arc band cyan→violet→pink (or the amber / red palettes), blurred glow, caps. */
    fun ring(cx: Float, cy: Float, r: Float, thick: Float, frac: Float, g1: Int, g2: Int, g3: Int) {
        val rect = RectF(px(cx - r + thick / 2f), px(cy - r + thick / 2f), px(cx + r - thick / 2f), px(cy + r - thick / 2f))
        p.reset(); p.isAntiAlias = true; p.style = Paint.Style.STROKE; p.strokeWidth = px(thick); p.color = pal.track
        c.drawArc(rect, 0f, 360f, false, p)
        val f = frac.coerceIn(0f, 1f)
        if (f <= 0f) return
        // glow under the arc
        c.drawArc(rect, -90f, 360f * f, false, blurPaint(g2.withAlpha(.7f), px(thick * .28f), true, px(thick)))
        val sweep = SweepGradient(px(cx), px(cy), intArrayOf(g1, g2, g3, g3), floatArrayOf(0f, .55f * f, f, 1f))
        val m = Matrix(); m.setRotate(-90f, px(cx), px(cy)); sweep.setLocalMatrix(m)
        p.reset(); p.isAntiAlias = true; p.style = Paint.Style.STROKE; p.strokeWidth = px(thick); p.shader = sweep
        c.drawArc(rect, -90f, 360f * f, false, p)
        p.shader = null
        // caps
        val cr = thick * .48f
        val rr = r - thick / 2f
        circle(cx, cy - rr, cr, g1)
        val ang = Math.toRadians((f * 360.0 - 90.0))
        val ex = cx + rr * cos(ang).toFloat(); val ey = cy + rr * sin(ang).toFloat()
        c.drawCircle(px(ex), px(ey), px(cr * 1.5f), blurPaint(g3.withAlpha(.55f), px(cr * .9f)))
        circle(ex, ey, cr, g3)
        circle(ex, ey, cr * .36f, Color.argb(235, 255, 255, 255))
    }

    /** The dark glass disc inside a ring (vertical gradient + hairline). */
    fun disc(cx: Float, cy: Float, r: Float, tint: Int) {
        p.reset(); p.isAntiAlias = true
        p.shader = LinearGradient(px(cx), px(cy - r), px(cx), px(cy + r), mix(tint, .14f, pal.discTop), pal.discBottom, Shader.TileMode.CLAMP)
        c.drawCircle(px(cx), px(cy), px(r), p); p.shader = null
        ringStroke(cx, cy, r - .5f, 1f, if (pal.light) argb(.10f, 15, 23, 42) else argb(.10f, 255, 255, 255))
    }

    /** Smooth line through [vals] inside the box, gradient stroke, soft area fill and an end dot. */
    fun spark(vals: List<Double>, x: Float, y: Float, w: Float, h: Float, c1: Int, c2: Int, fill: Boolean = true, dot: Boolean = true, strokeW: Float = 2.4f) {
        if (vals.size < 2) return
        val mn = vals.min(); val mx = vals.max()
        val span = if (mx - mn < 1e-9) 1.0 else mx - mn
        val pts = vals.mapIndexed { i, v -> floatArrayOf(px(x + w * i / (vals.size - 1)), px(y + h - ((v - mn) / span * h).toFloat())) }
        val path = Path()
        path.moveTo(pts[0][0], pts[0][1])
        for (i in 1 until pts.size) {
            val cx = (pts[i - 1][0] + pts[i][0]) / 2f
            path.cubicTo(cx, pts[i - 1][1], cx, pts[i][1], pts[i][0], pts[i][1])
        }
        if (fill) {
            val area = Path(path)
            area.lineTo(pts.last()[0], px(y + h)); area.lineTo(pts[0][0], px(y + h)); area.close()
            p.reset(); p.isAntiAlias = true
            p.shader = LinearGradient(0f, px(y), 0f, px(y + h), c2.withAlpha(.34f), c2.withAlpha(0f), Shader.TileMode.CLAMP)
            c.drawPath(area, p); p.shader = null
        }
        c.drawPath(path, blurPaint(c2.withAlpha(.65f), px(strokeW * 1.1f), true, px(strokeW), true))
        p.reset(); p.isAntiAlias = true; p.style = Paint.Style.STROKE; p.strokeWidth = px(strokeW); p.strokeCap = Paint.Cap.ROUND; p.strokeJoin = Paint.Join.ROUND
        p.shader = LinearGradient(px(x), 0f, px(x + w), 0f, c1, c2, Shader.TileMode.CLAMP)
        c.drawPath(path, p); p.shader = null
        if (dot) {
            val ex = x + w; val ey = y + h - ((vals.last() - mn) / span * h).toFloat()
            blurDot(ex, ey, strokeW * 2.2f, c2.withAlpha(.8f), strokeW * 1.6f)
            circle(ex, ey, strokeW * 1.6f, Color.WHITE)
            circle(ex, ey, strokeW * 0.9f, c2)
        }
    }

    /** Rounded horizontal progress bar. */
    fun progress(x: Float, y: Float, w: Float, h: Float, frac: Float, c1: Int, c2: Int) {
        fillRR(x, y, w, h, h / 2f, pal.track)
        val f = frac.coerceIn(0f, 1f)
        if (f > 0f) {
            val fw = max(h, w * f)
            // RTL: the bar fills from the right edge
            gradRR(x + w - fw, y, fw, h, h / 2f, intArrayOf(c2, c1), null, 90f)
        }
    }

    fun donut(cx: Float, cy: Float, r: Float, thick: Float, parts: List<Pair<Double, Int>>, total: Double) {
        val rect = RectF(px(cx - r + thick / 2f), px(cy - r + thick / 2f), px(cx + r - thick / 2f), px(cy + r - thick / 2f))
        p.reset(); p.isAntiAlias = true; p.style = Paint.Style.STROKE; p.strokeWidth = px(thick); p.color = pal.track
        c.drawArc(rect, 0f, 360f, false, p)
        if (total <= 0) return
        var a = -90f
        val gap = if (parts.size > 1) 2.2f else 0f
        for ((v, col) in parts) {
            val sweep = (v / total * 360.0).toFloat()
            p.reset(); p.isAntiAlias = true; p.style = Paint.Style.STROKE; p.strokeWidth = px(thick); p.color = col
            c.drawArc(rect, a + gap / 2f, max(0.5f, sweep - gap), false, p)
            a += sweep
        }
    }
}
