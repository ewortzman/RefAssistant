package com.refassistant.app.util

/** Formats a countdown as m:ss. Rounds up so the display holds "1:30" for the first full second and hits 0:00 exactly at expiry. */
fun formatElapsedTime(remainingMs: Long): String {
    val totalSeconds = (remainingMs + 999) / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "%d:%02d".format(minutes, seconds)
}
