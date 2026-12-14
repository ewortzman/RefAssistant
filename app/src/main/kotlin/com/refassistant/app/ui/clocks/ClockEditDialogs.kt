package com.refassistant.app.ui.clocks

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material.Button
import androidx.wear.compose.material.ButtonDefaults
import androidx.wear.compose.material.ChipDefaults
import androidx.wear.compose.material.CompactChip
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.Picker
import androidx.wear.compose.material.Text
import androidx.wear.compose.material.rememberPickerState
import com.refassistant.app.model.ClockType
import com.refassistant.app.ui.common.ActionMenu

private val UnusedTimeoutColor = Color(0xFF616161)

/** Menu shown on clock long-press: Edit or Reset. */
@Composable
fun ClockActionMenu(
    type: ClockType,
    onEdit: () -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit
) {
    ActionMenu(
        title = type.label,
        actions = listOf("Edit" to onEdit, "Reset" to onReset, "Cancel" to onDismiss)
    )
}

/**
 * Edit a clock: spinner pickers for minutes/seconds (remaining time) and, for Injury and HNC,
 * a second step to pick how many timeouts have been used. The time must be between 0:01 and the
 * clock's configured duration; otherwise Save is disabled.
 *
 * [onSave] receives the remaining ms and the timeout count (null for clocks without one).
 */
@Composable
fun ClockEditDialog(
    type: ClockType,
    initialRemainingMs: Long,
    durationMs: Long,
    initialCount: Int,
    onSave: (remainingMs: Long, count: Int?) -> Unit,
    onDismiss: () -> Unit
) {
    val maxCount = when (type) {
        ClockType.INJURY -> 2
        ClockType.HNC -> 1
        else -> 0
    }
    val hasCount = maxCount > 0
    val maxMinutes = (durationMs / 60_000L).toInt()
    val initialSeconds = ((initialRemainingMs + 999L) / 1000L).coerceIn(0L, durationMs / 1000L)

    val minuteState = rememberPickerState(maxMinutes + 1, (initialSeconds / 60).toInt().coerceAtMost(maxMinutes), false)
    val secondState = rememberPickerState(60, (initialSeconds % 60).toInt(), true)
    var count by remember { mutableStateOf(initialCount.coerceIn(0, maxCount)) }
    var step by remember { mutableStateOf(0) }

    val selectedMs = (minuteState.selectedOption * 60L + secondState.selectedOption) * 1000L
    val valid = selectedMs in 1_000L..durationMs

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (step == 0) {
                Text(
                    text = "Edit ${type.label}",
                    style = MaterialTheme.typography.caption1,
                    color = Color.Gray
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Picker(
                        state = minuteState,
                        contentDescription = "Minutes",
                        modifier = Modifier.size(width = 48.dp, height = 76.dp)
                    ) { i ->
                        Text(
                            "$i",
                            style = MaterialTheme.typography.display3,
                            color = if (valid) Color.White else Color.Red
                        )
                    }
                    Text(
                        ":",
                        style = MaterialTheme.typography.display3,
                        color = Color.White
                    )
                    Picker(
                        state = secondState,
                        contentDescription = "Seconds",
                        modifier = Modifier.size(width = 56.dp, height = 76.dp)
                    ) { i ->
                        Text(
                            "%02d".format(i),
                            style = MaterialTheme.typography.display3,
                            color = if (valid) Color.White else Color.Red
                        )
                    }
                }
                Text(
                    text = if (valid) " " else "Max ${durationMs / 60_000L}:%02d".format((durationMs / 1000L) % 60L),
                    style = MaterialTheme.typography.caption2,
                    color = Color.Red
                )
            } else {
                Text(
                    text = if (type == ClockType.INJURY) "Injury timeouts used" else "HNC used",
                    style = MaterialTheme.typography.caption1,
                    color = Color.Gray,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    repeat(maxCount) { i ->
                        val position = i + 1
                        val used = position <= count
                        val usedColor = if (type == ClockType.HNC) HncDotColor else Color.Yellow
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(if (used) usedColor else UnusedTimeoutColor)
                                .clickable {
                                    // Tapping the last used timeout clears all; otherwise it marks
                                    // this timeout and every earlier one as used.
                                    count = if (position == count) 0 else position
                                }
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Spacer(Modifier.height(14.dp))
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Button(
                    onClick = onDismiss,
                    modifier = Modifier.size(40.dp),
                    colors = ButtonDefaults.secondaryButtonColors(),
                    shape = CircleShape
                ) {
                    Text("✕", style = MaterialTheme.typography.title3, color = Color.White)
                }
                Spacer(Modifier.width(20.dp))
                val lastStep = step == 1 || !hasCount
                Button(
                    onClick = {
                        if (lastStep) {
                            onSave(selectedMs, if (hasCount) count else null)
                        } else {
                            step = 1
                        }
                    },
                    enabled = valid,
                    modifier = Modifier.size(40.dp),
                    colors = ButtonDefaults.primaryButtonColors(),
                    shape = CircleShape
                ) {
                    Text(if (lastStep) "✓" else "›", style = MaterialTheme.typography.title3)
                }
            }
        }
    }
}
