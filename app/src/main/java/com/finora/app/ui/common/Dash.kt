package com.finora.app.ui.common

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.floor
import kotlin.math.hypot

/**
 * Dashed straight line. `drawLine(pathEffect = …)` silently ignores the dash on some Android versions
 * (it shows up solid), so the line is drawn as a Path, which always honours the PathEffect.
 */
fun DrawScope.dashedLine(color: Color, start: Offset, end: Offset, widthPx: Float, onPx: Float, offPx: Float, cap: StrokeCap = StrokeCap.Butt) {
    val p = Path().apply { moveTo(start.x, start.y); lineTo(end.x, end.y) }
    drawPath(p, color, style = Stroke(widthPx, cap = cap, pathEffect = PathEffect.dashPathEffect(floatArrayOf(onPx, offPx))))
}

/** A line of round dots (canvas `setLineDash([1, gap])` + `lineCap = round`), drawn as explicit circles. */
fun DrawScope.dottedLine(color: Color, start: Offset, end: Offset, diameterPx: Float, spacingPx: Float) {
    val len = hypot(end.x - start.x, end.y - start.y)
    if (len <= 0f || spacingPx <= 0f) { drawCircle(color, diameterPx / 2f, start); return }
    val n = floor(len / spacingPx).toInt()
    val dx = (end.x - start.x) / len
    val dy = (end.y - start.y) / len
    for (i in 0..n) drawCircle(color, diameterPx / 2f, Offset(start.x + dx * spacingPx * i, start.y + dy * spacingPx * i))
}
