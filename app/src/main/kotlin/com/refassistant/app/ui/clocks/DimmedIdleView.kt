package com.refassistant.app.ui.clocks

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.Text
import androidx.wear.compose.material.TimeText
import androidx.wear.compose.material.TimeTextDefaults
import com.refassistant.app.model.ChoiceSide

private val RedChoice = Color(0xFFFF5252)
private val GreenChoice = Color(0xFF69F0AE)

/**
 * Low-power view shown after idle when no clock is running (Keep awake mode): the time at the top,
 * the current weight class in the center and a small arrow toward the side with choice.
 * Consumes all touches so the waking tap doesn't hit the UI beneath.
 */
@Composable
fun DimmedIdleView(
    weightLabel: String,
    choiceSide: ChoiceSide
) {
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
        TimeText(
            timeTextStyle = TimeTextDefaults.timeTextStyle(color = Color.Gray)
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Arrow points away from the weight toward its side, like the main screen.
            Text(
                text = "◀",
                style = MaterialTheme.typography.body2,
                color = if (choiceSide == ChoiceSide.RED) RedChoice else Color.Transparent
            )
            Text(
                text = weightLabel,
                style = MaterialTheme.typography.display3,
                color = Color.Gray
            )
            Text(
                text = "▶",
                style = MaterialTheme.typography.body2,
                color = if (choiceSide == ChoiceSide.GREEN) GreenChoice else Color.Transparent
            )
        }
    }
}
