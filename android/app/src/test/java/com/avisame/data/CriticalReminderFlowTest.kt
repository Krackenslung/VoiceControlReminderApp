package com.avisame.data

import com.avisame.FakeAlertDao
import com.avisame.FakeCalendar
import com.avisame.FakeEvaluationDao
import com.avisame.FakeReminderDao
import com.avisame.FakeRemote
import com.avisame.RecordingScheduler
import com.avisame.TestClock
import com.avisame.data.repo.EvaluationRepository
import com.avisame.data.repo.NewReminder
import com.avisame.data.repo.RoomReminderRepository
import com.avisame.domain.InputMode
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
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Flow: "Guardar" in screen 03 with a CRITICA reminder and Telegram connected.
 * Modules crossed: settings (DataStore) -> AlertPlanner -> Room (reminders + alerts)
 * -> AlertScheduler -> CalendarWriter -> RemoteReminders (backend) -> EvaluationRepository.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class CriticalReminderFlowTest {

    private val min = 60_000L
    private val clock = TestClock(1_800_000_000_000L)
    private val due = clock.now + 24 * 60 * min
    private val reminderDao = FakeReminderDao()
    private val alertDao = FakeAlertDao()
    private val evalDao = FakeEvaluationDao()
    private val scheduler = RecordingScheduler()
    private val calendar = FakeCalendar()
    private val remote = FakeRemote()
    private val settings = testSettings(TestScope(UnconfinedTestDispatcher()))
    private val repo = RoomReminderRepository(
        reminderDao, alertDao, settings, scheduler, calendar, remote,
        EvaluationRepository(evalDao, settings, clock::get), clock::get,
    )

    private val input = NewReminder(
        title = "Pagar la renta",
        originalText = "Recuérdame pagar la renta mañana, es muy importante",
        dueAt = due,
        severity = Severity.CRITICA,
        aiSeverity = Severity.CRITICA,
        aiExplanation = "Dijiste \"muy importante\" y es un pago.",
        inputMode = InputMode.VOZ,
        parseLatencyMs = 900,
    )

    /** Happy path: every module ends up with the state the spec promises. */
    @Test
    fun savingCriticalReminderPopulatesEveryModule() = runTest {
        settings.setWhatsapp("+526641234567", true)

        val r = repo.create(input)

        // Room: reminder row
        val row = reminderDao.get(r.id)!!
        assertEquals(ReminderStatus.PENDIENTE, row.status)
        assertEquals(due, row.dueAt)
        assertTrue(row.whatsappSynced)
        assertNotNull(row.calendarEventId)
        // Room: alert rows = 2 notifications + 1 alarm + 3 whatsapp + 1 calendar, all PROGRAMADO
        val alerts = alertDao.forReminder(r.id)
        assertEquals(2, alerts.count { it.type == "NOTIFICATION" })
        assertEquals(1, alerts.count { it.type == "ALARM" })
        assertEquals(3, alerts.count { it.type == "WHATSAPP" })
        assertEquals(1, alerts.count { it.type == "CALENDAR" })
        assertTrue(alerts.all { it.state == "PROGRAMADO" })
        // Scheduler: only local alerts (notifications + alarm), alarm exactly at dueAt
        assertEquals(3, scheduler.scheduled.size)
        assertEquals(due, scheduler.scheduled.values.single { it.type == "ALARM" }.scheduledAt)
        // Backend: Telegram at 30 min intervals ending at dueAt
        assertEquals(listOf(due - 60 * min, due - 30 * min, due), remote.sends[r.id]!!.sorted())
        // Calendar
        assertEquals("Pagar la renta", calendar.events[row.calendarEventId])
        // Evaluation
        val payload = Json.parseToJsonElement(evalDao.events.value.single { it.type == "reminder_created" }.payload).jsonObject
        assertEquals("CRITICA", payload["aiSeverity"]!!.jsonPrimitive.content)
        assertEquals("CRITICA", payload["finalSeverity"]!!.jsonPrimitive.content)
        assertEquals("false", payload["changedLevel"]!!.jsonPrimitive.content)
    }

    /** Forced error: the backend is unreachable. Local alerts must survive; the sync flag records the failure. */
    @Test
    fun backendFailureKeepsLocalAlertsAndMarksUnsynced() = runTest {
        settings.setWhatsapp("+526641234567", true)
        remote.fail = true

        val r = repo.create(input)   // must not throw

        val row = reminderDao.get(r.id)!!
        assertEquals(ReminderStatus.PENDIENTE, row.status)
        assertFalse(row.whatsappSynced)
        assertTrue(remote.sends[r.id] == null)
        // Local alarm is still scheduled even though Telegram could not be synced
        assertTrue(scheduler.scheduled.values.any { it.type == "ALARM" && it.scheduledAt == due })
        assertEquals(3, alertDao.forReminder(r.id).count { it.type == "WHATSAPP" && it.state == "PROGRAMADO" })
        assertTrue(evalDao.events.value.any { it.type == "reminder_created" })

        // Recovery: next app open retries the sync
        remote.fail = false
        repo.syncRemoteStatuses()
        assertTrue(reminderDao.get(r.id)!!.whatsappSynced)
        assertEquals(3, remote.sends[r.id]!!.size)
    }
}
