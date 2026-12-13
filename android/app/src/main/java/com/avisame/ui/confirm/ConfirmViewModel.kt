package com.avisame.ui.confirm

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.avisame.data.prefs.Settings
import com.avisame.data.prefs.SettingsRepository
import com.avisame.data.repo.DraftHolder
import com.avisame.data.repo.NewReminder
import com.avisame.data.repo.ParseOutcome
import com.avisame.data.repo.ParseResult
import com.avisame.data.repo.ReminderRepository
import com.avisame.domain.InputMode
import com.avisame.domain.LevelConfig
import com.avisame.domain.LevelText
import com.avisame.domain.Severity
import com.avisame.evaluation.EventLogger
import com.avisame.evaluation.EventType
import com.avisame.scheduling.AlertPlanner
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive

data class ConfirmState(
    val loading: Boolean = true,
    /** /parse failed: show the manual form. */
    val manual: Boolean = false,
    val originalText: String = "",
    val inputMode: InputMode = InputMode.TEXTO,
    val title: String = "",
    val dueAt: Long? = null,
    val severity: Severity? = null,
    val aiSeverity: Severity? = null,
    val explanation: String = "",
    val missing: List<String> = emptyList(),
    val latencyMs: Long? = null,
    val levels: Map<Severity, LevelConfig> = LevelConfig.defaults(),
    val channels: List<LevelText.ChannelLine> = emptyList(),
    val pastDate: Boolean = false,
    val saving: Boolean = false,
    val sheet: ConfirmSheet? = null,
)

enum class ConfirmSheet { CHANGE_IMPORTANCE, EDIT, MISSING }

fun ConfirmState.canSave(): Boolean =
    !loading && title.isNotBlank() && dueAt != null && severity != null && !pastDate && !saving

class ConfirmViewModel(
    private val drafts: DraftHolder,
    private val settings: SettingsRepository,
    private val reminders: ReminderRepository,
    private val logger: EventLogger,
    private val now: () -> Long = System::currentTimeMillis,
    /** Whether the calendar event can really be created (permission + a writable calendar). */
    private val calendarAvailable: () -> Boolean = { true },
) : ViewModel() {

    private val _state = MutableStateFlow(ConfirmState())
    val state: StateFlow<ConfirmState> = _state.asStateFlow()

    private val _saved = Channel<Unit>(Channel.BUFFERED)
    val saved = _saved.receiveAsFlow()

    private var current = Settings()

    // Time the AI proposed, and when. "en un minuto" can pass while the user reads this screen.
    private var aiDueAt: Long? = null
    private var parsedAt = 0L

    /** The AI time was in the future when it was parsed and the user has not changed it. */
    private fun isStaleAiTime(due: Long) = due == aiDueAt && due > parsedAt

    init {
        viewModelScope.launch {
            current = settings.current()
            load(drafts.take())
            settings.settings.collect { s ->
                current = s
                _state.update { it.copy(levels = s.levels) }
                recompute()
            }
        }
    }

    private suspend fun load(outcome: ParseOutcome?) {
        if (outcome == null) {
            _state.update { it.copy(loading = false, manual = true) }
            return
        }
        when (val r = outcome.result) {
            is ParseResult.Ok -> {
                val p = r.parsed
                aiDueAt = p.dueAt
                parsedAt = now()
                _state.update {
                    it.copy(
                        loading = false,
                        originalText = outcome.text,
                        inputMode = outcome.inputMode,
                        title = p.title,
                        dueAt = p.dueAt,
                        severity = p.severity,
                        aiSeverity = p.severity,
                        explanation = p.explanation,
                        missing = p.missing,
                        latencyMs = outcome.latencyMs,
                        sheet = if (p.missing.isNotEmpty() || p.dueAt == null) ConfirmSheet.MISSING else null,
                    )
                }
                if (p.missing.isNotEmpty()) {
                    logger.log(EventType.MISSING_FIELDS, null, mapOf("missingFields" to JsonArray(p.missing.map(::JsonPrimitive))))
                }
            }
            is ParseResult.Error -> {
                logger.log(EventType.AI_ERROR, null, mapOf("code" to JsonPrimitive(r.code)))
                _state.update {
                    it.copy(loading = false, manual = true, originalText = outcome.text, inputMode = outcome.inputMode, title = outcome.text.take(60), latencyMs = outcome.latencyMs)
                }
            }
        }
    }

    private fun recompute() {
        _state.update { st ->
            val due = st.dueAt
            val sev = st.severity
            val channels = if (due != null && sev != null) {
                val cfg = current.level(sev)
                val plan = AlertPlanner.plan(due, cfg, now(), current.quietHours, current.whatsappConnected, sev)
                LevelText.channelLines(due, cfg, plan, current.whatsappConnected, calendarAvailable())
            } else emptyList()
            st.copy(channels = channels, pastDate = due != null && due <= now() && !isStaleAiTime(due))
        }
    }


    fun openSheet(sheet: ConfirmSheet) = _state.update { it.copy(sheet = sheet) }
    fun closeSheet() = _state.update { it.copy(sheet = null) }

    fun applySeverity(s: Severity) {
        val from = _state.value.severity
        _state.update { it.copy(severity = s, sheet = null) }
        recompute()
        if (from != null && from != s) {
            viewModelScope.launch {
                logger.log(
                    EventType.LEVEL_CHANGED, null,
                    mapOf("from" to JsonPrimitive(from.name), "to" to JsonPrimitive(s.name), "where" to JsonPrimitive("confirm")),
                )
            }
        }
    }

    fun applyEdit(title: String, dueAt: Long) {
        _state.update { it.copy(title = title, dueAt = dueAt, sheet = null) }
        recompute()
    }

    /** Manual form (AI failed). */
    fun setTitle(t: String) = _state.update { it.copy(title = t) }
    fun setDueAt(d: Long) { _state.update { it.copy(dueAt = d) }; recompute() }
    fun setManualSeverity(s: Severity) { _state.update { it.copy(severity = s) }; recompute() }

    fun save() {
        val st = _state.value
        var due = st.dueAt ?: return
        val sev = st.severity ?: return
        if (st.title.isBlank()) return
        if (due <= now()) {
            // The time the AI gave (e.g. "en un minuto") passed while the user confirmed: fire right away.
            if (isStaleAiTime(due)) due = now() + 10_000L
            else { _state.update { it.copy(pastDate = true) }; return }
        }
        _state.update { it.copy(saving = true) }
        viewModelScope.launch {
            reminders.create(
                NewReminder(
                    title = st.title.trim(),
                    originalText = st.originalText,
                    dueAt = due,
                    severity = sev,
                    aiSeverity = st.aiSeverity ?: sev,
                    aiExplanation = st.explanation,
                    inputMode = st.inputMode,
                    missingFields = st.missing,
                    parseLatencyMs = st.latencyMs,
                    aiFailed = st.aiSeverity == null,
                ),
            )
            _saved.send(Unit)
        }
    }
}
