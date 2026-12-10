package com.finora.app.ui.analytics

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.finora.app.ui.common.FText
import com.finora.app.ui.theme.Finora
import com.finora.app.ui.theme.rgba

/** `.section-head`: title + muted caption, 14px below. */
@Composable
internal fun SectionHead(title: String, caption: String) {
    val c = Finora.colors
    Row(
        Modifier.fillMaxWidth().padding(bottom = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        FText(title, 14.4f, weight = FontWeight.Bold)
        FText(caption, 12f, color = c.muted)
    }
}

/**
 * Nested surface used by legend rows / report boxes / summary items:
 * dark = translucent white, light = `--l-surface` with `--l-line` border.
 */
@Composable
internal fun Modifier.nestedSurface(radius: Dp, darkFill: Float, darkLine: Float): Modifier {
    val c = Finora.colors
    val shape = RoundedCornerShape(radius)
    return this
        .background(if (c.isLight) c.surface else rgba(255, 255, 255, darkFill), shape)
        .border(1.dp, if (c.isLight) rgba(15, 23, 42, .10f) else rgba(255, 255, 255, darkLine), shape)
}
