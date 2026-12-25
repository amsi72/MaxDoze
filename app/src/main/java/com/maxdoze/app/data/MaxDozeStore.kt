package com.maxdoze.app.data

import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import com.maxdoze.app.shizuku.ChargerDumpsysInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.Calendar

data class BatterySnapshot(
    val level: Int = 0,
    val isPlugged: Boolean = false,
    val pluggedType: Int = 0,
    val isCharging: Boolean = false,
    val temperatureC: Float = 0f,
    val voltageV: Float = 0f,
    val currentMa: Int = 0,
    val powerW: Float = 0f,
    val healthCode: Int = BatteryManager.BATTERY_HEALTH_GOOD,
    val chargerInfo: ChargerDumpsysInfo? = null
)

data class MaxDozeUiState(
    // Percentage threshold
    val targetPercent: Int = 80,
    val thresholdEnabled: Boolean = false,
    // Direct bypass
    val directBypassActive: Boolean = false,
    // Temperature threshold
    val tempCutEnabled: Boolean = false,
    val targetTempC: Int = 40,
    // Night schedule + pre-wake release
    val scheduleEnabled: Boolean = false,
    val scheduleStartMinutes: Int = 22 * 60, // 22:00
    val scheduleTargetPercent: Int = 80,
    val scheduleUseSystemAlarm: Boolean = true,
    val scheduleFixedEndMinutes: Int = 6 * 60 + 30, // 06:30
    val schedulePreWakeMinutes: Int = 15, // 15 min before alarm
    val nextSystemAlarmMillis: Long? = null,
    // Temporary per-session 100% charge override (auto-resets when unplugged)
    val sessionFullChargeOverride: Boolean = false,
    // Appearance & updates
    val themeMode: com.maxdoze.app.ui.theme.AppThemeMode = com.maxdoze.app.ui.theme.AppThemeMode.DARK,
    val autoUpdateEnabled: Boolean = true,
    // Runtime state
    val bypassApplied: Boolean = false,
    val activeReason: String = "",
    val battery: BatterySnapshot = BatterySnapshot()
) {
    val hasAnyAutoRule: Boolean
        get() = directBypassActive || thresholdEnabled || tempCutEnabled || scheduleEnabled || sessionFullChargeOverride
}

object MaxDozeStore {

    private const val PREFS_NAME = "maxdoze_prefs"
    private const val KEY_TARGET = "target_percent"
    private const val KEY_THRESHOLD_ENABLED = "threshold_enabled"
    private const val KEY_DIRECT_ACTIVE = "direct_active"
    private const val KEY_TEMP_ENABLED = "temp_cut_enabled"
    private const val KEY_TEMP_TARGET = "target_temp_c"
    private const val KEY_SCHED_ENABLED = "sched_enabled"
    private const val KEY_SCHED_START = "sched_start_min"
    private const val KEY_SCHED_TARGET = "sched_target_pct"
    private const val KEY_SCHED_USE_ALARM = "sched_use_alarm"
    private const val KEY_SCHED_END = "sched_end_min"
    private const val KEY_SCHED_PREWAKE = "sched_prewake_min"
    private const val KEY_BATTERY_OPT_ASKED = "battery_opt_asked"
    private const val KEY_THEME_MODE = "theme_mode"
    private const val KEY_AUTO_UPDATE = "auto_update_enabled"
    private const val KEY_SESSION_FULL = "session_full_charge"

    private val _state = MutableStateFlow(MaxDozeUiState())
    val state: StateFlow<MaxDozeUiState> = _state.asStateFlow()

    @Volatile
    private var loaded = false

