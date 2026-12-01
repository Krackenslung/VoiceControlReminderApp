package com.avisame.ui.history

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.avisame.domain.Fmt
import com.avisame.ui.components.FilterPill
import com.avisame.ui.components.ReminderCard
import com.avisame.ui.components.SectionLabel
import com.avisame.ui.theme.AvisameColors
import com.avisame.ui.theme.AvisameType
import com.avisame.ui.theme.Dimens

@Composable
fun HistoryScreen(
    state: HistoryState,
    onQuery: (String) -> Unit,
    onFilter: (HistoryFilter) -> Unit,
    onOpen: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = Dimens.ScreenPadding, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text("Historial", style = AvisameType.Display)
            Spacer(Modifier.height(2.dp))
            Text(Fmt.plural(state.monthCount, "recordatorio este mes", "recordatorios este mes"), style = AvisameType.Body, color = AvisameColors.TextSecondary)
        }
        item {
            val shape = RoundedCornerShape(12.dp)
            Row(
                Modifier.fillMaxWidth().height(44.dp).clip(shape).background(AvisameColors.Card).border(1.dp, AvisameColors.Border, shape).padding(horizontal = 15.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.Search, null, Modifier.size(18.dp), tint = AvisameColors.TextLabel)
                Spacer(Modifier.width(10.dp))
                Box(Modifier.weight(1f)) {
                    if (state.query.isEmpty()) Text("Buscar recordatorios", style = AvisameType.Body, color = AvisameColors.TextLabel)
                    BasicTextField(state.query, onQuery, singleLine = true, textStyle = AvisameType.Body, cursorBrush = SolidColor(AvisameColors.Indigo), modifier = Modifier.fillMaxWidth())
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HistoryFilter.entries.forEach { FilterPill(it.label, it == state.filter, { onFilter(it) }) }
            }
        }
        if (state.empty) {
            item {
                Text(
                    if (state.query.isNotBlank()) "No encontré recordatorios con “${state.query}”." else "Aún no tienes recordatorios aquí.",
                    style = AvisameType.Secondary, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 32.dp),
                )
            }
        }
        state.sections.forEach { section ->
            item(key = "label-${section.label}") { SectionLabel(section.label) }
            items(section.items, key = { it.id }) { item ->
                ReminderCard(item.title, item.date, item.channel, item.reminder.severity, item.done, onClick = { onOpen(item.id) })
            }
        }
        item { Spacer(Modifier.height(8.dp)) }
    }
}
