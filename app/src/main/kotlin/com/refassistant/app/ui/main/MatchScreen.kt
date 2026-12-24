package com.refassistant.app.ui.main

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.delay
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material.Button
import androidx.wear.compose.material.ButtonDefaults
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.Text
import androidx.wear.compose.material.TimeText
import androidx.wear.compose.material.TimeTextDefaults
import com.refassistant.app.model.BoutOutcome
import com.refassistant.app.ui.common.ActionMenu
import com.refassistant.app.model.ChoiceParity
import com.refassistant.app.model.ChoiceSide
import com.refassistant.app.model.WeightClass
import com.refassistant.app.model.WeightFormat
import com.refassistant.app.util.rememberBatteryPercent

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MatchScreen(
    currentWeight: WeightClass,
    currentFormat: WeightFormat,
    boutNumber: Int,
    totalBouts: Int,
    choiceForBout: ChoiceSide,
    choicePrompted: Boolean,
    availableFormats: List<WeightFormat>,
    redTeamScore: Int,
    greenTeamScore: Int,
    lastDualRedScore: Int?,
    lastDualGreenScore: Int?,
    exhMatchNumber: Int,
    teamScoreTrackingEnabled: Boolean,
    onNextMatch: () -> Unit,
    onUndoPreviousMatch: () -> Unit,
    resultDisplayMs: Long = 3_000L,
    canOpenDualLog: Boolean = false,
    onOpenDualLog: () -> Unit = {},
    setupPending: Boolean = false,
    onDismissSetup: () -> Unit = {},
    onRecordBoutResult: (ChoiceSide, BoutOutcome) -> Unit,
    onEndDual: () -> Unit,
    onSetFormatAndWeight: (WeightFormat, WeightClass) -> Unit,
    onSetChoice: (ChoiceSide, ChoiceParity) -> Unit,
    onDismissChoicePrompt: () -> Unit,
    onLongPressFeedback: () -> Unit = {},
    onLastBoutResultFeedback: () -> Unit = {},
    isAmbient: Boolean = false
) {
    var showPicker by remember { mutableStateOf(false) }
    var showWeightMenu by remember { mutableStateOf(false) }
    var resultFlash by remember { mutableStateOf<ResultFlash?>(null) }

    // Briefly show the result that was just entered, then fall through to the next match.
    LaunchedEffect(resultFlash) {
        if (resultFlash != null) {
            delay(resultDisplayMs)
            resultFlash = null
        }
    }
    resultFlash?.let { flash ->
        if (!isAmbient) {
            ResultFlashScreen(flash = flash, onDismiss = { resultFlash = null })
            return
        }
    }

    // After New Event / first launch, open the picker once so a dual is set up before its coin toss.
    LaunchedEffect(setupPending) {
        if (setupPending && !isAmbient) showPicker = true
    }
    var showOutcomePicker by remember { mutableStateOf(false) }
    var pendingEndDual by remember { mutableStateOf<PendingEndDual?>(null) }
    val isLastBout = boutNumber > 0 && boutNumber == totalBouts

    // Buzz when the last bout's result is entered and the end-dual prompt appears.
    LaunchedEffect(pendingEndDual != null) {
        if (pendingEndDual != null) onLastBoutResultFeedback()
    }

    if (showPicker && !isAmbient) {
        WeightClassPicker(
            currentFormat = currentFormat,
            availableFormats = availableFormats,
            onSelect = { format, weight ->
                onSetFormatAndWeight(format, weight)
                showPicker = false
            },
            onDismiss = {
                showPicker = false
                onDismissSetup()
            }
        )
        return
    }

    if (showWeightMenu && !isAmbient) {
        ActionMenu(
            title = "Bout $boutNumber",
            actions = buildList {
                if (boutNumber > 1) {
                    add("Previous match" to {
                        showWeightMenu = false
                        onUndoPreviousMatch()
                    })
                }
                add("New dual" to {
                    showWeightMenu = false
                    showPicker = true
                })
                add("Cancel" to { showWeightMenu = false })
            }
        )
        return
    }

    if (!isAmbient && !choicePrompted && !currentWeight.isExhibition) {
        ChoicePrompt(
            onSelect = onSetChoice,
            onSkip = onDismissChoicePrompt
        )
        return
    }

    if (showOutcomePicker && !isAmbient) {
        BoutOutcomePicker(
            onSelect = { winner, outcome ->
                showOutcomePicker = false
                if (isLastBout) {
                    val (rNew, gNew) = projectedScore(
                        redTeamScore, greenTeamScore, winner, outcome
                    )
                    pendingEndDual = PendingEndDual.Outcome(winner, outcome, rNew, gNew)
                } else {
                    val flash = ResultFlash(currentWeight.label, winner, outcome)
                    onRecordBoutResult(winner, outcome)
                    if (resultDisplayMs > 0) resultFlash = flash
                }
            },
            onSkip = {
                showOutcomePicker = false
                if (isLastBout) {
                    pendingEndDual = PendingEndDual.Skip(redTeamScore, greenTeamScore)
                } else {
                    onNextMatch()
                }
            }
        )
        return
    }

    pendingEndDual?.let { pending ->
        EndDualPrompt(
            redScore = pending.redScore,
            greenScore = pending.greenScore,
            showScore = teamScoreTrackingEnabled,
            onConfirm = {
                when (pending) {
                    is PendingEndDual.Outcome -> {
                        val flash = ResultFlash(currentWeight.label, pending.winner, pending.outcome)
                        onRecordBoutResult(pending.winner, pending.outcome)
                        if (resultDisplayMs > 0) resultFlash = flash
                    }
                    is PendingEndDual.Skip -> onNextMatch()
                }
                onEndDual()
                pendingEndDual = null
            },
            onCancel = { pendingEndDual = null }
        )
        return
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        val batteryPct = rememberBatteryPercent()
        TimeText(
            timeTextStyle = TimeTextDefaults.timeTextStyle(
                color = if (isAmbient) Color.DarkGray else Color.White
            )
        )
        // Low-battery warning at the bottom center, mirroring the clock at the top. The old
        // top-left spot was outside the round display's visible area.
        if (batteryPct <= LOW_BATTERY_PERCENT) {
            Text(
                text = "${batteryPct}%",
                style = MaterialTheme.typography.caption2,
                color = when {
                    isAmbient -> Color.DarkGray
                    batteryPct <= 5 -> Color(0xFFFF5252)
                    batteryPct <= 15 -> Color(0xFFFF9800)
                    else -> Color.White // same as the clock above
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 8.dp)
            )
        }

        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Dual status section (bout counter, score, format): tap to open the dual's log.
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = if (canOpenDualLog && !isAmbient) {
                    Modifier
                        .clickable(onClick = onOpenDualLog)
                        .padding(horizontal = 16.dp, vertical = 2.dp)
                } else {
                    Modifier
                }
            ) {
            if (boutNumber > 0) {
                Text(
                    text = "Bout $boutNumber / $totalBouts",
                    style = MaterialTheme.typography.caption2,
                    color = if (isAmbient) Color.DarkGray else Color.Gray
                )
            }

            val showLiveScore = teamScoreTrackingEnabled && !currentWeight.isExhibition
            val showLastScore = teamScoreTrackingEnabled && currentWeight.isExhibition &&
                lastDualRedScore != null && lastDualGreenScore != null
            if (showLiveScore) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "$redTeamScore",
                        style = MaterialTheme.typography.caption1,
                        color = if (isAmbient) Color.DarkGray else Color(0xFFFF8A80)
                    )
                    Text(
                        text = "  -  ",
                        style = MaterialTheme.typography.caption1,
                        color = if (isAmbient) Color.DarkGray else Color.Gray
                    )
                    Text(
                        text = "$greenTeamScore",
                        style = MaterialTheme.typography.caption1,
                        color = if (isAmbient) Color.DarkGray else Color(0xFF69F0AE)
                    )
                }
            } else if (showLastScore) {
                Text(
                    text = "Last dual",
                    style = MaterialTheme.typography.caption3,
                    color = if (isAmbient) Color.DarkGray else Color.Gray
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "$lastDualRedScore",
                        style = MaterialTheme.typography.caption1,
                        color = if (isAmbient) Color.DarkGray else Color(0xFFFF8A80)
                    )
                    Text(
                        text = "  -  ",
                        style = MaterialTheme.typography.caption1,
                        color = if (isAmbient) Color.DarkGray else Color.Gray
                    )
                    Text(
                        text = "$lastDualGreenScore",
                        style = MaterialTheme.typography.caption1,
                        color = if (isAmbient) Color.DarkGray else Color(0xFF69F0AE)
                    )
                }
            }

            Text(
                text = currentFormat.label,
                style = MaterialTheme.typography.caption1,
                color = if (isAmbient) Color.DarkGray else Color.Gray
            )
            }

            Spacer(modifier = Modifier.height(2.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                ChoiceArrow(
                    side = ChoiceSide.RED,
                    active = choiceForBout == ChoiceSide.RED,
                    leftSlot = true,
                    isAmbient = isAmbient
                )
                Spacer(Modifier.width(4.dp))
                val weightLabel = if (currentWeight.isExhibition)
                    "${currentWeight.label} - $exhMatchNumber"
                else currentWeight.label
                Text(
                    text = weightLabel,
                    style = if (currentWeight.isExhibition)
                        MaterialTheme.typography.display2
                    else MaterialTheme.typography.display1,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    modifier = if (isAmbient) Modifier else Modifier.combinedClickable(
                        onClick = {},
                        // Shortcut for Previous match (same as the long-press menu entry).
                        onDoubleClick = {
                            if (boutNumber > 1) {
                                onLongPressFeedback()
                                onUndoPreviousMatch()
                            }
                        },
                        onLongClick = {
                            onLongPressFeedback()
                            // Exhibition has nothing to undo, so go straight to the picker.
                            if (currentWeight.isExhibition) showPicker = true
                            else showWeightMenu = true
                        }
                    )
                )
                Spacer(Modifier.width(4.dp))
                ChoiceArrow(
                    side = ChoiceSide.GREEN,
                    active = choiceForBout == ChoiceSide.GREEN,
                    leftSlot = false,
                    isAmbient = isAmbient
                )
            }

            if (!isAmbient) {
                Spacer(modifier = Modifier.height(16.dp))

                Button(
                    onClick = {
                        when {
                            currentWeight.isExhibition -> onNextMatch()
                            !teamScoreTrackingEnabled && isLastBout ->
                                pendingEndDual = PendingEndDual.Skip(redTeamScore, greenTeamScore)
                            !teamScoreTrackingEnabled -> onNextMatch()
                            else -> showOutcomePicker = true
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth(0.65f)
                        .height(36.dp),
                    shape = RoundedCornerShape(50)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Text("Next Match", style = MaterialTheme.typography.body2)
                    }
                }
            }
        }

        if (!isAmbient) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .width(15.dp)
                    .fillMaxHeight()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color.Red.copy(alpha = 0.5f),
                                Color.Transparent
                            )
                        )
                    )
            )

            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .width(15.dp)
                    .fillMaxHeight()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.Green.copy(alpha = 0.5f)
                            )
                        )
                    )
            )
        }
    }
}

