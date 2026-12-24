package com.refassistant.app.model

/**
 * Snapshot of a dual meet. Completed duals are stored in event history; the active dual is
 * shown in review as an in-progress summary.
 */
data class DualSummary(
    val format: WeightFormat,
    val startingWeight: String,
    val boutsCompleted: Int,
    val totalBouts: Int,
    val redTeamScore: Int,
    val greenTeamScore: Int,
    val startedAtEpochMs: Long,
    val endedAtEpochMs: Long,
    val results: List<BoutResult> = emptyList(),
    val penalties: List<TeamPenalty> = emptyList(),
    /** True for the dual currently being run (not persisted; built on demand for review). */
    val inProgress: Boolean = false
) {
    val durationMs: Long get() = endedAtEpochMs - startedAtEpochMs

    /** Copy with new bout results and/or penalties and the team scores recomputed from them. */
    fun rescored(
        results: List<BoutResult> = this.results,
        penalties: List<TeamPenalty> = this.penalties
    ): DualSummary = copy(
        results = results,
        penalties = penalties,
        redTeamScore = results.redScore() + penalties.pointsFor(ChoiceSide.RED),
        greenTeamScore = results.greenScore() + penalties.pointsFor(ChoiceSide.GREEN)
    )
}
