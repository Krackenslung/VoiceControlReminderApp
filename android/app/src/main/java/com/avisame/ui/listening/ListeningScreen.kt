package com.avisame.ui.listening

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.avisame.ui.theme.AvisameColors
import com.avisame.ui.theme.AvisameTheme
import com.avisame.ui.theme.AvisameType

private val BAR_SHAPE = listOf(10, 18, 28, 16, 34, 22, 40, 26, 14, 30, 20, 36, 18, 24, 12, 8)

@Composable
fun ListeningScreen(
    state: ListeningState,
    onCancel: () -> Unit,
    onDone: () -> Unit,
    onRetry: () -> Unit,
    onRequestPermission: () -> Unit,
) {
    Column(
        Modifier.fillMaxSize().background(AvisameColors.DarkBackground).systemBarsPadding().padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(24.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(if (state.listening) AvisameColors.RecordingDot else AvisameColors.DarkTextSecondary))
            Spacer(Modifier.width(8.dp))
            Text(
                when {
                    state.parsing -> "Entendiendo tu recordatorio…"
                    state.listening -> "Escuchando…"
                    else -> "Listo para escuchar"
                },
                style = AvisameType.Body, color = AvisameColors.DarkTextSecondary,
            )
        }

        Spacer(Modifier.weight(0.6f))
        Halos(active = state.listening, level = state.level)
        Spacer(Modifier.height(28.dp))
        Wave(active = state.listening, level = state.level)
        Spacer(Modifier.height(28.dp))

        Box(Modifier.fillMaxWidth().heightIn(min = 72.dp), contentAlignment = Alignment.Center) {
            when {
                state.parsing -> Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(18.dp), color = AvisameColors.WaveBar, strokeWidth = 2.dp)
                    Spacer(Modifier.width(10.dp))
                    Text("Entendiendo tu recordatorio…", style = AvisameType.Section, color = AvisameColors.DarkText)
                }
                state.error != null && state.transcript.isBlank() -> Text(state.error, style = AvisameType.Body, color = AvisameColors.DarkText, textAlign = TextAlign.Center)
                state.transcript.isNotBlank() -> Text(
                    "“${state.transcript}”",
                    style = AvisameType.Title.copy(fontSize = 20.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold),
                    color = AvisameColors.DarkText, textAlign = TextAlign.Center,
                )
                else -> Text("Di tu recordatorio…", style = AvisameType.Section, color = AvisameColors.DarkTextSecondary)
            }
        }
        Spacer(Modifier.height(24.dp))
        Text(
            "Habla con naturalidad: la IA detecta la fecha, la hora y qué tan importante es.",
            style = AvisameType.Secondary, color = AvisameColors.DarkTextSecondary, textAlign = TextAlign.Center,
        )
        Spacer(Modifier.weight(1f))

        Row(horizontalArrangement = Arrangement.spacedBy(56.dp)) {
            RoundAction("Cancelar", Icons.Outlined.Close, dark = true, onClick = onCancel)
            when {
                state.needsPermission -> RoundAction("Permitir", Icons.Outlined.Mic, dark = false, onClick = onRequestPermission)
                !state.listening && !state.parsing && state.transcript.isBlank() -> RoundAction("Reintentar", Icons.Outlined.Mic, dark = false, onClick = onRetry)
                else -> RoundAction("Listo", Icons.Outlined.Check, dark = false, enabled = !state.parsing, onClick = onDone)
            }
        }
        Spacer(Modifier.height(40.dp))
    }
}

@Composable
private fun Halos(active: Boolean, level: Float) {
    val t = rememberInfiniteTransition(label = "halo")
    val pulse by t.animateFloat(1f, 1.06f, infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "pulse")
    val lvl by animateFloatAsState(level, label = "level")
    val outer = if (active) pulse + lvl * 0.06f else 1f
    Box(Modifier.size(230.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.size(230.dp).scale(outer).clip(CircleShape).background(AvisameColors.DarkHaloOuter))
        Box(Modifier.size(176.dp).scale(if (active) 1f + lvl * 0.08f else 1f).clip(CircleShape).background(AvisameColors.DarkHaloMiddle))
        Box(Modifier.size(124.dp).clip(CircleShape).background(AvisameColors.Indigo), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.Mic, null, Modifier.size(52.dp), tint = AvisameColors.White)
        }
    }
}

@Composable
private fun Wave(active: Boolean, level: Float) {
    val t = rememberInfiniteTransition(label = "wave")
    val phase by t.animateFloat(0f, 6.283f, infiniteRepeatable(tween(1200)), label = "phase")
    Row(Modifier.height(40.dp), horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
        BAR_SHAPE.forEachIndexed { i, h ->
            val factor = if (active) (0.35f + level * 0.65f) * (0.75f + 0.25f * kotlin.math.sin(phase + i * 0.7f)) else 0.25f
            Box(
                Modifier
                    .width(4.dp)
                    .height((h * factor).coerceAtLeast(4f).dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(AvisameColors.WaveBar),
            )
        }
    }
}

@Composable
private fun RoundAction(label: String, icon: ImageVector, dark: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .size(60.dp)
                .clip(CircleShape)
                .background(if (dark) AvisameColors.DarkSurface else AvisameColors.White)
                .clickable(enabled = enabled, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = label, Modifier.size(24.dp), tint = if (dark) AvisameColors.White else AvisameColors.Indigo)
        }
        Spacer(Modifier.height(8.dp))
        Text(label, style = AvisameType.Caption, color = AvisameColors.DarkTextSecondary)
    }
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun ListeningPreview() = AvisameTheme {
    ListeningScreen(ListeningState(listening = true, transcript = "Recuérdame pagar la renta mañana a las 9, es muy importante", level = 0.6f), {}, {}, {}, {})
}