    fun load(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!loaded) {
            loaded = true
            _state.update {
                it.copy(
                    targetPercent = prefs.getInt(KEY_TARGET, 80).coerceIn(20, 95),
                    thresholdEnabled = prefs.getBoolean(KEY_THRESHOLD_ENABLED, false),
                    directBypassActive = prefs.getBoolean(KEY_DIRECT_ACTIVE, false),
                    tempCutEnabled = prefs.getBoolean(KEY_TEMP_ENABLED, false),
                    targetTempC = prefs.getInt(KEY_TEMP_TARGET, 40).coerceIn(30, 50),
                    scheduleEnabled = prefs.getBoolean(KEY_SCHED_ENABLED, false),
                    scheduleStartMinutes = prefs.getInt(KEY_SCHED_START, 22 * 60).coerceIn(0, 1439),
                    scheduleTargetPercent = prefs.getInt(KEY_SCHED_TARGET, 80).coerceIn(20, 95),
                    scheduleUseSystemAlarm = prefs.getBoolean(KEY_SCHED_USE_ALARM, true),
                    scheduleFixedEndMinutes = prefs.getInt(KEY_SCHED_END, 6 * 60 + 30).coerceIn(0, 1439),
                    schedulePreWakeMinutes = prefs.getInt(KEY_SCHED_PREWAKE, 15).coerceIn(5, 60),
                    sessionFullChargeOverride = prefs.getBoolean(KEY_SESSION_FULL, false),
                    themeMode = com.maxdoze.app.ui.theme.AppThemeMode.fromId(prefs.getString(KEY_THEME_MODE, null)),
                    autoUpdateEnabled = prefs.getBoolean(KEY_AUTO_UPDATE, true)
                )
            }
        }
        refreshBattery(context)
        refreshNextSystemAlarm(context)
    }

    fun setSessionFullChargeOverride(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_SESSION_FULL, enabled).apply()
        _state.update { it.copy(sessionFullChargeOverride = enabled) }
    }

    fun setThemeMode(context: Context, mode: com.maxdoze.app.ui.theme.AppThemeMode) {
        prefs(context).edit().putString(KEY_THEME_MODE, mode.id).apply()
        _state.update { it.copy(themeMode = mode) }
    }

    fun setAutoUpdateEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_AUTO_UPDATE, enabled).apply()
        _state.update { it.copy(autoUpdateEnabled = enabled) }
    }

    fun wasBatteryOptPromptShown(context: Context): Boolean =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_BATTERY_OPT_ASKED, false)

    fun markBatteryOptPromptShown(context: Context) {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_BATTERY_OPT_ASKED, true).apply()
    }

    fun setTargetPercent(context: Context, percent: Int) {
        val clamped = percent.coerceIn(20, 95)
        prefs(context).edit().putInt(KEY_TARGET, clamped).apply()
        _state.update { it.copy(targetPercent = clamped) }
    }

    fun setThresholdEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_THRESHOLD_ENABLED, enabled).apply()
        _state.update { it.copy(thresholdEnabled = enabled) }
    }

    fun setDirectBypassActive(context: Context, active: Boolean) {
        prefs(context).edit().putBoolean(KEY_DIRECT_ACTIVE, active).apply()
        _state.update { it.copy(directBypassActive = active) }
    }

    fun setTempCutEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_TEMP_ENABLED, enabled).apply()
        _state.update { it.copy(tempCutEnabled = enabled) }
    }

    fun setTargetTempC(context: Context, tempC: Int) {
        val clamped = tempC.coerceIn(30, 50)
        prefs(context).edit().putInt(KEY_TEMP_TARGET, clamped).apply()
        _state.update { it.copy(targetTempC = clamped) }
    }

    fun setScheduleEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_SCHED_ENABLED, enabled).apply()
        _state.update { it.copy(scheduleEnabled = enabled) }
    }

    fun setScheduleStartMinutes(context: Context, minutes: Int) {
        val clamped = minutes.coerceIn(0, 1439)
        prefs(context).edit().putInt(KEY_SCHED_START, clamped).apply()
        _state.update { it.copy(scheduleStartMinutes = clamped) }
    }

    fun setScheduleTargetPercent(context: Context, percent: Int) {
        val clamped = percent.coerceIn(20, 95)
        prefs(context).edit().putInt(KEY_SCHED_TARGET, clamped).apply()
        _state.update { it.copy(scheduleTargetPercent = clamped) }
    }

    fun setScheduleUseSystemAlarm(context: Context, useAlarm: Boolean) {
        prefs(context).edit().putBoolean(KEY_SCHED_USE_ALARM, useAlarm).apply()
        _state.update { it.copy(scheduleUseSystemAlarm = useAlarm) }
    }

    fun setScheduleFixedEndMinutes(context: Context, minutes: Int) {
        val clamped = minutes.coerceIn(0, 1439)
        prefs(context).edit().putInt(KEY_SCHED_END, clamped).apply()
        _state.update { it.copy(scheduleFixedEndMinutes = clamped) }
    }

    fun setSchedulePreWakeMinutes(context: Context, minutes: Int) {
        val clamped = minutes.coerceIn(5, 60)
        prefs(context).edit().putInt(KEY_SCHED_PREWAKE, clamped).apply()
        _state.update { it.copy(schedulePreWakeMinutes = clamped) }
    }

    fun setBypassApplied(applied: Boolean, reason: String = "") {
        _state.update { it.copy(bypassApplied = applied, activeReason = if (applied) reason else "") }
    }

    fun updateChargerInfo(info: ChargerDumpsysInfo?) {
        _state.update { it.copy(battery = it.battery.copy(chargerInfo = info)) }
    }

    fun refreshNextSystemAlarm(context: Context): Long? {
        val am = context.applicationContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        val triggerMs = runCatching { am?.nextAlarmClock?.triggerTime }.getOrNull()
        _state.update { it.copy(nextSystemAlarmMillis = triggerMs) }
        return triggerMs
    }

    fun updateBatteryFromIntent(context: Context, intent: Intent?) {
        if (intent == null) return
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        val pct = if (level >= 0 && scale > 0) (level * 100) / scale else _state.value.battery.level
        val pluggedType = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
        val plugged = pluggedType != 0
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        val tempTenths = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0)
        val voltageMv = intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0)
        val voltageV = if (voltageMv > 100) voltageMv / 1000f else voltageMv.toFloat()
        val health = intent.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_GOOD)

        val bm = context.applicationContext.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        val rawCurrentUa = runCatching {
            bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW) ?: 0
        }.getOrDefault(0)
        // Android BatteryManager.BATTERY_PROPERTY_CURRENT_NOW reports microamperes (uA)
        val currentMa = kotlin.math.round(rawCurrentUa / 1000f).toInt()
        val powerW = if (voltageV > 0f) voltageV * (rawCurrentUa / 1_000_000f) else 0f

        _state.update { prev ->
            prev.copy(
                battery = prev.battery.copy(
                    level = pct,
                    isPlugged = plugged,
                    pluggedType = pluggedType,
                    isCharging = charging,
                    temperatureC = tempTenths / 10f,
                    voltageV = voltageV,
                    currentMa = currentMa,
                    powerW = powerW,
                    healthCode = health,
                    chargerInfo = if (plugged) prev.battery.chargerInfo else null
                )
            )
        }
    }

    fun refreshBattery(context: Context) {
        val intent = context.applicationContext.registerReceiver(
            null,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        )
        updateBatteryFromIntent(context, intent)
    }

    /**
     * Computes whether the current time falls inside the Night Schedule active window
     * (after start time and BEFORE the pre-wake release time).
     */
    fun isInsideNightBypassWindow(state: MaxDozeUiState, nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (!state.scheduleEnabled) return false
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val nowMin = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val startMin = state.scheduleStartMinutes

        val releaseMin = computeReleaseMinuteOfDay(state) ?: return false

        return if (startMin < releaseMin) {
            nowMin in startMin until releaseMin
        } else if (startMin > releaseMin) {
            nowMin >= startMin || nowMin < releaseMin
        } else {
            false
        }
    }

    /**
     * Returns true when we are in the pre-wake 100% top-up window (between release time and alarm/end + 10 min).
     */
    fun isInPreWakeTopUpWindow(state: MaxDozeUiState, nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (!state.scheduleEnabled) return false
        if (state.scheduleUseSystemAlarm) {
            val alarmMs = state.nextSystemAlarmMillis ?: return false
            val releaseMs = alarmMs - state.schedulePreWakeMinutes * 60_000L
            return nowMillis in releaseMs..(alarmMs + 10 * 60_000L)
        } else {
            val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
            val nowMin = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
            val endMin = state.scheduleFixedEndMinutes
            val windowEnd = (endMin + 30) % 1440
            return if (endMin <= windowEnd) {
                nowMin in endMin..windowEnd
            } else {
                nowMin >= endMin || nowMin <= windowEnd
            }
        }
    }

    fun computeReleaseMinuteOfDay(state: MaxDozeUiState): Int? {
        return if (state.scheduleUseSystemAlarm) {
            val alarmMs = state.nextSystemAlarmMillis ?: return null
            val releaseMs = alarmMs - state.schedulePreWakeMinutes * 60_000L
            val cal = Calendar.getInstance().apply { timeInMillis = releaseMs }
            cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        } else {
            state.scheduleFixedEndMinutes
        }
    }

    fun formatMinutes(minutesOfDay: Int): String {
        val m = ((minutesOfDay % 1440) + 1440) % 1440
        return String.format("%02d:%02d", m / 60, m % 60)
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
