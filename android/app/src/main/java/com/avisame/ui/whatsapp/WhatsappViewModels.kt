package com.avisame.ui.whatsapp

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.avisame.data.prefs.SettingsRepository
import com.avisame.data.repo.WaResult
import com.avisame.data.repo.WhatsappRepository
import com.avisame.data.repo.normalizePhone
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ConnectState(
    val countryCode: String = "52",
    val number: String = "",
    val consent: Boolean = false,
    val sending: Boolean = false,
    val error: String? = null,
) {
    val validNumber get() = number.count { it.isDigit() } in 8..12
    val canSend get() = validNumber && consent && !sending
}

class ConnectWhatsappViewModel(private val wa: WhatsappRepository) : ViewModel() {
    private val _state = MutableStateFlow(ConnectState())
    val state: StateFlow<ConnectState> = _state.asStateFlow()

    private val _sent = Channel<String>(Channel.BUFFERED)
    /** Emits the normalized phone when the code was sent. */
    val sent = _sent.receiveAsFlow()

    fun setCountry(c: String) = _state.update { it.copy(countryCode = c.filter(Char::isDigit).take(3), error = null) }
    fun setNumber(n: String) = _state.update { it.copy(number = n.filter { c -> c.isDigit() || c == ' ' }.take(16), error = null) }
    fun setConsent(v: Boolean) = _state.update { it.copy(consent = v) }

    fun send() {
        val st = _state.value
        if (!st.canSend) return
        val phone = normalizePhone(st.countryCode, st.number)
        _state.update { it.copy(sending = true, error = null) }
        viewModelScope.launch {
            when (val r = wa.startVerification(phone)) {
                WaResult.Ok -> { _state.update { it.copy(sending = false) }; _sent.send(phone) }
                is WaResult.Error -> _state.update { it.copy(sending = false, error = r.message) }
            }
        }
    }
}

data class VerifyState(
    val phone: String = "",
    val code: String = "",
    val secondsLeft: Int = 60,
    val verifying: Boolean = false,
    val error: String? = null,
) {
    val canVerify get() = code.length == 6 && !verifying
}

class VerifyNumberViewModel(
    savedState: SavedStateHandle,
    private val wa: WhatsappRepository,
    private val settings: SettingsRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(VerifyState(phone = checkNotNull(savedState["phone"])))
    val state: StateFlow<VerifyState> = _state.asStateFlow()

    private val _verified = Channel<Unit>(Channel.BUFFERED)
    val verified = _verified.receiveAsFlow()

    private var timer: Job? = null

    init { startTimer() }

    private fun startTimer() {
        timer?.cancel()
        _state.update { it.copy(secondsLeft = 60) }
        timer = viewModelScope.launch {
            while (_state.value.secondsLeft > 0) {
                delay(1000)
                _state.update { it.copy(secondsLeft = it.secondsLeft - 1) }
            }
        }
    }

    fun setCode(c: String) = _state.update { it.copy(code = c.filter(Char::isDigit).take(6), error = null) }

    fun resend() {
        if (_state.value.secondsLeft > 0) return
        viewModelScope.launch {
            when (val r = wa.startVerification(_state.value.phone)) {
                WaResult.Ok -> startTimer()
                is WaResult.Error -> _state.update { it.copy(error = r.message) }
            }
        }
    }

    fun verify() {
        val st = _state.value
        if (!st.canVerify) return
        _state.update { it.copy(verifying = true, error = null) }
        viewModelScope.launch {
            when (val r = wa.checkCode(st.phone, st.code)) {
                WaResult.Ok -> {
                    settings.setWhatsapp(st.phone, connected = true)
                    _verified.send(Unit)
                }
                is WaResult.Error -> _state.update { it.copy(verifying = false, error = r.message, code = "") }
            }
        }
    }
}

/** "+526641234567" → "+52 664 123 4567" */
fun prettyPhone(p: String): String {
    val d = p.filter(Char::isDigit)
    if (d.length == 12 && d.startsWith("52")) return "+52 ${d.substring(2, 5)} ${d.substring(5, 8)} ${d.substring(8)}"
    return "+$d"
}
