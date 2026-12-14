package com.avisame.ui.history

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.avisame.data.prefs.SettingsRepository
import com.avisame.data.repo.CompletionVia
import com.avisame.data.repo.ReminderRepository
import com.avisame.domain.Alert
import com.avisame.domain.AlertState
import com.avisame.domain.Channel
import com.avisame.domain.LevelConfig
import com.avisame.domain.Reminder
import com.avisame.domain.Severity
import com.avisame.evaluation.EventLogger
import com.avisame.evaluation.EventType
import kotlinx.coroutines.channels.Channel as KChannel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonPrimitive

/** One channel row in 10 · Detalle with its state. */
data class ChannelStatus(val channel: Channel, val title: String, val detail: String, val state: String)

enum class DetailSheet { EDIT, CHANGE_IMPORTANCE, DELETE }

data class DetailState(
    val loading: Boolean = true,
    val reminder: Reminder? = null,
    val channels: List<ChannelStatus> = emptyList(),
    val levels: Map<Severity, LevelConfig> = LevelConfig.defaults(),
    val sheet: DetailSheet? = null,
)

class DetailViewModel(
    savedState: SavedStateHandle,
    private val reminders: ReminderRepository,
    settings: SettingsRepository,
    private val logger: EventLogger,
) : ViewModel() {

    val id: String = checkNotNull(savedState["id"])
    private val sheet = MutableStateFlow<DetailSheet?>(null)

    private val _closed = KChannel<String?>(KChannel.BUFFERED)
    /** Emits a snackbar message when the screen should close. */
    val closed = _closed.receiveAsFlow()

    val state: StateFlow<DetailState> = combine(
        reminders.observeReminder(id), reminders.observeAlerts(id), settings.settings, sheet,
    ) { r, alerts, s, sh ->
        DetailState(false, r, if (r != null) channelStatuses(r, alerts) else emptyList(), s.levels, sh)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DetailState())

    fun open(s: DetailSheet) { sheet.value = s }
    fun close() { sheet.value = null }

    fun complete() = viewModelScope.launch {
        reminders.complete(id, CompletionVia.APP)
        _closed.send("Marcado como hecho")
    }

    fun edit(title: String, dueAt: Long) = viewModelScope.launch {
        sheet.value = null
        reminders.edit(id, title, dueAt)
    }

    fun changeSeverity(s: Severity) = viewModelScope.launch {
        sheet.value = null
        val from = state.value.reminder?.severity ?: return@launch
        if (from == s) return@launch
        reminders.changeSeverity(id, s)
        logger.log(EventType.LEVEL_CHANGED, id, mapOf("from" to JsonPrimitive(from.name), "to" to JsonPrimitive(s.name), "where" to JsonPrimitive("detail")))
    }

    fun delete() = viewModelScope.launch {
        sheet.value = null
        reminders.delete(id)
        _closed.send("Recordatorio eliminado")
    }

    companion object {
        fun channelStatuses(r: Reminder, alerts: List<Alert>): List<ChannelStatus> {
            val out = mutableListOf<ChannelStatus>()
            fun stateOf(list: List<Alert>): String = when {
                list.isEmpty() -> "Cancelado"
                list.any { it.state == AlertState.PROGRAMADO } -> "Programado"
                list.any { it.state == AlertState.DISPARADO } -> "Enviado"
                else -> "Cancelado"
            }
            fun count(list: List<Alert>) = "${list.count { it.state == AlertState.DISPARADO }} de ${list.size} enviados"
            val notif = alerts.filter { it.type == Channel.NOTIFICATION }
            if (notif.isNotEmpty() || r.levelConfig.notifications > 0) out += ChannelStatus(Channel.NOTIFICATION, "Notificaciones", count(notif), stateOf(notif))
            val alarm = alerts.filter { it.type == Channel.ALARM }
            if (r.levelConfig.alarm) out += ChannelStatus(Channel.ALARM, "Alarma", if (alarm.isEmpty()) "Sin programar" else "Suena hasta que la apagues", stateOf(alarm))
            val wa = alerts.filter { it.type == Channel.WHATSAPP }
            if (r.levelConfig.whatsapp) out += ChannelStatus(Channel.WHATSAPP, "Telegram", if (wa.isEmpty()) "Telegram no conectado" else count(wa), stateOf(wa))
            if (r.levelConfig.calendar) out += ChannelStatus(
                Channel.CALENDAR, "Google Calendar",
                if (r.calendarEventId != null) "Evento en tu calendario" else "Sin evento (revisa el permiso)",
                if (r.calendarEventId != null) "Programado" else "Cancelado",
            )
            return out
        }
    }
}
