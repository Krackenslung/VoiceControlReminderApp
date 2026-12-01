package com.avisame.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

object Dimens {
    val ScreenPadding = 16.dp
    val StatusBar = 32.dp
    val BottomNav = 72.dp
    val CardRadius = 16.dp
    val ButtonRadius = 12.dp
    val ButtonHeight = 48.dp
    val IconBox = 36.dp
    val ChipHeight = 23.dp
}

val CardShape = RoundedCornerShape(Dimens.CardRadius)
val ButtonShape = RoundedCornerShape(Dimens.ButtonRadius)

private val LightColors = lightColorScheme(
    primary = AvisameColors.Indigo,
    onPrimary = AvisameColors.White,
    primaryContainer = AvisameColors.IndigoLight,
    onPrimaryContainer = AvisameColors.IndigoDark,
    secondary = AvisameColors.Indigo,
    background = AvisameColors.Background,
    onBackground = AvisameColors.TextPrimary,
    surface = AvisameColors.Card,
    onSurface = AvisameColors.TextPrimary,
    surfaceVariant = AvisameColors.Background,
    onSurfaceVariant = AvisameColors.TextSecondary,
    surfaceContainerHigh = AvisameColors.Card,
    surfaceContainerHighest = AvisameColors.Card,
    surfaceContainerLow = AvisameColors.Card,
    surfaceContainer = AvisameColors.Card,
    outline = AvisameColors.Border,
    outlineVariant = AvisameColors.Border,
    error = AvisameColors.Danger,
)

@Composable
fun AvisameTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LightColors,
        typography = AvisameTypography,
        shapes = Shapes(
            small = ButtonShape,
            medium = ButtonShape,
            large = CardShape,
            extraLarge = RoundedCornerShape(24.dp),
        ),
        content = content,
    )
}
