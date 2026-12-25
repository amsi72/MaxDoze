package com.maxdoze.app.data

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class BatterySnapshot(
    val level: Int = 0,
    val isPlugged: Boolean = false,
    val isCharging: Boolean = false,
    val temperatureC: Float = 0f
)

data class MaxDozeUiState(
    val targetPercent: Int = 80,
    val thresholdEnabled: Boolean = false,
    val directBypassActive: Boolean = false,
    val bypassApplied: Boolean = false,
    val battery: BatterySnapshot = BatterySnapshot()
)

object MaxDozeStore {

    private const val PREFS_NAME = "maxdoze_prefs"
    private const val KEY_TARGET = "target_percent"
    private const val KEY_THRESHOLD_ENABLED = "threshold_enabled"
    private const val KEY_DIRECT_ACTIVE = "direct_active"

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
                    directBypassActive = prefs.getBoolean(KEY_DIRECT_ACTIVE, false)
                )
            }
        }
        refreshBattery(context)
    }

    fun setTargetPercent(context: Context, percent: Int) {
        val clamped = percent.coerceIn(20, 95)
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putInt(KEY_TARGET, clamped).apply()
        _state.update { it.copy(targetPercent = clamped) }
    }

    fun setThresholdEnabled(context: Context, enabled: Boolean) {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_THRESHOLD_ENABLED, enabled).apply()
        _state.update { it.copy(thresholdEnabled = enabled) }
    }

    fun setDirectBypassActive(context: Context, active: Boolean) {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_DIRECT_ACTIVE, active).apply()
        _state.update { it.copy(directBypassActive = active) }
    }

    fun setBypassApplied(applied: Boolean) {
        _state.update { it.copy(bypassApplied = applied) }
    }

    fun updateBatteryFromIntent(intent: Intent?) {
        if (intent == null) return
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        val pct = if (level >= 0 && scale > 0) (level * 100) / scale else _state.value.battery.level
        val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        val tempTenths = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0)
        _state.update {
            it.copy(
                battery = BatterySnapshot(
                    level = pct,
                    isPlugged = plugged,
                    isCharging = charging,
                    temperatureC = tempTenths / 10f
                )
            )
        }
    }

    fun refreshBattery(context: Context) {
        val intent = context.applicationContext.registerReceiver(
            null,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        )
        updateBatteryFromIntent(intent)
    }
}
