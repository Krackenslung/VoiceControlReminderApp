package com.avisame.domain

import kotlinx.serialization.Serializable

/** Order matters: it is the ordinal scale used for the weighted kappa (BAJA=1 … CRITICA=4). */
enum class Severity(val level: Int, val label: String) {
    BAJA(1, "Baja"),
    MEDIA(2, "Media"),
    ALTA(3, "Alta"),
    CRITICA(4, "Crítica");

    companion object {
        fun fromName(name: String?): Severity? = entries.firstOrNull { it.name == name }
    }
}

enum class ReminderStatus { PENDIENTE, COMPLETADO, VENCIDO, ELIMINADO }

enum class InputMode { VOZ, TEXTO }

enum class Channel { NOTIFICATION, ALARM, WHATSAPP, CALENDAR }

enum class AlertState { PROGRAMADO, DISPARADO, CANCELADO }

enum class Insistence(val label: String) { MUY_POCOS("Muy pocos"), ADECUADOS("Adecuados"), DEMASIADOS("Demasiados") }

@Serializable
data class LevelConfig(
    val notifications: Int,
    val minutesBefore: List<Int>,
    val alarm: Boolean,
    val whatsapp: Boolean,
    val whatsappMessages: Int,
    val whatsappIntervalMin: Int,
    val calendar: Boolean,
) {
    companion object {
        val MINUTE_OPTIONS = listOf(0, 5, 10, 15, 30, 60, 120, 1440)
        val INTERVAL_OPTIONS = listOf(5, 10, 15, 30, 60)

        fun default(severity: Severity): LevelConfig = when (severity) {
            Severity.BAJA -> LevelConfig(1, listOf(0), alarm = false, whatsapp = false, whatsappMessages = 1, whatsappIntervalMin = 30, calendar = true)
            Severity.MEDIA -> LevelConfig(2, listOf(30, 0), alarm = false, whatsapp = false, whatsappMessages = 1, whatsappIntervalMin = 30, calendar = true)
            Severity.ALTA -> LevelConfig(2, listOf(30, 0), alarm = false, whatsapp = true, whatsappMessages = 1, whatsappIntervalMin = 30, calendar = true)
            Severity.CRITICA -> LevelConfig(2, listOf(30, 0), alarm = true, whatsapp = true, whatsappMessages = 3, whatsappIntervalMin = 30, calendar = true)
        }

        fun defaults(): Map<Severity, LevelConfig> = Severity.entries.associateWith { default(it) }
    }
}

data class Reminder(
    val id: String,
    val title: String,
    val originalText: String,
    val dueAt: Long,
    val severity: Severity,
    val aiSeverity: Severity,
    val aiExplanation: String,
    val inputMode: InputMode,
    val status: ReminderStatus,
    val calendarEventId: Long?,
    val whatsappSynced: Boolean,
    val createdAt: Long,
    val completedAt: Long?,
    val levelConfig: LevelConfig,
)

data class Alert(
    val id: Long,
    val reminderId: String,
    val type: Channel,
    val scheduledAt: Long,
    val firedAt: Long?,
    val state: AlertState,
)

/** An alert the planner wants scheduled. [index] is 1..n within its channel. */
data class PlannedAlert(val type: Channel, val at: Long, val index: Int)

/** Quiet hours as minutes from midnight. start > end means it crosses midnight (22:00–07:00). */
data class QuietHours(val enabled: Boolean, val startMinutes: Int = 22 * 60, val endMinutes: Int = 7 * 60)
