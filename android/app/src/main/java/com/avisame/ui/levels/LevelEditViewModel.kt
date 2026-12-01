package com.avisame.ui.levels

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.avisame.data.prefs.SettingsRepository
import com.avisame.domain.LevelConfig
import com.avisame.domain.Severity
import com.avisame.evaluation.EventLogger
import com.avisame.evaluation.EventType
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.encodeToJsonElement

data class LevelEditState(
    val severity: Severity,
    val config: LevelConfig,
    val saved: LevelConfig,
    val whatsappConnected: Boolean = false,
) {
    val dirty get() = config != saved
}

class LevelEditViewModel(
    savedState: SavedStateHandle,
    private val settings: SettingsRepository,
    private val logger: EventLogger,
) : ViewModel() {

    private val severity = Severity.valueOf(checkNotNull(savedState.get<String>("severity")))

    private val _state = MutableStateFlow(LevelEditState(severity, LevelConfig.default(severity), LevelConfig.default(severity)))
    val state: StateFlow<LevelEditState> = _state.asStateFlow()

    private val _done = Channel<Unit>(Channel.BUFFERED)
    val done = _done.receiveAsFlow()

    init {
        viewModelScope.launch {
            val s = settings.current()
            val c = s.level(severity)
            _state.value = LevelEditState(severity, c, c, s.whatsappConnected)
            settings.settings.collect { st -> _state.update { it.copy(whatsappConnected = st.whatsappConnected) } }
        }
    }

    private fun edit(f: (LevelConfig) -> LevelConfig) = _state.update { it.copy(config = f(it.config)) }

    /** Stepper 0–5. Adding picks the next sensible "minutes before" option. */
    fun setNotifications(n: Int) = edit { c ->
        val target = n.coerceIn(0, MAX_NOTIFICATIONS)
        var list = c.minutesBefore.sortedDescending()
        while (list.size > target) list = list.drop(1) // drop the earliest one
        while (list.size < target) {
            val next = ADD_ORDER.firstOrNull { it !in list } ?: break
            list = (list + next).sortedDescending()
        }
        c.copy(notifications = list.size, minutesBefore = list)
    }

    fun addMinutes(m: Int) = edit { c ->
        if (m in c.minutesBefore || c.minutesBefore.size >= MAX_NOTIFICATIONS) c
        else (c.minutesBefore + m).sortedDescending().let { c.copy(notifications = it.size, minutesBefore = it) }
    }

    fun removeMinutes(m: Int) = edit { c ->
        (c.minutesBefore - m).let { c.copy(notifications = it.size, minutesBefore = it) }
    }

    fun setAlarm(v: Boolean) = edit { it.copy(alarm = v) }
    fun setWhatsapp(v: Boolean) = edit { it.copy(whatsapp = v) }
    fun setWhatsappMessages(n: Int) = edit { it.copy(whatsappMessages = n.coerceIn(1, 5)) }
    fun setWhatsappInterval(m: Int) = edit { it.copy(whatsappIntervalMin = m) }
    fun setCalendar(v: Boolean) = edit { it.copy(calendar = v) }
    fun reset() = edit { LevelConfig.default(severity) }

    fun save() = viewModelScope.launch {
        val st = _state.value
        settings.setLevel(severity, st.config)
        if (st.config != st.saved) {
            logger.log(
                EventType.LEVEL_CONFIG_CHANGED, null,
                mapOf(
                    "level" to JsonPrimitive(severity.name),
                    "before" to Json.encodeToJsonElement(st.saved),
                    "after" to Json.encodeToJsonElement(st.config),
                ),
            )
        }
        _done.send(Unit)
    }

    companion object {
        const val MAX_NOTIFICATIONS = 5
        val ADD_ORDER = listOf(0, 30, 60, 15, 10, 5, 120, 1440)
    }
}
