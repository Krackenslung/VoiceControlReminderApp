package com.avisame.data

import app.cash.turbine.test
import com.avisame.FakeAlertDao
import com.avisame.FakeCalendar
import com.avisame.FakeEvaluationDao
import com.avisame.FakeReminderDao
import com.avisame.FakeRemote
import com.avisame.RecordingScheduler
import com.avisame.TestClock
import com.avisame.data.repo.CompletionVia
import com.avisame.data.repo.EvaluationRepository
import com.avisame.data.repo.NewReminder
import com.avisame.data.repo.RoomReminderRepository
import com.avisame.domain.InputMode
import com.avisame.domain.LevelConfig
import com.avisame.domain.ReminderStatus
import com.avisame.domain.Severity
import com.avisame.testSettings
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RoomReminderRepositoryTest {

    private val hour = 3_600_000L
    private val clock = TestClock(1_800_000_000_000L)
    private val reminderDao = FakeReminderDao()
    private val alertDao = FakeAlertDao()
    private val evalDao = FakeEvaluationDao()
    private val scheduler = RecordingScheduler()
    private val calendar = FakeCalendar()
    private val remote = FakeRemote()
    private val settings = testSettings(TestScope(UnconfinedTestDispatcher()))
    private val evaluation = EvaluationRepository(evalDao, settings, clock::get)
    private val repo = RoomReminderRepository(reminderDao, alertDao, settings, scheduler, calendar, remote, evaluation, clock::get)

    private fun draft(sev: Severity = Severity.MEDIA, ai: Severity = sev, due: Long = clock.now + 24 * hour) = NewReminder(
        title = "Pagar la renta", originalText = "Recuérdame pagar la renta", dueAt = due, severity = sev, aiSeverity = ai,
        aiExplanation = "Es un pago.", inputMode = InputMode.VOZ, parseLatencyMs = 850,
    )

    @Test
    fun createPersistsSchedulesAndLogs() = runTest {
        val r = repo.create(draft(Severity.MEDIA))
        val stored = reminderDao.get(r.id)!!
        assertEquals(ReminderStatus.PENDIENTE, stored.status)
        // MEDIA default: 2 notifications (30 min before and on time) + calendar
        assertEquals(2, scheduler.scheduled.size)
        assertNotNull(stored.calendarEventId)
        val created = evalDao.events.value.single { it.type == "reminder_created" }
        val payload = Json.parseToJsonElement(created.payload).jsonObject
        assertEquals("MEDIA", payload["finalSeverity"]!!.jsonPrimitive.content)
        assertEquals("false", payload["changedLevel"]!!.jsonPrimitive.content)
        assertEquals("850", payload["parseLatencyMs"]!!.jsonPrimitive.content)
    }

    @Test
    fun changedLevelIsLoggedWhenUserDiffersFromAi() = runTest {
        repo.create(draft(sev = Severity.ALTA, ai = Severity.MEDIA))
        val payload = Json.parseToJsonElement(evalDao.events.value.single { it.type == "reminder_created" }.payload).jsonObject
        assertEquals("MEDIA", payload["aiSeverity"]!!.jsonPrimitive.content)
        assertEquals("true", payload["changedLevel"]!!.jsonPrimitive.content)
    }

    /** Criterion 3: changing a level's config affects new reminders only. */
    @Test
    fun levelConfigChangesOnlyAffectNewReminders() = runTest {
        val old = repo.create(draft(Severity.BAJA))
        settings.setLevel(Severity.BAJA, LevelConfig.default(Severity.BAJA).copy(notifications = 3, minutesBefore = listOf(60, 30, 0)))
        val new = repo.create(draft(Severity.BAJA))
        assertEquals(1, repo.getReminder(old.id)!!.levelConfig.notifications)
        assertEquals(3, repo.getReminder(new.id)!!.levelConfig.notifications)
        // Editing the old one keeps its snapshot
        repo.edit(old.id, "Nuevo título", clock.now + 30 * hour)
        assertEquals(1, repo.getReminder(old.id)!!.levelConfig.notifications)
        assertEquals(1, alertDao.forReminder(old.id).count { it.type == "NOTIFICATION" && it.state == "PROGRAMADO" })
    }

    /** Criterion 6: completing cancels the remaining alerts and the Telegram sends. */
    @Test
    fun completeCancelsRemainingAlerts() = runTest {
        settings.setWhatsapp("+526641234567", true)
        val r = repo.create(draft(Severity.CRITICA))
        assertEquals(3, remote.sends[r.id]!!.size)
        assertTrue(scheduler.scheduled.isNotEmpty())
        repo.complete(r.id, CompletionVia.ALARM)
        assertTrue(scheduler.scheduled.isEmpty())
        assertNull(remote.sends[r.id])
        assertTrue(alertDao.forReminder(r.id).none { it.state == "PROGRAMADO" })
        assertEquals(ReminderStatus.COMPLETADO, repo.getReminder(r.id)!!.status)
        val payload = Json.parseToJsonElement(evalDao.events.value.single { it.type == "reminder_completed" }.payload).jsonObject
        assertEquals("alarma", payload["via"]!!.jsonPrimitive.content)
    }

    @Test
    fun editReschedulesAlertsAndUpdatesCalendar() = runTest {
        val r = repo.create(draft(Severity.MEDIA))
        val firstIds = scheduler.scheduled.keys.toSet()
        val newDue = clock.now + 48 * hour
        repo.edit(r.id, "Pagar la luz", newDue)
        assertTrue(scheduler.cancelled.containsAll(firstIds))
        assertEquals(setOf(newDue - 30 * 60_000L, newDue), scheduler.scheduled.values.map { it.scheduledAt }.toSet())
        assertEquals("Pagar la luz", calendar.events[repo.getReminder(r.id)!!.calendarEventId])
    }

    @Test
    fun deleteRemovesCalendarEventAndHidesReminder() = runTest {
        val r = repo.create(draft())
        val eventId = repo.getReminder(r.id)!!.calendarEventId!!
        repo.delete(r.id)
        assertFalse(calendar.events.containsKey(eventId))
        repo.observeReminders().test {
            assertTrue(awaitItem().none { it.id == r.id })
        }
    }

    @Test
    fun changeSeverityUsesNewLevelConfig() = runTest {
        val r = repo.create(draft(Severity.BAJA))
        repo.changeSeverity(r.id, Severity.CRITICA)
        val updated = repo.getReminder(r.id)!!
        assertEquals(Severity.CRITICA, updated.severity)
        assertTrue(updated.levelConfig.alarm)
        assertTrue(scheduler.scheduled.values.any { it.type == "ALARM" })
    }

    @Test
    fun expiresTwoHoursAfterDue() = runTest {
        val r = repo.create(draft(due = clock.now + hour))
        clock.now += 2 * hour
        repo.expireOverdue()
        assertEquals(ReminderStatus.PENDIENTE, repo.getReminder(r.id)!!.status)
        clock.now += hour + 1
        repo.expireOverdue()
        assertEquals(ReminderStatus.VENCIDO, repo.getReminder(r.id)!!.status)
        assertTrue(evalDao.events.value.any { it.type == "reminder_expired" })
    }

    @Test
    fun firedAlertIsLoggedWithIndexAndSnoozeMovesOnlyThatAlert() = runTest {
        val r = repo.create(draft(Severity.MEDIA))
        val first = alertDao.forReminder(r.id).first { it.type == "NOTIFICATION" }
        clock.now = first.scheduledAt
        val (fired, _) = repo.onAlertFired(first.id)!!
        assertEquals("DISPARADO", fired.state)
        val payload = Json.parseToJsonElement(evalDao.events.value.last { it.type == "alert_fired" }.payload).jsonObject
        assertEquals("1", payload["index"]!!.jsonPrimitive.content)
        repo.snooze(first.id)
        assertEquals(clock.now + 10 * 60_000L, alertDao.get(first.id)!!.scheduledAt)
        assertEquals(r.dueAt, repo.getReminder(r.id)!!.dueAt)
    }

    @Test
    fun whatsappCompletionIsSyncedOnOpen() = runTest {
        settings.setWhatsapp("+526641234567", true)
        val r = repo.create(draft(Severity.ALTA))
        remote.completed += r.id
        repo.syncRemoteStatuses()
        assertEquals(ReminderStatus.COMPLETADO, repo.getReminder(r.id)!!.status)
    }

    @Test
    fun failedWhatsappSyncIsRetried() = runTest {
        settings.setWhatsapp("+526641234567", true)
        remote.fail = true
        val r = repo.create(draft(Severity.ALTA))
        assertFalse(reminderDao.get(r.id)!!.whatsappSynced)
        remote.fail = false
        repo.syncRemoteStatuses()
        assertTrue(reminderDao.get(r.id)!!.whatsappSynced)
    }
}
