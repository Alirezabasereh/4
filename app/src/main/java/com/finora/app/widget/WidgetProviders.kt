package com.finora.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Handler
import android.os.Looper
import android.widget.RemoteViews
import com.finora.app.MainActivity
import com.finora.app.R

/**
 * One home-screen widget. The picture is drawn by [WidgetRenderer]; the transparent layers of the layout
 * on top of it are the tap targets ([hits]: view id → app destination, see MainShell's widget routing).
 */
abstract class FinoraWidgetProvider(
    private val kind: WKind,
    private val defW: Float,
    private val defH: Float,
    private val layoutRes: Int,
    private val hits: List<Pair<Int, String>>
) : AppWidgetProvider() {

    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) {
        val model = WidgetModel.load(ctx)
        for (id in ids) update(ctx, mgr, id, model)
    }

    override fun onAppWidgetOptionsChanged(ctx: Context, mgr: AppWidgetManager, id: Int, newOptions: android.os.Bundle) {
        update(ctx, mgr, id, WidgetModel.load(ctx))
    }

    fun update(ctx: Context, mgr: AppWidgetManager, id: Int, model: WidgetModel) {
        val (w, h) = sizeOf(ctx, mgr, id)
        val bmp = try { WidgetRenderer.render(ctx, kind, w, h, model) } catch (e: Exception) { return }
        val rv = RemoteViews(ctx.packageName, layoutRes)
        rv.setImageViewBitmap(R.id.w_img, bmp)
        for ((viewId, target) in hits) rv.setOnClickPendingIntent(viewId, pending(ctx, target))
        mgr.updateAppWidget(id, rv)
    }

    private fun sizeOf(ctx: Context, mgr: AppWidgetManager, id: Int): Pair<Float, Float> {
        val o = mgr.getAppWidgetOptions(id)
        val land = ctx.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val w = (if (land) o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 0) else o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0))
        val h = (if (land) o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0) else o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0))
        return (if (w > 40) w.toFloat() else defW) to (if (h > 40) h.toFloat() else defH)
    }

    companion object {
        fun pending(ctx: Context, target: String): PendingIntent {
            val i = Intent(ctx, MainActivity::class.java).apply {
                action = "com.finora.app.WIDGET_OPEN"
                putExtra("widget_target", target)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            return PendingIntent.getActivity(ctx, target.hashCode(), i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        }
    }
}

private val SINGLE = R.layout.widget_single

// ── the widgets ──
class OverviewWidget : FinoraWidgetProvider(
    WKind.OVERVIEW, 250f, 190f, R.layout.widget_overview,
    listOf(R.id.w_top to "analytics:pace", R.id.w_b0 to "home", R.id.w_b1 to "analytics", R.id.w_b2 to "add_expense")
)
class BalanceWidget : FinoraWidgetProvider(WKind.BALANCE, 250f, 110f, SINGLE, listOf(R.id.w_hit to "home"))
class BudgetRingWidget : FinoraWidgetProvider(WKind.RING, 110f, 110f, SINGLE, listOf(R.id.w_hit to "analytics:pace"))
class WeekBarsWidget : FinoraWidgetProvider(WKind.WEEK, 250f, 110f, SINGLE, listOf(R.id.w_hit to "analytics"))
class BudgetBarWidget : FinoraWidgetProvider(WKind.BUDGET_BAR, 250f, 62f, SINGLE, listOf(R.id.w_hit to "budget"))
class TodayWidget : FinoraWidgetProvider(WKind.TODAY, 180f, 110f, SINGLE, listOf(R.id.w_hit to "home"))
class TopCategoriesWidget : FinoraWidgetProvider(WKind.TOP_CATS, 250f, 110f, SINGLE, listOf(R.id.w_hit to "analytics"))
class InsightWidget : FinoraWidgetProvider(WKind.INSIGHT, 180f, 110f, SINGLE, listOf(R.id.w_hit to "ai"))
class MonthPaceWidget : FinoraWidgetProvider(WKind.PACE, 250f, 110f, SINGLE, listOf(R.id.w_hit to "analytics:pace"))
class HealthWidget : FinoraWidgetProvider(WKind.HEALTH, 110f, 110f, SINGLE, listOf(R.id.w_hit to "analytics:health"))
class QuickActionsWidget : FinoraWidgetProvider(
    WKind.QUICK, 250f, 62f, R.layout.widget_quick,
    listOf(R.id.w_q0 to "budget", R.id.w_q1 to "analytics", R.id.w_q2 to "add_income", R.id.w_q3 to "add_expense")
)

/** Refreshes every placed widget — called after data / theme / session changes (debounced) and by the system timer. */
object WidgetUpdater {
    private val providers = listOf(
        OverviewWidget::class.java, BalanceWidget::class.java, BudgetRingWidget::class.java, WeekBarsWidget::class.java,
        BudgetBarWidget::class.java, TodayWidget::class.java, TopCategoriesWidget::class.java, InsightWidget::class.java,
        MonthPaceWidget::class.java, HealthWidget::class.java, QuickActionsWidget::class.java
    )
    private val handler = Handler(Looper.getMainLooper())
    private var pending: Runnable? = null

    /** Coalesces bursts of changes (sync pushes many keys) into one redraw. */
    fun requestUpdate(ctx: Context) {
        val app = ctx.applicationContext
        pending?.let { handler.removeCallbacks(it) }
        val r = Runnable { updateAll(app) }
        pending = r
        handler.postDelayed(r, 900)
    }

    fun updateAll(ctx: Context) {
        val mgr = AppWidgetManager.getInstance(ctx)
        var model: WidgetModel? = null
        for (cls in providers) {
            val ids = mgr.getAppWidgetIds(ComponentName(ctx, cls))
            if (ids.isEmpty()) continue
            val m = model ?: WidgetModel.load(ctx).also { model = it }
            val provider = cls.getDeclaredConstructor().newInstance()
            for (id in ids) provider.update(ctx, mgr, id, m)
        }
    }
}
