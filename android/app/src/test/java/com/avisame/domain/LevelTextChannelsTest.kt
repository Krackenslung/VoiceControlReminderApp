package com.avisame.domain

import com.avisame.scheduling.AlertPlanner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class LevelTextChannelsTest {
    private val zone = ZoneId.of("America/Tijuana")
    private val now = ZonedDateTime.of(2026, 12, 12, 10, 0, 0, 0, zone).toInstant().toEpochMilli()
    private val due = now + 3 * 60 * 60 * 1000L

    private fun lines(severity: Severity, whatsappConnected: Boolean, calendarAvailable: Boolean = true): List<LevelText.ChannelLine> {
        val cfg = LevelConfig.default(severity)
        val plan = AlertPlanner.plan(due, cfg, now, QuietHours(false), whatsappConnected, severity, zone)
        return LevelText.channelLines(due, cfg, plan, whatsappConnected, calendarAvailable)
    }

    @Test
    fun `whatsapp is not active when it is not connected`() {
        val wa = lines(Severity.CRITICA, whatsappConnected = false).single { it.channel == Channel.WHATSAPP }
        assertFalse(wa.active)
        assertEquals("Conecta WhatsApp en Perfil para recibirlos", wa.detail)
    }

    @Test
    fun `whatsapp is active when connected and has messages to send`() {
        val wa = lines(Severity.CRITICA, whatsappConnected = true).single { it.channel == Channel.WHATSAPP }
        assertTrue(wa.active)
    }

    @Test
    fun `other channels stay active`() {
        lines(Severity.CRITICA, whatsappConnected = false)
            .filter { it.channel != Channel.WHATSAPP }
            .forEach { assertTrue("${it.channel} should be active", it.active) }
    }

    @Test
    fun `levels without whatsapp show no whatsapp line`() {
        assertTrue(lines(Severity.MEDIA, whatsappConnected = false).none { it.channel == Channel.WHATSAPP })
    }

    @Test
    fun `calendar is not active without permission or a calendar`() {
        val cal = lines(Severity.MEDIA, whatsappConnected = false, calendarAvailable = false).single { it.channel == Channel.CALENDAR }
        assertFalse(cal.active)
        assertEquals("Permite el acceso al calendario en Perfil para crear el evento", cal.detail)
    }

    @Test
    fun `calendar is active when an event can be created`() {
        val cal = lines(Severity.MEDIA, whatsappConnected = false, calendarAvailable = true).single { it.channel == Channel.CALENDAR }
        assertTrue(cal.active)
        assertEquals("Evento creado en tu calendario", cal.detail)
    }

    @Test
    fun `an unavailable calendar does not affect the other channels`() {
        lines(Severity.CRITICA, whatsappConnected = true, calendarAvailable = false)
            .filter { it.channel != Channel.CALENDAR }
            .forEach { assertTrue("${it.channel} should stay active", it.active) }
    }
}
