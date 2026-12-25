package com.maxdoze.app.service

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.maxdoze.app.MainActivity
import com.maxdoze.app.R
import com.maxdoze.app.data.MaxDozeStore
import com.maxdoze.app.shizuku.SystemAccessManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Locale

class BypassMonitorService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var receiverRegistered = false

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_BATTERY_CHANGED -> {
                    MaxDozeStore.updateBatteryFromIntent(context, intent)
                    evaluateAndApply()
                }
                Intent.ACTION_POWER_DISCONNECTED -> {
                    MaxDozeStore.refreshBattery(context)
                    // Clear temporary per-session states when charger is unplugged
                    if (MaxDozeStore.state.value.directBypassActive) {
                        MaxDozeStore.setDirectBypassActive(context, false)
                    }
                    if (MaxDozeStore.state.value.sessionFullChargeOverride) {
                        MaxDozeStore.setSessionFullChargeOverride(context, false)
                    }
                    evaluateAndApply()
                }
                Intent.ACTION_POWER_CONNECTED -> {
                    MaxDozeStore.refreshBattery(context)
                    MaxDozeStore.refreshNextSystemAlarm(context)
                    scheduleNightTriggers()
                    evaluateAndApply()
                }
                AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED -> {
                    MaxDozeStore.refreshNextSystemAlarm(context)
                    scheduleNightTriggers()
                    evaluateAndApply()
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        MaxDozeStore.load(this)
        SystemAccessManager.init(this)
        createChannel()
        registerBatteryReceiver()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForegroundSafe()
        when (intent?.action) {
            ACTION_STOP_ALL -> {
                MaxDozeStore.setDirectBypassActive(this, false)
                MaxDozeStore.setThresholdEnabled(this, false)
                MaxDozeStore.setTempCutEnabled(this, false)
                MaxDozeStore.setScheduleEnabled(this, false)
                MaxDozeStore.setSessionFullChargeOverride(this, false)
                cancelNightTriggers()
                scope.launch {
                    SystemAccessManager.setPassThrough(this@BypassMonitorService, false)
                    MaxDozeStore.setBypassApplied(false)
                    stopSelf()
                }
                return START_NOT_STICKY
            }
            ACTION_SESSION_FULL_CHARGE -> {
                MaxDozeStore.refreshBattery(this)
                if (MaxDozeStore.state.value.battery.isPlugged) {
                    MaxDozeStore.setDirectBypassActive(this, false)
                    MaxDozeStore.setSessionFullChargeOverride(this, true)
                }
                evaluateAndApply()
            }
            ACTION_RESUME_BYPASS -> {
                MaxDozeStore.setSessionFullChargeOverride(this, false)
                MaxDozeStore.refreshBattery(this)
                evaluateAndApply()
            }
            else -> {
                MaxDozeStore.refreshBattery(this)
                MaxDozeStore.refreshNextSystemAlarm(this)
                scheduleNightTriggers()
                evaluateAndApply()
            }
        }
        return START_STICKY
    }

    private fun startForegroundSafe() {
        runCatching {
            val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            } else {
                0
            }
            ServiceCompat.startForeground(this, NOTIF_ID, buildNotification(), fgsType)
        }
    }

    private fun evaluateAndApply() {
        val current = MaxDozeStore.state.value
        val shouldStayRunning = current.hasAnyAutoRule

        var shouldEnableBypass = false
        var reason = ""

        if (current.battery.isPlugged) {
            if (current.sessionFullChargeOverride) {
                // Temporarily paused for this charging session so battery reaches 100%
                shouldEnableBypass = false
                reason = ""
            } else {
                val inPreWakeTopUp = MaxDozeStore.isInPreWakeTopUpWindow(current)
                val tempTriggered = current.tempCutEnabled && if (current.bypassApplied && current.activeReason == REASON_TEMP) {
                    current.battery.temperatureC > (current.targetTempC - 1.5f)
                } else {
                    current.battery.temperatureC >= current.targetTempC
                }

                val nightTriggered = MaxDozeStore.isInsideNightBypassWindow(current) && if (current.bypassApplied && current.activeReason == REASON_NIGHT) {
                    current.battery.level > (current.scheduleTargetPercent - 2)
                } else {
                    current.battery.level >= current.scheduleTargetPercent
                }

                val percentTriggered = current.thresholdEnabled && !inPreWakeTopUp && if (current.bypassApplied && current.activeReason == REASON_PERCENT) {
                    current.battery.level > (current.targetPercent - 2)
                } else {
                    current.battery.level >= current.targetPercent
                }

                when {
                    current.directBypassActive -> {
                        shouldEnableBypass = true
                        reason = REASON_DIRECT
                    }
                    tempTriggered -> {
                        shouldEnableBypass = true
                        reason = REASON_TEMP
                    }
                    inPreWakeTopUp -> {
                        shouldEnableBypass = false
                        reason = ""
                    }
                    nightTriggered -> {
                        shouldEnableBypass = true
                        reason = REASON_NIGHT
                    }
                    percentTriggered -> {
                        shouldEnableBypass = true
                        reason = REASON_PERCENT
                    }
                }
            }
        } else if (current.sessionFullChargeOverride) {
            MaxDozeStore.setSessionFullChargeOverride(this, false)
        }

        scope.launch {
            if (shouldEnableBypass != current.bypassApplied || (shouldEnableBypass && reason != current.activeReason)) {
                val ok = if (shouldEnableBypass != current.bypassApplied) {
                    SystemAccessManager.setPassThrough(this@BypassMonitorService, shouldEnableBypass)
                } else {
                    true
                }
                if (ok) {
                    MaxDozeStore.setBypassApplied(shouldEnableBypass, reason)
                } else if (!shouldEnableBypass) {
                    MaxDozeStore.setBypassApplied(false)
                }
            }
            if (!MaxDozeStore.state.value.hasAnyAutoRule) {
                cancelNightTriggers()
                stopSelf()
            } else {
                updateNotification()
            }
        }
    }

    private fun scheduleNightTriggers() {
        val state = MaxDozeStore.state.value
        val am = getSystemService(AlarmManager::class.java) ?: return
        if (!state.scheduleEnabled) {
            cancelNightTriggers()
            return
        }

        runCatching {
            val startMillis = nextOccurrenceMillis(state.scheduleStartMinutes)
            am.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                startMillis,
                alarmPendingIntent(REQ_SCHED_START)
            )

            val releaseMillis = if (state.scheduleUseSystemAlarm) {
                val alarmMs = state.nextSystemAlarmMillis
                if (alarmMs != null) {
                    val target = alarmMs - state.schedulePreWakeMinutes * 60_000L
                    if (target > System.currentTimeMillis()) target else null
                } else null
            } else {
                nextOccurrenceMillis(state.scheduleFixedEndMinutes)
            }

            if (releaseMillis != null) {
                am.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    releaseMillis,
                    alarmPendingIntent(REQ_SCHED_RELEASE)
                )
            }
        }
    }

    private fun cancelNightTriggers() {
        val am = getSystemService(AlarmManager::class.java) ?: return
        runCatching {
            am.cancel(alarmPendingIntent(REQ_SCHED_START))
            am.cancel(alarmPendingIntent(REQ_SCHED_RELEASE))
        }
    }

    private fun alarmPendingIntent(requestCode: Int): PendingIntent {
        val intent = Intent(this, ScheduleAlarmReceiver::class.java)
        return PendingIntent.getBroadcast(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun nextOccurrenceMillis(minutesOfDay: Int): Long {
        val now = Calendar.getInstance()
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, minutesOfDay / 60)
            set(Calendar.MINUTE, minutesOfDay % 60)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (cal.timeInMillis <= now.timeInMillis) {
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        return cal.timeInMillis
    }

    private fun registerBatteryReceiver() {
        if (receiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
            addAction(AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED)
        }
        runCatching {
            ContextCompat.registerReceiver(this, batteryReceiver, filter, ContextCompat.RECEIVER_EXPORTED)
            receiverRegistered = true
        }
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
            getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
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
        val sessionToggleIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, BypassMonitorService::class.java).apply {
                action = if (state.sessionFullChargeOverride) ACTION_RESUME_BYPASS else ACTION_SESSION_FULL_CHARGE
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val tempText = String.format(Locale.getDefault(), "%.1f °C", state.battery.temperatureC)
        val title = when {
            state.sessionFullChargeOverride ->
                getString(R.string.notif_title_session_100, state.battery.level, tempText)
            state.bypassApplied ->
                getString(R.string.notif_title_active, state.battery.level, tempText)
            else ->
                getString(R.string.notif_title_monitoring, state.battery.level, tempText)
        }

        val text = when {
            state.sessionFullChargeOverride ->
                getString(R.string.notif_text_session_100)
            state.bypassApplied && state.activeReason == REASON_DIRECT ->
                getString(R.string.notif_text_direct)
            state.bypassApplied && state.activeReason == REASON_TEMP ->
                getString(R.string.notif_text_temp, state.targetTempC)
            state.bypassApplied && state.activeReason == REASON_NIGHT ->
                getString(R.string.notif_text_night, state.scheduleTargetPercent)
            state.thresholdEnabled ->
                getString(R.string.notif_text_threshold, state.targetPercent)
            state.tempCutEnabled ->
                getString(R.string.notif_text_temp, state.targetTempC)
            else ->
                getString(R.string.notif_text_night, state.scheduleTargetPercent)
        }

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notif_bolt)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openIntent)

        if (state.battery.isPlugged) {
            val sessionLabel = if (state.sessionFullChargeOverride) {
                getString(R.string.notif_action_resume_doze)
            } else {
                getString(R.string.notif_action_charge_100)
            }
            builder.addAction(0, sessionLabel, sessionToggleIntent)
        }
        builder.addAction(0, getString(R.string.notif_action_stop), stopIntent)
        return builder.build()
    }

    private fun updateNotification() {
        runCatching {
            getSystemService(NotificationManager::class.java)?.notify(NOTIF_ID, buildNotification())
        }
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
        private const val REQ_SCHED_START = 2001
        private const val REQ_SCHED_RELEASE = 2002
        private const val ACTION_SYNC = "com.maxdoze.app.ACTION_SYNC"
        private const val ACTION_STOP_ALL = "com.maxdoze.app.ACTION_STOP_ALL"
        private const val ACTION_SESSION_FULL_CHARGE = "com.maxdoze.app.ACTION_SESSION_FULL_CHARGE"
        private const val ACTION_RESUME_BYPASS = "com.maxdoze.app.ACTION_RESUME_BYPASS"

        private const val REASON_DIRECT = "direct"
        private const val REASON_TEMP = "temp"
        private const val REASON_NIGHT = "night"
        private const val REASON_PERCENT = "percent"

        fun sync(context: Context) {
            val state = MaxDozeStore.state.value
            val intent = Intent(context, BypassMonitorService::class.java).apply {
                action = if (state.hasAnyAutoRule) ACTION_SYNC else ACTION_STOP_ALL
            }
            runCatching {
                if (state.hasAnyAutoRule) {
                    ContextCompat.startForegroundService(context, intent)
                } else {
                    context.stopService(intent)
                }
            }
        }
    }
}
