package com.avisame.domain

/** Human texts generated from a [LevelConfig]. */
object LevelText {

    /** Short summary used in Perfil (05): "1 notificación", "Alarma + WhatsApp insistente". */
    fun short(c: LevelConfig): String {
        val parts = mutableListOf<String>()
        if (c.alarm) parts += "Alarma"
        else if (c.notifications > 0) {
            parts += if (c.whatsapp) "Notificaciones" else Fmt.plural(c.notifications, "notificación", "notificaciones")
        }
        if (c.whatsapp) parts += if (c.whatsappMessages > 1) "WhatsApp insistente" else "WhatsApp"
        if (parts.isEmpty()) return if (c.calendar) "Solo calendario" else "Sin avisos"
        return parts.joinToString(" + ")
    }

    /** Longer summary used in Cambiar importancia (07): "Alarma + 3 WhatsApp + calendario". */
    fun long(c: LevelConfig): String {
        val parts = mutableListOf<String>()
        if (c.alarm) parts += "Alarma"
        if (c.notifications > 0 && !c.alarm) {
            parts += if (c.notifications == 1 && c.minutesBefore == listOf(0) && !c.whatsapp) "1 notificación a la hora"
            else if (c.whatsapp) "Notificaciones"
            else Fmt.plural(c.notifications, "notificación", "notificaciones")
        }
        if (c.whatsapp) parts += "${c.whatsappMessages} WhatsApp"
        if (c.calendar && parts.size >= 2) parts += "calendario"
        if (parts.isEmpty()) return if (c.calendar) "Solo calendario" else "Sin avisos"
        return parts.joinToString(" + ")
    }

    /** One line per channel for 03 · Confirmar: title + detail. */
    /** [active] is false when the channel is configured but nothing will go through it (e.g. WhatsApp not connected). */
    data class ChannelLine(val channel: Channel, val title: String, val detail: String, val active: Boolean = true)

    fun channelLines(
        dueAt: Long,
        c: LevelConfig,
        plan: List<PlannedAlert>,
        whatsappConnected: Boolean,
        calendarAvailable: Boolean = true,
    ): List<ChannelLine> {
        val lines = mutableListOf<ChannelLine>()
        if (c.alarm) {
            lines += ChannelLine(Channel.ALARM, "Alarma", "${Fmt.dayAndTime(dueAt)} · suena hasta que la apagues")
        }
        val notifs = plan.filter { it.type == Channel.NOTIFICATION }.sortedBy { it.at }
        if (c.notifications > 0 && notifs.isNotEmpty()) {
            val times = notifs.map { Fmt.shortTime(it.at) }
            lines += ChannelLine(
                Channel.NOTIFICATION,
                "Notificaciones",
                "${Fmt.plural(notifs.size, "aviso", "avisos")}: ${Fmt.joinY(times)} ${ampm(notifs.last().at)}",
            )
        }
        if (c.whatsapp) {
            val sends = plan.filter { it.type == Channel.WHATSAPP }.sortedBy { it.at }
            val detail = when {
                !whatsappConnected -> "Conecta WhatsApp en Perfil para recibirlos"
                sends.isEmpty() -> "Sin mensajes pendientes"
                else -> "${Fmt.plural(sends.size, "mensaje", "mensajes")}: ${Fmt.joinY(sends.map { Fmt.shortTime(it.at) })} ${ampm(sends.last().at)}"
            }
            lines += ChannelLine(Channel.WHATSAPP, "WhatsApp", detail, active = whatsappConnected && sends.isNotEmpty())
        }
        if (c.calendar) {
            lines += if (calendarAvailable) ChannelLine(Channel.CALENDAR, "Google Calendar", "Evento creado en tu calendario")
            else ChannelLine(Channel.CALENDAR, "Google Calendar", "Permite el acceso al calendario en Perfil para crear el evento", active = false)
        }
        return lines
    }

    /** Preview sentence in 06 · Editar nivel, for an example at 9:00 AM. */
    fun preview(c: LevelConfig): String {
        val base = 9 * 60
        fun hm(min: Int): String {
            val m = ((min % 1440) + 1440) % 1440
            return "%d:%02d".format(m / 60, m % 60)
        }
        val parts = mutableListOf<String>()
        if (c.notifications > 0) {
            val times = c.minutesBefore.sortedDescending().map { hm(base - it) }
            parts += (if (times.size == 1) "notificación a las " else "notificaciones a las ") + Fmt.joinY(times)
        }
        if (c.alarm) parts += "alarma a las 9:00"
        if (c.whatsapp) {
            val times = (c.whatsappMessages - 1 downTo 0).map { hm(base - it * c.whatsappIntervalMin) }
            parts += "WhatsApp a las " + Fmt.joinY(times)
        }
        if (c.calendar) parts += "evento en tu calendario"
        if (parts.isEmpty()) return "Con esta configuración no recibirás avisos."
        return "Para un recordatorio a las 9:00 AM: " + Fmt.joinY(parts) + "."
    }

    private fun ampm(millis: Long): String = Fmt.time(millis).substringAfter(' ')
}
