//rpackage com.avisame.ui.home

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.avisame.ui.theme.AvisameColors
import com.avisame.ui.theme.AvisameTheme
import com.avisame.ui.theme.AvisameType
import com.avisame.ui.theme.Dimens

data class HomeState(
    val userName: String = "",
    val text: String = "",
    val parsing: Boolean = false,
    val error: String? = null,
)

@Composable
fun HomeScreen(
    state: HomeState,
    onTextChange: (String) -> Unit,
    onSend: () -> Unit,
    onMic: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize().padding(horizontal = Dimens.ScreenPadding).imePadding()) {
        Spacer(Modifier.height(8.dp))
        Text(if (state.userName.isBlank()) "Hola" else "Hola, ${state.userName.substringBefore(' ')}", style = AvisameType.Display)
        Spacer(Modifier.height(4.dp))
        Text("¿Qué quieres que te recuerde?", style = AvisameType.Body, color = AvisameColors.TextSecondary)

        Column(
            Modifier.weight(1f).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(Modifier.size(150.dp).clip(CircleShape).background(AvisameColors.IndigoHalo), contentAlignment = Alignment.Center) {
                Box(
                    Modifier
                        .size(112.dp)
                        .clip(CircleShape)
                        .background(AvisameColors.Indigo)
                        .clickable(enabled = !state.parsing, onClick = onMic)
                        .semantics { contentDescription = "Hablar" },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Outlined.Mic, null, Modifier.size(48.dp), tint = AvisameColors.White)
                }
            }
            Spacer(Modifier.height(10.dp))
            Text("Toca para hablar", style = AvisameType.Section)
            Spacer(Modifier.height(10.dp))
            Text(
                "Ej. “Recuérdame llamar al dentista el sábado a las 10”",
                style = AvisameType.Secondary,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(260.dp),
            )
        }

        if (state.parsing) {
            Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = AvisameColors.Indigo)
                Spacer(Modifier.width(8.dp))
                Text("Entendiendo tu recordatorio…", style = AvisameType.Secondary)
            }
        }
        state.error?.let {
            Text(it, style = AvisameType.Secondary, color = AvisameColors.Danger, modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp), textAlign = TextAlign.Center)
        }

        Row(
            Modifier
                .fillMaxWidth()
                .height(54.dp)
                .clip(RoundedCornerShape(27.dp))
                .background(AvisameColors.Card)
                .border(1.dp, AvisameColors.Border, RoundedCornerShape(27.dp))
                .padding(start = 17.dp, end = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.Keyboard, null, Modifier.size(20.dp), tint = AvisameColors.TextLabel)
            Spacer(Modifier.width(10.dp))
            Box(Modifier.weight(1f)) {
                if (state.text.isEmpty()) Text("Escribe un recordatorio…", style = AvisameType.Body, color = AvisameColors.TextLabel)
                BasicTextField(
                    value = state.text,
                    onValueChange = onTextChange,
                    singleLine = true,
                    enabled = !state.parsing,
                    textStyle = AvisameType.Body,
                    cursorBrush = SolidColor(AvisameColors.Indigo),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { onSend() }),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.width(10.dp))
            Box(
                Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(AvisameColors.Indigo)
                    .clickable(enabled = !state.parsing, onClick = onSend)
                    .semantics { contentDescription = "Enviar" },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.AutoMirrored.Outlined.Send, null, Modifier.size(18.dp), tint = AvisameColors.White)
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF7F7FB, widthDp = 360, heightDp = 728)
@Composable
private fun HomePreview() = AvisameTheme {
    HomeScreen(HomeState(userName = "Jesús"), {}, {}, {})
}
