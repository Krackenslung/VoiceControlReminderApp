package com.avisame.ui.confirm

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import com.avisame.domain.Channel
import com.avisame.domain.Fmt
import com.avisame.domain.LevelConfig
import com.avisame.domain.LevelText
import com.avisame.domain.Severity
import com.avisame.ui.components.AvisameCard
import com.avisame.ui.components.DateTimeFields
import com.avisame.ui.components.IconBox
import com.avisame.ui.components.PrimaryButton
import com.avisame.ui.components.SeverityChip
import com.avisame.ui.theme.AvisameColors
import com.avisame.ui.theme.AvisameType
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

data class ChannelStyle(val icon: ImageVector, val background: Color, val tint: Color)

fun Channel.style(): ChannelStyle = when (this) {
    Channel.ALARM -> ChannelStyle(Icons.Outlined.Alarm, AvisameColors.DangerLight, AvisameColors.Danger)
    Channel.WHATSAPP -> ChannelStyle(Icons.AutoMirrored.Outlined.Chat, AvisameColors.GreenLight, AvisameColors.Green)
    Channel.CALENDAR -> ChannelStyle(Icons.Outlined.CalendarMonth, AvisameColors.IndigoLight, AvisameColors.Indigo)
    Channel.NOTIFICATION -> ChannelStyle(Icons.Outlined.NotificationsNone, AvisameColors.MediaBg, AvisameColors.MediaText)
}

/** "Cómo te voy a avisar" card. [trailing] lets 10 · Detalle show a state instead of the check. */
@Composable
fun ChannelList(
    lines: List<LevelText.ChannelLine>,
    modifier: Modifier = Modifier,
    trailing: @Composable (LevelText.ChannelLine) -> Unit = { line ->
        // A check means "this will reach you". Show an info icon when the channel is configured but inactive.
        if (line.active) Icon(Icons.Outlined.Check, "Activo", Modifier.size(18.dp), tint = AvisameColors.Green)
        else Icon(Icons.Outlined.Info, "No activo", Modifier.size(18.dp), tint = AvisameColors.TextSecondary)
    },
) {
    AvisameCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(7.dp)) {
            if (lines.isEmpty()) {
                Text("Este nivel no tiene avisos configurados.", style = AvisameType.Secondary, modifier = Modifier.padding(12.dp))
            }
            lines.forEach { line ->
                val st = line.channel.style()
                Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconBox(st.icon, size = 40.dp, iconSize = 20.dp, background = st.background, tint = st.tint, radius = 12.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(line.title, style = AvisameType.BodyStrong)
                        Spacer(Modifier.height(2.dp))
                        Text(line.detail, style = AvisameType.Caption)
                    }
                    Spacer(Modifier.width(12.dp))
                    trailing(line)
                }
            }
        }
    }
}

