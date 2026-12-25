package com.maxdoze.app.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.maxdoze.app.data.MaxDozeStore

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED ||
            intent.action == Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            MaxDozeStore.load(context)
            // Clear per-session overrides on cold boot; preserve automatic rules
            if (MaxDozeStore.state.value.directBypassActive) {
                MaxDozeStore.setDirectBypassActive(context, false)
            }
            if (MaxDozeStore.state.value.sessionFullChargeOverride) {
                MaxDozeStore.setSessionFullChargeOverride(context, false)
            }
            if (MaxDozeStore.state.value.hasAnyAutoRule) {
                BypassMonitorService.sync(context)
            }
        }
    }
}
