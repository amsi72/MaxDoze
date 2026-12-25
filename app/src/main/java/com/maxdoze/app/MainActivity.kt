package com.maxdoze.app

import android.Manifest
import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.maxdoze.app.data.MaxDozeStore
import com.maxdoze.app.service.BypassMonitorService
import com.maxdoze.app.shizuku.ShizukuBypassController
import com.maxdoze.app.shizuku.SystemAccessManager
import com.maxdoze.app.ui.AboutScreen
import com.maxdoze.app.ui.MainScreen
import com.maxdoze.app.ui.SupportScreen
import com.maxdoze.app.ui.UpdateAvailableDialog
import com.maxdoze.app.ui.theme.AppThemeMode
import com.maxdoze.app.ui.theme.MaxDozeTheme
import com.maxdoze.app.update.ReleaseInfo
import com.maxdoze.app.update.UpdateChecker
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private enum class ActiveScreen {
    MAIN, ABOUT, SUPPORT
}

class MainActivity : ComponentActivity() {

    private var telemetryJob: Job? = null

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    private val uiBatteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            MaxDozeStore.updateBatteryFromIntent(context, intent)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        MaxDozeStore.load(this)
        SystemAccessManager.init(this)
        requestNotificationPermissionIfNeeded()
        promptUnrestrictedBatteryOnFirstLaunch()

