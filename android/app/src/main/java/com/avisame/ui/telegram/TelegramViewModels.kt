package com.avisame.ui.telegram

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.avisame.data.prefs.SettingsRepository
import com.avisame.data.repo.LinkStart
import com.avisame.data.repo.TelegramRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class LinkPhase { IDLE, STARTING, WAITING }

data class ConnectState(
    val consent: Boolean = false,
    val phase: LinkPhase = LinkPhase.IDLE,
    val error: String? = null,
) {
    val canOpen get() = consent && phase == LinkPhase.IDLE
}

sealed interface ConnectEvent {
    /** The screen should open this link (Telegram app, or the browser if Telegram is not installed). */
    data class OpenUrl(val url: String) : ConnectEvent
    data object Linked : ConnectEvent
}

/** 08 · Conectar Telegram. One screen: open the bot, press Start there, and the app notices by itself. */
class ConnectTelegramViewModel(
    private val telegram: TelegramRepository,
    private val settings: SettingsRepository,
    private val pollEveryMs: Long = 2000,
    private val maxPolls: Int = 300, // 10 min, the same time the link stays valid on the backend
) : ViewModel() {
    private val _state = MutableStateFlow(ConnectState())
    val state: StateFlow<ConnectState> = _state.asStateFlow()

    private val _events = Channel<ConnectEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private var lastUrl: String? = null
    private var poller: Job? = null

    fun setConsent(v: Boolean) = _state.update { it.copy(consent = v) }

    fun open() {
        if (!_state.value.canOpen) return
        _state.update { it.copy(phase = LinkPhase.STARTING, error = null) }
        viewModelScope.launch {
            when (val r = telegram.startLink()) {
                is LinkStart.Ready -> {
                    lastUrl = r.url
                    _state.update { it.copy(phase = LinkPhase.WAITING) }
                    _events.send(ConnectEvent.OpenUrl(r.url))
                    startPolling()
                }
                is LinkStart.Error -> _state.update { it.copy(phase = LinkPhase.IDLE, error = "No pude conectar con el servidor. Revisa tu conexión e inténtalo otra vez.") }
            }
        }
    }

    /** The person came back without pressing Start: open the same link again. */
    fun reopen() {
        val url = lastUrl ?: return
        viewModelScope.launch { _events.send(ConnectEvent.OpenUrl(url)) }
    }

    fun cancel() {
        poller?.cancel()
        _state.update { it.copy(phase = LinkPhase.IDLE) }
    }

    private fun startPolling() {
        poller?.cancel()
        poller = viewModelScope.launch {
            repeat(maxPolls) {
                delay(pollEveryMs)
                val s = telegram.linkStatus()
                if (s?.linked == true) {
                    settings.setWhatsapp(s.username ?: "Telegram", connected = true)
                    _events.send(ConnectEvent.Linked)
                    return@launch
                }
            }
            _state.update { it.copy(phase = LinkPhase.IDLE, error = "No recibimos la confirmación. Toca «Abrir Telegram» otra vez y pulsa Iniciar.") }
        }
    }
}
