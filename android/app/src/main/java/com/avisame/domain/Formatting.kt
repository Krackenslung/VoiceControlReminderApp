package com.avisame.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.TextStyle
import java.util.Locale

/** Spanish (Mexico) date/time texts used across the UI. */
object Fmt {
    val locale: Locale = Locale.forLanguageTag("es-MX")
    var zone: ZoneId = ZoneId.systemDefault()

    private fun zdt(millis: Long) = Instant.ofEpochMilli(millis).atZone(zone)

    /** "9:00 AM" */
    fun time(millis: Long): String = time(zdt(millis))

    fun time(z: ZonedDateTime): String {
        val h = z.hour % 12
        return "%d:%02d %s".format(if (h == 0) 12 else h, z.minute, if (z.hour < 12) "AM" else "PM")
    }

    /** "8:00" without AM/PM, for lists like "8:00, 8:30 y 9:00 AM" */
    fun shortTime(millis: Long): String {
        val z = zdt(millis)
        val h = z.hour % 12
        return "%d:%02d".format(if (h == 0) 12 else h, z.minute)
    }

    private fun month(z: ZonedDateTime) = z.month.getDisplayName(TextStyle.SHORT, locale).trimEnd('.').lowercase(locale)
    private fun dayLong(z: ZonedDateTime) = z.dayOfWeek.getDisplayName(TextStyle.FULL, locale).replaceFirstChar { it.titlecase(locale) }
    private fun dayShort(z: ZonedDateTime) = z.dayOfWeek.getDisplayName(TextStyle.SHORT, locale).trimEnd('.').replaceFirstChar { it.titlecase(locale) }

    /** "Viernes 20 nov · 9:00 AM" (03 · Confirmar) */
    fun longDateTime(millis: Long): String {
        val z = zdt(millis)
        return "${dayLong(z)} ${z.dayOfMonth} ${month(z)} · ${time(z)}"
    }

    /** "Hoy · 4:00 PM", "Mañana · 9:00 AM" or "Vie 20 nov · 9:00 AM" (cards) */
    fun cardDateTime(millis: Long, now: Long = System.currentTimeMillis()): String {
        val z = zdt(millis)
        val today = zdt(now).toLocalDate()
        val prefix = when (z.toLocalDate()) {
            today -> "Hoy"
            today.plusDays(1) -> "Mañana"
            today.minusDays(1) -> "Ayer"
            else -> "${dayShort(z)} ${z.dayOfMonth} ${month(z)}"
        }
        return "$prefix · ${time(z)}"
    }

    /** "Vie 9:00 AM" */
    fun dayAndTime(millis: Long): String {
        val z = zdt(millis)
        return "${dayShort(z)} ${time(z)}"
    }

    /** "20 nov 2026" */
    fun date(millis: Long): String {
        val z = zdt(millis)
        return "${z.dayOfMonth} ${month(z)} ${z.year}"
    }

    fun localDate(millis: Long): LocalDate = zdt(millis).toLocalDate()

    /** Joins with commas and "y": "8:00, 8:30 y 9:00" */
    fun joinY(items: List<String>): String = when (items.size) {
        0 -> ""
        1 -> items[0]
        else -> items.dropLast(1).joinToString(", ") + " y " + items.last()
    }

    fun minutesBeforeLabel(m: Int): String = when {
        m == 0 -> "A la hora"
        m % 1440 == 0 -> if (m == 1440) "1 día antes" else "${m / 1440} días antes"
        m % 60 == 0 -> if (m == 60) "1 hora antes" else "${m / 60} horas antes"
        else -> "$m min antes"
    }

    fun plural(n: Int, one: String, many: String) = if (n == 1) "$n $one" else "$n $many"
}
