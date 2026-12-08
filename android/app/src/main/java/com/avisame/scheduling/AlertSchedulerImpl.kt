package com.avisame.scheduling

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.avisame.data.db.AlertEntity
import com.avisame.data.repo.AlertScheduler

class AlertSchedulerImpl(private val context: Context) : AlertScheduler {

    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    @SuppressLint("MissingPermission")
    override fun schedule(alert: AlertEntity) {
        val intent = Intent(context, AlertReceiver::class.java).apply {
            putExtra("alert_id", alert.id)
            putExtra("reminder_id", alert.reminderId)
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val pendingIntent = PendingIntent.getBroadcast(context, alert.id.toInt(), intent, flags)

        if (alert.type == "ALARM") {
            alarmManager.setAlarmClock(
                AlarmManager.AlarmClockInfo(alert.scheduledAt, pendingIntent),
                pendingIntent
            )
        } else {
            alarmManager.setExactAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                alert.scheduledAt,
                pendingIntent
            )
        }
    }

    override fun cancel(alertId: Long) {
        val intent = Intent(context, AlertReceiver::class.java)
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val pendingIntent = PendingIntent.getBroadcast(context, alertId.toInt(), intent, flags)
        alarmManager.cancel(pendingIntent)
    }
}
