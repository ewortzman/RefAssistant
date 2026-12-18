package com.refassistant.app.ui.clocks

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.refassistant.app.model.AppSettings
import com.refassistant.app.model.ClockType
import com.refassistant.app.model.StopwatchState
import com.refassistant.app.ui.common.ConfirmDialog
import com.refassistant.app.viewmodel.ClockColor

// Same base colors, alpha and fade width as the side gradients on the main (match) screen.
private val RedHalo = Color.Red
private val GreenHalo = Color.Green
private const val HALO_ALPHA = 0.5f
private val HALO_FADE_WIDTH = 15.dp
private val RedAccent = Color(0xFFFF8A80)
private val GreenAccent = Color(0xFF69F0AE)

@Composable
fun ClockScreen(
    color: ClockColor,
    clocks: Map<ClockType, StopwatchState>,
    tickNanos: () -> Long,
    injuryTimeouts: Int,
    hncStarts: Int,
    settings: AppSettings,
    undoPulseKeys: Map<ClockType, Int>,
    onToggle: (ClockType) -> Unit,
    onDoubleTap: (ClockType) -> Unit,
    onReset: (ClockType) -> Unit,
    onEdit: (ClockType, Long, Int?) -> Unit,
    onLongPressFeedback: () -> Unit = {},
    isAmbient: Boolean = false
) {
    val haloColor = if (color == ClockColor.RED) RedHalo else GreenHalo
    val accent = if (color == ClockColor.RED) RedAccent else GreenAccent
    val quadrantSize = 80.dp
    var menuType by remember { mutableStateOf<ClockType?>(null) }
    var editType by remember { mutableStateOf<ClockType?>(null) }
    var confirmResetType by remember { mutableStateOf<ClockType?>(null) }

    // Back closes an open dialog before it can send the user home.
    BackHandler(enabled = !isAmbient && (menuType != null || editType != null || confirmResetType != null)) {
        menuType = null
        editType = null
        confirmResetType = null
    }

    val handleLongPress: (ClockType) -> Unit = { type ->
        if (!isAmbient) {
            onLongPressFeedback()
            menuType = type
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        if (!isAmbient) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val radius = size.minDimension / 2f
                val fadeStart = (1f - HALO_FADE_WIDTH.toPx() / radius).coerceIn(0f, 1f)
                drawRect(
                    brush = Brush.radialGradient(
                        colorStops = arrayOf(
                            0f to Color.Transparent,
                            fadeStart to Color.Transparent,
                            1f to haloColor.copy(alpha = HALO_ALPHA)
                        ),
                        center = center,
                        radius = radius
                    )
                )
            }
        }
        StopwatchQuadrant(
            clockType = ClockType.BLOOD,
            stopwatchState = clocks[ClockType.BLOOD] ?: StopwatchState(),
            durationMs = settings.durationFor(ClockType.BLOOD),
            tickNanos = tickNanos,
            onTap = { if (!isAmbient) onToggle(ClockType.BLOOD) },
            onDoubleTap = { if (!isAmbient) onDoubleTap(ClockType.BLOOD) },
            onLongPress = { handleLongPress(ClockType.BLOOD) },
            isAmbient = isAmbient,
            accent = accent,
            undoPulseKey = undoPulseKeys[ClockType.BLOOD] ?: 0,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 16.dp)
                .size(quadrantSize)
        )

        StopwatchQuadrant(
            clockType = ClockType.INJURY,
            stopwatchState = clocks[ClockType.INJURY] ?: StopwatchState(),
            durationMs = settings.durationFor(ClockType.INJURY),
            tickNanos = tickNanos,
            onTap = { if (!isAmbient) onToggle(ClockType.INJURY) },
            onDoubleTap = { if (!isAmbient) onDoubleTap(ClockType.INJURY) },
            onLongPress = { handleLongPress(ClockType.INJURY) },
            injuryTimeouts = injuryTimeouts,
            hncStarts = hncStarts,
            isAmbient = isAmbient,
            accent = accent,
            undoPulseKey = undoPulseKeys[ClockType.INJURY] ?: 0,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 4.dp)
                .size(quadrantSize)
        )

        StopwatchQuadrant(
            clockType = ClockType.RECOVERY,
            stopwatchState = clocks[ClockType.RECOVERY] ?: StopwatchState(),
            durationMs = settings.durationFor(ClockType.RECOVERY),
            tickNanos = tickNanos,
            onTap = { if (!isAmbient) onToggle(ClockType.RECOVERY) },
            onDoubleTap = { if (!isAmbient) onDoubleTap(ClockType.RECOVERY) },
            onLongPress = { handleLongPress(ClockType.RECOVERY) },
            isAmbient = isAmbient,
            accent = accent,
            undoPulseKey = undoPulseKeys[ClockType.RECOVERY] ?: 0,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 16.dp)
                .size(quadrantSize)
        )

        StopwatchQuadrant(
            clockType = ClockType.HNC,
            stopwatchState = clocks[ClockType.HNC] ?: StopwatchState(),
            durationMs = settings.durationFor(ClockType.HNC),
            tickNanos = tickNanos,
            onTap = { if (!isAmbient) onToggle(ClockType.HNC) },
            onDoubleTap = { if (!isAmbient) onDoubleTap(ClockType.HNC) },
            onLongPress = { handleLongPress(ClockType.HNC) },
            hncStarts = hncStarts,
            isAmbient = isAmbient,
            accent = accent,
            undoPulseKey = undoPulseKeys[ClockType.HNC] ?: 0,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 4.dp)
                .size(quadrantSize)
        )

        if (!isAmbient) {
            menuType?.let { type ->
                ClockActionMenu(
                    type = type,
                    onEdit = {
                        menuType = null
                        editType = type
                    },
                    onReset = {
                        menuType = null
                        if (settings.confirmResetEnabled) confirmResetType = type
                        else onReset(type)
                    },
                    onDismiss = { menuType = null }
                )
            }
            editType?.let { type ->
                val sw = clocks[type] ?: StopwatchState()
                val duration = settings.durationFor(type)
                // Only read the tick for a running clock, so idle screens don't recompose per tick.
                val now = if (sw.isRunning) tickNanos() else 0L
                val initialRemaining = remember(type) { sw.remainingMs(duration, now) }
                ClockEditDialog(
                    type = type,
                    initialRemainingMs = initialRemaining,
                    durationMs = duration,
                    initialCount = if (type == ClockType.HNC) hncStarts else injuryTimeouts,
                    onSave = { remainingMs, count ->
                        onEdit(type, remainingMs, count)
                        editType = null
                    },
                    onDismiss = { editType = null }
                )
            }
            confirmResetType?.let { type ->
                ConfirmDialog(
                    message = "Reset ${type.label}?",
                    onConfirm = {
                        onReset(type)
                        confirmResetType = null
                    },
                    onDismiss = { confirmResetType = null }
                )
            }
        }
    }
}
