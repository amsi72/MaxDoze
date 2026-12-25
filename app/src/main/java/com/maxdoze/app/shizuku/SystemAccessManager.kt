package com.maxdoze.app.shizuku

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader

enum class AccessMode(val id: String) {
    AUTO("auto"),
    SHIZUKU("shizuku"),
    WIRELESS_ADB("wireless_adb"),
    ROOT("root");

    companion object {
        fun fromId(id: String?): AccessMode = entries.firstOrNull { it.id == id } ?: AUTO
    }
}

enum class ActiveBackend {
    NONE,
    SHIZUKU,
    WIRELESS_ADB,
    ROOT
}

data class AccessState(
    val preferredMode: AccessMode = AccessMode.AUTO,
    val activeBackend: ActiveBackend = ActiveBackend.NONE,
    val shizukuStatus: ShizukuStatus = ShizukuStatus.OFFLINE,
    val adbPort: Int = 5555,
    val adbConnected: Boolean = false,
    val rootAvailable: Boolean = false
) {
    val isReady: Boolean get() = activeBackend != ActiveBackend.NONE
}

data class ChargerDumpsysInfo(
    val maxPowerWatts: Int? = null,
    val maxVoltageV: Float? = null,
    val maxCurrentA: Float? = null,
    val sourceLabel: String? = null
)

object SystemAccessManager {

    private const val PREFS = "maxdoze_access_prefs"
    private const val KEY_MODE = "access_mode"
    private const val KEY_ADB_PORT = "adb_port"

    private val _state = MutableStateFlow(AccessState())
    val state: StateFlow<AccessState> = _state.asStateFlow()

    @Volatile
    private var rootChecked = false

    @Volatile
    private var rootCached = false

    fun init(context: Context) {
        ShizukuBypassController.init()
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val mode = AccessMode.fromId(prefs.getString(KEY_MODE, AccessMode.AUTO.id))
        val port = prefs.getInt(KEY_ADB_PORT, 5555).coerceIn(1024, 65535)
        val shizuku = ShizukuBypassController.refreshStatus()
        _state.value = _state.value.copy(
            preferredMode = mode,
            adbPort = port,
            shizukuStatus = shizuku,
            activeBackend = resolveSyncBackend(mode, shizuku, _state.value.adbConnected, rootCached)
        )
    }

