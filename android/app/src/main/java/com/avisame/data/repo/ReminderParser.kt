package com.avisame.data.repo

import com.avisame.domain.InputMode
import com.avisame.domain.Severity
import kotlinx.coroutines.delay

/** What /parse understood. dueAt is null when date or time is missing. */
data class ParsedReminder(
    val title: String,
    val dueAt: Long?,
    val severity: Severity,
    val explanation: String,
    val missing: List<String>,
)

sealed interface ParseResult {
    data class Ok(val parsed: ParsedReminder) : ParseResult
    /** code: NETWORK, AI_INVALID, TIMEOUT, HTTP_xxx */
    data class Error(val code: String) : ParseResult
}

/** The result of a parse attempt, handed from 01/02 to 03. */
data class ParseOutcome(
    val text: String,
    val inputMode: InputMode,
    val result: ParseResult,
    val latencyMs: Long,
)

interface ReminderParser {
    suspend fun parse(text: String): ParseResult
}

/** Placeholder parser used until the backend is connected. */
class FakeReminderParser(private val now: () -> Long = System::currentTimeMillis) : ReminderParser {
    override suspend fun parse(text: String): ParseResult {
        delay(600)
        val important = text.contains("importante", ignoreCase = true) || text.contains("urgente", ignoreCase = true)
        return ParseResult.Ok(
            ParsedReminder(
                title = text.removePrefix("Recuérdame ").removePrefix("recuérdame ").replaceFirstChar { it.uppercase() }.take(40),
                dueAt = now() + 24 * 60 * 60 * 1000L,
                severity = if (important) Severity.CRITICA else Severity.MEDIA,
                explanation = if (important) "Dijiste \"importante\"." else "Parece una tarea normal del día.",
                missing = emptyList(),
            ),
        )
    }
}

/** Runs a parse and measures its latency (parseLatencyMs for the evaluation). */
class ParseService(private val parser: ReminderParser, private val clock: () -> Long = System::currentTimeMillis) {
    suspend fun run(text: String, mode: InputMode): ParseOutcome {
        val start = clock()
        val result = runCatching { parser.parse(text.trim()) }.getOrElse { ParseResult.Error("NETWORK") }
        return ParseOutcome(text.trim(), mode, result, clock() - start)
    }
}

/** Holds the last parse result between screens (01/02 → 03). */
class DraftHolder {
    @Volatile var pending: ParseOutcome? = null
    fun take(): ParseOutcome? = pending.also { pending = null }
}
