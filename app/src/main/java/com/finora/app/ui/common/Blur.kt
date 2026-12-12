package com.finora.app.ui.common

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint as AndroidPaint
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlin.math.max

/** CSS blur: Gaussian sigma (px) → Skia BlurMaskFilter radius. */
fun skBlurRadius(sigmaPx: Float): Float = max(0.01f, (sigmaPx - 0.5f) / 0.57735f)

/** A paint whose shape is Gaussian-blurred with the given sigma (same as CSS `filter: blur()` / `drop-shadow()`). */
fun blurPaint(argb: Int, sigmaPx: Float, stroke: Boolean = false, strokeWidthPx: Float = 0f, round: Boolean = false): AndroidPaint =
    AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
        color = argb
        style = if (stroke) AndroidPaint.Style.STROKE else AndroidPaint.Style.FILL
        if (stroke) {
            strokeWidth = strokeWidthPx
            strokeCap = if (round) AndroidPaint.Cap.ROUND else AndroidPaint.Cap.BUTT
            strokeJoin = AndroidPaint.Join.ROUND
        }
        if (sigmaPx > 0f) maskFilter = BlurMaskFilter(skBlurRadius(sigmaPx), BlurMaskFilter.Blur.NORMAL)
    }

/**
 * Renders [draw] into an offscreen SOFTWARE bitmap. Unlike the hardware canvas, a software canvas honours
 * mask filters on every Android version (Android 8 included), so real blurs / glows are possible everywhere.
 * Callers cache the result (`remember`) — never create it per frame.
 */
fun softwareBitmap(wPx: Int, hPx: Int, draw: (AndroidCanvas) -> Unit): ImageBitmap {
    val bmp = Bitmap.createBitmap(max(1, wPx), max(1, hPx), Bitmap.Config.ARGB_8888)
    draw(AndroidCanvas(bmp))
    return bmp.asImageBitmap()
}
