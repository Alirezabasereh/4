package com.finora.app.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp

/** Two-or-more inline items that wrap like CSS flex-wrap (column-gap [hGap], row-gap [vGap]). */
@Composable
fun Wrap(modifier: Modifier = Modifier, hGap: Int, vGap: Int, content: @Composable () -> Unit) {
    Layout(content = content, modifier = modifier) { measurables, constraints ->
        val h = hGap.dp.roundToPx()
        val v = vGap.dp.roundToPx()
        val placeables = measurables.map { it.measure(Constraints(maxWidth = constraints.maxWidth)) }
        var x = 0
        var y = 0
        var rowH = 0
        val pos = ArrayList<Pair<Int, Int>>()
        for (p in placeables) {
            if (x > 0 && x + p.width > constraints.maxWidth) { x = 0; y += rowH + v; rowH = 0 }
            pos.add(x to y)
            x += p.width + h
            rowH = maxOf(rowH, p.height)
        }
        layout(constraints.maxWidth, y + rowH) {
            placeables.forEachIndexed { i, p -> p.placeRelative(pos[i].first, pos[i].second) }
        }
    }
}


/**
 * CSS `display:flex; flex-wrap:wrap; justify-content:space-between` — items are packed greedily into lines; a line
 * with two or more items pushes the first to the start and the last to the end, a lone item sits at the start.
 */
@Composable
fun JustifyWrap(modifier: Modifier = Modifier, hGap: Int, vGap: Int, content: @Composable () -> Unit) {
    Layout(content = content, modifier = modifier) { measurables, constraints ->
        val h = hGap.dp.roundToPx()
        val v = vGap.dp.roundToPx()
        val placeables = measurables.map { it.measure(Constraints(maxWidth = constraints.maxWidth)) }
        val lines = ArrayList<MutableList<androidx.compose.ui.layout.Placeable>>()
        var cur = ArrayList<androidx.compose.ui.layout.Placeable>()
        var used = 0
        for (p in placeables) {
            val need = if (cur.isEmpty()) p.width else used + h + p.width
            if (cur.isNotEmpty() && need > constraints.maxWidth) { lines.add(cur); cur = ArrayList(); used = p.width } else used = need
            cur.add(p)
        }
        if (cur.isNotEmpty()) lines.add(cur)
        val lineHeights = lines.map { l -> l.maxOf { it.height } }
        val totalH = lineHeights.sum() + v * maxOf(0, lines.size - 1)
        layout(constraints.maxWidth, totalH) {
            var y = 0
            lines.forEachIndexed { li, line ->
                if (line.size == 1) line[0].placeRelative(0, y)
                else {
                    val sum = line.sumOf { it.width }
                    val gap = (constraints.maxWidth - sum) / (line.size - 1)
                    var x = 0
                    for (p in line) { p.placeRelative(x, y); x += p.width + gap }
                }
                y += lineHeights[li] + v
            }
        }
    }
}
