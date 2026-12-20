package com.refassistant.app.model

data class AppSettings(
    val hapticsEnabled: Boolean = true,
    val confirmResetEnabled: Boolean = true,
    val teamScoreTrackingEnabled: Boolean = true,
    val keepAwakeEnabled: Boolean = true,
    val feeTrackingEnabled: Boolean = true,
    val dualFeeCents: Int = DEFAULT_DUAL_FEE_CENTS,
    val exhFeeCents: Int = DEFAULT_EXH_FEE_CENTS,
    val bloodDurationMs: Long = 300_000L,
    val injuryDurationMs: Long = 90_000L,
    val recoveryDurationMs: Long = 120_000L,
    val hncDurationMs: Long = 300_000L,
    val dimAfterMs: Long = DEFAULT_DIM_AFTER_MS,
    val dimBrightnessPercent: Int = DEFAULT_DIM_BRIGHTNESS_PERCENT,
    val resultDisplayMs: Long = DEFAULT_RESULT_DISPLAY_MS,
    val clockPageTimeoutMs: Long = DEFAULT_CLOCK_PAGE_TIMEOUT_MS,
    val enabledFormats: Set<WeightFormat> = DEFAULT_ENABLED_FORMATS
) {
    fun durationFor(type: ClockType): Long = when (type) {
        ClockType.BLOOD -> bloodDurationMs
        ClockType.INJURY -> injuryDurationMs
        ClockType.RECOVERY -> recoveryDurationMs
        ClockType.HNC -> hncDurationMs
    }

    fun withDurationFor(type: ClockType, ms: Long): AppSettings = when (type) {
        ClockType.BLOOD -> copy(bloodDurationMs = ms)
        ClockType.INJURY -> copy(injuryDurationMs = ms)
        ClockType.RECOVERY -> copy(recoveryDurationMs = ms)
        ClockType.HNC -> copy(hncDurationMs = ms)
    }

    /**
     * Returns formats visible in picker. Exhibition always included.
     * If user has toggled off every non-Exhibition format, fall back to all enabled so picker stays usable.
     */
    fun visibleFormats(): List<WeightFormat> {
        val regular = WeightFormat.entries.filter { it != WeightFormat.EXH && it in enabledFormats }
        val effective = if (regular.isEmpty()) WeightFormat.entries.filter { it != WeightFormat.EXH } else regular
        return effective + WeightFormat.EXH
    }

    companion object {
        const val DEFAULT_RESULT_DISPLAY_MS = 3_000L
        const val DEFAULT_CLOCK_PAGE_TIMEOUT_MS = 15_000L
        const val DEFAULT_DUAL_FEE_CENTS = 10_900
        const val DEFAULT_EXH_FEE_CENTS = 580
        const val DEFAULT_DIM_AFTER_MS = 10_000L
        const val DEFAULT_DIM_BRIGHTNESS_PERCENT = 5
        val DEFAULT_ENABLED_FORMATS: Set<WeightFormat> = WeightFormat.entries
            .filter { it != WeightFormat.EXH }
            .toSet()
    }
}
