package com.avisame.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.avisame.domain.Severity
import com.avisame.ui.theme.AvisameColors
import com.avisame.ui.theme.AvisameTheme
import com.avisame.ui.theme.AvisameType
import com.avisame.ui.theme.Dimens

data class SeverityColors(val background: Color, val dot: Color, val text: Color)

fun Severity.colors(): SeverityColors = when (this) {
    Severity.BAJA -> SeverityColors(AvisameColors.BajaBg, AvisameColors.BajaDot, AvisameColors.BajaText)
    Severity.MEDIA -> SeverityColors(AvisameColors.MediaBg, AvisameColors.MediaDot, AvisameColors.MediaText)
    Severity.ALTA -> SeverityColors(AvisameColors.AltaBg, AvisameColors.AltaDot, AvisameColors.AltaText)
    Severity.CRITICA -> SeverityColors(AvisameColors.CriticaBg, AvisameColors.CriticaDot, AvisameColors.CriticaText)
}

/** 23 dp pill with a colored dot and the level name. */
@Composable
fun SeverityChip(
    severity: Severity,
    modifier: Modifier = Modifier,
    dimmed: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val c = severity.colors()
    Row(
        modifier = modifier
            .height(Dimens.ChipHeight)
            .clip(CircleShape)
            .background(c.background)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 10.dp)
            .alpha(if (dimmed) 0.6f else 1f),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.size(6.dp).clip(CircleShape).background(c.dot))
        Text(severity.label, style = AvisameType.Chip, color = c.text)
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF7F7FB)
@Composable
private fun SeverityChipPreview() = AvisameTheme {
    Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Severity.entries.forEach { SeverityChip(it) }
    }
}
