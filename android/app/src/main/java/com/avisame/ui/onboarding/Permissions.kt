package com.avisame.ui.onboarding

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat

enum class AppPermission(val title: String, val description: String, val critical: Boolean, val optional: Boolean = false) {
    MICROPHONE("Micrófono", "Para dictar tus recordatorios.", critical = false),
    NOTIFICATIONS("Notificaciones", "Para avisarte de tus recordatorios.", critical = true),
    EXACT_ALARMS("Alarmas exactas", "Para que los avisos lleguen a la hora exacta.", critical = true),
    FULL_SCREEN("Pantalla completa para la alarma", "Para que la alarma de lo Crítico se vea con el teléfono bloqueado.", critical = true),
    BATTERY(
        "Sin ahorro de batería",
        "En Samsung, Xiaomi y otros teléfonos, sin esto la alarma puede no sonar porque el sistema cierra la app.",
        critical = false,
    ),
    CALENDAR("Calendario", "Para agregar tus recordatorios a Google Calendar.", critical = false, optional = true),
}

/** Checks and requests the permissions shown in 00 · Permisos. */
object Permissions {

    fun applies(p: AppPermission): Boolean = when (p) {
        AppPermission.NOTIFICATIONS -> Build.VERSION.SDK_INT >= 33
        AppPermission.EXACT_ALARMS -> Build.VERSION.SDK_INT >= 31
        AppPermission.FULL_SCREEN -> Build.VERSION.SDK_INT >= 34
        else -> true
    }

    @SuppressLint("NewApi")
    fun granted(context: Context, p: AppPermission): Boolean {
        if (!applies(p)) return true
        return when (p) {
            AppPermission.MICROPHONE -> has(context, Manifest.permission.RECORD_AUDIO)
            AppPermission.NOTIFICATIONS -> has(context, Manifest.permission.POST_NOTIFICATIONS)
            AppPermission.EXACT_ALARMS -> context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
            AppPermission.FULL_SCREEN -> context.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()
            AppPermission.BATTERY -> context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName)
            AppPermission.CALENDAR -> has(context, Manifest.permission.READ_CALENDAR) && has(context, Manifest.permission.WRITE_CALENDAR)
        }
    }

    fun missingCritical(context: Context): Boolean = AppPermission.entries.any { it.critical && !granted(context, it) }

    /** Runtime permissions to request with the launcher; null if it needs a settings screen. */
    fun runtimePermissions(p: AppPermission): Array<String>? = when (p) {
        AppPermission.MICROPHONE -> arrayOf(Manifest.permission.RECORD_AUDIO)
        AppPermission.NOTIFICATIONS -> if (Build.VERSION.SDK_INT >= 33) arrayOf(Manifest.permission.POST_NOTIFICATIONS) else null
        AppPermission.CALENDAR -> arrayOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR)
        else -> null
    }

    /** Settings screen for special permissions. */
    @SuppressLint("BatteryLife", "InlinedApi")
    fun settingsIntent(context: Context, p: AppPermission): Intent {
        val pkg = Uri.parse("package:${context.packageName}")
        return when (p) {
            AppPermission.EXACT_ALARMS -> Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, pkg)
            AppPermission.FULL_SCREEN -> Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, pkg)
            AppPermission.BATTERY -> Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, pkg)
            else -> Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkg)
        }
    }

    private fun has(context: Context, perm: String) = ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
}
