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

/** Things Perfil needs from the system: the calendars to choose from and telling the backend about WhatsApp. */
interface ProfileActions {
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

    fun setName(v: String) = viewModelScope.launch { settings.setUserName(v) }
    fun setQuietEnabled(v: Boolean) = viewModelScope.launch { settings.setQuietHours(state.value.quietHours.copy(enabled = v)) }
    fun setQuietStart(min: Int) = viewModelScope.launch { settings.setQuietHours(state.value.quietHours.copy(startMinutes = min)) }
    fun setQuietEnd(min: Int) = viewModelScope.launch { settings.setQuietHours(state.value.quietHours.copy(endMinutes = min)) }
    fun setCalendar(id: Long, name: String) = viewModelScope.launch { settings.setCalendar(id, name) }
    /** Back to the default calendar (first writable @gmail.com one). */
    fun clearCalendar() = viewModelScope.launch { settings.setCalendar(null, null) }

    suspend fun calendars() = actions.calendars()

    fun disconnectWhatsapp() = viewModelScope.launch {
        runCatching { actions.disconnectWhatsapp() }
        settings.setWhatsapp(null, false)
        _messages.send("WhatsApp desconectado")
    }
}
