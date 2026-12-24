package com.refassistant.app.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import com.refassistant.app.ui.clocks.DimmedClockView
import com.refassistant.app.ui.clocks.DimmedIdleView
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.refassistant.app.util.Haptics
import com.refassistant.app.model.ClockType
import com.refassistant.app.ui.clocks.ClockScreen
import com.refassistant.app.ui.exhcounter.DualLogHost
import com.refassistant.app.ui.exhcounter.EventSummaryScreen
import com.refassistant.app.ui.exhcounter.ExhCounterScreen
import com.refassistant.app.ui.main.MatchScreen
import com.refassistant.app.ui.settings.SettingsGateScreen
import com.refassistant.app.ui.settings.SettingsScreen
import com.refassistant.app.viewmodel.ClockColor
import com.refassistant.app.viewmodel.ClockEffect
import com.refassistant.app.viewmodel.MatchViewModel
import kotlinx.coroutines.flow.collectLatest

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RootPager(viewModel: MatchViewModel, onExit: () -> Unit, isAmbient: Boolean = false) {
    val state by viewModel.uiState.collectAsState()
    val tickState = viewModel.tickNanos.collectAsState()
    val tickNanos: () -> Long = remember(tickState) { { tickState.value } }
    val settings by viewModel.settings.collectAsState()
    val dimmed by viewModel.dimmed.collectAsState()
    val context = LocalContext.current
    val longPressFeedback: () -> Unit = remember(context, settings.hapticsEnabled) {
        { if (settings.hapticsEnabled) Haptics.longPress(context) }
    }
    val lastBoutResultFeedback: () -> Unit = remember(context, settings.hapticsEnabled) {
        { if (settings.hapticsEnabled) Haptics.rolloverWarning(context) }
    }

    val redUndoPulses = remember { mutableStateMapOf<ClockType, Int>() }
    val greenUndoPulses = remember { mutableStateMapOf<ClockType, Int>() }

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            if (effect is ClockEffect.Undone) {
                val map = if (effect.color == ClockColor.RED) redUndoPulses else greenUndoPulses
                map[effect.type] = (map[effect.type] ?: 0) + 1
            }
        }
    }

    var settingsOpen by remember { mutableStateOf(false) }
    var summaryOpen by remember { mutableStateOf(false) }
    var reviewDualIndex by remember { mutableStateOf<Int?>(null) }
    // Dual whose log is open over the home screen (index just past the archived duals = active dual)
    var homeLogIndex by remember { mutableStateOf<Int?>(null) }
    val verticalPagerState = rememberPagerState(initialPage = 0) { 3 }
    val horizontalPagerState = rememberPagerState(initialPage = 1) { 3 }
    val scope = rememberCoroutineScope()

    // Home = the match screen: top row, middle column.
    val atHome by remember {
        derivedStateOf { verticalPagerState.currentPage == 0 && horizontalPagerState.currentPage == 1 }
    }

    // Close settings when pager moves away from the settings gate page
    LaunchedEffect(verticalPagerState) {
        snapshotCollectPage(verticalPagerState) { page ->
            if (page != 2) settingsOpen = false
            if (page != 1) {
                summaryOpen = false
                reviewDualIndex = null
            }
        }
    }

    // Clock page idle: with no clock running and no input for the configured time, go home.
    val onClockPage by remember {
        derivedStateOf { verticalPagerState.currentPage == 0 && horizontalPagerState.currentPage != 1 }
    }
    val anyClockRunning = state.redClocks.values.any { it.isRunning } ||
        state.greenClocks.values.any { it.isRunning }
    val interactionCount by viewModel.interactionCount.collectAsState()
    LaunchedEffect(onClockPage, anyClockRunning, interactionCount, settings.clockPageTimeoutMs, isAmbient) {
        if (onClockPage && !anyClockRunning && !isAmbient && settings.clockPageTimeoutMs > 0) {
            delay(settings.clockPageTimeoutMs)
            // Launch from the composition-level scope: halfway through the scroll the pager's
            // current page becomes home, which changes onClockPage and cancels this effect. A
            // scroll running inside it would be cancelled mid-swipe.
            scope.launch { horizontalPagerState.animateScrollToPage(1) }
        }
    }

    // Back from a top-level page (clocks, Exhibition, settings gate) returns home first; back at
    // home falls through to the system and closes the app. Sub-screens are handled below.
    BackHandler(enabled = !isAmbient && !atHome && !settingsOpen && !summaryOpen) {
        scope.launch {
            if (verticalPagerState.currentPage == 0) {
                horizontalPagerState.animateScrollToPage(1)
            } else {
                horizontalPagerState.scrollToPage(1)
                verticalPagerState.animateScrollToPage(0)
            }
        }
    }

    BackHandler(enabled = settingsOpen || summaryOpen) {
        if (reviewDualIndex != null) {
            reviewDualIndex = null
        } else {
            settingsOpen = false
            summaryOpen = false
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
    VerticalPager(
        state = verticalPagerState,
        userScrollEnabled = !isAmbient && !settingsOpen && !summaryOpen
    ) { row ->
        when (row) {
            0 -> {
                HorizontalPager(
                    state = horizontalPagerState,
                    userScrollEnabled = !isAmbient
                ) { col ->
                    when (col) {
                        0 -> ClockScreen(
                            color = ClockColor.RED,
                            clocks = state.redClocks,
                            tickNanos = tickNanos,
                            injuryTimeouts = state.redInjuryTimeouts,
                            hncStarts = state.redHncStarts,
                            settings = settings,
                            undoPulseKeys = redUndoPulses,
                            onToggle = { viewModel.toggleClock(ClockColor.RED, it) },
                            onDoubleTap = { viewModel.undoClock(ClockColor.RED, it) },
                            onReset = { viewModel.resetClock(ClockColor.RED, it) },
                            onEdit = { t, ms, c -> viewModel.editClock(ClockColor.RED, t, ms, c) },
                            onLongPressFeedback = longPressFeedback,
                            isAmbient = isAmbient
                        )
                        1 -> {
                            val lastDual = state.eventHistory.lastOrNull()
                            MatchScreen(
                                currentWeight = state.currentWeight,
                                currentFormat = state.weightFormat,
                                boutNumber = state.boutNumber,
                                totalBouts = state.totalBouts,
                                choiceForBout = state.choiceForCurrentBout,
                                choicePrompted = state.choicePrompted,
                                availableFormats = settings.visibleFormats(),
                                redTeamScore = state.redTeamScore,
                                greenTeamScore = state.greenTeamScore,
                                lastDualRedScore = lastDual?.redTeamScore,
                                lastDualGreenScore = lastDual?.greenTeamScore,
                                exhMatchNumber = state.exhCount + 1,
                                teamScoreTrackingEnabled = settings.teamScoreTrackingEnabled,
                                onNextMatch = viewModel::nextMatch,
                                onUndoPreviousMatch = viewModel::undoPreviousMatch,
                                resultDisplayMs = settings.resultDisplayMs,
                                canOpenDualLog = !state.currentWeight.isExhibition || state.eventHistory.isNotEmpty(),
                                onOpenDualLog = {
                                    homeLogIndex = if (state.currentWeight.isExhibition) {
                                        state.eventHistory.lastIndex
                                    } else {
                                        state.eventHistory.size
                                    }
                                },
                                setupPending = state.setupPending,
                                onDismissSetup = viewModel::dismissSetup,
                                onRecordBoutResult = viewModel::recordBoutResult,
                                onEndDual = viewModel::endDualAndRecord,
                                onSetFormatAndWeight = viewModel::setFormatAndWeight,
                                onSetChoice = viewModel::setChoice,
                                onDismissChoicePrompt = viewModel::dismissChoicePrompt,
                                onLongPressFeedback = longPressFeedback,
                                onLastBoutResultFeedback = lastBoutResultFeedback,
                                isAmbient = isAmbient
                            )
                        }
                        2 -> ClockScreen(
                            color = ClockColor.GREEN,
                            clocks = state.greenClocks,
                            tickNanos = tickNanos,
                            injuryTimeouts = state.greenInjuryTimeouts,
                            hncStarts = state.greenHncStarts,
                            settings = settings,
                            undoPulseKeys = greenUndoPulses,
                            onToggle = { viewModel.toggleClock(ClockColor.GREEN, it) },
                            onDoubleTap = { viewModel.undoClock(ClockColor.GREEN, it) },
                            onReset = { viewModel.resetClock(ClockColor.GREEN, it) },
                            onEdit = { t, ms, c -> viewModel.editClock(ClockColor.GREEN, t, ms, c) },
                            onLongPressFeedback = longPressFeedback,
                            isAmbient = isAmbient
                        )
                    }
                }
            }
            1 -> {
                val reviewDuals = state.reviewDuals
                val reviewDual = reviewDualIndex?.let { reviewDuals.getOrNull(it) }
                if (summaryOpen && !isAmbient && reviewDual != null) {
                    val dualIndex = reviewDualIndex ?: 0
                    DualLogHost(
                        number = dualIndex + 1,
                        dual = reviewDual,
                        showScore = settings.teamScoreTrackingEnabled,
                        flashMs = settings.resultDisplayMs,
                        onEditBout = { bout, winner, outcome ->
                            viewModel.editDualResult(dualIndex, bout, winner, outcome)
                        },
                        onAssessPenalty = { side, type -> viewModel.assessPenalty(dualIndex, side, type) },
                        onRemovePenalty = { viewModel.removePenalty(dualIndex, it) },
                        onDismiss = { reviewDualIndex = null }
                    )
                } else if (summaryOpen && !isAmbient) {
                    EventSummaryScreen(
                        duals = reviewDuals,
                        showFees = settings.feeTrackingEnabled,
                        exhCount = state.exhCount,
                        dualFeeCents = settings.dualFeeCents,
                        exhFeeCents = settings.exhFeeCents,
                        onSelectDual = { reviewDualIndex = it },
                        onDismiss = { summaryOpen = false }
                    )
                } else {
                    ExhCounterScreen(
                        exhCount = state.exhCount,
                        dualsInEvent = state.eventHistory.size,
                        dualActive = !state.currentWeight.isExhibition && state.dualStartedAtEpochMs > 0L,
                        onIncrement = viewModel::incrementExh,
                        onDecrement = viewModel::decrementExh,
                        onReset = viewModel::resetExh,
                        onEndDual = viewModel::endDualAndRecord,
                        onNewEvent = viewModel::newEvent,
                        onOpenSummary = { summaryOpen = true },
                        confirmReset = settings.confirmResetEnabled,
                        onLongPressFeedback = longPressFeedback,
                        isAmbient = isAmbient
                    )
                }
            }
            2 -> {
                if (settingsOpen && !isAmbient) {
                    SettingsScreen(
                        settings = settings,
                        onToggleHaptics = viewModel::setHapticsEnabled,
                        onToggleConfirm = viewModel::setConfirmResetEnabled,
                        onToggleTeamScore = viewModel::setTeamScoreTrackingEnabled,
                        onToggleKeepAwake = viewModel::setKeepAwakeEnabled,
                        onChangeDuration = viewModel::setClockDuration,
                        onChangeDimAfter = viewModel::setDimAfter,
                        onChangeDimBrightness = viewModel::setDimBrightness,
                        onChangeResultDisplay = viewModel::setResultDisplay,
                        onChangeClockPageTimeout = viewModel::setClockPageTimeout,
                        onToggleFeeTracking = viewModel::setFeeTrackingEnabled,
                        onChangeDualFee = viewModel::setDualFee,
                        onChangeExhFee = viewModel::setExhFee,
                        onToggleFormat = viewModel::setFormatEnabled,
                        isAmbient = false
                    )
                } else {
                    SettingsGateScreen(
                        onOpen = { settingsOpen = true },
                        onExit = onExit,
                        isAmbient = isAmbient
                    )
                }
            }
        }
    }

    // Dual log opened from the home screen's dual status section.
    val homeLogDual = homeLogIndex?.let { index ->
        if (index == state.eventHistory.size) state.activeDual else state.eventHistory.getOrNull(index)
    }
    if (homeLogIndex != null && homeLogDual != null && !isAmbient) {
        val dualIndex = homeLogIndex ?: 0
        DualLogHost(
            number = dualIndex + 1,
            dual = homeLogDual,
            showScore = settings.teamScoreTrackingEnabled,
            flashMs = settings.resultDisplayMs,
            onEditBout = { bout, winner, outcome ->
                viewModel.editDualResult(dualIndex, bout, winner, outcome)
            },
            onAssessPenalty = { side, type -> viewModel.assessPenalty(dualIndex, side, type) },
            onRemovePenalty = { viewModel.removePenalty(dualIndex, it) },
            onDismiss = { homeLogIndex = null }
        )
    }
    // If the dual behind the open log disappears (or we go ambient), close the log.
    LaunchedEffect(homeLogIndex, homeLogDual == null, isAmbient) {
        if (homeLogIndex != null && (homeLogDual == null || isAmbient)) homeLogIndex = null
    }

    if (dimmed && !isAmbient) {
        val clockRunning = state.redClocks.values.any { it.isRunning } ||
            state.greenClocks.values.any { it.isRunning }
        if (clockRunning) {
            DimmedClockView(
                redClocks = state.redClocks,
                greenClocks = state.greenClocks,
                settings = settings,
                tickNanos = tickNanos
            )
        } else {
            DimmedIdleView(
                weightLabel = state.currentWeight.label,
                choiceSide = state.choiceForCurrentBout
            )
        }
    }
    }
}

@OptIn(ExperimentalFoundationApi::class)
private suspend fun snapshotCollectPage(
    pagerState: androidx.compose.foundation.pager.PagerState,
    onPage: (Int) -> Unit
) {
    androidx.compose.runtime.snapshotFlow { pagerState.currentPage }
        .collectLatest { onPage(it) }
}
