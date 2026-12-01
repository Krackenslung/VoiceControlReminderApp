package com.avisame.ui.confirm

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.avisame.domain.Fmt
import com.avisame.domain.LevelConfig
import com.avisame.domain.LevelText
import com.avisame.domain.Severity
import com.avisame.ui.components.AiBadge
import com.avisame.ui.components.AiNote
import com.avisame.ui.components.AvisameCard
import com.avisame.ui.components.DateTimeFields
import com.avisame.ui.components.IconBox
import com.avisame.ui.components.LinkText
import com.avisame.ui.components.PrimaryButton
import com.avisame.ui.components.SecondaryButton
import com.avisame.ui.components.SeverityChip
import com.avisame.ui.components.TopBar
import com.avisame.ui.theme.AvisameColors
import com.avisame.ui.theme.AvisameTheme
import com.avisame.ui.theme.AvisameType
import com.avisame.ui.theme.Dimens
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

const val PAST_DATE_ERROR = "Esa fecha ya pasó"
const val MISSING_ERROR = "Falta la fecha o la hora"
const val AI_ERROR_MESSAGE = "No pude entender tu recordatorio. Revisa tu conexión o escríbelo tú."

@Composable
fun ConfirmScreen(
    state: ConfirmState,
    canSave: Boolean,
    onBack: () -> Unit,
    onPreRate: (Severity) -> Unit,
    onOpenSheet: (ConfirmSheet) -> Unit,
    onCloseSheet: () -> Unit,
    onApplySeverity: (Severity) -> Unit,
    onApplyEdit: (String, Long) -> Unit,
    onTitle: (String) -> Unit,
    onDueAt: (Long) -> Unit,
    onManualSeverity: (Severity) -> Unit,
    onSave: () -> Unit,
) {
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = Dimens.ScreenPadding),
        ) {
            TopBar("Nuevo recordatorio", onBack)
            Spacer(Modifier.height(8.dp))
            when {
                state.loading -> Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = AvisameColors.Indigo)
                }
                state.manual -> ManualForm(state, onTitle, onDueAt, onManualSeverity)
                else -> AiContent(state, onPreRate, onOpenSheet)
            }
            Spacer(Modifier.height(16.dp))
        }
        if (!state.loading) {
            Row(Modifier.fillMaxWidth().padding(horizontal = Dimens.ScreenPadding, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (!state.manual) SecondaryButton("Editar", { onOpenSheet(ConfirmSheet.EDIT) }, Modifier.weight(1f))
                PrimaryButton("Guardar", onSave, Modifier.weight(1f), enabled = canSave, loading = state.saving)
            }
        }
    }

    when (state.sheet) {
        ConfirmSheet.CHANGE_IMPORTANCE -> ChangeImportanceSheet(state.aiSeverity, state.severity ?: Severity.MEDIA, state.levels, onApplySeverity, onCloseSheet)
        ConfirmSheet.EDIT -> EditReminderSheet(state.title, state.dueAt, onApplyEdit, onCloseSheet)
        ConfirmSheet.MISSING -> EditReminderSheet(
            title = state.title,
            dueAt = state.dueAt,
            onSave = onApplyEdit,
            onDismiss = onCloseSheet,
            heading = missingTitle(state.missing.ifEmpty { listOf("date", "time") }),
            highlightDate = "date" in state.missing || state.dueAt == null,
            highlightTime = "time" in state.missing || state.dueAt == null,
            showTitle = false,
        )
        null -> Unit
    }
}

