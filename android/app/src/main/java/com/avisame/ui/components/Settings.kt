package com.avisame.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.avisame.ui.theme.AvisameColors
import com.avisame.ui.theme.AvisameTheme
import com.avisame.ui.theme.AvisameType

/** Icon in a 36 dp box + title + subtitle + trailing control. */
@Composable
fun SettingRow(
    title: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    subtitle: String? = null,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
    trailing: @Composable () -> Unit = {},
) {
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(12.dp))
            .then(if (onClick != null) Modifier.clickable(enabled = enabled, onClick = onClick) else Modifier)
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .alpha(if (enabled) 1f else 0.5f),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            IconBox(icon)
            Spacer(Modifier.width(12.dp))
        } else {
            Spacer(Modifier.width(48.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = AvisameType.BodyMedium)
            if (subtitle != null) Text(subtitle, style = AvisameType.Caption, modifier = Modifier.padding(top = 2.dp))
        }
        Spacer(Modifier.width(12.dp))
        trailing()
    }
}

/** Card that groups setting rows with 5 dp inner padding. */
@Composable
fun SettingsGroup(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    AvisameCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(5.dp)) { content() }
    }
}

/** Indigo switch, 44 × 26. */
@Composable
fun AvisameSwitch(checked: Boolean, onCheckedChange: ((Boolean) -> Unit)?, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        enabled = enabled,
        modifier = modifier,
        colors = SwitchDefaults.colors(
            checkedThumbColor = AvisameColors.White,
            checkedTrackColor = AvisameColors.Indigo,
            checkedBorderColor = AvisameColors.Indigo,
            uncheckedThumbColor = AvisameColors.White,
            uncheckedTrackColor = AvisameColors.Border,
            uncheckedBorderColor = AvisameColors.Border,
        ),
        thumbContent = null,
    )
}

/** − n + stepper, 90 × 32. */
@Composable
fun Stepper(value: Int, onChange: (Int) -> Unit, min: Int, max: Int, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Row(
        modifier
            .clip(RoundedCornerShape(10.dp))
            .background(AvisameColors.IconBox)
            .padding(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StepperButton("−", enabled && value > min) { onChange(value - 1) }
        Text(value.toString(), style = AvisameType.BodyStrong, textAlign = TextAlign.Center, modifier = Modifier.width(26.dp))
        StepperButton("+", enabled && value < max) { onChange(value + 1) }
    }
}

@Composable
private fun StepperButton(symbol: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .size(28.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(AvisameColors.Card)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(symbol, style = AvisameType.Section, color = if (enabled) AvisameColors.TextPrimary else AvisameColors.TextLabel)
    }
}

/** Small selectable pill used for "30 min antes", "A la hora". */
@Composable
fun OptionPill(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) AvisameColors.IndigoLight else AvisameColors.Card)
            .border(1.dp, if (selected) AvisameColors.Indigo else AvisameColors.Border, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
    ) {
        Text(text, style = AvisameType.Caption, color = if (selected) AvisameColors.IndigoDark else AvisameColors.TextPrimary)
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF7F7FB, widthDp = 360)
@Composable
private fun SettingsPreview() = AvisameTheme {
    var on by remember { mutableStateOf(true) }
    var n by remember { mutableIntStateOf(2) }
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionLabel("Conexiones")
        SettingsGroup {
            SettingRow("WhatsApp", icon = Icons.AutoMirrored.Outlined.Chat) { StatusPill("Conectado") }
            SettingRow("Alarma", icon = Icons.Outlined.Alarm, subtitle = "Suena con el cel bloqueado") { AvisameSwitch(on, { on = it }) }
            SettingRow("Horario silencioso", icon = Icons.Outlined.DarkMode) { Stepper(n, { n = it }, 0, 5) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OptionPill("30 min antes", true, {}); OptionPill("A la hora", true, {}); OptionPill("+", false, {})
        }
    }
}
