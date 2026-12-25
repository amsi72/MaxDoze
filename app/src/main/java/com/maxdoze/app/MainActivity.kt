package com.maxdoze.app

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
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
import com.maxdoze.app.shizuku.ShizukuStatus
import com.maxdoze.app.ui.AboutScreen
import com.maxdoze.app.ui.MainScreen
import com.maxdoze.app.ui.theme.MaxDozeTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    private val uiBatteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            MaxDozeStore.updateBatteryFromIntent(intent)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        MaxDozeStore.load(this)
        ShizukuBypassController.init()
        requestNotificationPermissionIfNeeded()

        setContent {
            MaxDozeTheme {
                val uiState by MaxDozeStore.state.collectAsState()
                val shizukuStatus by ShizukuBypassController.status.collectAsState()
                var showAbout by remember { mutableStateOf(false) }

                if (showAbout) {
                    BackHandler { showAbout = false }
                    AboutScreen(onClose = { showAbout = false })
                } else {
                    MainScreen(
                        uiState = uiState,
                        shizukuStatus = shizukuStatus,
                        onShizukuChipClick = { handleShizukuClick(shizukuStatus) },
                        onToggleDirectBypass = { handleToggleDirectBypass() },
                        onToggleThreshold = { enabled -> handleToggleThreshold(enabled) },
                        onTargetPercentChange = { percent ->
                            MaxDozeStore.setTargetPercent(this, percent)
                            if (MaxDozeStore.state.value.thresholdEnabled) {
                                BypassMonitorService.sync(this)
                            }
                        },
                        onOpenAbout = { showAbout = true }
                    )
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        registerReceiver(uiBatteryReceiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        MaxDozeStore.refreshBattery(this)
        ShizukuBypassController.refreshStatus()
        lifecycleScope.launch {
            if (ShizukuBypassController.status.value == ShizukuStatus.READY) {
                val active = ShizukuBypassController.isPassThroughActive()
                MaxDozeStore.setBypassApplied(active)
            }
        }
    }

    override fun onStop() {
        runCatching { unregisterReceiver(uiBatteryReceiver) }
        super.onStop()
    }

    private fun handleShizukuClick(status: ShizukuStatus) {
        when (status) {
            ShizukuStatus.NEEDS_PERMISSION -> ShizukuBypassController.requestPermission()
            ShizukuStatus.OFFLINE -> {
                ShizukuBypassController.refreshStatus()
                Toast.makeText(this, getString(R.string.shizuku_help), Toast.LENGTH_LONG).show()
            }
            ShizukuStatus.READY -> {
                Toast.makeText(this, getString(R.string.shizuku_ok), Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun handleToggleDirectBypass() {
        val state = MaxDozeStore.state.value
        val enabling = !state.directBypassActive

        if (enabling) {
            if (ShizukuBypassController.refreshStatus() != ShizukuStatus.READY) {
                Toast.makeText(this, getString(R.string.error_shizuku_required), Toast.LENGTH_SHORT).show()
                ShizukuBypassController.requestPermission()
                return
            }
            if (!state.battery.isPlugged) {
                Toast.makeText(this, getString(R.string.error_plug_charger), Toast.LENGTH_SHORT).show()
                return
            }
        }

        lifecycleScope.launch {
            if (enabling) {
                val ok = ShizukuBypassController.setPassThrough(true)
                if (ok) {
                    MaxDozeStore.setDirectBypassActive(this@MainActivity, true)
                    MaxDozeStore.setBypassApplied(true)
                    BypassMonitorService.sync(this@MainActivity)
                } else {
                    Toast.makeText(
                        this@MainActivity,
                        getString(R.string.error_command_failed),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            } else {
                MaxDozeStore.setDirectBypassActive(this@MainActivity, false)
                if (!MaxDozeStore.state.value.thresholdEnabled) {
                    ShizukuBypassController.setPassThrough(false)
                    MaxDozeStore.setBypassApplied(false)
                }
                BypassMonitorService.sync(this@MainActivity)
            }
        }
    }

    private fun handleToggleThreshold(enabled: Boolean) {
        if (enabled && ShizukuBypassController.refreshStatus() != ShizukuStatus.READY) {
            Toast.makeText(this, getString(R.string.error_shizuku_required), Toast.LENGTH_SHORT).show()
            ShizukuBypassController.requestPermission()
            return
        }
        MaxDozeStore.setThresholdEnabled(this, enabled)
        if (!enabled && !MaxDozeStore.state.value.directBypassActive) {
            lifecycleScope.launch {
                ShizukuBypassController.setPassThrough(false)
                MaxDozeStore.setBypassApplied(false)
            }
        }
        BypassMonitorService.sync(this)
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
