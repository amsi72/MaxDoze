package com.maxdoze.app.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.maxdoze.app.data.MaxDozeStore

class ScheduleAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        MaxDozeStore.load(context)
        if (MaxDozeStore.state.value.hasAnyAutoRule) {
            BypassMonitorService.sync(context)
        }
    }
}
