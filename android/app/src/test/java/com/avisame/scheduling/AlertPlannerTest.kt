package com.avisame.scheduling

import com.avisame.domain.Channel
import com.avisame.domain.LevelConfig
import com.avisame.domain.QuietHours
import com.avisame.domain.Severity
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

class AlertPlannerTest {

    private val zone = ZoneId.of("America/Tijuana")
    // Use a fixed "now" of 2026-11-30 10:00:00
    private val nowTime = ZonedDateTime.of(2026, 11, 30, 10, 0, 0, 0, zone).toInstant().toEpochMilli()
    private val MINUTE = 60_000L

    @Test
    fun `baja - one notification at time of reminder`() {
        val dueAt = nowTime + 60 * MINUTE
        val cfg = LevelConfig.default(Severity.BAJA)
        val plan = AlertPlanner.plan(dueAt, cfg, nowTime, QuietHours(false), false, Severity.BAJA, zone)

        assertEquals(1, plan.size)
        assertEquals(Channel.NOTIFICATION, plan[0].type)
        assertEquals(dueAt, plan[0].at)
    }

    @Test
    fun `media - two notifications (30 min before and exactly at reminder)`() {
        val dueAt = nowTime + 60 * MINUTE
        val cfg = LevelConfig.default(Severity.MEDIA)
        val plan = AlertPlanner.plan(dueAt, cfg, nowTime, QuietHours(false), false, Severity.MEDIA, zone)

        assertEquals(2, plan.size)
        assertEquals(dueAt - 30 * MINUTE, plan[0].at)
        assertEquals(Channel.NOTIFICATION, plan[0].type)
        assertEquals(dueAt, plan[1].at)
    }

    @Test
    fun `alta - two notifications and whatsapp if connected`() {
        val dueAt = nowTime + 60 * MINUTE
        val cfg = LevelConfig.default(Severity.ALTA)
        val plan = AlertPlanner.plan(dueAt, cfg, nowTime, QuietHours(false), true, Severity.ALTA, zone)

        assertEquals(3, plan.size) // 2 notif, 1 whatsapp
        assertEquals(dueAt - 30 * MINUTE, plan[0].at) // First notif
        assertEquals(dueAt, plan[1].at)               // Second notif
        assertEquals(Channel.WHATSAPP, plan[2].type)
        assertEquals(dueAt, plan[2].at)               // Telegram at exactly the time
    }

    @Test
    fun `critica - notifications, whatsapp and alarm`() {
        val dueAt = nowTime + 90 * MINUTE
        val cfg = LevelConfig.default(Severity.CRITICA)
        val plan = AlertPlanner.plan(dueAt, cfg, nowTime, QuietHours(false), true, Severity.CRITICA, zone)

        // expected:
        // Notifications: dueAt - 30, dueAt
        // Alarm: dueAt
        // Whatsapp (3 messages every 30 mins): dueAt - 60, dueAt - 30, dueAt

        assertEquals(6, plan.size)

        assertEquals(dueAt - 60 * MINUTE, plan[0].at)
        assertEquals(Channel.WHATSAPP, plan[0].type)

        assertEquals(dueAt - 30 * MINUTE, plan[1].at)
        assertEquals(Channel.NOTIFICATION, plan[1].type)

        assertEquals(dueAt - 30 * MINUTE, plan[2].at)
        assertEquals(Channel.WHATSAPP, plan[2].type)

        assertEquals(dueAt, plan[3].at)
        assertEquals(Channel.NOTIFICATION, plan[3].type)

        assertEquals(dueAt, plan[4].at)
        assertEquals(Channel.ALARM, plan[4].type)

        assertEquals(dueAt, plan[5].at)
        assertEquals(Channel.WHATSAPP, plan[5].type)
    }

    @Test
    fun `all past alerts fall back to one immediate notification`() {
        val dueAt = nowTime - 60 * MINUTE
        val cfg = LevelConfig.default(Severity.CRITICA)
        val plan = AlertPlanner.plan(dueAt, cfg, nowTime, QuietHours(false), true, Severity.CRITICA, zone)

        assertEquals(1, plan.size)
        assertEquals(Channel.NOTIFICATION, plan[0].type)
        assertEquals(nowTime + MINUTE, plan[0].at)
    }

    @Test
    fun `quiet hours move baja and media out, but not alta or critica`() {
        val q = QuietHours(true, 22 * 60, 7 * 60) // 22:00 - 07:00

        // Schedule at 23:00
        val dueAt = ZonedDateTime.of(2026, 11, 30, 23, 0, 0, 0, zone).toInstant().toEpochMilli()
        val expectedEnd = ZonedDateTime.of(2026, 12, 1, 7, 0, 0, 0, zone).toInstant().toEpochMilli()

        val planBaja = AlertPlanner.plan(dueAt, LevelConfig.default(Severity.BAJA), nowTime, q, false, Severity.BAJA, zone)
        assertEquals(expectedEnd, planBaja[0].at)

        val planCritica = AlertPlanner.plan(dueAt, LevelConfig.default(Severity.CRITICA), nowTime, q, false, Severity.CRITICA, zone)
        assertEquals(dueAt - 30 * MINUTE, planCritica[0].at) // 22:30
        assertEquals(dueAt, planCritica[1].at)               // 23:00 NOTIFICATION
        assertEquals(dueAt, planCritica[2].at)               // 23:00 ALARM
    }

    private val quiet = QuietHours(true, 22 * 60, 7 * 60)
    private val night = ZonedDateTime.of(2026, 11, 30, 23, 0, 0, 0, zone).toInstant().toEpochMilli()

    @Test
    fun `a reminder due in under an hour ignores quiet hours`() {
        val dueAt = night + MINUTE // "en un minuto" at 23:00
        val plan = AlertPlanner.plan(dueAt, LevelConfig.default(Severity.MEDIA), night, quiet, false, Severity.MEDIA, zone)
        assertEquals(listOf(dueAt), plan.map { it.at }) // the 30-min-before alert already passed
    }

    @Test
    fun `quiet hours still apply from one hour away`() {
        val dueAt = night + 60 * MINUTE // exactly one hour: 00:00
        val expectedEnd = ZonedDateTime.of(2026, 12, 1, 7, 0, 0, 0, zone).toInstant().toEpochMilli()
        val plan = AlertPlanner.plan(dueAt, LevelConfig.default(Severity.BAJA), night, quiet, false, Severity.BAJA, zone)
        assertEquals(expectedEnd, plan[0].at)
    }
}
