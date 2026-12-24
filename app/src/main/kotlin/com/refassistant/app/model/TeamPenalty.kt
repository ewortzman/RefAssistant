package com.refassistant.app.model

/** Team penalties. Points are added to the penalized team's score (so they are <= 0). */
enum class PenaltyType(
    val fullName: String,
    val shortLabel: String,
    val points: Int,
    val valueLabel: String
) {
    UC_1("Unsportsmanlike Conduct", "UC -1", -1, "-1"),
    UC_2("Unsportsmanlike Conduct", "UC -2", -2, "-2"),
    CM_WARNING("Coach Misconduct", "CM W", 0, "W"),
    CM_1("Coach Misconduct", "CM -1", -1, "-1"),
    CM_2("Coach Misconduct", "CM -2", -2, "-2"),
    FM_3("Flagrant Misconduct", "FM -3", -3, "-3")
}

/**
 * A penalty assessed against [side] (RED or GREEN) after [afterBouts] bouts had been completed in
 * the dual, which positions it in the dual log.
 */
data class TeamPenalty(
    val side: ChoiceSide,
    val type: PenaltyType,
    val afterBouts: Int
)

fun List<TeamPenalty>.pointsFor(side: ChoiceSide): Int =
    filter { it.side == side }.sumOf { it.type.points }

/** Encodes as `R|G:TYPE:afterBouts` entries joined by `;`. */
fun encodePenalties(penalties: List<TeamPenalty>): String = penalties.joinToString(";") { p ->
    "${if (p.side == ChoiceSide.RED) "R" else "G"}:${p.type.name}:${p.afterBouts}"
}

fun decodePenalties(raw: String?): List<TeamPenalty> {
    if (raw.isNullOrBlank()) return emptyList()
    return raw.split(";").mapNotNull { entry ->
        val parts = entry.split(":")
        if (parts.size != 3) return@mapNotNull null
        runCatching {
            TeamPenalty(
                side = if (parts[0] == "R") ChoiceSide.RED else ChoiceSide.GREEN,
                type = PenaltyType.valueOf(parts[1]),
                afterBouts = parts[2].toInt()
            )
        }.getOrNull()
    }
}
