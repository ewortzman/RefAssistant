package com.refassistant.app.ui.clocks

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material.Icon
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.Text
import com.refassistant.app.model.AppSettings
import com.refassistant.app.model.ClockType
import com.refassistant.app.model.StopwatchState
import com.refassistant.app.util.formatElapsedTime

private val RedAccent = Color(0xFFFF8A80)
private val GreenAccent = Color(0xFF69F0AE)

/**
 * Low-power view shown after idle while a clock runs: black everywhere except each running
 * clock's icon and time. Consumes all touches so the waking tap doesn't hit the UI beneath.
 */
@Composable
fun DimmedClockView(
    redClocks: Map<ClockType, StopwatchState>,
    greenClocks: Map<ClockType, StopwatchState>,
    settings: AppSettings,
    tickNanos: () -> Long
) {
    val running = buildList {
        redClocks.forEach { (type, sw) -> if (sw.isRunning) add(Triple(type, sw, RedAccent)) }
        greenClocks.forEach { (type, sw) -> if (sw.isRunning) add(Triple(type, sw, GreenAccent)) }
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent().changes.forEach { it.consume() }
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val now = tickNanos()
            running.forEach { (type, sw, accent) ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        painter = painterResource(id = type.iconRes),
                        contentDescription = type.label,
                        tint = accent,
                        modifier = Modifier.size(24.dp)
                    )
                    Text(
                        text = formatElapsedTime(sw.remainingMs(settings.durationFor(type), now)),
                        style = MaterialTheme.typography.display3,
                        color = accent
                    )
                }
            }
        }
    }
}
