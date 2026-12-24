package com.refassistant.app.viewmodel

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.refassistant.app.data.MatchStateRepository
import com.refassistant.app.data.SettingsRepository
import com.refassistant.app.model.AppSettings
import com.refassistant.app.model.BoutOutcome
import com.refassistant.app.model.BoutResult
import com.refassistant.app.model.PenaltyType
import com.refassistant.app.model.TeamPenalty
import com.refassistant.app.model.pointsFor
import com.refassistant.app.model.greenScore
import com.refassistant.app.model.redScore
import com.refassistant.app.model.ChoiceParity
import com.refassistant.app.model.ChoiceSide
import com.refassistant.app.model.ClockType
import com.refassistant.app.model.DualSummary
import com.refassistant.app.model.StopwatchState
import com.refassistant.app.model.WeightClass
import com.refassistant.app.model.WeightFormat
import com.refassistant.app.model.choiceForBout
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class ClockColor { RED, GREEN }

/**
 * State before one run of a clock was started. [count] is that clock's own counter
 * (injury runs for INJURY, HNC starts for HNC, unused otherwise).
 */
data class ClockUndoSnapshot(
    val clockState: StopwatchState,
    val count: Int
)

sealed class ClockEffect {
    object Expired : ClockEffect()
    object Defaulted : ClockEffect()
    data class Undone(val color: ClockColor, val type: ClockType) : ClockEffect()
}

data class MatchUiState(
    val weightFormat: WeightFormat = WeightFormat.COED_14,
    val matchOrder: List<WeightClass> = WeightClass.buildMatchOrder(WeightFormat.COED_14, WeightClass.defaultFirst()),
    val matchIndex: Int = 0,
    val currentWeight: WeightClass = WeightClass.defaultFirst(),
    val redClocks: Map<ClockType, StopwatchState> = ClockType.entries.associateWith { StopwatchState() },
    val greenClocks: Map<ClockType, StopwatchState> = ClockType.entries.associateWith { StopwatchState() },
    val redInjuryTimeouts: Int = 0,
    val greenInjuryTimeouts: Int = 0,
    val redHncStarts: Int = 0,
    val greenHncStarts: Int = 0,
    val redUndo: Map<ClockType, List<ClockUndoSnapshot>> = emptyMap(),
    val greenUndo: Map<ClockType, List<ClockUndoSnapshot>> = emptyMap(),
    val exhCount: Int = 0,
    val choiceWinner: ChoiceSide = ChoiceSide.NONE,
    val choiceWinnerTook: ChoiceParity = ChoiceParity.ODD,
    val choicePrompted: Boolean = false,
    val boutResults: List<BoutResult> = emptyList(),
    val penalties: List<TeamPenalty> = emptyList(),
    val dualStartedAtEpochMs: Long = 0L,
    val eventHistory: List<DualSummary> = emptyList(),
    val eventStartedAtEpochMs: Long = 0L,
    /** One-shot: open the weight picker on the main screen. Not persisted. */
    val setupPending: Boolean = false
) {
    /** Bout number (1-indexed). 0 if in Exhibition mode. */
    val boutNumber: Int
        get() = if (currentWeight.isExhibition) 0 else matchIndex + 1

    val totalBouts: Int
        get() = matchOrder.size

    /** Team scores are derived from the bout log (single source of truth). */
    val redTeamScore: Int get() = boutResults.redScore() + penalties.pointsFor(ChoiceSide.RED)
    val greenTeamScore: Int get() = boutResults.greenScore() + penalties.pointsFor(ChoiceSide.GREEN)

    /** The dual in progress as a summary (null in Exhibition). */
    val activeDual: DualSummary?
        get() {
            if (currentWeight.isExhibition) return null
            return DualSummary(
                format = weightFormat,
                startingWeight = matchOrder.firstOrNull()?.label ?: "?",
                boutsCompleted = boutResults.size,
                totalBouts = matchOrder.size,
                redTeamScore = redTeamScore,
                greenTeamScore = greenTeamScore,
                startedAtEpochMs = dualStartedAtEpochMs,
                endedAtEpochMs = dualStartedAtEpochMs,
                results = boutResults,
                penalties = penalties,
                inProgress = true
            )
        }

    /** Completed duals plus the active dual once it has a result or penalty, for review. */
    val reviewDuals: List<DualSummary>
        get() {
            val active = activeDual
            return if (active != null && (active.results.isNotEmpty() || active.penalties.isNotEmpty())) {
                eventHistory + active
            } else {
                eventHistory
            }
        }

    val choiceForCurrentBout: ChoiceSide
        get() = if (boutNumber == 0) ChoiceSide.NONE
            else choiceForBout(choiceWinner, choiceWinnerTook, boutNumber)
}

