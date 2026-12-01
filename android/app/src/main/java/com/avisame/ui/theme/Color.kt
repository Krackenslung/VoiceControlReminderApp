package com.avisame.ui.theme

import androidx.compose.ui.graphics.Color

/** Design tokens from Figma. Screens must use these instead of literal colors. */
object AvisameColors {
    val Indigo = Color(0xFF4F46E5)
    val IndigoLight = Color(0xFFEEF2FF)
    val IndigoDark = Color(0xFF3730A3)
    val IndigoHalo = Color(0xFFE0E7FF)

    val Background = Color(0xFFF7F7FB)
    val Card = Color(0xFFFFFFFF)
    val Border = Color(0xFFE5E7EB)
    val Divider = Color(0xFFF3F4F6)
    val IconBox = Color(0xFFF3F4F6)

    val TextPrimary = Color(0xFF111827)
    val TextSecondary = Color(0xFF6B7280)
    val TextLabel = Color(0xFF9CA3AF)
    val TextIcon = Color(0xFF374151)

    val GreenLight = Color(0xFFDCFCE7)
    val GreenText = Color(0xFF166534)
    val Green = Color(0xFF16A34A)

    val AiBackground = Color(0xFFFFF7ED)
    val AiText = Color(0xFF9A3412)
    val AiIcon = Color(0xFFF97316)

    val Danger = Color(0xFFDC2626)
    val DangerLight = Color(0xFFFEE2E2)

    // Severity chips: background, dot, text
    val BajaBg = Color(0xFFDCFCE7); val BajaDot = Color(0xFF22C55E); val BajaText = Color(0xFF166534)
    val MediaBg = Color(0xFFFEF9C3); val MediaDot = Color(0xFFEAB308); val MediaText = Color(0xFF854D0E)
    val AltaBg = Color(0xFFFFEDD5); val AltaDot = Color(0xFFF97316); val AltaText = Color(0xFF9A3412)
    val CriticaBg = Color(0xFFFEE2E2); val CriticaDot = Color(0xFFEF4444); val CriticaText = Color(0xFF991B1B)

    // Dark screens (02 · Escuchando, 11 · Alarma)
    val DarkBackground = Color(0xFF0F172A)
    val DarkHaloOuter = Color(0xFF1A1F3D)
    val DarkHaloMiddle = Color(0xFF272A5C)
    val DarkSurface = Color(0xFF1E293B)
    val DarkText = Color(0xFFFFFFFF)
    val DarkTextSecondary = Color(0xFF94A3B8)
    val WaveBar = Color(0xFFA5B4FC)
    val RecordingDot = Color(0xFFEF4444)

    val Scrim = Color(0x66111827)
    val White = Color(0xFFFFFFFF)
}
