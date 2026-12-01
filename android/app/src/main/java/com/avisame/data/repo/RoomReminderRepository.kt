package com.avisame.data.repo

import com.avisame.data.db.AlertDao
import com.avisame.data.db.AlertEntity
import com.avisame.data.db.ReminderDao
import com.avisame.data.db.ReminderEntity
import com.avisame.data.prefs.SettingsRepository
import com.avisame.domain.Alert
import com.avisame.domain.AlertState
import com.avisame.domain.Channel
import com.avisame.domain.LevelConfig
import com.avisame.domain.Reminder
import com.avisame.domain.ReminderStatus
import com.avisame.domain.Severity
import com.avisame.evaluation.EventLogger
import com.avisame.evaluation.EventType
import com.avisame.scheduling.AlertPlanner
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.encodeToJsonElement
import java.util.UUID

/**
 * Source of truth for reminders. Every change keeps alerts, calendar and backend in sync
 * and writes the evaluation events.
 */
class RoomReminderRepository(
    private val reminderDao: ReminderDao,
    private val alertDao: AlertDao,
    private val settings: SettingsRepository,
    private val scheduler: AlertScheduler,
    private val calendar: CalendarWriter,
    private val remote: RemoteReminders,
    private val logger: EventLogger,
    private val now: () -> Long = System::currentTimeMillis,
) : ReminderRepository {

    private val mutex = Mutex()
    private val json = Json { ignoreUnknownKeys = true }

    override fun observeReminders(): Flow<List<Reminder>> = reminderDao.observeAll().map { l -> l.map { it.toDomain() } }
    override fun observeReminder(id: String): Flow<Reminder?> = reminderDao.observe(id).map { it?.toDomain() }
    override fun observeAlerts(reminderId: String): Flow<List<Alert>> = alertDao.observeFor(reminderId).map { l -> l.map { it.toDomain() } }
    override suspend fun getReminder(id: String): Reminder? = reminderDao.get(id)?.toDomain()

    override suspend fun create(draft: NewReminder): Reminder = mutex.withLock {
        val s = settings.current()
        val config = s.level(draft.severity)
        val entity = ReminderEntity(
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
            levelConfigSnapshot = json.encodeToString(LevelConfig.serializer(), config),
        )
        reminderDao.insert(entity)
        val synced = planAndSync(entity, isNew = true)
        logger.log(
            EventType.REMINDER_CREATED, entity.id,
            mapOf(
                "inputMode" to JsonPrimitive(draft.inputMode.name),
                "originalText" to JsonPrimitive(draft.originalText),
                "aiSeverity" to if (draft.aiFailed) JsonNull else JsonPrimitive(draft.aiSeverity.name),
                "finalSeverity" to JsonPrimitive(draft.severity.name),
                "changedLevel" to JsonPrimitive(!draft.aiFailed && draft.aiSeverity != draft.severity),
                "missingFields" to JsonArray(draft.missingFields.map(::JsonPrimitive)),
                "parseLatencyMs" to (draft.parseLatencyMs?.let(::JsonPrimitive) ?: JsonNull),
                "userPreRating" to (draft.userPreRating?.let { JsonPrimitive(it.name) } ?: JsonNull),
                "aiFailed" to JsonPrimitive(draft.aiFailed),
                "levelConfig" to json.encodeToJsonElement(config),
            ),
        )
        synced.toDomain()
    }

    override suspend fun edit(id: String, title: String, dueAt: Long) = mutex.withLock {
        val r = reminderDao.get(id) ?: return@withLock
        if (r.status != ReminderStatus.PENDIENTE) return@withLock
        cancelScheduled(id)
        val updated = r.copy(title = title, dueAt = dueAt)
        reminderDao.update(updated)
        planAndSync(updated, isNew = false)
        Unit
    }

    /** A new level means that level's current configuration becomes the snapshot. */
    override suspend fun changeSeverity(id: String, severity: Severity) = mutex.withLock {
        val r = reminderDao.get(id) ?: return@withLock
        if (r.status != ReminderStatus.PENDIENTE || r.severity == severity) return@withLock
        cancelScheduled(id)
        val config = settings.current().level(severity)
        val updated = r.copy(severity = severity, levelConfigSnapshot = json.encodeToString(LevelConfig.serializer(), config))
        reminderDao.update(updated)
        planAndSync(updated, isNew = false)
        Unit
    }

    override suspend fun complete(id: String, via: CompletionVia) = mutex.withLock {
        val r = reminderDao.get(id) ?: return@withLock
        if (r.status != ReminderStatus.PENDIENTE && r.status != ReminderStatus.VENCIDO) return@withLock
        val t = now()
        cancelScheduled(id, keepRows = true)
        reminderDao.update(r.copy(status = ReminderStatus.COMPLETADO, completedAt = t))
        if (via != CompletionVia.WHATSAPP) runCatching { remote.delete(id) }
        val fired = alertDao.forReminder(id).count { it.state == AlertState.DISPARADO.name && it.type != Channel.CALENDAR.name }
        logger.log(
            EventType.REMINDER_COMPLETED, id,
            mapOf(
                "via" to JsonPrimitive(via.value),
                "alertsBeforeCompletion" to JsonPrimitive(fired),
                "minutesFromDue" to JsonPrimitive((t - r.dueAt) / 60_000L),
            ),
        )
    }

    override suspend fun delete(id: String) = mutex.withLock {
        val r = reminderDao.get(id) ?: return@withLock
        cancelScheduled(id, keepRows = true)
        r.calendarEventId?.let { runCatching { calendar.delete(it) } }
        reminderDao.update(r.copy(status = ReminderStatus.ELIMINADO, calendarEventId = null))
        runCatching { remote.delete(id) }
        Unit
    }

    override suspend fun expireOverdue() = mutex.withLock {
        val limit = now() - EXPIRE_AFTER_MS
        reminderDao.pendingDueBefore(limit).forEach { r ->
            cancelScheduled(r.id, keepRows = true)
            reminderDao.update(r.copy(status = ReminderStatus.VENCIDO))
            val fired = alertDao.forReminder(r.id).count { it.state == AlertState.DISPARADO.name && it.type != Channel.CALENDAR.name }
            logger.log(EventType.REMINDER_EXPIRED, r.id, mapOf("alertsFired" to JsonPrimitive(fired)))
        }
    }

    /** Completed by answering "listo" on WhatsApp; also retries WhatsApp syncs that failed. */
    override suspend fun syncRemoteStatuses() {
        val pending = reminderDao.pending()
        if (pending.isEmpty()) return
        val statuses = runCatching { remote.statuses(pending.map { it.id }) }.getOrDefault(emptyMap())
        statuses.filterValues { it == "COMPLETADO" }.keys.forEach { complete(it, CompletionVia.WHATSAPP) }
        mutex.withLock {
            reminderDao.unsynced().forEach { r ->
                val sends = alertDao.forReminder(r.id).filter { it.type == Channel.WHATSAPP.name && it.state == AlertState.PROGRAMADO.name }
                if (sends.isNotEmpty() && runCatching { remote.upsert(r.id, r.title, r.dueAt, sends.map { it.scheduledAt }, isNew = false) }.getOrDefault(false)) {
                    reminderDao.update(r.copy(whatsappSynced = true))
                }
            }
        }
    }

    // ---- Alert lifecycle (called from receivers) ----

    /** Marks the alert as fired and logs alert_fired. Returns the alert and its reminder, or null if it should not show. */
    suspend fun onAlertFired(alertId: Long): Pair<AlertEntity, ReminderEntity>? = mutex.withLock {
        val a = alertDao.get(alertId) ?: return@withLock null
        val r = reminderDao.get(a.reminderId) ?: return@withLock null
        if (a.state != AlertState.PROGRAMADO.name || r.status != ReminderStatus.PENDIENTE) return@withLock null
        val t = now()
        val fired = a.copy(state = AlertState.DISPARADO.name, firedAt = t)
        alertDao.update(fired)
        val sameType = alertDao.forReminder(r.id).filter { it.type == a.type }.sortedBy { it.scheduledAt }
        logger.log(
            EventType.ALERT_FIRED, r.id,
            mapOf(
                "alertType" to JsonPrimitive(a.type),
                "scheduledAt" to JsonPrimitive(a.scheduledAt),
                "firedAt" to JsonPrimitive(t),
                "index" to JsonPrimitive(sameType.indexOfFirst { it.id == a.id } + 1),
            ),
        )
        fired to r
    }

    /** "Posponer 10 min": moves only this alert. */
    suspend fun snooze(alertId: Long, minutes: Int = 10) = mutex.withLock {
        val a = alertDao.get(alertId) ?: return@withLock
        val r = reminderDao.get(a.reminderId) ?: return@withLock
        logAction("posponer", a)
        if (r.status != ReminderStatus.PENDIENTE) return@withLock
        val moved = a.copy(scheduledAt = now() + minutes * 60_000L, state = AlertState.PROGRAMADO.name, firedAt = null)
        alertDao.update(moved)
        scheduler.schedule(moved)
    }

    suspend fun logAction(action: String, alertId: Long) {
        alertDao.get(alertId)?.let { logAction(action, it) }
    }

    private suspend fun logAction(action: String, a: AlertEntity) {
        val since = a.firedAt?.let { (now() - it) / 1000L }
        logger.log(
            EventType.ALERT_ACTION, a.reminderId,
            mapOf(
                "action" to JsonPrimitive(action),
                "alertType" to JsonPrimitive(a.type),
                "secondsSinceFired" to (since?.let(::JsonPrimitive) ?: JsonNull),
            ),
        )
    }

    /** After boot, time change or app update. Past alerts are rescheduled to fire right away. */
    suspend fun rescheduleAll() = mutex.withLock {
        alertDao.scheduledLocal().forEach { a ->
            val r = reminderDao.get(a.reminderId)
            if (r == null || r.status != ReminderStatus.PENDIENTE) {
                alertDao.update(a.copy(state = AlertState.CANCELADO.name))
            } else {
                scheduler.schedule(if (a.scheduledAt < now()) a.copy(scheduledAt = now() + 5_000) else a)
            }
        }
    }

    // ---- internals ----

    /** Plans alerts from the reminder's snapshot, schedules local ones, writes calendar and syncs WhatsApp. */
    private suspend fun planAndSync(r: ReminderEntity, isNew: Boolean): ReminderEntity {
        val s = settings.current()
        val config = r.config()
        val plan = AlertPlanner.plan(r.dueAt, config, now(), s.quietHours, s.whatsappConnected, r.severity)
        val sends = mutableListOf<Long>()
        plan.forEach { p ->
            val id = alertDao.insert(AlertEntity(reminderId = r.id, type = p.type.name, scheduledAt = p.at, firedAt = null, state = AlertState.PROGRAMADO.name))
            when (p.type) {
                Channel.NOTIFICATION, Channel.ALARM -> scheduler.schedule(AlertEntity(id, r.id, p.type.name, p.at, null, AlertState.PROGRAMADO.name))
                Channel.WHATSAPP -> sends += p.at
                Channel.CALENDAR -> Unit
            }
        }

        var eventId = r.calendarEventId
        if (config.calendar) {
            eventId = runCatching { calendar.upsert(r.toDomain(), r.calendarEventId) }.getOrNull() ?: r.calendarEventId
            if (eventId != null) {
                alertDao.insert(AlertEntity(reminderId = r.id, type = Channel.CALENDAR.name, scheduledAt = r.dueAt, firedAt = null, state = AlertState.PROGRAMADO.name))
            }
        } else if (eventId != null) {
            runCatching { calendar.delete(eventId) }
            eventId = null
        }

        val synced = when {
            sends.isNotEmpty() -> runCatching { remote.upsert(r.id, r.title, r.dueAt, sends, isNew) }.getOrDefault(false)
            isNew -> true
            else -> { runCatching { remote.delete(r.id) }; true }
        }
        val updated = r.copy(calendarEventId = eventId, whatsappSynced = synced)
        reminderDao.update(updated)
        return updated
    }

    /** Cancels the reminder's scheduled alerts. keepRows=true leaves them as CANCELADO for the history. */
    private suspend fun cancelScheduled(reminderId: String, keepRows: Boolean = false) {
        val scheduled = alertDao.forReminder(reminderId).filter { it.state == AlertState.PROGRAMADO.name }
        scheduled.forEach { a ->
            if (a.type == Channel.NOTIFICATION.name || a.type == Channel.ALARM.name) scheduler.cancel(a.id)
            if (keepRows) alertDao.update(a.copy(state = AlertState.CANCELADO.name))
        }
        if (!keepRows) alertDao.deleteScheduled(reminderId)
    }

    private fun ReminderEntity.config(): LevelConfig =
        runCatching { json.decodeFromString(LevelConfig.serializer(), levelConfigSnapshot) }.getOrElse { LevelConfig.default(severity) }

    private fun ReminderEntity.toDomain() = Reminder(
        id, title, originalText, dueAt, severity, aiSeverity, aiExplanation, inputMode, status,
        calendarEventId, whatsappSynced, createdAt, completedAt, config(),
    )

    private fun AlertEntity.toDomain() = Alert(id, reminderId, Channel.valueOf(type), scheduledAt, firedAt, AlertState.valueOf(state))

    companion object {
        const val EXPIRE_AFTER_MS = 2 * 60 * 60 * 1000L
    }
}
