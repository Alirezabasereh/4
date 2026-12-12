package com.finora.app.ui.common

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot

/**
 * Reports every real TAP (finger down + up without dragging) anywhere inside this element, whatever is tapped
 * and WITHOUT consuming it — scrolling and the tapped element's own click keep working. [onTap] receives the
 * position in root coordinates so callers can compare it with `boundsInRoot()` of their own widgets.
 */
fun Modifier.tapAnywhere(key: Any? = Unit, onTap: (rootPosition: Offset) -> Unit): Modifier = composed {
    var origin by remember { mutableStateOf(Offset.Zero) }
    val current by rememberUpdatedState(onTap)
    this
        .onGloballyPositioned { origin = it.positionInRoot() }
        .pointerInput(key) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                val slop = viewConfiguration.touchSlop
                var moved = false
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val ch = event.changes.firstOrNull { it.id == down.id } ?: break
                    if ((ch.position - down.position).getDistance() > slop) moved = true
                    if (ch.changedToUpIgnoreConsumed()) {
                        if (!moved) current(origin + down.position)
                        break
                    }
                    if (!ch.pressed) break
                }
            }
        }
}

/** A tap that happened somewhere on the page (see [tapAnywhere]); [id] changes on every tap. */
class PageTap(val id: Int, val position: Offset)

val LocalPageTap = compositionLocalOf { PageTap(0, Offset.Zero) }

/** Calls [onDismiss] when the user taps anywhere on the page outside [bounds] (root coordinates). */
@Composable
fun DismissOnOutsideTap(bounds: Rect?, active: Boolean = true, onDismiss: () -> Unit) {
    val tap = LocalPageTap.current
    val b by rememberUpdatedState(bounds)
    val a by rememberUpdatedState(active)
    val d by rememberUpdatedState(onDismiss)
    LaunchedEffect(tap.id) {
        if (tap.id > 0 && a && b?.contains(tap.position) != true) d()
    }
}