    fun setPreferredMode(context: Context, mode: AccessMode) {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_MODE, mode.id).apply()
        val s = _state.value
        _state.value = s.copy(
            preferredMode = mode,
            activeBackend = resolveSyncBackend(mode, s.shizukuStatus, s.adbConnected, s.rootAvailable)
        )
    }

    fun setAdbPort(context: Context, port: Int) {
        val clamped = port.coerceIn(1024, 65535)
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putInt(KEY_ADB_PORT, clamped).apply()
        _state.value = _state.value.copy(adbPort = clamped)
    }

    suspend fun refreshAll(context: Context): AccessState = withContext(Dispatchers.IO) {
        val shizuku = ShizukuBypassController.refreshStatus()
        val current = _state.value
        val hasRoot = if (!rootChecked || current.preferredMode == AccessMode.ROOT) {
            rootChecked = true
            checkRoot().also { rootCached = it }
        } else {
            rootCached
        }
        val adbOk = if (
            current.preferredMode == AccessMode.WIRELESS_ADB ||
            (current.preferredMode == AccessMode.AUTO && shizuku != ShizukuStatus.READY && !hasRoot)
        ) {
            WirelessAdbClient.testConnection(context, current.adbPort)
        } else {
            current.adbConnected
        }

        val active = resolveSyncBackend(current.preferredMode, shizuku, adbOk, hasRoot)
        val updated = current.copy(
            shizukuStatus = shizuku,
            rootAvailable = hasRoot,
            adbConnected = adbOk,
            activeBackend = active
        )
        _state.value = updated
        updated
    }

    suspend fun testWirelessAdb(context: Context, port: Int): Boolean {
        setAdbPort(context, port)
        val ok = WirelessAdbClient.testConnection(context, port)
        val s = _state.value
        val active = resolveSyncBackend(s.preferredMode, s.shizukuStatus, ok, s.rootAvailable)
        _state.value = s.copy(adbConnected = ok, activeBackend = active)
        return ok
    }

    suspend fun exec(context: Context, command: String): String? = withContext(Dispatchers.IO) {
        val st = _state.value
        val order = when (st.preferredMode) {
            AccessMode.SHIZUKU -> listOf(ActiveBackend.SHIZUKU)
            AccessMode.WIRELESS_ADB -> listOf(ActiveBackend.WIRELESS_ADB)
            AccessMode.ROOT -> listOf(ActiveBackend.ROOT)
            AccessMode.AUTO -> listOf(ActiveBackend.SHIZUKU, ActiveBackend.ROOT, ActiveBackend.WIRELESS_ADB)
        }

        for (backend in order) {
            when (backend) {
                ActiveBackend.SHIZUKU -> {
                    if (ShizukuBypassController.refreshStatus() == ShizukuStatus.READY) {
                        val out = ShizukuBypassController.execRaw(command)
                        if (out != null && !out.startsWith("ERR")) {
                            updateActive(ActiveBackend.SHIZUKU)
                            return@withContext out
                        }
                    }
                }
                ActiveBackend.ROOT -> {
                    if (rootCached || checkRoot().also { rootChecked = true; rootCached = it }) {
                        val out = execRoot(command)
                        if (out != null && !out.startsWith("ERR")) {
                            updateActive(ActiveBackend.ROOT)
                            return@withContext out
                        }
                    }
                }
                ActiveBackend.WIRELESS_ADB -> {
                    val out = WirelessAdbClient.exec(context, st.adbPort, command)
                    if (out != null) {
                        _state.value = _state.value.copy(adbConnected = true, activeBackend = ActiveBackend.WIRELESS_ADB)
                        return@withContext out
                    }
                }
                ActiveBackend.NONE -> Unit
            }
        }
        null
    }

    suspend fun setPassThrough(context: Context, enabled: Boolean): Boolean {
        val value = if (enabled) "1" else "0"
        exec(context, "settings put system pass_through $value") ?: return false
        val verify = exec(context, "settings get system pass_through")?.trim()
        return verify == value
    }

    suspend fun isPassThroughActive(context: Context): Boolean {
        val out = exec(context, "settings get system pass_through")?.trim()
        return out == "1"
    }

    suspend fun whitelistBatteryOptimization(context: Context) {
        exec(context, "dumpsys deviceidle whitelist +${context.packageName}")
    }

    suspend fun readChargerDumpsys(context: Context): ChargerDumpsysInfo? {
        val raw = exec(context, "dumpsys battery") ?: return null
        var maxVoltV: Float? = null
        var maxCurrA: Float? = null
        var sourceHint: String? = null

        raw.lineSequence().forEach { line ->
            val trimmed = line.trim()
            val lower = trimmed.lowercase()
            when {
                lower.startsWith("max charging voltage:") || lower.startsWith("mchargingvoltage:") -> {
                    val v = trimmed.substringAfter(":").trim().toLongOrNull()
                    if (v != null && v > 0) {
                        maxVoltV = when {
                            v >= 1_000_000 -> v / 1_000_000f
                            v >= 1_000 -> v / 1_000f
                            else -> v.toFloat()
                        }
                    }
                }
                lower.startsWith("max charging current:") || lower.startsWith("mchargingcurrent:") -> {
                    val c = trimmed.substringAfter(":").trim().toLongOrNull()
                    if (c != null && c > 0) {
                        maxCurrA = when {
                            c >= 100_000 -> c / 1_000_000f
                            c >= 100 -> c / 1_000f
                            else -> c.toFloat()
                        }
                    }
                }
                lower.contains("pdic") || lower.contains("usb_pd") || lower.contains("direct") || lower.contains("pps") -> {
                    if (sourceHint == null) sourceHint = "USB PD / PPS"
                }
                lower.startsWith("mchargingtype:") || lower.startsWith("charge type:") -> {
                    val valStr = trimmed.substringAfter(":").trim()
                    if (valStr.contains("Fast", ignoreCase = true) || valStr == "2" || valStr == "4") {
                        if (sourceHint == null) sourceHint = "Carregamento Rápido"
                    }
                }
            }
        }

        val watts = if (maxVoltV != null && maxCurrA != null) {
            kotlin.math.round(maxVoltV!! * maxCurrA!!).toInt().takeIf { it > 0 }
        } else null

        val sourceLabel = when {
            watts != null && watts >= 25 -> "USB PD / PPS"
            sourceHint != null -> sourceHint
            watts != null && watts >= 15 -> "USB PD / Rápido"
            else -> null
        }

        return ChargerDumpsysInfo(
            maxPowerWatts = watts,
            maxVoltageV = maxVoltV,
            maxCurrentA = maxCurrA,
            sourceLabel = sourceLabel
        )
    }

    private fun updateActive(backend: ActiveBackend) {
        if (_state.value.activeBackend != backend) {
            _state.value = _state.value.copy(activeBackend = backend)
        }
    }

    private fun resolveSyncBackend(
        mode: AccessMode,
        shizuku: ShizukuStatus,
        adbOk: Boolean,
        hasRoot: Boolean
    ): ActiveBackend = when (mode) {
        AccessMode.SHIZUKU -> if (shizuku == ShizukuStatus.READY) ActiveBackend.SHIZUKU else ActiveBackend.NONE
        AccessMode.WIRELESS_ADB -> if (adbOk) ActiveBackend.WIRELESS_ADB else ActiveBackend.NONE
        AccessMode.ROOT -> if (hasRoot) ActiveBackend.ROOT else ActiveBackend.NONE
        AccessMode.AUTO -> when {
            shizuku == ShizukuStatus.READY -> ActiveBackend.SHIZUKU
            hasRoot -> ActiveBackend.ROOT
            adbOk -> ActiveBackend.WIRELESS_ADB
            else -> ActiveBackend.NONE
        }
    }

    private fun checkRoot(): Boolean {
        val out = execRoot("id")
        return out != null && out.contains("uid=0")
    }

    private fun execRoot(command: String): String? {
        return try {
            val proc = Runtime.getRuntime().exec(arrayOf("su", "-c", command))
            val out = BufferedReader(InputStreamReader(proc.inputStream)).use { it.readText() }
            val code = proc.waitFor()
            if (code == 0) out.trim() else null
        } catch (_: Throwable) {
            null
        }
    }
}
