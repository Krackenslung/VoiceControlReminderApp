package com.avisame.ui.feedback

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.avisame.domain.Insistence
import com.avisame.domain.Severity
import com.avisame.ui.components.FilterPill
import com.avisame.ui.components.LinkText
import com.avisame.ui.components.PrimaryButton
import com.avisame.ui.confirm.SeverityPicker
import com.avisame.ui.theme.AvisameColors
import com.avisame.ui.theme.AvisameType

/** 12 · ¿Qué tal la insistencia? */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeedbackSheet(
    title: String,
    onSubmit: (Insistence, Severity, Boolean?) -> Unit,
    onSkip: () -> Unit,
) {
    var insistence by rememberSaveable { mutableStateOf<Insistence?>(null) }
    var importance by rememberSaveable { mutableStateOf<Severity?>(null) }
    var helped by rememberSaveable { mutableStateOf<Boolean?>(null) }
    ModalBottomSheet(onDismissRequest = onSkip, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = AvisameColors.Card) {
        Column(Modifier.padding(horizontal = 16.dp).navigationBarsPadding().verticalScroll(rememberScrollState())) {
            Text("¿Qué tal la insistencia?", style = AvisameType.TopBar)
            Spacer(Modifier.height(14.dp))
            Text(
                buildAnnotatedString {
                    append("¿Cómo te pareció la cantidad de avisos para ")
                    withStyle(SpanStyle(fontStyle = FontStyle.Italic, fontWeight = FontWeight.SemiBold)) { append(title) }
                    append("?")
                },
                style = AvisameType.Body,
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Insistence.entries.forEach { FilterPill(it.label, insistence == it, { insistence = it }) }
            }
            Spacer(Modifier.height(18.dp))
            Text("¿Qué tan importante era para ti?", style = AvisameType.Body)
            Spacer(Modifier.height(10.dp))
            SeverityPicker(importance, { importance = it })
            Spacer(Modifier.height(18.dp))
            Text("¿Te sirvió para no olvidarlo? (opcional)", style = AvisameType.Body)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterPill("Sí", helped == true, { helped = if (helped == true) null else true })
                FilterPill("No", helped == false, { helped = if (helped == false) null else false })
            }
            Spacer(Modifier.height(20.dp))
            PrimaryButton(
                "Enviar",
                { val i = insistence; val s = importance; if (i != null && s != null) onSubmit(i, s, helped) },
                Modifier.fillMaxWidth(),
                enabled = insistence != null && importance != null,
            )
            Spacer(Modifier.height(6.dp))
            LinkText("Omitir", onSkip, color = AvisameColors.TextSecondary, modifier = Modifier.align(Alignment.CenterHorizontally))
            Spacer(Modifier.height(12.dp))
        }
    }
}
