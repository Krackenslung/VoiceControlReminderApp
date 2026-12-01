package com.avisame.ui.listening

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.avisame.data.repo.DraftHolder
import com.avisame.data.repo.ParseService
import com.avisame.domain.InputMode
import com.avisame.voice.SpeechController
import com.avisame.voice.SpeechError
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ListeningState(
    val listening: Boolean = false,
    val transcript: String = "",
    val level: Float = 0f,
    val parsing: Boolean = false,
    val error: String? = null,
    val needsPermission: Boolean = false,
)

class ListeningViewModel(
    private val speech: SpeechController,
    private val parseService: ParseService,
    private val drafts: DraftHolder,
) : ViewModel() {

    private val _state = MutableStateFlow(ListeningState())
    val state: StateFlow<ListeningState> = _state.asStateFlow()

    private val _goToConfirm = Channel<Unit>(Channel.BUFFERED)
    val goToConfirm = _goToConfirm.receiveAsFlow()

    private var parseStarted = false
    private var fallbackJob: Job? = null

    init {
        viewModelScope.launch {
            speech.state.collect { s ->
                _state.update {
                    it.copy(
                        listening = s.listening,
                        transcript = s.final ?: s.partial,
                        level = s.level,
                        error = if (parseStarted) it.error else s.error?.message,
                        needsPermission = s.error == SpeechError.NO_PERMISSION,
                    )
                }
                if (s.final != null) parse(s.final)
            }
        }
    }

    fun start() {
        parseStarted = false
        _state.update { it.copy(error = null, needsPermission = false) }
        speech.start()
    }

    /** "Listo": stop and use the final result; if it doesn't arrive in 2 s, use the partial text. */
    fun done() {
        speech.stop()
        fallbackJob?.cancel()
        fallbackJob = viewModelScope.launch {
            delay(2000)
            parse(_state.value.transcript)
        }
    }

    fun cancel() {
        fallbackJob?.cancel()
        speech.cancel()
    }

    private fun parse(text: String) {
        if (parseStarted) return
        if (text.isBlank()) {
            if (_state.value.error == null && !_state.value.listening) _state.update { it.copy(error = SpeechError.NO_MATCH.message) }
            return
        }
        parseStarted = true
        fallbackJob?.cancel()
        _state.update { it.copy(parsing = true, error = null) }
        viewModelScope.launch {
            drafts.pending = parseService.run(text, InputMode.VOZ)
            _state.update { it.copy(parsing = false) }
            _goToConfirm.send(Unit)
        }
    }

    override fun onCleared() {
        speech.release()
    }
}
