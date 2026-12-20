package com.refassistant.app.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.rotary.onRotaryScrollEvent
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material.Button
import androidx.wear.compose.material.ButtonDefaults
import androidx.wear.compose.material.Chip
import androidx.wear.compose.material.ChipDefaults
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.ScalingLazyColumn
import androidx.wear.compose.material.Text
import androidx.wear.compose.material.ToggleChip
import androidx.wear.compose.material.ToggleChipDefaults
import androidx.wear.compose.material.rememberScalingLazyListState
import com.refassistant.app.model.AppSettings
import com.refassistant.app.model.ClockType
import com.refassistant.app.model.WeightFormat
import com.refassistant.app.util.formatCents
import kotlinx.coroutines.launch

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    onToggleHaptics: (Boolean) -> Unit,
    onToggleConfirm: (Boolean) -> Unit,
    onToggleTeamScore: (Boolean) -> Unit,
    onToggleKeepAwake: (Boolean) -> Unit,
    onChangeDuration: (ClockType, Long) -> Unit,
    onChangeDimAfter: (Long) -> Unit,
    onChangeDimBrightness: (Int) -> Unit,
    onChangeResultDisplay: (Long) -> Unit,
    onChangeClockPageTimeout: (Long) -> Unit,
    onToggleFeeTracking: (Boolean) -> Unit,
    onChangeDualFee: (Int) -> Unit,
    onChangeExhFee: (Int) -> Unit,
    onToggleFormat: (WeightFormat, Boolean) -> Unit,
    isAmbient: Boolean = false
) {
    val listState = rememberScalingLazyListState()
    val focusRequester = remember { FocusRequester() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    var editingFee by remember { mutableStateOf<FeeKind?>(null) }

    Box(modifier = Modifier.fillMaxSize()) {
    ScalingLazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onRotaryScrollEvent { event ->
                scope.launch { listState.scrollBy(event.verticalScrollPixels) }
                true
            }
            .focusRequester(focusRequester)
            .focusable(),
        state = listState
    ) {
        item {
            Text(
                text = "Settings",
                style = MaterialTheme.typography.title2,
                color = if (isAmbient) Color.DarkGray else Color.White,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
            )
        }
        item {
            ToggleChip(
                checked = settings.hapticsEnabled,
                onCheckedChange = onToggleHaptics,
                label = { Text("Haptics", style = MaterialTheme.typography.body2) },
                toggleControl = {
                    androidx.wear.compose.material.Switch(checked = settings.hapticsEnabled)
                },
                colors = ToggleChipDefaults.toggleChipColors(),
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            ToggleChip(
                checked = settings.confirmResetEnabled,
                onCheckedChange = onToggleConfirm,
                label = { Text("Confirm reset", style = MaterialTheme.typography.body2) },
                toggleControl = {
                    androidx.wear.compose.material.Switch(checked = settings.confirmResetEnabled)
                },
                colors = ToggleChipDefaults.toggleChipColors(),
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            ToggleChip(
                checked = settings.teamScoreTrackingEnabled,
                onCheckedChange = onToggleTeamScore,
                label = { Text("Track team score", style = MaterialTheme.typography.body2) },
                toggleControl = {
                    androidx.wear.compose.material.Switch(checked = settings.teamScoreTrackingEnabled)
                },
                colors = ToggleChipDefaults.toggleChipColors(),
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            Text(
                text = "Durations",
                style = MaterialTheme.typography.caption1,
                color = Color.Gray,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 2.dp)
            )
        }
        ClockType.entries.forEach { type ->
            item {
                DurationRow(
                    label = type.label,
                    currentMs = settings.durationFor(type),
                    onChange = { onChangeDuration(type, it) }
                )
            }
        }
        item {
            Text(
                text = "Display",
                style = MaterialTheme.typography.caption1,
                color = Color.Gray,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 2.dp)
            )
        }
        item {
            ToggleChip(
                checked = settings.keepAwakeEnabled,
                onCheckedChange = onToggleKeepAwake,
                label = { Text("Keep awake", style = MaterialTheme.typography.body2) },
                toggleControl = {
                    androidx.wear.compose.material.Switch(checked = settings.keepAwakeEnabled)
                },
                colors = ToggleChipDefaults.toggleChipColors(),
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            StepperRow(
                label = "Dim after",
                valueText = "${settings.dimAfterMs / 1000}s",
                onMinus = {
                    onChangeDimAfter((settings.dimAfterMs - DIM_AFTER_STEP_MS).coerceAtLeast(DIM_AFTER_MIN_MS))
                },
                onPlus = {
                    onChangeDimAfter((settings.dimAfterMs + DIM_AFTER_STEP_MS).coerceAtMost(DIM_AFTER_MAX_MS))
                }
            )
        }
        item {
            StepperRow(
                label = "Dim level",
                valueText = "${settings.dimBrightnessPercent}%",
                onMinus = {
                    onChangeDimBrightness((settings.dimBrightnessPercent - DIM_LEVEL_STEP).coerceAtLeast(DIM_LEVEL_MIN))
                },
                onPlus = {
                    onChangeDimBrightness((settings.dimBrightnessPercent + DIM_LEVEL_STEP).coerceAtMost(DIM_LEVEL_MAX))
                }
            )
        }
        item {
            StepperRow(
                label = "Show result",
                valueText = if (settings.resultDisplayMs <= 0L) "Off" else "${settings.resultDisplayMs / 1000}s",
                onMinus = {
                    onChangeResultDisplay((settings.resultDisplayMs - RESULT_DISPLAY_STEP_MS).coerceAtLeast(0L))
                },
                onPlus = {
                    onChangeResultDisplay((settings.resultDisplayMs + RESULT_DISPLAY_STEP_MS).coerceAtMost(RESULT_DISPLAY_MAX_MS))
                }
            )
        }
        item {
            StepperRow(
                label = "Clock return",
                valueText = if (settings.clockPageTimeoutMs <= 0L) "Off" else "${settings.clockPageTimeoutMs / 1000}s",
                onMinus = {
                    onChangeClockPageTimeout((settings.clockPageTimeoutMs - CLOCK_RETURN_STEP_MS).coerceAtLeast(0L))
                },
                onPlus = {
                    onChangeClockPageTimeout((settings.clockPageTimeoutMs + CLOCK_RETURN_STEP_MS).coerceAtMost(CLOCK_RETURN_MAX_MS))
                }
            )
        }
        item {
            Text(
                text = "Fees",
                style = MaterialTheme.typography.caption1,
                color = Color.Gray,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 2.dp)
            )
        }
        item {
            ToggleChip(
                checked = settings.feeTrackingEnabled,
                onCheckedChange = onToggleFeeTracking,
                label = { Text("Track fee", style = MaterialTheme.typography.body2) },
                toggleControl = {
                    androidx.wear.compose.material.Switch(checked = settings.feeTrackingEnabled)
                },
                colors = ToggleChipDefaults.toggleChipColors(),
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (settings.feeTrackingEnabled) {
            item {
                StepperRow(
                    label = "Dual",
                    valueText = formatCents(settings.dualFeeCents),
                    onMinus = {
                        onChangeDualFee((settings.dualFeeCents - DUAL_FEE_STEP).coerceAtLeast(0))
                    },
                    onPlus = {
                        onChangeDualFee((settings.dualFeeCents + DUAL_FEE_STEP).coerceAtMost(DUAL_FEE_MAX))
                    },
                    onValueClick = { editingFee = FeeKind.DUAL }
                )
            }
            item {
                StepperRow(
                    label = "Exhibition",
                    valueText = formatCents(settings.exhFeeCents),
                    onMinus = {
                        onChangeExhFee((settings.exhFeeCents - EXH_FEE_STEP).coerceAtLeast(0))
                    },
                    onPlus = {
                        onChangeExhFee((settings.exhFeeCents + EXH_FEE_STEP).coerceAtMost(EXH_FEE_MAX))
                    },
                    onValueClick = { editingFee = FeeKind.EXHIBITION }
                )
            }
        }
        item {
            Text(
                text = "Weight formats",
                style = MaterialTheme.typography.caption1,
                color = Color.Gray,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 2.dp)
            )
        }
        WeightFormat.entries.filter { it != WeightFormat.EXH }.forEach { format ->
            item {
                val isEnabled = format in settings.enabledFormats
                ToggleChip(
                    checked = isEnabled,
                    onCheckedChange = { onToggleFormat(format, it) },
                    label = { Text(format.label, style = MaterialTheme.typography.body2) },
                    toggleControl = {
                        androidx.wear.compose.material.Switch(checked = isEnabled)
                    },
                    colors = ToggleChipDefaults.toggleChipColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    editingFee?.let { kind ->
        val dual = kind == FeeKind.DUAL
        FeeEditDialog(
            title = if (dual) "Dual fee" else "Exhibition fee",
            initialCents = if (dual) settings.dualFeeCents else settings.exhFeeCents,
            maxCents = if (dual) DUAL_FEE_MAX else EXH_FEE_MAX,
            onSave = { cents ->
                if (dual) onChangeDualFee(cents) else onChangeExhFee(cents)
                editingFee = null
            },
            onDismiss = { editingFee = null }
        )
    }
    }
}

private enum class FeeKind { DUAL, EXHIBITION }

private const val DIM_AFTER_STEP_MS = 5_000L
private const val DIM_AFTER_MIN_MS = 5_000L
private const val DIM_AFTER_MAX_MS = 60_000L
private const val DIM_LEVEL_STEP = 5
private const val DIM_LEVEL_MIN = 5
private const val DIM_LEVEL_MAX = 50
private const val RESULT_DISPLAY_STEP_MS = 1_000L
private const val RESULT_DISPLAY_MAX_MS = 10_000L
private const val CLOCK_RETURN_STEP_MS = 5_000L
private const val CLOCK_RETURN_MAX_MS = 120_000L
private const val DUAL_FEE_STEP = 100 // $1.00
private const val DUAL_FEE_MAX = 100_000
private const val EXH_FEE_STEP = 5 // $0.05
private const val EXH_FEE_MAX = 10_000

@Composable
private fun StepperRow(
    label: String,
    valueText: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    onValueClick: (() -> Unit)? = null
) {
    Chip(
        onClick = {},
        label = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(label, style = MaterialTheme.typography.body2)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Button(
                        onClick = onMinus,
                        modifier = Modifier.size(28.dp),
                        colors = ButtonDefaults.secondaryButtonColors()
                    ) { Text("−", style = MaterialTheme.typography.caption1) }
                    Text(
                        text = valueText,
                        style = MaterialTheme.typography.body2,
                        // Tapping an underlined value opens an exact-value editor.
                        textDecoration = if (onValueClick != null) TextDecoration.Underline else null,
                        modifier = Modifier
                            .then(if (onValueClick != null) Modifier.clickable { onValueClick() } else Modifier)
                            .padding(horizontal = 6.dp)
                    )
                    Button(
                        onClick = onPlus,
                        modifier = Modifier.size(28.dp),
                        colors = ButtonDefaults.secondaryButtonColors()
                    ) { Text("+", style = MaterialTheme.typography.caption1) }
                }
            }
        },
        colors = ChipDefaults.secondaryChipColors(),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun DurationRow(
    label: String,
    currentMs: Long,
    onChange: (Long) -> Unit
) {
    Chip(
        onClick = {},
        label = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(label, style = MaterialTheme.typography.body2)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Button(
                        onClick = { if (currentMs > 15_000L) onChange(currentMs - 15_000L) },
                        modifier = Modifier.size(28.dp),
                        colors = ButtonDefaults.secondaryButtonColors()
                    ) { Text("−", style = MaterialTheme.typography.caption1) }
                    Text(
                        text = formatDuration(currentMs),
                        style = MaterialTheme.typography.body2,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )
                    Button(
                        onClick = { onChange(currentMs + 15_000L) },
                        modifier = Modifier.size(28.dp),
                        colors = ButtonDefaults.secondaryButtonColors()
                    ) { Text("+", style = MaterialTheme.typography.caption1) }
                }
            }
        },
        colors = ChipDefaults.secondaryChipColors(),
        modifier = Modifier.fillMaxWidth()
    )
}

private fun formatDuration(ms: Long): String {
    val totalSec = ms / 1000
    val m = totalSec / 60
    val s = totalSec % 60
    return if (s == 0L) "${m}:00" else "%d:%02d".format(m, s)
}
