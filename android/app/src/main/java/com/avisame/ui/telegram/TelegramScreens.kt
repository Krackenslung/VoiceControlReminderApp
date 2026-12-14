package com.avisame.ui.telegram

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.avisame.ui.components.AiNote
import com.avisame.ui.components.IconBox
import com.avisame.ui.components.LinkText
import com.avisame.ui.components.PrimaryButton
import com.avisame.ui.components.TopBar
import com.avisame.ui.theme.AvisameColors
import com.avisame.ui.theme.AvisameType
import com.avisame.ui.theme.Dimens

/** 08 · Conectar Telegram */
@Composable
fun ConnectTelegramScreen(
    state: ConnectState,
    onBack: () -> Unit,
    onConsent: (Boolean) -> Unit,
    onOpen: () -> Unit,
    onReopen: () -> Unit,
    onCancel: () -> Unit,
) {
    val shape = RoundedCornerShape(12.dp)
    val waiting = state.phase == LinkPhase.WAITING
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = Dimens.ScreenPadding)) {
            TopBar("Conectar Telegram", onBack)
            Spacer(Modifier.height(16.dp))
            IconBox(Icons.AutoMirrored.Outlined.Send, size = 56.dp, iconSize = 28.dp, background = AvisameColors.IndigoLight, tint = AvisameColors.Indigo, radius = 16.dp)
            Spacer(Modifier.height(10.dp))
            Text("Recibe tus recordatorios importantes por Telegram", style = AvisameType.Title)
            Spacer(Modifier.height(10.dp))
            Text(
                "El bot de Avisame te escribe cuando un recordatorio es Alto o Crítico. Tú decides cuántos mensajes en cada nivel.",
                style = AvisameType.Body, color = AvisameColors.TextSecondary,
            )
            Spacer(Modifier.height(16.dp))
            Text("Cómo conectarlo", style = AvisameType.Secondary.copy(color = AvisameColors.TextPrimary))
            Spacer(Modifier.height(6.dp))
            Step(1, "Toca «Abrir Telegram».")
            Step(2, "En Telegram, pulsa «Iniciar» (Start) en el chat con el bot.")
            Step(3, "Vuelve aquí: la app detecta la conexión sola.")
            Spacer(Modifier.height(14.dp))
            Row(
                Modifier.fillMaxWidth().clip(shape).background(AvisameColors.Card).border(1.dp, AvisameColors.Border, shape)
                    .clickable(enabled = !waiting) { onConsent(!state.consent) }.padding(6.dp),
            ) {
                Checkbox(state.consent, onConsent, enabled = !waiting, colors = CheckboxDefaults.colors(checkedColor = AvisameColors.Indigo))
                Text(
                    "Acepto recibir mensajes de recordatorio de Avisame por Telegram. Puedo dejar de recibirlos cuando quiera respondiendo BAJA.",
                    style = AvisameType.Secondary.copy(color = AvisameColors.TextPrimary),
                    modifier = Modifier.padding(top = 12.dp, end = 8.dp, bottom = 8.dp),
                )
            }
            Spacer(Modifier.height(14.dp))
            if (waiting) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = AvisameColors.Indigo)
                    Spacer(Modifier.width(12.dp))
                    Text("Esperando que pulses Iniciar en Telegram…", style = AvisameType.Secondary.copy(color = AvisameColors.TextPrimary))
                }
            } else {
                AiNote("No necesitas dar tu número de teléfono: Telegram nos dice solo con quién hablar.")
            }
            state.error?.let {
                Spacer(Modifier.height(10.dp))
                Text(it, style = AvisameType.Secondary, color = AvisameColors.Danger)
            }
        }
        Column(Modifier.padding(horizontal = Dimens.ScreenPadding, vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (waiting) {
                PrimaryButton("Abrir Telegram otra vez", onReopen, Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                LinkText("Cancelar", onCancel, color = AvisameColors.TextSecondary)
            } else {
                PrimaryButton("Abrir Telegram", onOpen, Modifier.fillMaxWidth(), enabled = state.canOpen, loading = state.phase == LinkPhase.STARTING)
                Spacer(Modifier.height(8.dp))
                LinkText("Ahora no", onBack, color = AvisameColors.TextSecondary)
            }
        }
    }
}

@Composable
private fun Step(n: Int, text: String) {
    Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.Top) {
        Text("$n.", style = AvisameType.Secondary.copy(color = AvisameColors.Indigo), modifier = Modifier.width(22.dp))
        Text(text, style = AvisameType.Secondary.copy(color = AvisameColors.TextPrimary))
    }
}
