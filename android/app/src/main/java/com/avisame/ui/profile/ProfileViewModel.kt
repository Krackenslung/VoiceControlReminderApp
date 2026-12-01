package com.avisame.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.avisame.data.prefs.Settings
import com.avisame.data.prefs.SettingsRepository
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Hooks implemented by later phases (CSV export, calendar list, WhatsApp disconnect). */
interface ProfileActions {
    suspend fun exportCsv(): android.content.Intent? = null
    suspend fun clearEvaluation() {}
    suspend fun disconnectWhatsapp() {}
    suspend fun calendars(): List<Pair<Long, String>> = emptyList()
}

class ProfileViewModel(
    private val settings: SettingsRepository,
    private val actions: ProfileActions,
) : ViewModel() {

    val state: StateFlow<Settings> = settings.settings.stateIn(viewModelScope, SharingStarted.Eagerly, Settings())

    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    private val _share = Channel<android.content.Intent>(Channel.BUFFERED)
    val share = _share.receiveAsFlow()

    fun setName(v: String) = viewModelScope.launch { settings.setUserName(v) }
    fun setParticipant(v: String) = viewModelScope.launch { settings.setParticipantId(v) }
    fun setQuietEnabled(v: Boolean) = viewModelScope.launch { settings.setQuietHours(state.value.quietHours.copy(enabled = v)) }
    fun setQuietStart(min: Int) = viewModelScope.launch { settings.setQuietHours(state.value.quietHours.copy(startMinutes = min)) }
    fun setQuietEnd(min: Int) = viewModelScope.launch { settings.setQuietHours(state.value.quietHours.copy(endMinutes = min)) }
    fun setAskInsistence(v: Boolean) = viewModelScope.launch { settings.setAskInsistence(v) }
    fun setBlindRating(v: Boolean) = viewModelScope.launch { settings.setBlindRating(v) }
    fun setCalendar(id: Long, name: String) = viewModelScope.launch { settings.setCalendar(id, name) }

    suspend fun calendars() = actions.calendars()

    fun export() = viewModelScope.launch {
        val intent = runCatching { actions.exportCsv() }.getOrNull()
        if (intent != null) _share.send(intent) else _messages.send("No se pudo exportar")
    }

    fun clearEvaluation() = viewModelScope.launch {
        actions.clearEvaluation()
        _messages.send("Datos de evaluación borrados")
    }

    fun disconnectWhatsapp() = viewModelScope.launch {
        runCatching { actions.disconnectWhatsapp() }
        settings.setWhatsapp(null, false)
        _messages.send("WhatsApp desconectado")
    }
}
