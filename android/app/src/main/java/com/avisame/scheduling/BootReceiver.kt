package com.avisame.scheduling

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.avisame.container
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
    @OptIn(DelicateCoroutinesApi::class)
    override fun onReceive(context: Context, intent: Intent) {
        val validActions = listOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED
        )

        if (intent.action !in validActions) return

        val result = goAsync()
        GlobalScope.launch {
            try {
                context.container.reminders.rescheduleAll()
            } finally {
                result.finish()
            }
        }
    }
}
