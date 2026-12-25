package com.maxdoze.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.maxdoze.app.MainActivity
import com.maxdoze.app.R
import com.maxdoze.app.data.MaxDozeStore
import com.maxdoze.app.shizuku.ShizukuBypassController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class BypassMonitorService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var receiverRegistered = false

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_BATTERY_CHANGED -> {
                    MaxDozeStore.updateBatteryFromIntent(intent)
                    evaluateAndApply()
                }
                Intent.ACTION_POWER_DISCONNECTED -> {
                    MaxDozeStore.refreshBattery(context)
                    // Turn off Direct Bypass automatically when unplugged
                    if (MaxDozeStore.state.value.directBypassActive) {
                        MaxDozeStore.setDirectBypassActive(context, false)
                    }
                    evaluateAndApply()
                }
                Intent.ACTION_POWER_CONNECTED -> {
                    MaxDozeStore.refreshBattery(context)
                    evaluateAndApply()
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        MaxDozeStore.load(this)
        ShizukuBypassController.init()
        createChannel()
        registerBatteryReceiver()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP_ALL -> {
                MaxDozeStore.setDirectBypassActive(this, false)
                MaxDozeStore.setThresholdEnabled(this, false)
                scope.launch {
                    ShizukuBypassController.setPassThrough(false)
                    MaxDozeStore.setBypassApplied(false)
                    stopSelf()
                }
                return START_NOT_STICKY
            }
            else -> {
                startForeground(NOTIF_ID, buildNotification())
                MaxDozeStore.refreshBattery(this)
                evaluateAndApply()
            }
        }
        return START_STICKY
    }

    private fun evaluateAndApply() {
        val current = MaxDozeStore.state.value
        val shouldStayRunning = current.directBypassActive || current.thresholdEnabled

        val shouldEnableBypass = when {
            !current.battery.isPlugged -> false
            current.directBypassActive -> true
            current.thresholdEnabled -> {
                if (current.bypassApplied) {
                    // 2% hysteresis to prevent rapid cycling
                    current.battery.level > (current.targetPercent - 2)
                } else {
                    current.battery.level >= current.targetPercent
                }
            }
            else -> false
        }

        scope.launch {
            if (shouldEnableBypass != current.bypassApplied) {
                val ok = ShizukuBypassController.setPassThrough(shouldEnableBypass)
                if (ok) {
                    MaxDozeStore.setBypassApplied(shouldEnableBypass)
                } else if (!shouldEnableBypass) {
                    MaxDozeStore.setBypassApplied(false)
                }
            }
            if (!shouldStayRunning) {
                stopSelf()
            } else {
                updateNotification()
            }
        }
    }

    private fun registerBatteryReceiver() {
        if (receiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
        }
        registerReceiver(batteryReceiver, filter)
        receiverRegistered = true
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notif_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notif_channel_desc)
                setShowBadge(false)
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val state = MaxDozeStore.state.value
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, BypassMonitorService::class.java).apply { action = ACTION_STOP_ALL },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (state.bypassApplied) {
            getString(R.string.notif_title_active, state.battery.level)
        } else {
            getString(R.string.notif_title_monitoring, state.battery.level, state.targetPercent)
        }

        val text = if (state.directBypassActive) {
            getString(R.string.notif_text_direct)
        } else {
            getString(R.string.notif_text_threshold, state.targetPercent)
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notif_bolt)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openIntent)
            .addAction(0, getString(R.string.notif_action_stop), stopIntent)
            .build()
    }

    private fun updateNotification() {
        getSystemService(NotificationManager::class.java).notify(NOTIF_ID, buildNotification())
    }

    override fun onDestroy() {
        if (receiverRegistered) {
            runCatching { unregisterReceiver(batteryReceiver) }
            receiverRegistered = false
        }
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val CHANNEL_ID = "maxdoze_bypass_channel"
        private const val NOTIF_ID = 1072
        private const val ACTION_SYNC = "com.maxdoze.app.ACTION_SYNC"
        private const val ACTION_STOP_ALL = "com.maxdoze.app.ACTION_STOP_ALL"

        fun sync(context: Context) {
            val state = MaxDozeStore.state.value
            val intent = Intent(context, BypassMonitorService::class.java).apply {
                action = if (state.directBypassActive || state.thresholdEnabled) {
                    ACTION_SYNC
                } else {
                    ACTION_STOP_ALL
                }
            }
            if (state.directBypassActive || state.thresholdEnabled) {
                ContextCompat.startForegroundService(context, intent)
            } else {
                context.stopService(intent)
            }
        }
    }
}
