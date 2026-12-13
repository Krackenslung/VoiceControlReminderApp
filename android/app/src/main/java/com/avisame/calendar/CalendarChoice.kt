package com.avisame.calendar

/** A calendar on the phone where Avisame could write events. */
data class CalendarInfo(
    val id: Long,
    val displayName: String,
    val account: String,
    val accountType: String,
) {
    /**
     * Text shown in Perfil. Several accounts have calendars with the same name (e.g. "Festivos en México"),
     * so the account is part of the label. Calendars of the "local" account never sync to Google.
     */
    val label: String
        get() = if (accountType.equals("LOCAL", ignoreCase = true)) "En este teléfono (no se sincroniza)"
        else if (displayName.isBlank() || displayName.equals(account, ignoreCase = true)) account // main calendar: name = account
        else "$displayName · $account"
}

object CalendarChoice {
    /**
     * Calendar to write to: the one the user chose in Perfil if it still exists and is writable; otherwise
     * the first writable calendar of a @gmail.com account (CLAUDE.md), otherwise the first writable one.
     */
    fun pick(chosen: Long?, writable: List<CalendarInfo>): Long? =
        writable.firstOrNull { it.id == chosen }?.id
            ?: writable.firstOrNull { it.account.endsWith("@gmail.com", ignoreCase = true) }?.id
            ?: writable.firstOrNull()?.id
}
