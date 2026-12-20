package com.refassistant.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.refassistant.app.model.AppSettings
import com.refassistant.app.model.ClockType
import com.refassistant.app.model.WeightFormat
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class SettingsRepository(private val context: Context) {

    val settings: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        val enabledRaw = prefs[ENABLED_FORMATS]
        val enabled = if (enabledRaw == null) AppSettings.DEFAULT_ENABLED_FORMATS
            else enabledRaw.split(",")
                .filter { it.isNotBlank() }
                .mapNotNull { runCatching { WeightFormat.valueOf(it) }.getOrNull() }
                .toSet()
        AppSettings(
            hapticsEnabled = prefs[HAPTICS] ?: true,
            confirmResetEnabled = prefs[CONFIRM_RESET] ?: true,
            teamScoreTrackingEnabled = prefs[TEAM_SCORE_TRACKING] ?: true,
            keepAwakeEnabled = prefs[KEEP_AWAKE] ?: true,
            feeTrackingEnabled = prefs[FEE_TRACKING] ?: true,
            dualFeeCents = prefs[DUAL_FEE_CENTS] ?: AppSettings.DEFAULT_DUAL_FEE_CENTS,
            exhFeeCents = prefs[EXH_FEE_CENTS] ?: AppSettings.DEFAULT_EXH_FEE_CENTS,
            bloodDurationMs = prefs[BLOOD_MS] ?: ClockType.BLOOD.defaultDurationMs,
            injuryDurationMs = prefs[INJURY_MS] ?: ClockType.INJURY.defaultDurationMs,
            recoveryDurationMs = prefs[RECOVERY_MS] ?: ClockType.RECOVERY.defaultDurationMs,
            hncDurationMs = prefs[HNC_MS] ?: ClockType.HNC.defaultDurationMs,
            dimAfterMs = prefs[DIM_AFTER_MS] ?: AppSettings.DEFAULT_DIM_AFTER_MS,
            dimBrightnessPercent = prefs[DIM_BRIGHTNESS] ?: AppSettings.DEFAULT_DIM_BRIGHTNESS_PERCENT,
            resultDisplayMs = prefs[RESULT_DISPLAY_MS] ?: AppSettings.DEFAULT_RESULT_DISPLAY_MS,
            clockPageTimeoutMs = prefs[CLOCK_PAGE_TIMEOUT_MS] ?: AppSettings.DEFAULT_CLOCK_PAGE_TIMEOUT_MS,
            enabledFormats = enabled
        )
    }

    suspend fun setHaptics(enabled: Boolean) {
        context.settingsDataStore.edit { it[HAPTICS] = enabled }
    }

    suspend fun setConfirmReset(enabled: Boolean) {
        context.settingsDataStore.edit { it[CONFIRM_RESET] = enabled }
    }

    suspend fun setTeamScoreTracking(enabled: Boolean) {
        context.settingsDataStore.edit { it[TEAM_SCORE_TRACKING] = enabled }
    }

    suspend fun setResultDisplay(ms: Long) {
        context.settingsDataStore.edit { it[RESULT_DISPLAY_MS] = ms }
    }

    suspend fun setClockPageTimeout(ms: Long) {
        context.settingsDataStore.edit { it[CLOCK_PAGE_TIMEOUT_MS] = ms }
    }

    suspend fun setKeepAwake(enabled: Boolean) {
        context.settingsDataStore.edit { it[KEEP_AWAKE] = enabled }
    }

    suspend fun setFeeTracking(enabled: Boolean) {
        context.settingsDataStore.edit { it[FEE_TRACKING] = enabled }
    }

    suspend fun setDualFee(cents: Int) {
        context.settingsDataStore.edit { it[DUAL_FEE_CENTS] = cents }
    }

    suspend fun setExhFee(cents: Int) {
        context.settingsDataStore.edit { it[EXH_FEE_CENTS] = cents }
    }

    suspend fun setDuration(type: ClockType, ms: Long) {
        val key = when (type) {
            ClockType.BLOOD -> BLOOD_MS
            ClockType.INJURY -> INJURY_MS
            ClockType.RECOVERY -> RECOVERY_MS
            ClockType.HNC -> HNC_MS
        }
        context.settingsDataStore.edit { it[key] = ms }
    }

    suspend fun setDimAfter(ms: Long) {
        context.settingsDataStore.edit { it[DIM_AFTER_MS] = ms }
    }

    suspend fun setDimBrightness(percent: Int) {
        context.settingsDataStore.edit { it[DIM_BRIGHTNESS] = percent }
    }

    suspend fun setEnabledFormats(formats: Set<WeightFormat>) {
        val value = formats.joinToString(",") { it.name }
        context.settingsDataStore.edit { it[ENABLED_FORMATS] = value }
    }

    companion object {
        private val HAPTICS = booleanPreferencesKey("haptics")
        private val CONFIRM_RESET = booleanPreferencesKey("confirm_reset")
        private val RESULT_DISPLAY_MS = longPreferencesKey("result_display_ms")
        private val CLOCK_PAGE_TIMEOUT_MS = longPreferencesKey("clock_page_timeout_ms")
        private val FEE_TRACKING = booleanPreferencesKey("fee_tracking")
        private val DUAL_FEE_CENTS = intPreferencesKey("dual_fee_cents")
        private val EXH_FEE_CENTS = intPreferencesKey("exh_fee_cents")
        private val KEEP_AWAKE = booleanPreferencesKey("keep_awake")
        private val TEAM_SCORE_TRACKING = booleanPreferencesKey("team_score_tracking")
        private val BLOOD_MS = longPreferencesKey("blood_ms")
        private val INJURY_MS = longPreferencesKey("injury_ms")
        private val RECOVERY_MS = longPreferencesKey("recovery_ms")
        private val HNC_MS = longPreferencesKey("hnc_ms")
        private val DIM_AFTER_MS = longPreferencesKey("dim_after_ms")
        private val DIM_BRIGHTNESS = intPreferencesKey("dim_brightness_percent")
        private val ENABLED_FORMATS = stringPreferencesKey("enabled_formats")
    }
}
