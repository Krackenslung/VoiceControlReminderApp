package com.avisame.ui.onboarding

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.avisame.ui.components.AvisameCard
import com.avisame.ui.components.IconBox
import com.avisame.ui.components.PrimaryButton
import com.avisame.ui.components.SectionLabel
import com.avisame.ui.components.SecondaryButton
import com.avisame.ui.theme.AvisameColors
import com.avisame.ui.theme.AvisameType
import com.avisame.ui.theme.Dimens

private fun AppPermission.icon(): ImageVector = when (this) {
    AppPermission.MICROPHONE -> Icons.Outlined.Mic
    AppPermission.NOTIFICATIONS -> Icons.Outlined.NotificationsNone
    AppPermission.EXACT_ALARMS -> Icons.Outlined.Alarm
    AppPermission.FULL_SCREEN -> Icons.Outlined.Fullscreen
    AppPermission.BATTERY -> Icons.Outlined.BatteryChargingFull
    AppPermission.CALENDAR -> Icons.Outlined.CalendarMonth
}

/** 00 · Permisos */
@Composable
fun OnboardingScreen(
    initialName: String,
    initialParticipant: String,
    onFinish: (name: String, participant: String) -> Unit,
) {
    val context = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) { tick++; onPauseOrDispose { } }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { tick++ }
    val settingsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { tick++ }

    var name by rememberSaveable { mutableStateOf(initialName) }
    var participant by rememberSaveable { mutableStateOf(initialParticipant) }

    val perms = AppPermission.entries.filter { Permissions.applies(it) }
    val status = remember(tick) { perms.associateWith { Permissions.granted(context, it) } }
    val criticalOk = perms.filter { it.critical }.all { status[it] == true }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = Dimens.ScreenPadding)) {
            Spacer(Modifier.height(16.dp))
            Text("Bienvenido a Avisame", style = AvisameType.Display)
            Spacer(Modifier.height(6.dp))
            Text("Para avisarte a tiempo necesito algunos permisos.", style = AvisameType.Body, color = AvisameColors.TextSecondary)
            Spacer(Modifier.height(16.dp))
            perms.forEach { p ->
                val ok = status[p] == true
                AvisameCard(Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconBox(p.icon(), background = if (ok) AvisameColors.GreenLight else AvisameColors.IndigoLight, tint = if (ok) AvisameColors.Green else AvisameColors.Indigo)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(p.title + if (p.optional) " (opcional)" else "", style = AvisameType.BodyStrong)
                            Spacer(Modifier.height(2.dp))
                            Text(p.description, style = AvisameType.Caption)
                        }
                        Spacer(Modifier.width(10.dp))
                        if (ok) Icon(Icons.Outlined.CheckCircle, "Listo", Modifier.size(24.dp), tint = AvisameColors.Green)
                        else SecondaryButton("Permitir", {
                            val runtime = Permissions.runtimePermissions(p)
                            if (runtime != null) launcher.launch(runtime)
                            else runCatching { settingsLauncher.launch(Permissions.settingsIntent(context, p)) }
                                .onFailure { settingsLauncher.launch(Intent(android.provider.Settings.ACTION_SETTINGS)) }
                        }, contentColor = AvisameColors.Indigo)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            SectionLabel("Tus datos")
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                name, { name = it }, label = { Text("¿Cómo te llamas?") }, singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                colors = fieldColors(), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                participant, { participant = it }, label = { Text("Código de participante (si te lo dieron)") }, singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                colors = fieldColors(), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(16.dp))
        }
        Column(Modifier.padding(horizontal = Dimens.ScreenPadding, vertical = 12.dp)) {
            if (!criticalOk) Text(
                "Falta permitir notificaciones, alarmas exactas o pantalla completa: sin eso los avisos pueden no llegar.",
                style = AvisameType.Caption, color = AvisameColors.Danger, modifier = Modifier.padding(bottom = 8.dp),
            )
            PrimaryButton("Empezar", { onFinish(name, participant) }, Modifier.fillMaxWidth(), enabled = name.isNotBlank())
        }
    }
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = AvisameColors.Indigo, unfocusedBorderColor = AvisameColors.Border,
    focusedContainerColor = AvisameColors.Card, unfocusedContainerColor = AvisameColors.Card,
)
