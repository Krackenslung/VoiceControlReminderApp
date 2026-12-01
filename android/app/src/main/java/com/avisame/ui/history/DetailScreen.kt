package com.avisame.ui.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.avisame.domain.Fmt
import com.avisame.domain.LevelText
import com.avisame.domain.ReminderStatus
import com.avisame.domain.Severity
import com.avisame.ui.components.AiNote
import com.avisame.ui.components.AvisameCard
import com.avisame.ui.components.IconBox
import com.avisame.ui.components.LinkText
import com.avisame.ui.components.PrimaryButton
import com.avisame.ui.components.SecondaryButton
import com.avisame.ui.components.SeverityChip
import com.avisame.ui.components.StatusPill
import com.avisame.ui.components.TopBar
import com.avisame.ui.confirm.ChangeImportanceSheet
import com.avisame.ui.confirm.ChannelList
import com.avisame.ui.confirm.EditReminderSheet
import com.avisame.ui.theme.AvisameColors
import com.avisame.ui.theme.AvisameType
import com.avisame.ui.theme.Dimens

@Composable
fun DetailScreen(
    state: DetailState,
    onBack: () -> Unit,
    onComplete: () -> Unit,
    onOpen: (DetailSheet) -> Unit,
    onClose: () -> Unit,
    onEdit: (String, Long) -> Unit,
    onSeverity: (Severity) -> Unit,
    onDelete: () -> Unit,
) {
    val r = state.reminder
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = Dimens.ScreenPadding)) {
            TopBar("Recordatorio", onBack)
            Spacer(Modifier.height(8.dp))
            if (r == null) {
                Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
                    if (state.loading) CircularProgressIndicator(color = AvisameColors.Indigo) else Text("Este recordatorio ya no existe.", style = AvisameType.Secondary)
                }
                return@Column
            }
            val active = r.status == ReminderStatus.PENDIENTE
            AvisameCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(19.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(r.title, style = AvisameType.Title, modifier = Modifier.weight(1f))
                        when (r.status) {
                            ReminderStatus.COMPLETADO -> StatusPill("Hecho")
                            ReminderStatus.VENCIDO -> StatusPill("Vencido", AvisameColors.DangerLight, AvisameColors.CriticaText)
                            else -> Unit
                        }
                    }
                    if (r.originalText.isNotBlank()) {
                        Spacer(Modifier.height(12.dp))
                        Text("“${r.originalText}”", style = AvisameType.Secondary)
                    }
                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider(color = AvisameColors.Border)
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBox(Icons.Outlined.CalendarMonth)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("Fecha y hora", style = AvisameType.Caption)
                            Spacer(Modifier.height(4.dp))
                            Text(Fmt.longDateTime(r.dueAt), style = AvisameType.BodyStrong)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBox(Icons.Outlined.Flag)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Importancia", style = AvisameType.Caption)
                            Spacer(Modifier.height(4.dp))
                            SeverityChip(r.severity)
                        }
                        if (active) LinkText("Cambiar", { onOpen(DetailSheet.CHANGE_IMPORTANCE) })
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Text("Avisos", style = AvisameType.Section)
            Spacer(Modifier.height(12.dp))
            ChannelList(state.channels.map { LevelText.ChannelLine(it.channel, it.title, it.detail) }) { line ->
                val st = state.channels.first { it.channel == line.channel }.state
                when (st) {
                    "Programado" -> StatusPill(st, AvisameColors.IndigoLight, AvisameColors.IndigoDark)
                    "Enviado" -> StatusPill(st)
                    else -> StatusPill(st, AvisameColors.IconBox, AvisameColors.TextSecondary)
                }
            }
            if (r.aiExplanation.isNotBlank()) {
                Spacer(Modifier.height(12.dp))
                AiNote(r.aiExplanation)
            }
            Spacer(Modifier.height(16.dp))
            LinkText("Eliminar recordatorio", { onOpen(DetailSheet.DELETE) }, color = AvisameColors.Danger, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(16.dp))
        }
        if (r != null && r.status == ReminderStatus.PENDIENTE) {
            Row(Modifier.fillMaxWidth().padding(horizontal = Dimens.ScreenPadding, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SecondaryButton("Editar", { onOpen(DetailSheet.EDIT) }, Modifier.weight(1f))
                PrimaryButton("Marcar como hecho", onComplete, Modifier.weight(1.4f))
            }
        }
    }

    if (r != null) when (state.sheet) {
        DetailSheet.EDIT -> EditReminderSheet(r.title, r.dueAt, onEdit, onClose)
        DetailSheet.CHANGE_IMPORTANCE -> ChangeImportanceSheet(r.aiSeverity, r.severity, state.levels, onSeverity, onClose)
        DetailSheet.DELETE -> AlertDialog(
            onDismissRequest = onClose,
            title = { Text("¿Eliminar recordatorio?") },
            text = { Text("Se cancelan sus avisos y el evento del calendario.") },
            confirmButton = { TextButton(onClick = onDelete) { Text("Eliminar", color = AvisameColors.Danger) } },
            dismissButton = { TextButton(onClick = onClose) { Text("Cancelar") } },
            containerColor = AvisameColors.Card,
        )
        null -> Unit
    }
}