@OptIn(FlowPreview::class)
class MatchViewModel(
    application: Application,
    private val settingsRepo: SettingsRepository,
    private val stateRepo: MatchStateRepository
) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(MatchUiState())
    val uiState: StateFlow<MatchUiState> = _uiState.asStateFlow()

    private val _tickNanos = MutableStateFlow(SystemClock.elapsedRealtimeNanos())
    val tickNanos: StateFlow<Long> = _tickNanos.asStateFlow()

    /** True while any clock is running. Drives keep-screen-on so the screen can sleep otherwise. */
    val clockRunning: StateFlow<Boolean> = _uiState
        .map { state ->
            state.redClocks.values.any { it.isRunning } ||
                state.greenClocks.values.any { it.isRunning }
        }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    private val interaction = MutableStateFlow(0L)

    /** Increments on every touch/key/rotary input; used to restart idle timers. */
    val interactionCount: StateFlow<Long> get() = interaction
    private val _dimmed = MutableStateFlow(false)

    /** True when a clock is running and the user has been idle for the configured dim delay. */
    val dimmed: StateFlow<Boolean> = _dimmed.asStateFlow()

    /** Call on any user touch/key/rotary input. Wakes from dim and restarts the idle timer. */
    fun noteInteraction() {
        _dimmed.value = false
        interaction.value = interaction.value + 1
    }

    val settings: StateFlow<AppSettings> = settingsRepo.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    /**
     * Keep the screen on: while a clock runs, or whenever Keep awake is enabled. Only matters while
     * the app is in the foreground; pressing home lets the screen time out normally.
     */
    val screenAwake: StateFlow<Boolean> = combine(
        clockRunning,
        settings.map { it.keepAwakeEnabled }.distinctUntilChanged()
    ) { running, keepAwake -> running || keepAwake }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    private val _effects = MutableSharedFlow<ClockEffect>(extraBufferCapacity = 16)
    val effects: SharedFlow<ClockEffect> = _effects.asSharedFlow()

    private val _initialized = MutableStateFlow(false)
    val initialized: StateFlow<Boolean> = _initialized.asStateFlow()

    private var startingWeight: String = "106"

    init {
        viewModelScope.launch {
            val restored = stateRepo.loadOnce()
            if (restored != null) {
                _uiState.value = stampActiveDual(restored)
                startingWeight = restored.matchOrder.firstOrNull()?.label ?: "106"
            } else {
                _uiState.value = freshEventState()
            }
            _initialized.value = true
        }

        // Tick loop: only runs while a clock is running. Wakes once per displayed-second boundary
        // of the soonest-changing running clock, so the display and expiry stay in sync at ~1 wakeup/s.
        viewModelScope.launch {
            while (true) {
                if (anyClockRunning()) {
                    val now = SystemClock.elapsedRealtimeNanos()
                    _tickNanos.value = now
                    autoStopExpired(now)
                    delay(nextTickDelayMs(now))
                } else {
                    // Wait for state change that makes any clock run
                    _uiState.first { state ->
                        state.redClocks.values.any { it.isRunning } ||
                            state.greenClocks.values.any { it.isRunning }
                    }
                }
            }
        }

        // Dim after idle while a clock runs; any interaction or clock stop restarts the timer.
        viewModelScope.launch {
            val dimAfter = settings.map { it.dimAfterMs }.distinctUntilChanged()
            combine(screenAwake, interaction, dimAfter) { running, _, after -> running to after }
                .collectLatest { (running, after) ->
                _dimmed.value = false
                if (running) {
                    delay(after)
                    _dimmed.value = true
                }
            }
        }

        // Persist state changes, debounced
        viewModelScope.launch {
            _uiState
                .drop(1)
                .debounce(300)
                .onEach { stateRepo.save(it, startingWeight) }
                .distinctUntilChanged()
                .collect {}
        }
    }

    /** Ms until the next displayed second changes on any running clock (plus a small margin). */
    private fun nextTickDelayMs(now: Long): Long {
        val state = _uiState.value
        var next = 1000L
        for (clocks in listOf(state.redClocks, state.greenClocks)) {
            for ((type, sw) in clocks) {
                if (!sw.isRunning) continue
                val frac = sw.remainingMs(settings.value.durationFor(type), now) % 1000
                val d = if (frac == 0L) 1000L else frac
                if (d < next) next = d
            }
        }
        return next + TICK_MARGIN_MS
    }

    private fun anyClockRunning(): Boolean {
        val state = _uiState.value
        return state.redClocks.values.any { it.isRunning } ||
            state.greenClocks.values.any { it.isRunning }
    }

    private fun autoStopExpired(now: Long) {
        var fired = false
        _uiState.update { state ->
            var changed = false
            fun stopIfExpired(clocks: Map<ClockType, StopwatchState>): Map<ClockType, StopwatchState> {
                return clocks.mapValues { (type, sw) ->
                    val duration = settings.value.durationFor(type)
                    if (sw.isRunning && sw.remainingMs(duration, now) == 0L) {
                        changed = true
                        fired = true
                        sw.copy(
                            elapsedMs = duration,
                            isRunning = false,
                            startTimeNanos = 0L
                        )
                    } else sw
                }
            }
            val newRed = stopIfExpired(state.redClocks)
            val newGreen = stopIfExpired(state.greenClocks)
            if (changed) state.copy(redClocks = newRed, greenClocks = newGreen) else state
        }
        if (fired) viewModelScope.launch { _effects.emit(ClockEffect.Expired) }
    }

    private val freshClocks get() = ClockType.entries.associateWith { StopwatchState() }

    fun setFormatAndWeight(format: WeightFormat, weight: WeightClass) {
        val matchOrder = if (format == WeightFormat.EXH) emptyList()
            else WeightClass.buildMatchOrder(format, weight)
        startingWeight = if (format == WeightFormat.EXH) "106" else weight.label
        val now = System.currentTimeMillis()
        _uiState.update {
            it.copy(
                setupPending = false,
                weightFormat = format,
                matchOrder = matchOrder,
                matchIndex = 0,
                currentWeight = if (format == WeightFormat.EXH) WeightClass.EXH else weight,
                redClocks = freshClocks, greenClocks = freshClocks,
                redInjuryTimeouts = 0, greenInjuryTimeouts = 0,
                redHncStarts = 0, greenHncStarts = 0,
                redUndo = emptyMap(), greenUndo = emptyMap(),
                choiceWinner = ChoiceSide.NONE,
                choiceWinnerTook = ChoiceParity.ODD,
                choicePrompted = false,
                boutResults = emptyList(),
                penalties = emptyList(),
                dualStartedAtEpochMs = if (format == WeightFormat.EXH) it.dualStartedAtEpochMs else now,
                eventStartedAtEpochMs = if (it.eventStartedAtEpochMs == 0L) now else it.eventStartedAtEpochMs
            )
        }
    }

    /**
     * End the current dual: snapshot it into event history, then reset dual state
     * to Exhibition mode (clocks/scores/choice cleared, exhCount preserved).
     * No-op if currently in Exhibition mode or no dual has been started.
     */
    fun endDualAndRecord() {
        val now = System.currentTimeMillis()
        _uiState.update { state ->
            val format = state.weightFormat
            if (format == WeightFormat.EXH) return@update state
            val startedAt = if (state.dualStartedAtEpochMs > 0L) state.dualStartedAtEpochMs else now
            val summary = DualSummary(
                format = format,
                startingWeight = state.matchOrder.firstOrNull()?.label ?: "?",
                boutsCompleted = state.matchIndex.coerceAtMost(state.matchOrder.size),
                totalBouts = state.matchOrder.size,
                redTeamScore = state.redTeamScore,
                greenTeamScore = state.greenTeamScore,
                startedAtEpochMs = startedAt,
                endedAtEpochMs = now,
                results = state.boutResults,
                penalties = state.penalties
            )
            state.copy(
                eventHistory = state.eventHistory + summary,
                weightFormat = WeightFormat.EXH,
                matchOrder = emptyList(),
                matchIndex = 0,
                currentWeight = WeightClass.EXH,
                redClocks = freshClocks, greenClocks = freshClocks,
                redInjuryTimeouts = 0, greenInjuryTimeouts = 0,
                redHncStarts = 0, greenHncStarts = 0,
                redUndo = emptyMap(), greenUndo = emptyMap(),
                choiceWinner = ChoiceSide.NONE,
                choiceWinnerTook = ChoiceParity.ODD,
                choicePrompted = false,
                boutResults = emptyList(),
                penalties = emptyList(),
                dualStartedAtEpochMs = 0L
            )
        }
    }

    /** Reset event: clears dual history, Exhibition count, and all dual state. */
    fun newEvent() {
        startingWeight = "106"
        _uiState.value = freshEventState()
    }

    /** Exhibition mode with no active dual; the main screen opens the picker once. */
    private fun freshEventState(): MatchUiState = MatchUiState(
        weightFormat = WeightFormat.EXH,
        matchOrder = emptyList(),
        currentWeight = WeightClass.EXH,
        eventStartedAtEpochMs = System.currentTimeMillis(),
        setupPending = true
    )

    /** The setup picker was shown and dismissed or used; don't open it again. */
    fun dismissSetup() {
        _uiState.update { if (it.setupPending) it.copy(setupPending = false) else it }
    }

    /**
     * The default state has an active (non-Exhibition) dual but no start timestamp, which hides the
     * End Dual button until a format is picked. Stamp it so the first dual behaves like later ones.
     */
    private fun stampActiveDual(state: MatchUiState): MatchUiState {
        if (state.currentWeight.isExhibition || state.dualStartedAtEpochMs > 0L) return state
        val now = System.currentTimeMillis()
        return state.copy(
            dualStartedAtEpochMs = now,
            eventStartedAtEpochMs = if (state.eventStartedAtEpochMs == 0L) now else state.eventStartedAtEpochMs
        )
    }

    fun setChoice(winner: ChoiceSide, took: ChoiceParity) {
        _uiState.update {
            it.copy(choiceWinner = winner, choiceWinnerTook = took, choicePrompted = true)
        }
    }

    fun dismissChoicePrompt() {
        _uiState.update { it.copy(choicePrompted = true) }
    }

    /** Skip: advance without a result. Logged as skipped in a dual; just counts in Exhibition. */
    fun nextMatch() {
        _uiState.update { advanceState(logResult(it, ChoiceSide.NONE, null)) }
    }

    /**
     * Record a dual-meet bout result with winner and outcome, then advance to next bout.
     * No scoring for Exhibition (matches user's admin-only scope).
     */
    fun recordBoutResult(winner: ChoiceSide, outcome: BoutOutcome) {
        _uiState.update { advanceState(logResult(it, winner, outcome)) }
    }

    /**
     * Change the result of one bout in an archived or the active dual and recompute that dual's
     * team scores. Used by the review screen to fix a wrongly entered result.
     */
    fun editDualResult(dualIndex: Int, boutIndex: Int, winner: ChoiceSide, outcome: BoutOutcome) {
        _uiState.update { state ->
            // The index just past the archived duals is the active dual: edit its live log.
            if (dualIndex == state.eventHistory.size) {
                val old = state.boutResults.getOrNull(boutIndex) ?: return@update state
                return@update state.copy(
                    boutResults = state.boutResults.toMutableList().also {
                        it[boutIndex] = BoutResult(old.weight, winner, outcome)
                    }
                )
            }
            val dual = state.eventHistory.getOrNull(dualIndex) ?: return@update state
            val old = dual.results.getOrNull(boutIndex) ?: return@update state
            val results = dual.results.toMutableList().also {
                it[boutIndex] = BoutResult(old.weight, winner, outcome)
            }
            val updated = dual.rescored(results = results)
            state.copy(
                eventHistory = state.eventHistory.toMutableList().also { it[dualIndex] = updated }
            )
        }
    }

    /**
     * Assess a team penalty on the dual at [dualIndex] (the index just past the archived duals is
     * the active dual). It is positioned after the bouts completed so far.
     */
    fun assessPenalty(dualIndex: Int, side: ChoiceSide, type: PenaltyType) {
        _uiState.update { state ->
            if (dualIndex == state.eventHistory.size) {
                if (state.currentWeight.isExhibition) return@update state
                return@update state.copy(
                    penalties = state.penalties + TeamPenalty(side, type, state.boutResults.size)
                )
            }
            val dual = state.eventHistory.getOrNull(dualIndex) ?: return@update state
            val updated = dual.rescored(
                penalties = dual.penalties + TeamPenalty(side, type, dual.results.size)
            )
            state.copy(eventHistory = state.eventHistory.toMutableList().also { it[dualIndex] = updated })
        }
    }

    fun removePenalty(dualIndex: Int, penaltyIndex: Int) {
        _uiState.update { state ->
            if (dualIndex == state.eventHistory.size) {
                if (penaltyIndex !in state.penalties.indices) return@update state
                return@update state.copy(
                    penalties = state.penalties.toMutableList().also { it.removeAt(penaltyIndex) }
                )
            }
            val dual = state.eventHistory.getOrNull(dualIndex) ?: return@update state
            if (penaltyIndex !in dual.penalties.indices) return@update state
            val updated = dual.rescored(
                penalties = dual.penalties.toMutableList().also { it.removeAt(penaltyIndex) }
            )
            state.copy(eventHistory = state.eventHistory.toMutableList().also { it[dualIndex] = updated })
        }
    }

    /**
     * Step back one bout in the active dual: drop the last logged result (and its points) and
     * return to that weight with fresh clocks. No-op in Exhibition or on the first bout.
     */
    fun undoPreviousMatch() {
        _uiState.update { state ->
            if (state.currentWeight.isExhibition || state.boutResults.isEmpty() || state.matchIndex == 0) {
                return@update state
            }
            val prev = state.matchIndex - 1
            state.copy(
                boutResults = state.boutResults.dropLast(1),
                matchIndex = prev,
                currentWeight = state.matchOrder[prev],
                redClocks = freshClocks, greenClocks = freshClocks,
                redInjuryTimeouts = 0, greenInjuryTimeouts = 0,
                redHncStarts = 0, greenHncStarts = 0,
                redUndo = emptyMap(), greenUndo = emptyMap()
            )
        }
    }

    private fun logResult(state: MatchUiState, winner: ChoiceSide, outcome: BoutOutcome?): MatchUiState {
        if (state.currentWeight.isExhibition) return state
        return state.copy(
            boutResults = state.boutResults + BoutResult(state.currentWeight.label, winner, outcome)
        )
    }

    private fun advanceState(state: MatchUiState): MatchUiState {
        val base = state.copy(
            redClocks = freshClocks, greenClocks = freshClocks,
            redInjuryTimeouts = 0, greenInjuryTimeouts = 0,
            redHncStarts = 0, greenHncStarts = 0,
            redUndo = emptyMap(), greenUndo = emptyMap()
        )
        return if (state.currentWeight.isExhibition) {
            base.copy(exhCount = state.exhCount + 1)
        } else {
            val nextIndex = state.matchIndex + 1
            if (nextIndex >= state.matchOrder.size) {
                base.copy(matchIndex = nextIndex, currentWeight = WeightClass.EXH)
            } else {
                base.copy(matchIndex = nextIndex, currentWeight = state.matchOrder[nextIndex])
            }
        }
    }

    private fun clocksOf(state: MatchUiState, color: ClockColor) =
        if (color == ClockColor.RED) state.redClocks else state.greenClocks

    private fun undosOf(state: MatchUiState, color: ClockColor) =
        if (color == ClockColor.RED) state.redUndo else state.greenUndo

    private fun withClocksAndUndos(
        state: MatchUiState,
        color: ClockColor,
        clocks: Map<ClockType, StopwatchState>,
        undos: Map<ClockType, List<ClockUndoSnapshot>>
    ): MatchUiState =
        if (color == ClockColor.RED) state.copy(redClocks = clocks, redUndo = undos)
        else state.copy(greenClocks = clocks, greenUndo = undos)

    private fun injuryRunsOf(state: MatchUiState, color: ClockColor): Int =
        if (color == ClockColor.RED) state.redInjuryTimeouts else state.greenInjuryTimeouts

    private fun hncStartsOf(state: MatchUiState, color: ClockColor): Int =
        if (color == ClockColor.RED) state.redHncStarts else state.greenHncStarts

    private fun withInjuryRuns(state: MatchUiState, color: ClockColor, value: Int): MatchUiState =
        if (color == ClockColor.RED) state.copy(redInjuryTimeouts = value)
        else state.copy(greenInjuryTimeouts = value)

    private fun withHncStarts(state: MatchUiState, color: ClockColor, value: Int): MatchUiState =
        if (color == ClockColor.RED) state.copy(redHncStarts = value)
        else state.copy(greenHncStarts = value)

    /** Timeouts counting toward a default: every injury run, plus one if HNC was used. */
    private fun injuryTotal(runs: Int, hncStarts: Int): Int = runs + minOf(hncStarts, 1)

    private fun counterOf(state: MatchUiState, color: ClockColor, type: ClockType): Int = when (type) {
        ClockType.INJURY -> injuryRunsOf(state, color)
        ClockType.HNC -> hncStartsOf(state, color)
        else -> 0
    }

    private fun withCounter(state: MatchUiState, color: ClockColor, type: ClockType, value: Int): MatchUiState =
        when (type) {
            ClockType.INJURY -> withInjuryRuns(state, color, value)
            ClockType.HNC -> withHncStarts(state, color, value)
            else -> state
        }

    /** Undo the most recent run of [type]: restore its clock and counter. Null if nothing to undo. */
    private fun popUndo(state: MatchUiState, color: ClockColor, type: ClockType): MatchUiState? {
        val undos = undosOf(state, color)
        val stack = undos[type].orEmpty()
        val snapshot = stack.lastOrNull() ?: return null
        val remaining = stack.dropLast(1)
        val newUndos = if (remaining.isEmpty()) undos - type else undos + (type to remaining)
        val newClocks = clocksOf(state, color) + (type to snapshot.clockState)
        return withCounter(withClocksAndUndos(state, color, newClocks, newUndos), color, type, snapshot.count)
    }

    fun toggleClock(color: ClockColor, type: ClockType) {
        val now = SystemClock.elapsedRealtimeNanos()
        var defTriggered = false
        var injuryUndone = false
        _uiState.update { state ->
            defTriggered = false
            injuryUndone = false
            val clocks = clocksOf(state, color)
            val current = clocks[type] ?: StopwatchState()
            val duration = settings.value.durationFor(type)
            if (!current.isRunning && current.elapsedMs >= duration) return@update state

            if (current.isRunning) {
                val stopped = current.copy(
                    elapsedMs = current.elapsedMs + (now - current.startTimeNanos) / 1_000_000,
                    isRunning = false,
                    startTimeNanos = 0L
                )
                return@update withClocksAndUndos(state, color, clocks + (type to stopped), undosOf(state, color))
            }

            // Starting HNC while Injury is running: undo that injury run (shortcut for stop + undo).
            var s = state
            if (type == ClockType.HNC && clocksOf(s, color)[ClockType.INJURY]?.isRunning == true) {
                popUndo(s, color, ClockType.INJURY)?.let {
                    s = it
                    injuryUndone = true
                }
            }

            val totalBefore = injuryTotal(injuryRunsOf(s, color), hncStartsOf(s, color))
            val snapshot = ClockUndoSnapshot(clockState = current, count = counterOf(s, color, type))
            when (type) {
                ClockType.INJURY -> s = withInjuryRuns(s, color, injuryRunsOf(s, color) + 1)
                ClockType.HNC -> {
                    val starts = hncStartsOf(s, color) + 1
                    s = withHncStarts(s, color, starts)
                    if (starts == 2) defTriggered = true
                }
                else -> {}
            }
            val totalAfter = injuryTotal(injuryRunsOf(s, color), hncStartsOf(s, color))
            if (totalBefore < 3 && totalAfter >= 3) defTriggered = true

            val running = current.copy(isRunning = true, startTimeNanos = now)
            val undos = undosOf(s, color)
            val newUndos = undos + (type to (undos[type].orEmpty() + snapshot))
            withClocksAndUndos(s, color, clocksOf(s, color) + (type to running), newUndos)
        }
        if (injuryUndone) viewModelScope.launch { _effects.emit(ClockEffect.Undone(color, ClockType.INJURY)) }
        if (defTriggered) viewModelScope.launch { _effects.emit(ClockEffect.Defaulted) }
    }

    fun undoClock(color: ClockColor, type: ClockType) {
        var didUndo = false
        _uiState.update { state ->
            val result = popUndo(state, color, type)
            didUndo = result != null
            result ?: state
        }
        if (didUndo) viewModelScope.launch { _effects.emit(ClockEffect.Undone(color, type)) }
    }

    /**
     * Manually set a clock to [remainingMs] (stopped) and optionally its timeout counter
     * (injury runs 0-2, HNC starts 0-1). Clears that clock's undo history. Rejects times
     * outside 1ms..duration. Fires the default haptic if the edit puts the wrestler in default.
     */
    fun editClock(color: ClockColor, type: ClockType, remainingMs: Long, count: Int?) {
        val duration = settings.value.durationFor(type)
        if (remainingMs !in 1L..duration) return
        var defTriggered = false
        _uiState.update { state ->
            defTriggered = false
            val totalBefore = injuryTotal(injuryRunsOf(state, color), hncStartsOf(state, color))
            val edited = StopwatchState(elapsedMs = duration - remainingMs)
            val clocks = clocksOf(state, color) + (type to edited)
            val undos = undosOf(state, color) - type
            var s = withClocksAndUndos(state, color, clocks, undos)
            if (count != null) {
                val max = when (type) {
                    ClockType.INJURY -> 2
                    ClockType.HNC -> 1
                    else -> 0
                }
                s = withCounter(s, color, type, count.coerceIn(0, max))
            }
            val totalAfter = injuryTotal(injuryRunsOf(s, color), hncStartsOf(s, color))
            if (totalBefore < 3 && totalAfter >= 3) defTriggered = true
            s
        }
        if (defTriggered) viewModelScope.launch { _effects.emit(ClockEffect.Defaulted) }
    }

    /** Reset a clock to zero, clearing its undo history and the dots it produced. */
    fun resetClock(color: ClockColor, type: ClockType) {
        _uiState.update { state ->
            val newClocks = clocksOf(state, color) + (type to StopwatchState())
            val newUndos = undosOf(state, color) - type
            withCounter(withClocksAndUndos(state, color, newClocks, newUndos), color, type, 0)
        }
    }

    fun incrementExh() {
        _uiState.update { it.copy(exhCount = it.exhCount + 1) }
    }

    fun decrementExh() {
        _uiState.update { it.copy(exhCount = maxOf(0, it.exhCount - 1)) }
    }

    fun resetExh() {
        _uiState.update { it.copy(exhCount = 0) }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setHaptics(enabled) }
    }

    fun setConfirmResetEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setConfirmReset(enabled) }
    }

    fun setResultDisplay(ms: Long) {
        viewModelScope.launch { settingsRepo.setResultDisplay(ms) }
    }

    fun setClockPageTimeout(ms: Long) {
        viewModelScope.launch { settingsRepo.setClockPageTimeout(ms) }
    }

    fun setFeeTrackingEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setFeeTracking(enabled) }
    }

    fun setDualFee(cents: Int) {
        viewModelScope.launch { settingsRepo.setDualFee(cents) }
    }

    fun setExhFee(cents: Int) {
        viewModelScope.launch { settingsRepo.setExhFee(cents) }
    }

    fun setKeepAwakeEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setKeepAwake(enabled) }
    }

    fun setTeamScoreTrackingEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setTeamScoreTracking(enabled) }
    }

    fun setClockDuration(type: ClockType, ms: Long) {
        viewModelScope.launch { settingsRepo.setDuration(type, ms) }
    }

    fun setDimAfter(ms: Long) {
        viewModelScope.launch { settingsRepo.setDimAfter(ms) }
    }

    fun setDimBrightness(percent: Int) {
        viewModelScope.launch { settingsRepo.setDimBrightness(percent) }
    }

    fun setFormatEnabled(format: WeightFormat, enabled: Boolean) {
        val current = settings.value.enabledFormats
        val updated = if (enabled) current + format else current - format
        viewModelScope.launch { settingsRepo.setEnabledFormats(updated) }
    }

    companion object {
        private const val TICK_MARGIN_MS = 5L

        fun factory(application: Application): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                MatchViewModel(
                    application = application,
                    settingsRepo = SettingsRepository(application),
                    stateRepo = MatchStateRepository(application)
                )
            }
        }
    }
}
