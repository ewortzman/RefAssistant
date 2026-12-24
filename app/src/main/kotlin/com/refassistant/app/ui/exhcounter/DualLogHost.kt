package com.refassistant.app.ui.exhcounter

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.refassistant.app.model.BoutOutcome
import com.refassistant.app.model.ChoiceSide
import com.refassistant.app.model.DualSummary
import com.refassistant.app.model.PenaltyType
import com.refassistant.app.ui.common.ConfirmDialog
import com.refassistant.app.ui.main.BoutOutcomePicker
import com.refassistant.app.ui.main.PenaltyFlash
import com.refassistant.app.ui.main.PenaltyFlashScreen
import com.refassistant.app.ui.main.PenaltyPicker
import kotlinx.coroutines.delay

/**
 * One dual's log with everything reachable from it: editing a bout result, assessing a penalty
 * (with its confirmation popup) and removing one. Used from both the event review and the home
 * screen's dual status section.
 */
@Composable
fun DualLogHost(
    number: Int,
    dual: DualSummary,
    showScore: Boolean,
    flashMs: Long,
    onEditBout: (boutIndex: Int, winner: ChoiceSide, outcome: BoutOutcome) -> Unit,
    onAssessPenalty: (ChoiceSide, PenaltyType) -> Unit,
    onRemovePenalty: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    var editingBout by remember { mutableStateOf<Int?>(null) }
    var showPenalties by remember { mutableStateOf(false) }
    var removingPenalty by remember { mutableStateOf<Int?>(null) }
    var flash by remember { mutableStateOf<PenaltyFlash?>(null) }

    LaunchedEffect(flash) {
        if (flash != null) {
            delay(flashMs)
            flash = null
        }
    }

    val editBout = editingBout?.let { dual.results.getOrNull(it) }
    val currentFlash = flash

    when {
        currentFlash != null -> {
            BackHandler(enabled = true) { flash = null }
            PenaltyFlashScreen(flash = currentFlash, onDismiss = { flash = null })
        }
        editBout != null -> {
            BackHandler(enabled = true) { editingBout = null }
            BoutOutcomePicker(
                title = "${editBout.weight} result",
                skipLabel = "Cancel",
                onSelect = { winner, outcome ->
                    onEditBout(editingBout ?: 0, winner, outcome)
                    editingBout = null
                },
                onSkip = { editingBout = null }
            )
        }
        showPenalties -> PenaltyPicker(
            onSelect = { side, type ->
                onAssessPenalty(side, type)
                showPenalties = false
                if (flashMs > 0) flash = PenaltyFlash(side, type)
            },
            onDismiss = { showPenalties = false }
        )
        else -> {
            DualDetailScreen(
                number = number,
                dual = dual,
                showScore = showScore,
                onEditBout = { editingBout = it },
                onOpenPenalties = { showPenalties = true },
                onPenaltyClick = { removingPenalty = it },
                onDismiss = onDismiss
            )
            removingPenalty?.let { index ->
                BackHandler(enabled = true) { removingPenalty = null }
                ConfirmDialog(
                    message = "Remove penalty?",
                    onConfirm = {
                        onRemovePenalty(index)
                        removingPenalty = null
                    },
                    onDismiss = { removingPenalty = null }
                )
            }
        }
    }
}
