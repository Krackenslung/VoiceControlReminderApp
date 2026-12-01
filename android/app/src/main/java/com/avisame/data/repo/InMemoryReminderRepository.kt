package com.avisame.data.repo

import com.avisame.domain.Alert
import com.avisame.domain.AlertState
import com.avisame.domain.Channel
import com.avisame.domain.InputMode
import com.avisame.domain.LevelConfig
import com.avisame.domain.Reminder
import com.avisame.domain.ReminderStatus
import com.avisame.domain.Severity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.util.UUID

/** In-memory repository: sample data for UI work and a fake for unit tests. */
class InMemoryReminderRepository(
    private val now: () -> Long = System::currentTimeMillis,
    private val levels: suspend (Severity) -> LevelConfig = { LevelConfig.default(it) },
    seed: Boolean = false,
) : ReminderRepository {

    private val reminders = MutableStateFlow<Map<String, Reminder>>(emptyMap())
    private val alerts = MutableStateFlow<List<Alert>>(emptyList())

    init {
        if (seed) reminders.value = sample().associateBy { it.id }
    }

    override fun observeReminders(): Flow<List<Reminder>> =
        reminders.map { m -> m.values.filter { it.status != ReminderStatus.ELIMINADO }.sortedByDescending { it.dueAt } }

    override fun observeReminder(id: String): Flow<Reminder?> = reminders.map { it[id] }

    override fun observeAlerts(reminderId: String): Flow<List<Alert>> =
        alerts.map { l -> l.filter { it.reminderId == reminderId } }

    override suspend fun getReminder(id: String): Reminder? = reminders.value[id]

    override suspend fun create(draft: NewReminder): Reminder {
        val r = Reminder(
            id = UUID.randomUUID().toString(),
            title = draft.title,
            originalText = draft.originalText,
            dueAt = draft.dueAt,
            severity = draft.severity,
            aiSeverity = draft.aiSeverity,
            aiExplanation = draft.aiExplanation,
            inputMode = draft.inputMode,
            status = ReminderStatus.PENDIENTE,
            calendarEventId = null,
            whatsappSynced = false,
            createdAt = now(),
            completedAt = null,
            levelConfig = levels(draft.severity),
        )
        reminders.update { it + (r.id to r) }
        alerts.update { it + Alert(0, r.id, Channel.NOTIFICATION, r.dueAt, null, AlertState.PROGRAMADO) }
        return r
    }

    override suspend fun edit(id: String, title: String, dueAt: Long) = mutate(id) { it.copy(title = title, dueAt = dueAt) }

    override suspend fun changeSeverity(id: String, severity: Severity) {
        val config = levels(severity)
        mutate(id) { it.copy(severity = severity, levelConfig = config) }
    }

    override suspend fun complete(id: String, via: CompletionVia) {
        mutate(id) { it.copy(status = ReminderStatus.COMPLETADO, completedAt = now()) }
        alerts.update { l -> l.map { if (it.reminderId == id && it.state == AlertState.PROGRAMADO) it.copy(state = AlertState.CANCELADO) else it } }
    }

    override suspend fun delete(id: String) = mutate(id) { it.copy(status = ReminderStatus.ELIMINADO) }

    override suspend fun expireOverdue() {
        val limit = now() - 2 * 60 * 60 * 1000L
        reminders.update { m ->
            m.mapValues { (_, r) -> if (r.status == ReminderStatus.PENDIENTE && r.dueAt < limit) r.copy(status = ReminderStatus.VENCIDO) else r }
        }
    }

    private fun mutate(id: String, f: (Reminder) -> Reminder) {
        reminders.update { m -> m[id]?.let { m + (id to f(it)) } ?: m }
    }

    private fun sample(): List<Reminder> {
        val h = 60 * 60 * 1000L
        val t = now()
        fun r(title: String, text: String, due: Long, s: Severity, status: ReminderStatus = ReminderStatus.PENDIENTE) = Reminder(
            id = UUID.randomUUID().toString(), title = title, originalText = text, dueAt = due, severity = s, aiSeverity = s,
            aiExplanation = "Ejemplo de explicación de la IA.", inputMode = InputMode.VOZ, status = status, calendarEventId = null,
            whatsappSynced = false, createdAt = t - 24 * h, completedAt = if (status == ReminderStatus.COMPLETADO) t - 30 * h else null,
            levelConfig = LevelConfig.default(s),
        )
        return listOf(
            r("Junta con el equipo", "Recuérdame la junta con el equipo hoy a las 4", t + 2 * h, Severity.MEDIA),
            r("Pagar la renta", "Recuérdame pagar la renta mañana a las 9, es muy importante", t + 20 * h, Severity.CRITICA),
            r("Llamar al dentista", "Recuérdame llamar al dentista el sábado a las 10", t + 70 * h, Severity.BAJA),
            r("Entregar proyecto de ética", "Entregar el proyecto de ética el miércoles", t - 40 * h, Severity.ALTA, ReminderStatus.COMPLETADO),
        )
    }
}
