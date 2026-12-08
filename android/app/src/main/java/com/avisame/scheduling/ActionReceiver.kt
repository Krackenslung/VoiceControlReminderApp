package com.avisame.scheduling

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.avisame.container
import com.avisame.data.repo.CompletionVia
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.launch

class ActionReceiver : BroadcastReceiver() {
    @OptIn(DelicateCoroutinesApi::class)
    override fun onReceive(context: Context, intent: Intent) {
        val reminderId = intent.getStringExtra("reminder_id") ?: return
        val action = intent.action ?: return

        val result = goAsync()
        GlobalScope.launch {
            try {
                handleAction(context, reminderId, action, intent)
            } finally {
                result.finish()
            }
        }
    }

    private suspend fun handleAction(context: Context, reminderId: String, action: String, intent: Intent) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancel(reminderId.hashCode())

        val reminders = context.container.reminders
        val alertId = intent.getLongExtra("alert_id", -1L)
        when (action) {
            "ACTION_DONE" -> {
                reminders.complete(reminderId, CompletionVia.NOTIFICATION)
                if (alertId != -1L) reminders.logAction("hecho", alertId)
            }
            "ACTION_SNOOZE" -> {
                if (alertId != -1L) reminders.snooze(alertId)
            }
        }
    }
}
