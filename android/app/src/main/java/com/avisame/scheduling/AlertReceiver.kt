package com.avisame.scheduling

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.avisame.MainActivity
import com.avisame.container
import com.avisame.domain.Channel
import com.avisame.domain.Severity
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.launch

class AlertReceiver : BroadcastReceiver() {
    @OptIn(DelicateCoroutinesApi::class)
    override fun onReceive(context: Context, intent: Intent) {
        val alertId = intent.getLongExtra("alert_id", -1L)
        if (alertId == -1L) return

        val result = goAsync()
        GlobalScope.launch {
            try {
                handleAlert(context, alertId)
            } finally {
                result.finish()
            }
        }
    }

    private suspend fun handleAlert(context: Context, alertId: Long) {
        val repo = context.container.reminders
        val pair = repo.onAlertFired(alertId) ?: return
        val alert = pair.first
        val reminder = pair.second

        val isAlarm = alert.type == Channel.ALARM.name
        if (isAlarm) {
            val alarmIntent = Intent(context, AlarmActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra("reminder_id", reminder.id)
                putExtra("alert_id", alertId)
            }
            context.startActivity(alarmIntent)
        } else {
            showNotification(context, alertId, reminder.id, reminder.title, reminder.severity)
        }
    }

    private fun showNotification(context: Context, alertId: Long, reminderId: String, title: String, severity: Severity) {
        val channelId = when (severity) {
            Severity.CRITICA -> "critica_alarma"
            Severity.ALTA -> "alta"
            Severity.MEDIA -> "media"
            Severity.BAJA -> "baja"
        }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            putExtra("reminder_id", reminderId)
        }
        val pendingOpen = PendingIntent.getActivity(context, reminderId.hashCode(), openIntent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

        val doneIntent = Intent(context, ActionReceiver::class.java).apply {
            action = "ACTION_DONE"
            putExtra("reminder_id", reminderId)
            putExtra("alert_id", alertId)
        }
        val pendingDone = PendingIntent.getBroadcast(context, reminderId.hashCode(), doneIntent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

        val snoozeIntent = Intent(context, ActionReceiver::class.java).apply {
            action = "ACTION_SNOOZE"
            putExtra("reminder_id", reminderId)
            putExtra("alert_id", alertId)
        }
        val pendingSnooze = PendingIntent.getBroadcast(context, reminderId.hashCode() + 1, snoozeIntent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

        val notif = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Avisame")
            .setContentText(title)
            .setPriority(if (severity >= Severity.ALTA) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pendingOpen)
            .addAction(0, "Ya lo hice", pendingDone)
            .addAction(0, "Posponer 10 min", pendingSnooze)
            .build()

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(reminderId.hashCode(), notif)
    }
}
