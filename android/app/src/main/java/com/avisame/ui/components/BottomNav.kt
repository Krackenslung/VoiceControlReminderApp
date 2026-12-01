package com.avisame.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.avisame.ui.theme.AvisameColors
import com.avisame.ui.theme.AvisameTheme
import com.avisame.ui.theme.AvisameType
import com.avisame.ui.theme.Dimens

enum class NavTab(val label: String, val icon: ImageVector) {
    HISTORIAL("Historial", Icons.Outlined.History),
    INICIO("Inicio", Icons.Outlined.Home),
    PERFIL("Perfil", Icons.Outlined.Person),
}

/** Historial · Inicio (center) · Perfil, 72 dp tall. */
@Composable
fun BottomNav(active: NavTab, onSelect: (NavTab) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().background(AvisameColors.Card).navigationBarsPadding()) {
        HorizontalDivider(color = AvisameColors.Border, thickness = 1.dp)
        Row(
            Modifier.fillMaxWidth().height(Dimens.BottomNav - 1.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NavTab.entries.forEach { tab ->
                val selected = tab == active
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(remember { MutableInteractionSource() }, indication = null) { onSelect(tab) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Box(
                        Modifier
                            .width(58.dp)
                            .height(30.dp)
                            .clip(CircleShape)
                            .background(if (selected) AvisameColors.IndigoLight else AvisameColors.Card),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            tab.icon,
                            contentDescription = tab.label,
                            modifier = Modifier.size(22.dp),
                            tint = if (selected) AvisameColors.Indigo else AvisameColors.TextIcon,
                        )
                    }
                    Text(
                        tab.label,
                        style = AvisameType.NavLabel,
                        color = if (selected) AvisameColors.Indigo else AvisameColors.TextIcon,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
        }
    }
}

@Preview(widthDp = 360)
@Composable
private fun BottomNavPreview() = AvisameTheme {
    Column { NavTab.entries.forEach { BottomNav(it, {}) } }
}
