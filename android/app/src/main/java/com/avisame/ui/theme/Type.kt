package com.avisame.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.avisame.R

@OptIn(ExperimentalTextApi::class)
private fun inter(weight: FontWeight) = Font(
    R.font.inter,
    weight = weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
)

val Inter = FontFamily(
    inter(FontWeight.Normal),
    inter(FontWeight.Medium),
    inter(FontWeight.SemiBold),
    inter(FontWeight.Bold),
)

/** Text styles used across screens (sizes taken from Figma). */
object AvisameType {
    val Display = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 29.sp, color = AvisameColors.TextPrimary)
    val Title = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 27.sp, color = AvisameColors.TextPrimary)
    val TopBar = TextStyle(fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, lineHeight = 22.sp, color = AvisameColors.TextPrimary)
    val Section = TextStyle(fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 19.sp, color = AvisameColors.TextPrimary)
    val BodyStrong = TextStyle(fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 18.sp, color = AvisameColors.TextPrimary)
    val Body = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 17.sp, color = AvisameColors.TextPrimary)
    val BodyMedium = Body.copy(fontWeight = FontWeight.Medium)
    val Secondary = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 16.sp, color = AvisameColors.TextSecondary)
    val Caption = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 15.sp, color = AvisameColors.TextSecondary)
    val SectionLabel = TextStyle(fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, lineHeight = 15.sp, color = AvisameColors.TextLabel, letterSpacing = 0.4.sp)
    val Chip = TextStyle(fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, lineHeight = 15.sp)
    val Button = TextStyle(fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 18.sp)
    val NavLabel = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 13.sp)
    val Clock = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Bold, fontSize = 64.sp, lineHeight = 72.sp, color = AvisameColors.DarkText)
}

val AvisameTypography = Typography(
    headlineLarge = AvisameType.Display,
    headlineMedium = AvisameType.Title,
    titleLarge = AvisameType.TopBar,
    titleMedium = AvisameType.Section,
    bodyLarge = AvisameType.Body,
    bodyMedium = AvisameType.Body,
    bodySmall = AvisameType.Caption,
    labelLarge = AvisameType.Button,
    labelMedium = AvisameType.Chip,
    labelSmall = AvisameType.NavLabel,
)