        setContent {
            val uiState by MaxDozeStore.state.collectAsState()
            val accessState by SystemAccessManager.state.collectAsState()
            var currentScreen by remember { mutableStateOf(ActiveScreen.MAIN) }
            val updateChecker = remember { UpdateChecker(this) }
            var startupRelease by remember { mutableStateOf<ReleaseInfo?>(null) }

            LaunchedEffect(uiState.themeMode) {
                val isLight = uiState.themeMode == AppThemeMode.LIGHT
                val style = if (isLight) {
                    SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                } else {
                    SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }

            LaunchedEffect(Unit) {
                if (uiState.autoUpdateEnabled) {
                    startupRelease = updateChecker.checkLatestRelease()
                }
            }

            MaxDozeTheme(themeMode = uiState.themeMode) {
                when (currentScreen) {
                    ActiveScreen.ABOUT -> {
                        BackHandler { currentScreen = ActiveScreen.MAIN }
                        AboutScreen(
                            autoUpdateEnabled = uiState.autoUpdateEnabled,
                            onToggleAutoUpdate = { MaxDozeStore.setAutoUpdateEnabled(this, it) },
                            onClose = { currentScreen = ActiveScreen.MAIN }
                        )
                    }
                    ActiveScreen.SUPPORT -> {
                        BackHandler { currentScreen = ActiveScreen.MAIN }
                        SupportScreen(onClose = { currentScreen = ActiveScreen.MAIN })
                    }
                    ActiveScreen.MAIN -> {
                        MainScreen(
                            uiState = uiState,
                            accessState = accessState,
                            onSelectTheme = { mode -> MaxDozeStore.setThemeMode(this, mode) },
                            onSelectAccessMode = { mode ->
                                SystemAccessManager.setPreferredMode(this, mode)
                                lifecycleScope.launch { SystemAccessManager.refreshAll(this@MainActivity) }
                            },
                            onRequestShizuku = {
                                ShizukuBypassController.requestPermission()
                                lifecycleScope.launch {
                                    delay(500)
                                    SystemAccessManager.refreshAll(this@MainActivity)
                                }
                            },
                            onTestWirelessAdb = { port ->
                                lifecycleScope.launch {
                                    val ok = SystemAccessManager.testWirelessAdb(this@MainActivity, port)
                                    Toast.makeText(
                                        this@MainActivity,
                                        getString(if (ok) R.string.access_adb_ok_toast else R.string.access_adb_fail_toast),
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            },
                            onRequestUnrestrictedBattery = { requestUnrestrictedBattery(showAlreadyOkToast = true) },
                            onToggleDirectBypass = { handleToggleDirectBypass() },
                            onToggleSessionFullCharge = { handleToggleSessionFullCharge() },
                            onToggleThreshold = { enabled ->
                                handleToggleAutoRule(enabled) {
                                    MaxDozeStore.setThresholdEnabled(this, enabled)
                                }
                            },
                            onTargetPercentChange = { percent ->
                                MaxDozeStore.setTargetPercent(this, percent)
                                if (MaxDozeStore.state.value.thresholdEnabled) {
                                    BypassMonitorService.sync(this)
                                }
                            },
                            onToggleTempCut = { enabled ->
                                handleToggleAutoRule(enabled) {
                                    MaxDozeStore.setTempCutEnabled(this, enabled)
                                }
                            },
                            onTargetTempChange = { tempC ->
                                MaxDozeStore.setTargetTempC(this, tempC)
                                if (MaxDozeStore.state.value.tempCutEnabled) {
                                    BypassMonitorService.sync(this)
                                }
                            },
                            onToggleSchedule = { enabled ->
                                handleToggleAutoRule(enabled) {
                                    MaxDozeStore.setScheduleEnabled(this, enabled)
                                }
                            },
                            onScheduleStartChange = { mins ->
                                MaxDozeStore.setScheduleStartMinutes(this, mins)
                                if (MaxDozeStore.state.value.scheduleEnabled) BypassMonitorService.sync(this)
                            },
                            onScheduleTargetChange = { pct ->
                                MaxDozeStore.setScheduleTargetPercent(this, pct)
                                if (MaxDozeStore.state.value.scheduleEnabled) BypassMonitorService.sync(this)
                            },
                            onScheduleUseAlarmChange = { useAlarm ->
                                MaxDozeStore.setScheduleUseSystemAlarm(this, useAlarm)
                                MaxDozeStore.refreshNextSystemAlarm(this)
                                if (MaxDozeStore.state.value.scheduleEnabled) BypassMonitorService.sync(this)
                            },
                            onScheduleFixedEndChange = { mins ->
                                MaxDozeStore.setScheduleFixedEndMinutes(this, mins)
                                if (MaxDozeStore.state.value.scheduleEnabled) BypassMonitorService.sync(this)
                            },
                            onSchedulePreWakeChange = { mins ->
                                MaxDozeStore.setSchedulePreWakeMinutes(this, mins)
                                if (MaxDozeStore.state.value.scheduleEnabled) BypassMonitorService.sync(this)
                            },
                            onOpenSupport = { currentScreen = ActiveScreen.SUPPORT },
                            onOpenAbout = { currentScreen = ActiveScreen.ABOUT }
                        )
                    }
                }

                val release = startupRelease
                if (release != null) {
                    UpdateAvailableDialog(
                        release = release,
                        updateChecker = updateChecker,
                        onDismiss = { startupRelease = null }
                    )
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        runCatching {
            ContextCompat.registerReceiver(
                this,
                uiBatteryReceiver,
                IntentFilter(Intent.ACTION_BATTERY_CHANGED),
                ContextCompat.RECEIVER_EXPORTED
            )
        }
        MaxDozeStore.refreshBattery(this)
        MaxDozeStore.refreshNextSystemAlarm(this)

        telemetryJob?.cancel()
        telemetryJob = lifecycleScope.launch {
            val access = SystemAccessManager.refreshAll(this@MainActivity)
            if (access.isReady) {
                SystemAccessManager.whitelistBatteryOptimization(this@MainActivity)
                val active = SystemAccessManager.isPassThroughActive(this@MainActivity)
                MaxDozeStore.setBypassApplied(active, MaxDozeStore.state.value.activeReason)
                val chargerInfo = SystemAccessManager.readChargerDumpsys(this@MainActivity)
                MaxDozeStore.updateChargerInfo(chargerInfo)
            }
            var ticks = 0
            while (isActive) {
                delay(2000L)
                MaxDozeStore.refreshBattery(this@MainActivity)
                ticks++
                if (ticks % 4 == 0 && SystemAccessManager.state.value.isReady) {
                    val info = SystemAccessManager.readChargerDumpsys(this@MainActivity)
                    MaxDozeStore.updateChargerInfo(info)
                }
            }
        }
    }

    override fun onStop() {
        telemetryJob?.cancel()
        telemetryJob = null
        runCatching { unregisterReceiver(uiBatteryReceiver) }
        super.onStop()
    }

    private fun handleToggleDirectBypass() {
        val state = MaxDozeStore.state.value
        val enabling = !state.directBypassActive

        lifecycleScope.launch {
            if (enabling) {
                val access = SystemAccessManager.refreshAll(this@MainActivity)
                if (!access.isReady) {
                    Toast.makeText(this@MainActivity, getString(R.string.error_access_required), Toast.LENGTH_SHORT).show()
                    ShizukuBypassController.requestPermission()
                    return@launch
                }
                if (!state.battery.isPlugged) {
                    Toast.makeText(this@MainActivity, getString(R.string.error_plug_charger), Toast.LENGTH_SHORT).show()
                    return@launch
                }
                MaxDozeStore.setSessionFullChargeOverride(this@MainActivity, false)
                val ok = SystemAccessManager.setPassThrough(this@MainActivity, true)
                if (ok) {
                    MaxDozeStore.setDirectBypassActive(this@MainActivity, true)
                    MaxDozeStore.setBypassApplied(true, "direct")
                    BypassMonitorService.sync(this@MainActivity)
                } else {
                    Toast.makeText(this@MainActivity, getString(R.string.error_command_failed), Toast.LENGTH_SHORT).show()
                }
            } else {
                MaxDozeStore.setDirectBypassActive(this@MainActivity, false)
                if (!MaxDozeStore.state.value.hasAnyAutoRule) {
                    SystemAccessManager.setPassThrough(this@MainActivity, false)
                    MaxDozeStore.setBypassApplied(false)
                }
                BypassMonitorService.sync(this@MainActivity)
            }
        }
    }

    private fun handleToggleSessionFullCharge() {
        val state = MaxDozeStore.state.value
        val enabling = !state.sessionFullChargeOverride

        lifecycleScope.launch {
            if (enabling) {
                if (!state.battery.isPlugged) {
                    Toast.makeText(this@MainActivity, getString(R.string.error_plug_charger), Toast.LENGTH_SHORT).show()
                    return@launch
                }
                MaxDozeStore.setDirectBypassActive(this@MainActivity, false)
                MaxDozeStore.setSessionFullChargeOverride(this@MainActivity, true)
                SystemAccessManager.setPassThrough(this@MainActivity, false)
                MaxDozeStore.setBypassApplied(false)
                BypassMonitorService.sync(this@MainActivity)
            } else {
                MaxDozeStore.setSessionFullChargeOverride(this@MainActivity, false)
                BypassMonitorService.sync(this@MainActivity)
            }
        }
    }

    private fun handleToggleAutoRule(enabling: Boolean, applyChange: () -> Unit) {
        lifecycleScope.launch {
            if (enabling) {
                val access = SystemAccessManager.refreshAll(this@MainActivity)
                if (!access.isReady) {
                    Toast.makeText(this@MainActivity, getString(R.string.error_access_required), Toast.LENGTH_SHORT).show()
                    ShizukuBypassController.requestPermission()
                    return@launch
                }
            }
            applyChange()
            if (!MaxDozeStore.state.value.hasAnyAutoRule) {
                SystemAccessManager.setPassThrough(this@MainActivity, false)
                MaxDozeStore.setBypassApplied(false)
            }
            BypassMonitorService.sync(this@MainActivity)
        }
    }

    private fun promptUnrestrictedBatteryOnFirstLaunch() {
        if (!MaxDozeStore.wasBatteryOptPromptShown(this)) {
            MaxDozeStore.markBatteryOptPromptShown(this)
            requestUnrestrictedBattery(showAlreadyOkToast = false)
        }
    }

    @SuppressLint("BatteryLife")
    private fun requestUnrestrictedBattery(showAlreadyOkToast: Boolean) {
        val pm = getSystemService(PowerManager::class.java)
        if (pm != null && !pm.isIgnoringBatteryOptimizations(packageName)) {
            val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                data = Uri.parse("package:$packageName")
            }
            runCatching { startActivity(intent) }
        } else if (showAlreadyOkToast) {
            Toast.makeText(this, getString(R.string.battery_unrestricted_ok), Toast.LENGTH_SHORT).show()
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}
