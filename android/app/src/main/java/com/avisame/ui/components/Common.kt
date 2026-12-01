package com.avisame.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.avisame.ui.theme.AvisameColors
import com.avisame.ui.theme.AvisameTheme
import com.avisame.ui.theme.AvisameType
import com.avisame.ui.theme.ButtonShape
import com.avisame.ui.theme.CardShape
import com.avisame.ui.theme.Dimens

/** White card, 1 dp #E5E7EB border, radius 16. */
@Composable
fun AvisameCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .clip(CardShape)
            .background(AvisameColors.Card)
            .border(1.dp, AvisameColors.Border, CardShape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        content = content,
    )
}

/** Uppercase gray section label, 12 Semi Bold. */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(text.uppercase(), style = AvisameType.SectionLabel, modifier = modifier)
}

/** Rounded square with a centered icon (36 dp by default). */
@Composable
fun IconBox(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    size: Dp = Dimens.IconBox,
    iconSize: Dp = 18.dp,
    background: Color = AvisameColors.IconBox,
    tint: Color = AvisameColors.TextIcon,
    radius: Dp = 10.dp,
) {
    Box(
        modifier.size(size).clip(RoundedCornerShape(radius)).background(background),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(iconSize), tint = tint)
    }
}

@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    container: Color = AvisameColors.Indigo,
) {
    Button(
        onClick = onClick,
        enabled = enabled && !loading,
        modifier = modifier.height(Dimens.ButtonHeight),
        shape = ButtonShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = container,
            contentColor = AvisameColors.White,
            disabledContainerColor = container.copy(alpha = 0.4f),
            disabledContentColor = AvisameColors.White,
        ),
        contentPadding = PaddingValues(horizontal = 16.dp),
    ) {
        if (loading) CircularProgressIndicator(Modifier.size(20.dp), color = AvisameColors.White, strokeWidth = 2.dp)
        else Text(text, style = AvisameType.Button)
    }
}

@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentColor: Color = AvisameColors.TextPrimary,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(Dimens.ButtonHeight),
        shape = ButtonShape,
        border = BorderStroke(1.dp, AvisameColors.Border),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = AvisameColors.Card, contentColor = contentColor),
        contentPadding = PaddingValues(horizontal = 16.dp),
    ) {
        Text(text, style = AvisameType.Button)
    }
}

/** Text-only link button, centered (e.g. "Ahora no", "Cambiar número"). */
@Composable
fun LinkText(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, color: Color = AvisameColors.Indigo, enabled: Boolean = true) {
    Text(
        text,
        style = AvisameType.BodyMedium,
        color = if (enabled) color else AvisameColors.TextLabel,
        textAlign = TextAlign.Center,
        modifier = modifier.clip(RoundedCornerShape(8.dp)).clickable(enabled = enabled, onClick = onClick).padding(vertical = 6.dp, horizontal = 4.dp),
    )
}

/** Back arrow + title (+ optional trailing content). */
@Composable
fun TopBar(title: String, onBack: () -> Unit, modifier: Modifier = Modifier, trailing: @Composable () -> Unit = {}) {
    Row(
        modifier.fillMaxWidth().padding(top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack, modifier = Modifier.size(32.dp)) {
            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Atrás", tint = AvisameColors.TextPrimary)
        }
        Spacer(Modifier.width(6.dp))
        Text(title, style = AvisameType.TopBar)
        Spacer(Modifier.width(8.dp))
        trailing()
    }
}

/** Orange box with the AI explanation (#FFF7ED / #9A3412). Also used for tips. */
@Composable
fun AiNote(text: String, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(AvisameColors.AiBackground).padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(Icons.Outlined.AutoAwesome, null, Modifier.size(16.dp).padding(top = 1.dp), tint = AvisameColors.AiIcon)
        Text(text, style = AvisameType.Secondary, color = AvisameColors.AiText)
    }
}

/** Indigo pill "La IA interpretó tu solicitud". */
@Composable
fun AiBadge(text: String, modifier: Modifier = Modifier) {
    Row(
        modifier.clip(CircleShape).background(AvisameColors.IndigoLight).padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(Icons.Outlined.AutoAwesome, null, Modifier.size(14.dp), tint = AvisameColors.Indigo)
        Text(text, style = AvisameType.Caption, color = AvisameColors.IndigoDark)
    }
}

/** Small colored status pill ("Conectado", "Permitido", "Programado"). */
@Composable
fun StatusPill(text: String, background: Color = AvisameColors.GreenLight, color: Color = AvisameColors.GreenText, modifier: Modifier = Modifier) {
    Box(modifier.clip(CircleShape).background(background).padding(horizontal = 10.dp, vertical = 4.dp)) {
        Text(text, style = AvisameType.Chip, color = color)
    }
}

/** Filter pill used in Historial. */
@Composable
fun FilterPill(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier
            .height(32.dp)
            .clip(CircleShape)
            .background(if (selected) AvisameColors.Indigo else AvisameColors.Card)
            .border(1.dp, if (selected) AvisameColors.Indigo else AvisameColors.Border, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 15.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = AvisameType.BodyMedium.copy(fontSize = AvisameType.Secondary.fontSize), color = if (selected) AvisameColors.White else AvisameColors.TextPrimary)
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF7F7FB, widthDp = 360)
@Composable
private fun CommonPreview() = AvisameTheme {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TopBar("Nuevo recordatorio", {})
        AiBadge("La IA interpretó tu solicitud")
        SectionLabel("Conexiones")
        AiNote("La marqué como Crítica porque dijiste “muy importante” y es un pago con fecha.")
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SecondaryButton("Editar", {}, Modifier.weight(1f))
            PrimaryButton("Guardar", {}, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterPill("Todos", true, {}); FilterPill("Pendientes", false, {}); StatusPill("Conectado")
        }
        Spacer(Modifier.height(4.dp))
    }
}
