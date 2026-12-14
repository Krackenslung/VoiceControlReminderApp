package com.avisame.ui.levels

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.avisame.domain.Fmt
import com.avisame.domain.LevelConfig
import com.avisame.domain.LevelText
import com.avisame.domain.Severity
import com.avisame.ui.components.AiNote
import com.avisame.ui.components.AvisameSwitch
import com.avisame.ui.components.LinkText
import com.avisame.ui.components.OptionPill
import com.avisame.ui.components.PrimaryButton
import com.avisame.ui.components.SecondaryButton
import com.avisame.ui.components.SectionLabel
import com.avisame.ui.components.SettingRow
import com.avisame.ui.components.SettingsGroup
import com.avisame.ui.components.SeverityChip
import com.avisame.ui.components.Stepper
import com.avisame.ui.components.TopBar
import com.avisame.ui.theme.AvisameColors
import com.avisame.ui.theme.AvisameType
import com.avisame.ui.theme.Dimens

private val severityAdjective = mapOf(
    Severity.BAJA to "Bajo", Severity.MEDIA to "Medio", Severity.ALTA to "Alto", Severity.CRITICA to "Crítico",
)

@Composable
fun LevelEditScreen(
    state: LevelEditState,
    onBack: () -> Unit,
    onNotifications: (Int) -> Unit,
    onAddMinutes: (Int) -> Unit,
    onRemoveMinutes: (Int) -> Unit,
    onAlarm: (Boolean) -> Unit,
    onWhatsapp: (Boolean) -> Unit,
    onWhatsappMessages: (Int) -> Unit,
    onWhatsappInterval: (Int) -> Unit,
    onCalendar: (Boolean) -> Unit,
    onConnectWhatsapp: () -> Unit,
    onReset: () -> Unit,
    onSave: () -> Unit,
) {
    val c = state.config
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = Dimens.ScreenPadding)) {
            TopBar("Nivel", onBack) { SeverityChip(state.severity) }
            Text(
                "Elige cómo te aviso cuando un recordatorio es ${severityAdjective[state.severity]}. Solo aplica a los recordatorios nuevos.",
                style = AvisameType.Secondary,
            )

            Label("Notificaciones")
            SettingsGroup {
                SettingRow("Cantidad", icon = Icons.Outlined.NotificationsNone) { Stepper(c.notifications, onNotifications, 0, LevelEditViewModel.MAX_NOTIFICATIONS) }
                if (c.notifications > 0 || c.minutesBefore.size < LevelEditViewModel.MAX_NOTIFICATIONS) {
                    var menu by remember { mutableStateOf(false) }
                    FlowRow(
                        Modifier.fillMaxWidth().padding(start = 58.dp, end = 10.dp, bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        c.minutesBefore.sortedDescending().forEach { m ->
                            OptionPill(Fmt.minutesBeforeLabel(m) + "  ×", true, { onRemoveMinutes(m) })
                        }
                        if (c.minutesBefore.size < LevelEditViewModel.MAX_NOTIFICATIONS) {
                            Box {
                                OptionPill("+", false, { menu = true })
                                DropdownMenu(menu, { menu = false }, containerColor = AvisameColors.Card) {
                                    LevelConfig.MINUTE_OPTIONS.filter { it !in c.minutesBefore }.forEach { m ->
                                        DropdownMenuItem({ Text(Fmt.minutesBeforeLabel(m)) }, { onAddMinutes(m); menu = false })
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Label("Alarma")
            SettingsGroup {
                SettingRow("Alarma", icon = Icons.Outlined.Alarm, subtitle = "Suena con el cel bloqueado") { AvisameSwitch(c.alarm, onAlarm) }
            }

            Label("Telegram")
            SettingsGroup {
                SettingRow(
                    "Mandar Telegram", icon = Icons.AutoMirrored.Outlined.Chat,
                    subtitle = if (!state.whatsappConnected) "Primero conecta tu número" else null,
                ) { AvisameSwitch(c.whatsapp && state.whatsappConnected, onWhatsapp, enabled = state.whatsappConnected) }
                if (!state.whatsappConnected) {
                    LinkText("Conectar Telegram", onConnectWhatsapp, modifier = Modifier.padding(start = 54.dp, bottom = 8.dp))
                }
                if (c.whatsapp && state.whatsappConnected) {
                    SettingRow("Mensajes") { Stepper(c.whatsappMessages, onWhatsappMessages, 1, 5) }
                    if (c.whatsappMessages > 1) {
                        SettingRow("Cada") { IntervalSelector(c.whatsappIntervalMin, onWhatsappInterval) }
                    }
                }
            }

            Label("Calendario")
            SettingsGroup {
                SettingRow("Agregar a Google Calendar", icon = Icons.Outlined.CalendarMonth) { AvisameSwitch(c.calendar, onCalendar) }
            }
            Spacer(Modifier.height(12.dp))
            AiNote(LevelText.preview(c.copy(whatsapp = c.whatsapp && state.whatsappConnected)))
            Spacer(Modifier.height(16.dp))
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = Dimens.ScreenPadding, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SecondaryButton("Restablecer", onReset, Modifier.weight(1f))
            PrimaryButton("Guardar", onSave, Modifier.weight(1f))
        }
    }
}

@Composable
private fun Label(text: String) {
    Spacer(Modifier.height(14.dp))
    SectionLabel(text)
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun IntervalSelector(value: Int, onChange: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        Text(
            "$value min  ▾",
            style = AvisameType.BodyMedium,
            modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(AvisameColors.IconBox).clickable { open = true }.padding(horizontal = 10.dp, vertical = 6.dp),
        )
        DropdownMenu(open, { open = false }, containerColor = AvisameColors.Card) {
            LevelConfig.INTERVAL_OPTIONS.forEach { m -> DropdownMenuItem({ Text("$m min") }, { onChange(m); open = false }) }
        }
    }
}
