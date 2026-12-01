package com.avisame.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.QuestionAnswer
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.avisame.data.prefs.Settings
import com.avisame.domain.LevelText
import com.avisame.domain.Severity
import com.avisame.ui.components.AvisameSwitch
import com.avisame.ui.components.SectionLabel
import com.avisame.ui.components.SettingRow
import com.avisame.ui.components.SettingsGroup
import com.avisame.ui.components.SeverityChip
import com.avisame.ui.components.StatusPill
import com.avisame.ui.components.TimePickerDialogM3
import com.avisame.ui.theme.AvisameColors
import com.avisame.ui.theme.AvisameType
import com.avisame.ui.theme.Dimens
import java.time.LocalTime

/** System state the screen shows but does not own. */
data class SystemStatus(val exactAlarms: Boolean, val calendarPermission: Boolean)

@Composable
fun ProfileScreen(
    s: Settings,
    system: SystemStatus,
    onName: (String) -> Unit,
    onParticipant: (String) -> Unit,
    onWhatsapp: () -> Unit,
    onWhatsappDisconnect: () -> Unit,
    onCalendar: () -> Unit,
    onExactAlarms: () -> Unit,
    onLevel: (Severity) -> Unit,
    onQuietEnabled: (Boolean) -> Unit,
    onQuietStart: (Int) -> Unit,
    onQuietEnd: (Int) -> Unit,
    onAskInsistence: (Boolean) -> Unit,
    onBlind: (Boolean) -> Unit,
    onExport: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var dialog by rememberSaveable { mutableStateOf<String?>(null) }

    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Dimens.ScreenPadding, vertical = 8.dp)) {
        Row(Modifier.fillMaxWidth().clip(CircleShape).clickable { dialog = "name" }, verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(52.dp).clip(CircleShape).background(AvisameColors.Indigo), contentAlignment = Alignment.Center) {
                Text(initials(s.userName), style = AvisameType.TopBar, color = AvisameColors.White)
            }
            Spacer(Modifier.width(14.dp))
            Column {
                Text(s.userName.ifBlank { "Tu nombre" }, style = AvisameType.TopBar)
                Text("Perfil y preferencias", style = AvisameType.Secondary)
            }
        }

        Section("Conexiones")
        SettingsGroup {
            SettingRow("WhatsApp", icon = Icons.AutoMirrored.Outlined.Chat, onClick = if (s.whatsappConnected) ({ dialog = "wa" }) else onWhatsapp) {
                if (s.whatsappConnected) StatusPill("Conectado") else Chevron()
            }
            SettingRow(
                "Google Calendar", icon = Icons.Outlined.CalendarMonth,
                subtitle = if (system.calendarPermission) s.calendarName ?: "Calendario predeterminado" else null,
                onClick = onCalendar,
            ) {
                if (system.calendarPermission) StatusPill("Conectado") else StatusPill("Conectar", AvisameColors.IndigoLight, AvisameColors.IndigoDark)
            }
            SettingRow("Alarmas del sistema", icon = Icons.Outlined.Alarm, onClick = if (system.exactAlarms) null else onExactAlarms) {
                if (system.exactAlarms) StatusPill("Permitido") else StatusPill("Sin permiso", AvisameColors.DangerLight, AvisameColors.CriticaText)
            }
        }

        Section("Cómo avisar según importancia")
        SettingsGroup {
            Severity.entries.forEach { sev ->
                Row(
                    Modifier.fillMaxWidth().clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp)).clickable { onLevel(sev) }.padding(horizontal = 10.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.width(76.dp)) { SeverityChip(sev) }
                    Spacer(Modifier.width(10.dp))
                    Text(LevelText.short(s.level(sev)), style = AvisameType.Secondary.copy(color = AvisameColors.TextPrimary), modifier = Modifier.weight(1f))
                    Chevron()
                }
            }
        }

        Section("General")
        SettingsGroup {
            SettingRow("Idioma de voz", icon = Icons.Outlined.Language) { Text("Español (MX)", style = AvisameType.Secondary) }
            SettingRow("Horario silencioso", icon = Icons.Outlined.DarkMode, subtitle = if (s.quietHours.enabled) "Baja y Media esperan al final" else null) {
                AvisameSwitch(s.quietHours.enabled, onQuietEnabled)
            }
            if (s.quietHours.enabled) {
                SettingRow("Desde", icon = Icons.Outlined.Schedule, onClick = { dialog = "qstart" }) { Text(hm(s.quietHours.startMinutes), style = AvisameType.BodyMedium, color = AvisameColors.Indigo) }
                SettingRow("Hasta", icon = Icons.Outlined.Schedule, onClick = { dialog = "qend" }) { Text(hm(s.quietHours.endMinutes), style = AvisameType.BodyMedium, color = AvisameColors.Indigo) }
            }
        }

        Section("Evaluación")
        SettingsGroup {
            SettingRow("Código de participante", icon = Icons.Outlined.Badge, onClick = { dialog = "participant" }) {
                Text(s.participantId.ifBlank { "Sin código" }, style = AvisameType.Secondary)
            }
            SettingRow("Preguntar qué tal la insistencia", icon = Icons.Outlined.QuestionAnswer, subtitle = "Al terminar cada recordatorio") {
                AvisameSwitch(s.askInsistence, onAskInsistence)
            }
            SettingRow("Elegir mi nivel antes de ver el de la IA", icon = Icons.Outlined.VisibilityOff) {
                AvisameSwitch(s.blindRating, onBlind)
            }
            SettingRow("Exportar datos (CSV)", icon = Icons.Outlined.FileDownload, onClick = onExport) { Chevron() }
            SettingRow("Borrar datos de evaluación", icon = Icons.Outlined.DeleteOutline, onClick = { dialog = "clear" }) { Chevron() }
        }
        Spacer(Modifier.height(24.dp))
    }

    when (dialog) {
        "name" -> TextDialog("Tu nombre", s.userName, { onName(it); dialog = null }, { dialog = null })
        "participant" -> TextDialog("Código de participante", s.participantId, { onParticipant(it); dialog = null }, { dialog = null })
        "qstart" -> TimePickerDialogM3(LocalTime.of(s.quietHours.startMinutes / 60, s.quietHours.startMinutes % 60), { dialog = null }) { onQuietStart(it.hour * 60 + it.minute); dialog = null }
        "qend" -> TimePickerDialogM3(LocalTime.of(s.quietHours.endMinutes / 60, s.quietHours.endMinutes % 60), { dialog = null }) { onQuietEnd(it.hour * 60 + it.minute); dialog = null }
        "clear" -> AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text("¿Borrar datos de evaluación?") },
            text = { Text("Se borran los eventos y las respuestas de insistencia. Tus recordatorios se quedan.") },
            confirmButton = { TextButton({ onClear(); dialog = null }) { Text("Borrar", color = AvisameColors.Danger) } },
            dismissButton = { TextButton({ dialog = null }) { Text("Cancelar") } },
            containerColor = AvisameColors.Card,
        )
        "wa" -> AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text("WhatsApp conectado") },
            text = { Text("Recibes recordatorios en ${s.whatsappPhone ?: "tu número"}. ¿Quieres desconectarlo?") },
            confirmButton = { TextButton({ onWhatsappDisconnect(); dialog = null }) { Text("Desconectar", color = AvisameColors.Danger) } },
            dismissButton = { TextButton({ dialog = null }) { Text("Cerrar") } },
            containerColor = AvisameColors.Card,
        )
    }
}

@Composable
private fun Section(text: String) {
    Spacer(Modifier.height(18.dp))
    SectionLabel(text)
    Spacer(Modifier.height(10.dp))
}

@Composable
private fun Chevron() = Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, Modifier.size(18.dp), tint = AvisameColors.TextLabel)

@Composable
fun TextDialog(title: String, initial: String, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var v by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { OutlinedTextField(v, { v = it }, singleLine = true) },
        confirmButton = { TextButton({ onSave(v) }) { Text("Guardar") } },
        dismissButton = { TextButton(onDismiss) { Text("Cancelar") } },
        containerColor = AvisameColors.Card,
    )
}

private fun hm(min: Int) = "%02d:%02d".format(min / 60, min % 60)

fun initials(name: String): String =
    name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.take(2).joinToString("") { it.first().uppercase() }.ifEmpty { "?" }
