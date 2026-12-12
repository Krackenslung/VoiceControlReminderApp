package com.avisame.scheduling

import com.avisame.domain.Channel
import com.avisame.domain.LevelConfig
import com.avisame.domain.PlannedAlert
import com.avisame.domain.QuietHours
import com.avisame.domain.Severity
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Pure function that decides when each alert fires. No Android dependencies, fully unit tested.
 * Calendar is not an alert (it is an event), so it never appears in the plan.
 */
object AlertPlanner {
    const val MINUTE = 60_000L

    /** A reminder due in less than this (e.g. "en un minuto") ignores quiet hours: the user asked for it now. */
    const val SOON = 60 * MINUTE

    fun plan(
        dueAt: Long,
        config: LevelConfig,
        now: Long,
        quietHours: QuietHours,
        whatsappConnected: Boolean,
        severity: Severity,
        zone: ZoneId = ZoneId.systemDefault(),
    ): List<PlannedAlert> {
        val out = mutableListOf<PlannedAlert>()
        val respectQuietHours = quietHours.enabled && dueAt - now >= SOON

        val minutes = config.minutesBefore.take(config.notifications).distinct().sortedDescending()
        minutes.forEachIndexed { i, m ->
            var at = dueAt - m * MINUTE
            if (respectQuietHours && (severity == Severity.BAJA || severity == Severity.MEDIA)) {
                at = moveOutOfQuietHours(at, quietHours, zone)
            }
            out += PlannedAlert(Channel.NOTIFICATION, at, i + 1)
        }

        if (config.alarm) out += PlannedAlert(Channel.ALARM, dueAt, 1)

        if (config.whatsapp && whatsappConnected && config.whatsappMessages > 0) {
            val n = config.whatsappMessages
            for (i in 0 until n) {
                val at = dueAt - (n - 1 - i) * config.whatsappIntervalMin * MINUTE
                out += PlannedAlert(Channel.WHATSAPP, at, i + 1)
            }
        }

        val future = out.filter { it.at > now }
        if (future.isEmpty()) {
            return listOf(PlannedAlert(Channel.NOTIFICATION, now + MINUTE, 1))
        }
        return future.sortedWith(compareBy({ it.at }, { it.type.ordinal }))
    }

    /** If [at] falls inside quiet hours, returns the end of that quiet period; otherwise [at]. */
    fun moveOutOfQuietHours(at: Long, q: QuietHours, zone: ZoneId): Long {
        if (!q.enabled || q.startMinutes == q.endMinutes) return at
        val z = Instant.ofEpochMilli(at).atZone(zone)
        val minuteOfDay = z.hour * 60 + z.minute
        val crossesMidnight = q.startMinutes > q.endMinutes
        val inside = if (crossesMidnight) minuteOfDay >= q.startMinutes || minuteOfDay < q.endMinutes
        else minuteOfDay >= q.startMinutes && minuteOfDay < q.endMinutes
        if (!inside) return at
        var end: ZonedDateTime = z.toLocalDate().atStartOfDay(zone).plusMinutes(q.endMinutes.toLong())
        if (crossesMidnight && minuteOfDay >= q.startMinutes) end = end.plusDays(1)
        return end.toInstant().toEpochMilli()
    }
}