/** 07 · Cambiar importancia. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChangeImportanceSheet(
    aiSeverity: Severity?,
    current: Severity,
    levels: Map<Severity, LevelConfig>,
    onApply: (Severity) -> Unit,
    onDismiss: () -> Unit,
) {
    var selected by rememberSaveable { mutableStateOf(current) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = AvisameColors.Card) {
        Column(Modifier.padding(horizontal = 16.dp).navigationBarsPadding().verticalScroll(rememberScrollState())) {
            Text("Cambiar importancia", style = AvisameType.TopBar)
            Spacer(Modifier.height(4.dp))
            Text(
                if (aiSeverity != null) "La IA sugirió ${aiSeverity.label}. Elige otro nivel si no estás de acuerdo."
                else "Elige qué tan importante es este recordatorio.",
                style = AvisameType.Secondary,
            )
            Spacer(Modifier.height(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Severity.entries.forEach { s ->
                    val isSel = s == selected
                    val shape = RoundedCornerShape(14.dp)
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .background(if (isSel) AvisameColors.IndigoLight else AvisameColors.Card)
                            .border(if (isSel) 2.dp else 1.dp, if (isSel) AvisameColors.Indigo else AvisameColors.Border, shape)
                            .clickable { selected = s }
                            .padding(horizontal = 15.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            SeverityChip(s)
                            Spacer(Modifier.height(6.dp))
                            Text(LevelText.long(levels[s] ?: LevelConfig.default(s)), style = AvisameType.Secondary)
                        }
                        RadioButton(isSel, onClick = { selected = s }, colors = RadioButtonDefaults.colors(selectedColor = AvisameColors.Indigo))
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Text("Cambia la forma de avisar de cada nivel en Perfil › Cómo avisar según importancia.", style = AvisameType.Caption)
            Spacer(Modifier.height(12.dp))
            PrimaryButton("Aplicar", { onApply(selected) }, Modifier.fillMaxWidth())
            Spacer(Modifier.height(16.dp))
        }
    }
}

/** Edit title, date and time (used by 03 and 10). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditReminderSheet(
    title: String,
    dueAt: Long?,
    onSave: (title: String, dueAt: Long) -> Unit,
    onDismiss: () -> Unit,
    heading: String = "Editar recordatorio",
    highlightDate: Boolean = false,
    highlightTime: Boolean = false,
    showTitle: Boolean = true,
) {
    var t by rememberSaveable { mutableStateOf(title) }
    val initial = dueAt?.let { Instant.ofEpochMilli(it).atZone(Fmt.zone) }
    var date by remember { mutableStateOf(initial?.toLocalDate() ?: (if (highlightDate) null else LocalDate.now(Fmt.zone))) }
    var time by remember { mutableStateOf(initial?.toLocalTime()?.withSecond(0)?.withNano(0) ?: (if (highlightTime) null else LocalTime.of(9, 0))) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = AvisameColors.Card) {
        Column(Modifier.padding(horizontal = 16.dp).navigationBarsPadding()) {
            Text(heading, style = AvisameType.TopBar)
            Spacer(Modifier.height(16.dp))
            if (showTitle) {
                OutlinedTextField(
                    value = t, onValueChange = { t = it }, label = { Text("Título") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = AvisameColors.Indigo, unfocusedBorderColor = AvisameColors.Border),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(12.dp))
            }
            DateTimeFields(date, time, { date = it }, { time = it }, highlightDate = highlightDate && date == null, highlightTime = highlightTime && time == null)
            val millis = date?.let { d -> time?.let { tm -> d.atTime(tm).atZone(Fmt.zone).toInstant().toEpochMilli() } }
            val past = millis != null && millis <= System.currentTimeMillis()
            if (past) Text(PAST_DATE_ERROR, style = AvisameType.Caption, color = AvisameColors.Danger, modifier = Modifier.padding(top = 6.dp))
            Spacer(Modifier.height(20.dp))
            PrimaryButton(
                "Guardar",
                onClick = { if (millis != null && !past) onSave(t.trim(), millis) },
                enabled = t.isNotBlank() && millis != null && !past,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(16.dp))
        }
    }
}

/** "Me falta la fecha | la hora | la fecha y la hora" */
fun missingTitle(missing: List<String>): String {
    val d = "date" in missing; val t = "time" in missing
    return when {
        d && t -> "Me falta la fecha y la hora"
        d -> "Me falta la fecha"
        else -> "Me falta la hora"
    }
}

/** Four severity chips to pick one (blind pre-rating and manual form). */
@Composable
fun SeverityPicker(selected: Severity?, onSelect: (Severity) -> Unit, modifier: Modifier = Modifier) {
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Severity.entries.forEach { s ->
            val sel = s == selected
            Box(
                Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .border(if (sel) 2.dp else 1.dp, if (sel) AvisameColors.Indigo else AvisameColors.Border, RoundedCornerShape(14.dp))
                    .clickable { onSelect(s) }
                    .padding(6.dp),
            ) { SeverityChip(s) }
        }
    }
}
