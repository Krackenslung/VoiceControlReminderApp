package com.avisame.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.avisame.domain.Severity
import com.avisame.ui.theme.AvisameColors
import com.avisame.ui.theme.AvisameTheme
import com.avisame.ui.theme.AvisameType

/** 328 × 101 dp reminder card (04 · Historial). Dimmed when completed. */
@Composable
fun ReminderCard(
    titulo: String,
    fecha: String,
    canal: String,
    severidad: Severity,
    completado: Boolean,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    AvisameCard(modifier = modifier.fillMaxWidth().heightIn(min = 101.dp), onClick = onClick) {
        Column(
            Modifier
                .padding(horizontal = 17.dp, vertical = 15.dp)
                .alpha(if (completado) 0.5f else 1f),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    titulo,
                    style = AvisameType.BodyStrong.copy(fontSize = AvisameType.BodyStrong.fontSize * 1.07f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                SeverityChip(severidad)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Schedule, null, Modifier.size(14.dp), tint = AvisameColors.TextSecondary)
                Spacer(Modifier.width(6.dp))
                Text(fecha, style = AvisameType.Secondary)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.NotificationsNone, null, Modifier.size(14.dp), tint = AvisameColors.Indigo)
                Spacer(Modifier.width(6.dp))
                Text(canal, style = AvisameType.Secondary, color = AvisameColors.Indigo)
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF7F7FB, widthDp = 360)
@Composable
private fun ReminderCardPreview() = AvisameTheme {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ReminderCard("Junta con el equipo", "Hoy · 4:00 PM", "2 notificaciones", Severity.MEDIA, false)
        ReminderCard("Pagar la renta", "Vie 20 nov · 9:00 AM", "Alarma + Telegram", Severity.CRITICA, false)
        ReminderCard("Entregar proyecto de ética", "Mié 18 nov · 11:59 PM", "Completado", Severity.ALTA, true)
    }
}
