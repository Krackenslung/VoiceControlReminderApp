package com.avisame.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.avisame.data.prefs.SettingsRepository
import com.avisame.data.repo.DraftHolder
import com.avisame.data.repo.ParseService
import com.avisame.domain.InputMode
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class HomeViewModel(
    settings: SettingsRepository,
    private val parseService: ParseService,
    private val drafts: DraftHolder,
) : ViewModel() {

    private val _state = MutableStateFlow(HomeState())
    val state: StateFlow<HomeState> = _state.asStateFlow()

    /** Emits once when 03 · Confirmar should open. */
    private val _goToConfirm = Channel<Unit>(Channel.BUFFERED)
    val goToConfirm = _goToConfirm.receiveAsFlow()

    init {
        viewModelScope.launch { settings.settings.collect { s -> _state.update { it.copy(userName = s.userName) } } }
    }

    fun onTextChange(t: String) = _state.update { it.copy(text = t, error = null) }

    fun send() {
        val text = _state.value.text.trim()
        if (text.isEmpty()) {
            _state.update { it.copy(error = EMPTY_ERROR) }
            return
        }
        _state.update { it.copy(parsing = true, error = null) }
        viewModelScope.launch {
            drafts.pending = parseService.run(text, InputMode.TEXTO)
            _state.update { it.copy(parsing = false, text = "") }
            _goToConfirm.send(Unit)
        }
    }

    companion object {
        const val EMPTY_ERROR = "Escribe o dicta tu recordatorio"
    }
}
