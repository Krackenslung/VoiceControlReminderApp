package com.avisame.data.repo

import com.avisame.data.db.AlertEntity
import com.avisame.domain.Reminder

/** Schedules local alerts (notifications and alarms) with AlarmManager. */
interface AlertScheduler {
    fun schedule(alert: AlertEntity)
    fun cancel(alertId: Long)
}

/** Writes the reminder to the phone calendar (CalendarContract). */
interface CalendarWriter {
    /** True when an event can really be written: calendar permission granted and a writable calendar exists. */
    fun isAvailable(): Boolean
    /** Calendars where an event can be created, for the picker in Perfil. */
    fun writableCalendars(): List<com.avisame.calendar.CalendarInfo> = emptyList()
    /** Creates or updates the event. Returns its id, or null if there is no permission/calendar. */
    suspend fun upsert(reminder: Reminder, existingEventId: Long?): Long?
    suspend fun delete(eventId: Long)
}

/** Reminder sync with the backend (WhatsApp sends). */
interface RemoteReminders {
    /** Replaces the pending WhatsApp sends. Returns true if the backend accepted it. */
    suspend fun upsert(id: String, title: String, dueAt: Long, sends: List<Long>, isNew: Boolean): Boolean
    suspend fun delete(id: String): Boolean
    /** Statuses as the backend sees them (COMPLETADO when answered "listo" on WhatsApp). */
    suspend fun statuses(ids: List<String>): Map<String, String>
}

class NoOpAlertScheduler : AlertScheduler {
    override fun schedule(alert: AlertEntity) = Unit
    override fun cancel(alertId: Long) = Unit
}

class NoOpCalendarWriter : CalendarWriter {
    override fun isAvailable() = false
    override suspend fun upsert(reminder: Reminder, existingEventId: Long?): Long? = null
    override suspend fun delete(eventId: Long) = Unit
}

class NoOpRemoteReminders : RemoteReminders {
    override suspend fun upsert(id: String, title: String, dueAt: Long, sends: List<Long>, isNew: Boolean) = false
    override suspend fun delete(id: String) = false
    override suspend fun statuses(ids: List<String>): Map<String, String> = emptyMap()
}
