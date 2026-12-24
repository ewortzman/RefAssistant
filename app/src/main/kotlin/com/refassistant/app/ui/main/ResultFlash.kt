package com.refassistant.app.ui.main

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.Text
import com.refassistant.app.model.BoutOutcome
import com.refassistant.app.model.BoutResult
import com.refassistant.app.model.ChoiceSide

/** The result that was just entered, shown briefly before the next match. */
data class ResultFlash(
    val weight: String,
    val winner: ChoiceSide,
    val outcome: BoutOutcome
)

private val RedTint = Color(0xFF4A2424)
private val GreenTint = Color(0xFF1F4228)
private val NoContestTint = Color(0xFF3D3D3D)
private val RedAccent = Color(0xFFFF8A80)
private val GreenAccent = Color(0xFF69F0AE)

/** Full-screen confirmation of the selected result. Tap to dismiss early. */
@Composable
fun ResultFlashScreen(flash: ResultFlash, onDismiss: () -> Unit) {
    val points = BoutResult(flash.weight, flash.winner, flash.outcome).points
    val tint = when (flash.winner) {
        ChoiceSide.RED -> RedTint
        ChoiceSide.GREEN -> GreenTint
        ChoiceSide.NONE -> NoContestTint
    }
    val accent = if (flash.winner == ChoiceSide.RED) RedAccent else GreenAccent
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(tint)
            .clickable(onClick = onDismiss),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = flash.weight,
            style = MaterialTheme.typography.display2,
            color = Color.White
        )
        Text(
            text = flash.outcome.label,
            style = MaterialTheme.typography.title3,
            color = Color.White,
            textAlign = TextAlign.Center
        )
        if (flash.winner != ChoiceSide.NONE && points > 0) {
            Text(
                text = "${if (flash.winner == ChoiceSide.RED) "Red" else "Green"} +$points",
                style = MaterialTheme.typography.title2,
                color = accent
            )
        }
    }
}

/** A penalty that was just assessed, shown briefly so the right button can be confirmed. */
data class PenaltyFlash(
    val side: ChoiceSide,
    val type: com.refassistant.app.model.PenaltyType
)

/** Full-screen confirmation of an assessed penalty. Tap to dismiss early. */
@Composable
fun PenaltyFlashScreen(flash: PenaltyFlash, onDismiss: () -> Unit) {
    val isRed = flash.side == ChoiceSide.RED
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(if (isRed) RedTint else GreenTint)
            .clickable(onClick = onDismiss),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = if (isRed) "Red" else "Green",
            style = MaterialTheme.typography.title3,
            color = if (isRed) RedAccent else GreenAccent
        )
        Text(
            text = flash.type.fullName,
            style = MaterialTheme.typography.title3,
            color = Color.White,
            textAlign = TextAlign.Center
        )
        Text(
            text = flash.type.valueLabel,
            style = MaterialTheme.typography.display2,
            color = if (isRed) RedAccent else GreenAccent
        )
    }
}
