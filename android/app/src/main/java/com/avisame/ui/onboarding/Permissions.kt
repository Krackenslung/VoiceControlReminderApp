package com.avisame.ui.onboarding

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.AppOpsManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.os.Process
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
    XIAOMI_LOCKSCREEN(
        "Pantalla de bloqueo (Xiaomi)",
        "En Xiaomi el sistema bloquea la alarma con el teléfono bloqueado. En \"Otros permisos\" activa \"Mostrar en pantalla de bloqueo\".",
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
        AppPermission.XIAOMI_LOCKSCREEN -> true // decided per phone in appliesTo()
        else -> true
    }

    /** Like [applies], but also looks at this phone (the Xiaomi step only exists on MIUI). */
    fun appliesTo(context: Context, p: AppPermission): Boolean =
        applies(p) && (p != AppPermission.XIAOMI_LOCKSCREEN || isMiui(context))

    @SuppressLint("NewApi")
    fun granted(context: Context, p: AppPermission): Boolean {
        if (!applies(p)) return true
        return when (p) {
            AppPermission.MICROPHONE -> has(context, Manifest.permission.RECORD_AUDIO)
            AppPermission.NOTIFICATIONS -> has(context, Manifest.permission.POST_NOTIFICATIONS)
            AppPermission.EXACT_ALARMS -> context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
            AppPermission.FULL_SCREEN -> context.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()
            AppPermission.BATTERY -> context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName)
            AppPermission.XIAOMI_LOCKSCREEN -> miuiShowWhenLocked(context) == true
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
            AppPermission.XIAOMI_LOCKSCREEN -> miuiPermissionEditorIntent(context)
            else -> Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkg)
        }
    }

    /** Brands that ship MIUI / HyperOS. Black Shark reports itself as "blackshark" but runs MIUI. */
    fun isXiaomi(manufacturer: String?, brand: String?): Boolean =
        listOf(manufacturer, brand).any { it?.trim()?.lowercase()?.replace(" ", "") in XIAOMI_BRANDS }

    /** True on MIUI / HyperOS: its Security Center is installed (more reliable than the brand name). */
    fun isMiui(context: Context): Boolean = isXiaomi(Build.MANUFACTURER, Build.BRAND) ||
        runCatching { context.packageManager.getPackageInfo(MIUI_SECURITY_CENTER, 0) }.isSuccess

    private val XIAOMI_BRANDS = setOf("xiaomi", "redmi", "poco", "blackshark")
    private const val MIUI_SECURITY_CENTER = "com.miui.securitycenter"

    /**
     * MIUI "Show on lock screen" (app op 10020). Without it MIUI refuses to open the alarm screen
     * over the lock screen ("Permission Denied Activity KeyguardLocked"). Returns null when it
     * cannot be read (not MIUI, or the system hides the method).
     */
    @SuppressLint("DiscouragedPrivateApi")
    fun miuiShowWhenLocked(context: Context): Boolean? = runCatching {
        val ops = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val check = AppOpsManager::class.java.getMethod(
            "checkOpNoThrow", Int::class.javaPrimitiveType, Int::class.javaPrimitiveType, String::class.java,
        )
        (check.invoke(ops, MIUI_OP_SHOW_WHEN_LOCKED, Process.myUid(), context.packageName) as Int) == AppOpsManager.MODE_ALLOWED
    }.getOrNull()

    /** MIUI's own permission editor for this app ("Otros permisos"); falls back to the app details screen. */
    fun miuiPermissionEditorIntent(context: Context): Intent =
        Intent("miui.intent.action.APP_PERM_EDITOR")
            .setClassName(MIUI_SECURITY_CENTER, "com.miui.permcenter.permissions.PermissionsEditorActivity")
            .putExtra("extra_pkgname", context.packageName)

    /** What to open if [settingsIntent] cannot be resolved on this phone. */
    fun fallbackIntent(context: Context): Intent =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))

    private const val MIUI_OP_SHOW_WHEN_LOCKED = 10020

    private fun has(context: Context, perm: String) = ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
}
