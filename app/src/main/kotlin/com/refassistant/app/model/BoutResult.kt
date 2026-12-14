package com.refassistant.app.model

/**
 * One bout of a dual. [outcome] is null when the bout was skipped (no result entered).
 * A no-contest is [BoutOutcome.DOUBLE_FORFEIT] with no winner.
 */
data class BoutResult(
    val weight: String,
    val winner: ChoiceSide,
    val outcome: BoutOutcome?
) {
    val skipped: Boolean get() = outcome == null
    val noContest: Boolean get() = outcome == BoutOutcome.DOUBLE_FORFEIT

    /** Team points earned by [winner] (0 for skipped, no contest, or no winner). */
    val points: Int
        get() = if (outcome == null || winner == ChoiceSide.NONE || outcome == BoutOutcome.DOUBLE_FORFEIT) 0
        else outcome.teamPoints
}

fun List<BoutResult>.redScore(): Int = filter { it.winner == ChoiceSide.RED }.sumOf { it.points }

fun List<BoutResult>.greenScore(): Int = filter { it.winner == ChoiceSide.GREEN }.sumOf { it.points }

private const val SKIPPED_TOKEN = "SKIP"

/** Encodes as `weight:R|G|N:OUTCOME|SKIP` entries joined by `;`. */
fun encodeBoutResults(results: List<BoutResult>): String = results.joinToString(";") { r ->
    val side = when (r.winner) {
        ChoiceSide.RED -> "R"
        ChoiceSide.GREEN -> "G"
        ChoiceSide.NONE -> "N"
    }
    "${r.weight}:$side:${r.outcome?.name ?: SKIPPED_TOKEN}"
}

fun decodeBoutResults(raw: String?): List<BoutResult> {
    if (raw.isNullOrBlank()) return emptyList()
    return raw.split(";").mapNotNull { entry ->
        val parts = entry.split(":")
        if (parts.size != 3) return@mapNotNull null
        runCatching {
            BoutResult(
                weight = parts[0],
                winner = when (parts[1]) {
                    "R" -> ChoiceSide.RED
                    "G" -> ChoiceSide.GREEN
                    else -> ChoiceSide.NONE
                },
                outcome = if (parts[2] == SKIPPED_TOKEN) null else BoutOutcome.valueOf(parts[2])
            )
        }.getOrNull()
    }
}
