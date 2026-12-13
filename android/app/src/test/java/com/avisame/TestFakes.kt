package com.avisame

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.avisame.data.db.AlertDao
import com.avisame.data.db.AlertEntity
import com.avisame.data.db.EvaluationDao
import com.avisame.data.db.EvaluationEventEntity
import com.avisame.data.db.FeedbackEntity
import com.avisame.data.db.ReminderDao
import com.avisame.data.db.ReminderEntity
import com.avisame.data.prefs.SettingsRepository
import com.avisame.data.repo.AlertScheduler
import com.avisame.data.repo.CalendarWriter
import com.avisame.data.repo.RemoteReminders
import com.avisame.domain.Reminder
import com.avisame.domain.ReminderStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.TestScope
import java.io.File
import java.nio.file.Files

class FakeReminderDao : ReminderDao {
    val rows = MutableStateFlow<Map<String, ReminderEntity>>(emptyMap())
    override fun observeAll(): Flow<List<ReminderEntity>> = rows.map { m -> m.values.filter { it.status != ReminderStatus.ELIMINADO }.sortedByDescending { it.dueAt } }
    override fun observe(id: String): Flow<ReminderEntity?> = rows.map { it[id] }
    override suspend fun get(id: String) = rows.value[id]
    override suspend fun all() = rows.value.values.sortedBy { it.createdAt }
    override suspend fun pendingDueBefore(before: Long) = rows.value.values.filter { it.status == ReminderStatus.PENDIENTE && it.dueAt < before }
    override suspend fun pending() = rows.value.values.filter { it.status == ReminderStatus.PENDIENTE }
    override suspend fun unsynced() = pending().filter { !it.whatsappSynced }
    override suspend fun finishedWithoutFeedback(): List<ReminderEntity> = rows.value.values.filter { it.status == ReminderStatus.COMPLETADO || it.status == ReminderStatus.VENCIDO }
    override suspend fun insert(r: ReminderEntity) { rows.value = rows.value + (r.id to r) }
    override suspend fun update(r: ReminderEntity) { rows.value = rows.value + (r.id to r) }
}

class FakeAlertDao : AlertDao {
    val rows = MutableStateFlow<List<AlertEntity>>(emptyList())
    private var nextId = 1L
    override fun observeFor(reminderId: String) = rows.map { l -> l.filter { it.reminderId == reminderId }.sortedBy { it.scheduledAt } }
    override suspend fun forReminder(reminderId: String) = rows.value.filter { it.reminderId == reminderId }.sortedBy { it.scheduledAt }
    override suspend fun get(id: Long) = rows.value.firstOrNull { it.id == id }
    override suspend fun scheduledLocal() = rows.value.filter { it.state == "PROGRAMADO" && (it.type == "NOTIFICATION" || it.type == "ALARM") }
    override suspend fun all() = rows.value
    override suspend fun insert(a: AlertEntity): Long { val id = nextId++; rows.value = rows.value + a.copy(id = id); return id }
    override suspend fun update(a: AlertEntity) { rows.value = rows.value.map { if (it.id == a.id) a else it } }
    override suspend fun deleteScheduled(reminderId: String) { rows.value = rows.value.filterNot { it.reminderId == reminderId && it.state == "PROGRAMADO" } }
}

class FakeEvaluationDao : EvaluationDao {
    val events = MutableStateFlow<List<EvaluationEventEntity>>(emptyList())
    val feedback = MutableStateFlow<Map<String, FeedbackEntity>>(emptyMap())
    override suspend fun insert(e: EvaluationEventEntity) { events.value = events.value + e.copy(id = events.value.size + 1L) }
    override suspend fun all() = events.value
    override suspend fun after(after: Long, limit: Int) = events.value.filter { it.id > after }.sortedBy { it.id }.take(limit)
    override fun count() = events.map { it.size }
    override suspend fun clear() { events.value = emptyList() }
    override suspend fun upsertFeedback(f: FeedbackEntity) { feedback.value = feedback.value + (f.reminderId to f) }
    override suspend fun allFeedback() = feedback.value.values.toList()
    override suspend fun clearFeedback() { feedback.value = emptyMap() }
}

class RecordingScheduler : AlertScheduler {
    val scheduled = mutableMapOf<Long, AlertEntity>()
    val cancelled = mutableListOf<Long>()
    override fun schedule(alert: AlertEntity) { scheduled[alert.id] = alert }
    override fun cancel(alertId: Long) { cancelled += alertId; scheduled.remove(alertId) }
}

class FakeCalendar : CalendarWriter {
    override fun isAvailable() = true
    var nextId = 100L
    val events = mutableMapOf<Long, String>()
    override suspend fun upsert(reminder: Reminder, existingEventId: Long?): Long {
        val id = existingEventId ?: nextId++
        events[id] = reminder.title
        return id
    }
    override suspend fun delete(eventId: Long) { events.remove(eventId) }
}

class FakeRemote : RemoteReminders {
    val sends = mutableMapOf<String, List<Long>>()
    val completed = mutableSetOf<String>()
    var fail = false
    override suspend fun upsert(id: String, title: String, dueAt: Long, sends: List<Long>, isNew: Boolean): Boolean {
        if (fail) return false
        this.sends[id] = sends; return true
    }
    override suspend fun delete(id: String): Boolean { sends.remove(id); return true }
    override suspend fun statuses(ids: List<String>) = ids.associateWith { if (it in completed) "COMPLETADO" else "PENDIENTE" }
}

fun testSettings(scope: CoroutineScope = TestScope()): SettingsRepository {
    val dir: File = Files.createTempDirectory("avisame").toFile()
    val store = PreferenceDataStoreFactory.create(scope = scope) { File(dir, "settings.preferences_pb") }
    return SettingsRepository(store)
}

/** Mutable clock for tests. */
class TestClock(var now: Long) { fun get() = now }
