package com.avisame.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.avisame.domain.Fmt
import com.avisame.ui.theme.AvisameColors
import com.avisame.ui.theme.AvisameType
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

/** Date + time fields that open Material 3 pickers. Values are LocalDate/LocalTime in the device zone. */
@Composable
fun DateTimeFields(
    date: LocalDate?,
    time: LocalTime?,
    onDate: (LocalDate) -> Unit,
    onTime: (LocalTime) -> Unit,
    modifier: Modifier = Modifier,
    highlightDate: Boolean = false,
    highlightTime: Boolean = false,
) {
    var showDate by remember { mutableStateOf(false) }
    var showTime by remember { mutableStateOf(false) }
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        PickerField(
            label = "Fecha",
            value = date?.let { "${it.dayOfMonth} ${it.month.getDisplayName(java.time.format.TextStyle.SHORT, Fmt.locale).trimEnd('.')} ${it.year}" } ?: "Elegir",
            icon = Icons.Outlined.CalendarMonth,
            highlight = highlightDate,
            onClick = { showDate = true },
            modifier = Modifier.weight(1f),
        )
        PickerField(
            label = "Hora",
            value = time?.let { Fmt.time(it.atDate(LocalDate.now()).atZone(Fmt.zone)) } ?: "Elegir",
            icon = Icons.Outlined.Schedule,
            highlight = highlightTime,
            onClick = { showTime = true },
            modifier = Modifier.weight(1f),
        )
    }
    if (showDate) DatePickerDialogM3(date ?: LocalDate.now(Fmt.zone), onDismiss = { showDate = false }) { onDate(it); showDate = false }
    if (showTime) TimePickerDialogM3(time ?: LocalTime.of(9, 0), onDismiss = { showTime = false }) { onTime(it); showTime = false }
}

@Composable
private fun PickerField(label: String, value: String, icon: ImageVector, highlight: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val shape = RoundedCornerShape(12.dp)
    Column(modifier) {
        Text(label, style = AvisameType.Caption, color = if (highlight) AvisameColors.Indigo else AvisameColors.TextSecondary)
        Spacer(Modifier.height(4.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .height(46.dp)
                .clip(shape)
                .background(AvisameColors.Card)
                .border(if (highlight) 2.dp else 1.dp, if (highlight) AvisameColors.Indigo else AvisameColors.Border, shape)
                .clickable(onClick = onClick)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, null, Modifier.size(18.dp), tint = AvisameColors.TextSecondary)
            Spacer(Modifier.width(8.dp))
            Text(value, style = AvisameType.Body)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DatePickerDialogM3(initial: LocalDate, onDismiss: () -> Unit, onPick: (LocalDate) -> Unit) {
    // DatePicker works with UTC midnight millis.
    val state = rememberDatePickerState(initialSelectedDateMillis = initial.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                state.selectedDateMillis?.let { onPick(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) } ?: onDismiss()
            }) { Text("Aceptar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    ) { DatePicker(state) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimePickerDialogM3(initial: LocalTime, onDismiss: () -> Unit, onPick: (LocalTime) -> Unit) {
    val state = rememberTimePickerState(initial.hour, initial.minute, is24Hour = false)
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = { onPick(LocalTime.of(state.hour, state.minute)) }) { Text("Aceptar") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
        text = { TimePicker(state) },
    )
}