@Composable
private fun AiContent(state: ConfirmState, onPreRate: (Severity) -> Unit, onOpenSheet: (ConfirmSheet) -> Unit) {
    AiBadge("La IA interpretó tu solicitud")
    Spacer(Modifier.height(12.dp))
    AvisameCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(19.dp)) {
            Text(state.title, style = AvisameType.Title)
            if (state.originalText.isNotBlank()) {
                Spacer(Modifier.height(12.dp))
                Text("“${state.originalText}”", style = AvisameType.Secondary)
            }
            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = AvisameColors.Border)
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBox(Icons.Outlined.CalendarMonth)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Fecha y hora", style = AvisameType.Caption)
                    Spacer(Modifier.height(4.dp))
                    when {
                        state.dueAt == null -> Text(MISSING_ERROR, style = AvisameType.BodyStrong, color = AvisameColors.Danger)
                        else -> Text(Fmt.longDateTime(state.dueAt), style = AvisameType.BodyStrong)
                    }
                    if (state.pastDate) Text(PAST_DATE_ERROR, style = AvisameType.Caption, color = AvisameColors.Danger)
                }
                if (state.dueAt == null || state.pastDate) LinkText("Elegir", { onOpenSheet(if (state.dueAt == null) ConfirmSheet.MISSING else ConfirmSheet.EDIT) })
            }
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBox(Icons.Outlined.Flag)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Importancia", style = AvisameType.Caption)
                    Spacer(Modifier.height(4.dp))
                    if (state.awaitingPreRating) Text("Elige tu nivel primero", style = AvisameType.Secondary)
                    else state.severity?.let { SeverityChip(it) }
                }
                if (!state.awaitingPreRating) LinkText("Cambiar", { onOpenSheet(ConfirmSheet.CHANGE_IMPORTANCE) })
            }
        }
    }

    if (state.awaitingPreRating) {
        Spacer(Modifier.height(16.dp))
        AvisameCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text("¿Qué tan importante es para ti?", style = AvisameType.Section)
                Spacer(Modifier.height(4.dp))
                Text("Elige antes de ver lo que sugiere la IA.", style = AvisameType.Secondary)
                Spacer(Modifier.height(12.dp))
                SeverityPicker(state.userPreRating, onPreRate)
            }
        }
        return
    }

    Spacer(Modifier.height(16.dp))
    Text("Cómo te voy a avisar", style = AvisameType.Section)
    Spacer(Modifier.height(12.dp))
    ChannelList(state.channels)
    if (state.explanation.isNotBlank()) {
        Spacer(Modifier.height(12.dp))
        AiNote(state.explanation)
    }
}

@Composable
private fun ManualForm(state: ConfirmState, onTitle: (String) -> Unit, onDueAt: (Long) -> Unit, onSeverity: (Severity) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(AvisameColors.DangerLight).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.ErrorOutline, null, Modifier.size(18.dp), tint = AvisameColors.Danger)
        Spacer(Modifier.width(8.dp))
        Text(AI_ERROR_MESSAGE, style = AvisameType.Secondary, color = AvisameColors.CriticaText)
    }
    Spacer(Modifier.height(16.dp))
    OutlinedTextField(
        value = state.title, onValueChange = onTitle, label = { Text("¿Qué te recuerdo?") }, singleLine = true,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = AvisameColors.Indigo, unfocusedBorderColor = AvisameColors.Border, unfocusedContainerColor = AvisameColors.Card, focusedContainerColor = AvisameColors.Card),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(Modifier.height(16.dp))
    val z = state.dueAt?.let { Instant.ofEpochMilli(it).atZone(Fmt.zone) }
    val date = z?.toLocalDate()
    val time = z?.toLocalTime()
    DateTimeFields(
        date = date, time = time,
        onDate = { d -> onDueAt(d.atTime(time ?: LocalTime.of(9, 0)).atZone(Fmt.zone).toInstant().toEpochMilli()) },
        onTime = { t -> onDueAt((date ?: LocalDate.now(Fmt.zone)).atTime(t).atZone(Fmt.zone).toInstant().toEpochMilli()) },
    )
    if (state.pastDate) Text(PAST_DATE_ERROR, style = AvisameType.Caption, color = AvisameColors.Danger, modifier = Modifier.padding(top = 6.dp))
    Spacer(Modifier.height(16.dp))
    Text("Importancia", style = AvisameType.Caption)
    Spacer(Modifier.height(8.dp))
    SeverityPicker(state.severity, onSeverity)
    if (state.channels.isNotEmpty()) {
        Spacer(Modifier.height(16.dp))
        Text("Cómo te voy a avisar", style = AvisameType.Section)
        Spacer(Modifier.height(12.dp))
        ChannelList(state.channels)
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF7F7FB, widthDp = 360, heightDp = 800)
@Composable
private fun ConfirmPreview() = AvisameTheme {
    val due = System.currentTimeMillis() + 86_400_000L
    val cfg = LevelConfig.default(Severity.CRITICA)
    ConfirmScreen(
        ConfirmState(
            loading = false, title = "Pagar la renta", originalText = "Recuérdame pagar la renta mañana a las 9, es muy importante",
            dueAt = due, severity = Severity.CRITICA, aiSeverity = Severity.CRITICA,
            explanation = "La marqué como Crítica porque dijiste “muy importante” y es un pago con fecha.",
            channels = LevelText.channelLines(due, cfg, emptyList(), true),
        ),
        true, {}, {}, {}, {}, {}, { _, _ -> }, {}, {}, {}, {},
    )
}
