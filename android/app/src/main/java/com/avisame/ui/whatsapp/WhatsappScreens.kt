package com.avisame.ui.whatsapp

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.avisame.ui.components.AiNote
import com.avisame.ui.components.IconBox
import com.avisame.ui.components.LinkText
import com.avisame.ui.components.PrimaryButton
import com.avisame.ui.components.TopBar
import com.avisame.ui.theme.AvisameColors
import com.avisame.ui.theme.AvisameType
import com.avisame.ui.theme.Dimens

/** 08 · Conectar WhatsApp */
@Composable
fun ConnectWhatsappScreen(
    state: ConnectState,
    onBack: () -> Unit,
    onCountry: (String) -> Unit,
    onNumber: (String) -> Unit,
    onConsent: (Boolean) -> Unit,
    onSend: () -> Unit,
) {
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = Dimens.ScreenPadding)) {
            TopBar("Conectar WhatsApp", onBack)
            Spacer(Modifier.height(16.dp))
            IconBox(Icons.AutoMirrored.Outlined.Chat, size = 56.dp, iconSize = 28.dp, background = AvisameColors.GreenLight, tint = AvisameColors.Green, radius = 16.dp)
            Spacer(Modifier.height(10.dp))
            Text("Recibe tus recordatorios importantes por WhatsApp", style = AvisameType.Title)
            Spacer(Modifier.height(10.dp))
            Text(
                "Te escribimos desde el número oficial de Avisame cuando un recordatorio es Alto o Crítico. Tú decides cuántos mensajes en cada nivel.",
                style = AvisameType.Body, color = AvisameColors.TextSecondary,
            )
            Spacer(Modifier.height(16.dp))
            Text("Número de WhatsApp", style = AvisameType.Secondary.copy(color = AvisameColors.TextPrimary))
            Spacer(Modifier.height(6.dp))
            val shape = RoundedCornerShape(12.dp)
            Row(
                Modifier.fillMaxWidth().height(47.dp).clip(shape).background(AvisameColors.Card).border(1.dp, AvisameColors.Border, shape).padding(horizontal = 15.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("🇲🇽 +", style = AvisameType.Body)
                BasicTextField(
                    state.countryCode, onCountry, singleLine = true, textStyle = AvisameType.Body,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    cursorBrush = SolidColor(AvisameColors.Indigo), modifier = Modifier.width(30.dp),
                )
                Box(Modifier.width(1.dp).height(20.dp).background(AvisameColors.Border))
                Spacer(Modifier.width(10.dp))
                Box(Modifier.weight(1f)) {
                    if (state.number.isEmpty()) Text("664 123 4567", style = AvisameType.Body, color = AvisameColors.TextLabel)
                    BasicTextField(
                        state.number, onNumber, singleLine = true, textStyle = AvisameType.Body,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        cursorBrush = SolidColor(AvisameColors.Indigo), modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Text("Usa el número donde tienes WhatsApp.", style = AvisameType.Caption)
            Spacer(Modifier.height(14.dp))
            Row(
                Modifier.fillMaxWidth().clip(shape).background(AvisameColors.Card).border(1.dp, AvisameColors.Border, shape).clickable { onConsent(!state.consent) }.padding(6.dp),
            ) {
                Checkbox(state.consent, onConsent, colors = CheckboxDefaults.colors(checkedColor = AvisameColors.Indigo))
                Text(
                    "Acepto recibir mensajes de recordatorio de Avisame por WhatsApp. Puedo dejar de recibirlos cuando quiera respondiendo BAJA.",
                    style = AvisameType.Secondary.copy(color = AvisameColors.TextPrimary),
                    modifier = Modifier.padding(top = 12.dp, end = 8.dp, bottom = 8.dp),
                )
            }
            Spacer(Modifier.height(14.dp))
            AiNote("Te mandaremos un código de 6 dígitos por WhatsApp para confirmar que el número es tuyo.")
            state.error?.let {
                Spacer(Modifier.height(10.dp))
                Text(it, style = AvisameType.Secondary, color = AvisameColors.Danger)
            }
        }
        Column(Modifier.padding(horizontal = Dimens.ScreenPadding, vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            PrimaryButton("Enviar código", onSend, Modifier.fillMaxWidth(), enabled = state.canSend, loading = state.sending)
            Spacer(Modifier.height(8.dp))
            LinkText("Ahora no", onBack, color = AvisameColors.TextSecondary)
        }
    }
}

/** 09 · Verificar número */
@Composable
fun VerifyNumberScreen(
    state: VerifyState,
    onBack: () -> Unit,
    onCode: (String) -> Unit,
    onResend: () -> Unit,
    onVerify: () -> Unit,
) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
        Column(Modifier.weight(1f).padding(horizontal = Dimens.ScreenPadding)) {
            TopBar("Verificar número", onBack)
            Spacer(Modifier.height(24.dp))
            Text("Escribe el código", style = AvisameType.Title)
            Spacer(Modifier.height(10.dp))
            Text("Te lo mandamos por WhatsApp al ${prettyPhone(state.phone)}.", style = AvisameType.Body, color = AvisameColors.TextSecondary)
            Spacer(Modifier.height(20.dp))
            BasicTextField(
                value = state.code,
                onValueChange = onCode,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
                decorationBox = {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        repeat(6) { i ->
                            val ch = state.code.getOrNull(i)?.toString() ?: ""
                            val active = i == state.code.length
                            val shape = RoundedCornerShape(12.dp)
                            Box(
                                Modifier.size(46.dp, 56.dp).clip(shape).background(AvisameColors.Card)
                                    .border(if (active) 2.dp else 1.dp, if (active) AvisameColors.Indigo else AvisameColors.Border, shape),
                                contentAlignment = Alignment.Center,
                            ) { Text(ch, style = AvisameType.Title, textAlign = TextAlign.Center) }
                        }
                    }
                },
            )
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                Text("¿No te llegó? ", style = AvisameType.Secondary)
                if (state.secondsLeft > 0) Text("Reenviar en 0:%02d".format(state.secondsLeft), style = AvisameType.Secondary.copy(color = AvisameColors.TextPrimary))
                else LinkText("Reenviar código", onResend)
            }
            state.error?.let {
                Spacer(Modifier.height(12.dp))
                Text(it, style = AvisameType.Secondary, color = AvisameColors.Danger, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            }
        }
        Column(Modifier.padding(horizontal = Dimens.ScreenPadding, vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            PrimaryButton("Verificar", onVerify, Modifier.fillMaxWidth(), enabled = state.canVerify, loading = state.verifying)
            Spacer(Modifier.height(8.dp))
            LinkText("Cambiar número", onBack, color = AvisameColors.TextSecondary)
        }
    }
}
