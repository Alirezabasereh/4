package com.finora.app.ui.analytics

import androidx.compose.foundation.background
import kotlin.math.roundToInt
import com.finora.app.ui.common.tapAnywhere
import com.finora.app.ui.common.PageTap
import com.finora.app.ui.common.LocalPageTap
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.geometry.Offset
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.finora.app.core.AppController
import com.finora.app.finance.Finance
import com.finora.app.ui.common.FText
import com.finora.app.ui.common.FaGlyph
import com.finora.app.ui.common.FaIcon
import com.finora.app.ui.common.boxShadow
import com.finora.app.ui.theme.Finora
import com.finora.app.ui.theme.rgba

/**
 * The analytics page («تحلیل مالی»). All 13 cards of the web page, in the same order: split pie, weekly bars, month pace, monthly report,
 * loan summary, calendar, 30-day trend, 6-month compare, peak months, health score, weekday, heat-map, donut.
 */
@Composable
fun AnalyticsScreen(
    controller: AppController,
    onProfile: () -> Unit,
    scrollToTopTick: Int = 0,
    jumpTarget: String = "",
    onJumpDone: () -> Unit = {}
) {
    val c = Finora.colors
    val data by controller.data.collectAsState()
    val exclude by controller.excludeLoans.collectAsState()
    val viewing by controller.viewingMonthKey.collectAsState()
    val tick by controller.tick.collectAsState()

    val scroll = rememberScrollState()
    val initialTick = remember { scrollToTopTick }   // only react to taps made AFTER this page appeared
    LaunchedEffect(scrollToTopTick) {
        if (scrollToTopTick != initialTick) scroll.animateScrollTo(0, tween(450, easing = FastOutSlowInEasing))
    }

    // a tap anywhere on the page dismisses the open chart tooltips (see DismissOnOutsideTap)
    var pageTap by remember { mutableStateOf(PageTap(0, Offset.Zero)) }

    // sections other pages can jump to (home tiles → «مسیر ماه» / «سلامت مالی»)
    var viewport by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var paceBox by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var healthBox by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val density = LocalDensity.current
    val statusTop = WindowInsets.statusBars.getTop(density)
    LaunchedEffect(jumpTarget) {
        if (jumpTarget.isNotEmpty()) {
            // let the first layout pass finish so the section positions are known
            repeat(2) { withFrameNanos { } }
            val box = if (jumpTarget == "pace") paceBox else healthBox
            val vp = viewport
            if (box != null && box.isAttached && vp != null && vp.isAttached) {
                val dy = box.positionInRoot().y - vp.positionInRoot().y - statusTop - 12f * density.density
                scroll.animateScrollTo((scroll.value + dy).roundToInt().coerceAtLeast(0), tween(750, easing = FastOutSlowInEasing))
            }
            onJumpDone()
        }
    }

    CompositionLocalProvider(LocalPageTap provides pageTap) {
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .onGloballyPositioned { viewport = it }
            .tapAnywhere { pos -> pageTap = PageTap(pageTap.id + 1, pos) }
    ) {
        val screenWidth = maxWidth.value
        val fin = remember(data, exclude, viewing, tick) {
            Finance(data, controller.zone, System.currentTimeMillis(), exclude, viewing)
        }
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(scroll)
                .padding(start = 14.dp, top = 18.dp, end = 14.dp, bottom = 106.dp)
        ) {
            // ── page head (.page-title-wrap.profile-page-head) ──
            Row(
                Modifier.fillMaxWidth().padding(bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    FText("تحلیل مالی", 14.4f, Modifier.padding(bottom = 6.dp), FontWeight.Bold, c.text)
                    FText("بر اساس تراکنش‌های ثبت شده", 14.4f, color = c.muted, lineHeight = 25f)
                }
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
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onProfile),
                    contentAlignment = Alignment.Center
                ) { FaIcon(FaGlyph.USER, 16f, color = c.text) }
            }

            // Vertical rhythm = card margin-bottom + grid gap (16): `.card` 16+16 = 32dp apart;
            // the report and calendar cards override their margin to 12px (28dp after them).
            PieCard(fin, exclude, { controller.setExcludeLoans(it) }, screenWidth)
            Spacer(Modifier.height(32.dp))
            WeeklyCard(fin, screenWidth)
            Spacer(Modifier.height(32.dp))
            Box(Modifier.onGloballyPositioned { paceBox = it }) { MonthPaceCard(fin, screenWidth) }
            Spacer(Modifier.height(32.dp))
            MonthlyReportCard(fin)
            Spacer(Modifier.height(28.dp))
            LoanSummaryCard(fin)
            Spacer(Modifier.height(32.dp))
            CalendarCard(fin, screenWidth)
            Spacer(Modifier.height(28.dp))
            TrendCard(fin)
            Spacer(Modifier.height(32.dp))
            CompareCard(fin)
            Spacer(Modifier.height(32.dp))
            PeakMonthsCard(fin)
            Spacer(Modifier.height(32.dp))
            Box(Modifier.onGloballyPositioned { healthBox = it }) { HealthCard(fin) }
            Spacer(Modifier.height(32.dp))
            WeekdayCard(fin)
            Spacer(Modifier.height(32.dp))
            HeatmapCard(fin)
            Spacer(Modifier.height(32.dp))
            DonutCard(fin, exclude, { controller.setExcludeLoans(it) })
            Spacer(Modifier.height(16.dp)) // the last card's own margin-bottom
        }
    }
    }
}
