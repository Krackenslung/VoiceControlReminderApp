package com.avisame.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.avisame.data.repo.ReminderRepository
import com.avisame.domain.Fmt
import com.avisame.domain.LevelText
import com.avisame.domain.Reminder
import com.avisame.domain.ReminderStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.text.Normalizer
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

enum class HistoryFilter(val label: String) { TODOS("Todos"), PENDIENTES("Pendientes"), COMPLETADOS("Completados") }

data class HistoryItem(val id: String, val title: String, val date: String, val channel: String, val reminder: Reminder, val done: Boolean)
data class HistorySection(val label: String, val items: List<HistoryItem>)

data class HistoryState(
    val monthCount: Int = 0,
    val query: String = "",
    val filter: HistoryFilter = HistoryFilter.TODOS,
    val sections: List<HistorySection> = emptyList(),
    val empty: Boolean = false,
)

class HistoryViewModel(
    reminders: ReminderRepository,
    private val now: () -> Long = System::currentTimeMillis,
) : ViewModel() {

    private val query = MutableStateFlow("")
    private val filter = MutableStateFlow(HistoryFilter.TODOS)

    val state: StateFlow<HistoryState> = combine(reminders.observeReminders(), query, filter) { list, q, f ->
        build(list, q, f)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HistoryState())

    fun setQuery(q: String) { query.value = q }
    fun setFilter(f: HistoryFilter) { filter.value = f }

    private fun build(list: List<Reminder>, q: String, f: HistoryFilter): HistoryState {
        val today = Fmt.localDate(now())
        val monthCount = list.count { Fmt.localDate(it.dueAt).let { d -> d.year == today.year && d.month == today.month } }
        val nq = normalize(q)
        val filtered = list.filter { r ->
            val okFilter = when (f) {
                HistoryFilter.TODOS -> true
                HistoryFilter.PENDIENTES -> r.status == ReminderStatus.PENDIENTE
                HistoryFilter.COMPLETADOS -> r.status == ReminderStatus.COMPLETADO
            }
            okFilter && (nq.isEmpty() || normalize(r.title).contains(nq) || normalize(r.originalText).contains(nq))
        }
        return HistoryState(monthCount, q, f, sections(filtered, today), empty = filtered.isEmpty())
    }

    private fun sections(list: List<Reminder>, today: LocalDate): List<HistorySection> {
        val weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val weekEnd = weekStart.plusDays(6)
        fun bucket(d: LocalDate) = when {
            d == today -> 0
            !d.isBefore(weekStart) && !d.isAfter(weekEnd) -> 1
            d.isAfter(weekEnd) -> 2
            else -> 3
        }
        val labels = listOf("Hoy", "Esta semana", "Más adelante", "Anteriores")
        val grouped = list.groupBy { bucket(Fmt.localDate(it.dueAt)) }
        return (0..3).mapNotNull { b ->
            val items = grouped[b] ?: return@mapNotNull null
            val sorted = if (b == 3) items.sortedByDescending { it.dueAt } else items.sortedBy { it.dueAt }
            HistorySection(labels[b], sorted.map { it.toItem() })
        }
    }

    private fun Reminder.toItem() = HistoryItem(
        id = id,
        title = title,
        date = Fmt.cardDateTime(dueAt, now()),
        channel = when (status) {
            ReminderStatus.COMPLETADO -> "Completado"
            ReminderStatus.VENCIDO -> "Vencido"
            else -> LevelText.short(levelConfig)
        },
        reminder = this,
        done = status == ReminderStatus.COMPLETADO || status == ReminderStatus.VENCIDO,
    )

    private fun normalize(s: String) =
        Normalizer.normalize(s.lowercase(Fmt.locale), Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").trim()
}
