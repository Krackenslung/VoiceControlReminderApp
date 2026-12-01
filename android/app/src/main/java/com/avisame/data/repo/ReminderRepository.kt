package com.avisame.data.repo

import com.avisame.domain.Alert
import com.avisame.domain.InputMode
import com.avisame.domain.Reminder
import com.avisame.domain.Severity
import kotlinx.coroutines.flow.Flow

/** Everything needed to save a new reminder from 03 · Confirmar. */
data class NewReminder(
    val title: String,
    val originalText: String,
    val dueAt: Long,
    val severity: Severity,
    val aiSeverity: Severity,
    val aiExplanation: String,
    val inputMode: InputMode,
    val missingFields: List<String> = emptyList(),
    val parseLatencyMs: Long? = null,
    val userPreRating: Severity? = null,
    val aiFailed: Boolean = false,
)

/** How a reminder was completed (evaluation `via`). */
enum class CompletionVia(val value: String) { APP("app"), NOTIFICATION("notificacion"), ALARM("alarma"), WHATSAPP("whatsapp") }

interface ReminderRepository {
    /** All reminders except deleted ones, newest due date first. */
    fun observeReminders(): Flow<List<Reminder>>
    fun observeReminder(id: String): Flow<Reminder?>
    fun observeAlerts(reminderId: String): Flow<List<Alert>>
    suspend fun getReminder(id: String): Reminder?

    /** Saves, schedules alerts, writes the calendar event and syncs WhatsApp sends. */
    suspend fun create(draft: NewReminder): Reminder
    suspend fun edit(id: String, title: String, dueAt: Long)
    suspend fun changeSeverity(id: String, severity: Severity)
    suspend fun complete(id: String, via: CompletionVia)
    suspend fun delete(id: String)

    /** PENDIENTE → VENCIDO 2 h after dueAt. */
    suspend fun expireOverdue()

    /** Re-reads statuses completed elsewhere (WhatsApp "listo"). */
    suspend fun syncRemoteStatuses() {}
}