/** Highest battery percentage at which the warning is shown (30% and below). */
private const val LOW_BATTERY_PERCENT = 30

private sealed class PendingEndDual {
    abstract val redScore: Int
    abstract val greenScore: Int

    data class Outcome(
        val winner: ChoiceSide,
        val outcome: BoutOutcome,
        override val redScore: Int,
        override val greenScore: Int
    ) : PendingEndDual()

    data class Skip(
        override val redScore: Int,
        override val greenScore: Int
    ) : PendingEndDual()
}

private fun projectedScore(
    red: Int,
    green: Int,
    winner: ChoiceSide,
    outcome: BoutOutcome
): Pair<Int, Int> {
    if (winner == ChoiceSide.NONE || outcome == BoutOutcome.DOUBLE_FORFEIT) return red to green
    val pts = outcome.teamPoints
    return when (winner) {
        ChoiceSide.RED -> (red + pts) to green
        ChoiceSide.GREEN -> red to (green + pts)
        ChoiceSide.NONE -> red to green
    }
}

@Composable
private fun EndDualPrompt(
    redScore: Int,
    greenScore: Int,
    showScore: Boolean,
    onConfirm: () -> Unit,
    onCancel: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            Text(
                text = "End dual?",
                style = MaterialTheme.typography.title3,
                color = Color.White,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )

            if (showScore) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "$redScore",
                        style = MaterialTheme.typography.title2,
                        color = Color(0xFFFF8A80)
                    )
                    Text(
                        text = "  -  ",
                        style = MaterialTheme.typography.title2,
                        color = Color.Gray
                    )
                    Text(
                        text = "$greenScore",
                        style = MaterialTheme.typography.title2,
                        color = Color(0xFF69F0AE)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onCancel,
                    modifier = Modifier.size(44.dp),
                    colors = ButtonDefaults.secondaryButtonColors(),
                    shape = CircleShape
                ) {
                    Text("✕", style = MaterialTheme.typography.title2, color = Color.White)
                }

                Spacer(modifier = Modifier.width(20.dp))

                Button(
                    onClick = onConfirm,
                    modifier = Modifier.size(44.dp),
                    colors = ButtonDefaults.primaryButtonColors(),
                    shape = CircleShape
                ) {
                    Text("✓", style = MaterialTheme.typography.title2)
                }
            }
        }
    }
}

@Composable
private fun ChoiceArrow(side: ChoiceSide, active: Boolean, leftSlot: Boolean, isAmbient: Boolean) {
    val color = when {
        !active -> Color.Transparent
        isAmbient -> Color.White
        side == ChoiceSide.RED -> Color(0xFFFF5252)
        else -> Color(0xFF69F0AE)
    }
    // Arrow points AWAY from the weight text toward its side, so left slot (red) points left
    Text(
        text = if (leftSlot) "◀" else "▶",
        style = MaterialTheme.typography.body1,
        color = color
    )
}
