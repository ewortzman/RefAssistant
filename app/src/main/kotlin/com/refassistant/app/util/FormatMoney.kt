package com.refassistant.app.util

/** Formats a cents amount as dollars, e.g. 10900 -> "$109.00". */
fun formatCents(cents: Int): String {
    val abs = kotlin.math.abs(cents)
    return "${if (cents < 0) "-" else ""}$${abs / 100}.${"%02d".format(abs % 100)}"
}
