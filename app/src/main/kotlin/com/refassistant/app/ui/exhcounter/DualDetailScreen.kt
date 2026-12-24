package com.refassistant.app.ui.exhcounter

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material.Card
import androidx.wear.compose.material.CardDefaults
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.ScalingLazyColumn
import androidx.wear.compose.material.Text
import androidx.wear.compose.material.rememberScalingLazyListState
import com.refassistant.app.model.BoutResult
import com.refassistant.app.model.ChoiceSide
import com.refassistant.app.model.DualSummary
import com.refassistant.app.model.TeamPenalty
import androidx.wear.compose.material.ChipDefaults
import androidx.wear.compose.material.CompactChip
import kotlinx.coroutines.launch

private val RedTint = Color(0xFF4A2424)
private val GreenTint = Color(0xFF1F4228)
private val NoContestTint = Color(0xFF3D3D3D)
private val SkippedTint = Color(0xFF212121)
private val RedAccent = Color(0xFFFF8A80)
private val GreenAccent = Color(0xFF69F0AE)

/** Match-by-match results of one dual: a card per weight class. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun DualDetailScreen(
    number: Int,
    dual: DualSummary,
    showScore: Boolean,
    onEditBout: (Int) -> Unit,
    onOpenPenalties: () -> Unit,
    onPenaltyClick: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val listState = rememberScalingLazyListState()
    val focusRequester = remember { FocusRequester() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    BackHandler(enabled = true) { onDismiss() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        ScalingLazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .onRotaryScrollEvent { event ->
                    scope.launch { listState.scrollBy(event.verticalScrollPixels) }
                    true
                }
                .focusRequester(focusRequester)
                .focusable(),
            state = listState
        ) {
            item {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 2.dp)
                ) {
                    Text(
                        text = "Dual $number",
                        style = MaterialTheme.typography.title3,
                        color = Color.White,
                        textAlign = TextAlign.Center
                    )
                    if (showScore) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("${dual.redTeamScore}", style = MaterialTheme.typography.caption1, color = RedAccent)
                            Text("  -  ", style = MaterialTheme.typography.caption1, color = Color.Gray)
                            Text("${dual.greenTeamScore}", style = MaterialTheme.typography.caption1, color = GreenAccent)
                        }
                    }
                }
            }
            item {
                CompactChip(
                    onClick = onOpenPenalties,
                    colors = ChipDefaults.secondaryChipColors(),
                    label = {
                        Text("Penalties", style = MaterialTheme.typography.caption1, textAlign = TextAlign.Center)
                    }
                )
            }
            if (dual.results.isEmpty() && dual.penalties.isEmpty()) {
                item {
                    Text(
                        text = if (dual.inProgress) "No bouts yet" else "No bout detail recorded",
                        style = MaterialTheme.typography.caption1,
                        color = Color.Gray,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(8.dp)
                    )
                }
            } else {
                // Bouts in order, with each penalty placed after the bouts completed when assessed.
                val bouts = dual.results.size
                for (position in 0..bouts) {
                    dual.penalties.forEachIndexed { penaltyIndex, penalty ->
                        if (penalty.afterBouts.coerceAtMost(bouts) == position) {
                            item { PenaltyCard(penalty, onClick = { onPenaltyClick(penaltyIndex) }) }
                        }
                    }
                    if (position < bouts) {
                        item { BoutCard(dual.results[position], onClick = { onEditBout(position) }) }
                    }
                }
            }
        }
    }
}

@Composable
private fun PenaltyCard(penalty: TeamPenalty, onClick: () -> Unit) {
    val isRed = penalty.side == ChoiceSide.RED
    val tint = if (isRed) RedTint else GreenTint
    val accent = if (isRed) RedAccent else GreenAccent
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
        backgroundPainter = CardDefaults.cardBackgroundPainter(
            startBackgroundColor = tint,
            endBackgroundColor = tint
        ),
        shape = RoundedCornerShape(12.dp)
    ) {
        Box(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
            Text(
                text = penalty.type.fullName,
                style = MaterialTheme.typography.caption1,
                fontWeight = FontWeight.Bold,
                color = accent,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth(0.7f)
            )
            Text(
                text = penalty.type.valueLabel,
                style = MaterialTheme.typography.title2,
                color = accent,
                modifier = Modifier
                    .align(if (isRed) Alignment.CenterStart else Alignment.CenterEnd)
                    .padding(horizontal = 6.dp)
            )
        }
    }
}

@Composable
private fun BoutCard(result: BoutResult, onClick: () -> Unit) {
    val tint = when {
        result.skipped -> SkippedTint
        result.noContest || result.winner == ChoiceSide.NONE -> NoContestTint
        result.winner == ChoiceSide.RED -> RedTint
        else -> GreenTint
    }
    val resultText = when {
        result.skipped -> "Skipped"
        else -> result.outcome!!.label
    }
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
        backgroundPainter = CardDefaults.cardBackgroundPainter(
            startBackgroundColor = tint,
            endBackgroundColor = tint
        ),
        shape = RoundedCornerShape(12.dp)
    ) {
        Box(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = result.weight,
                    style = MaterialTheme.typography.title3,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Text(
                    text = resultText,
                    style = MaterialTheme.typography.caption1,
                    color = if (result.skipped) Color.Gray else Color.White,
                    textAlign = TextAlign.Center
                )
            }
            if (result.points > 0) {
                val onLeft = result.winner == ChoiceSide.RED
                Text(
                    text = "${result.points}",
                    style = MaterialTheme.typography.title2,
                    color = if (onLeft) RedAccent else GreenAccent,
                    modifier = Modifier
                        .align(if (onLeft) Alignment.CenterStart else Alignment.CenterEnd)
                        .padding(horizontal = 6.dp)
                )
            }
        }
    }
}
