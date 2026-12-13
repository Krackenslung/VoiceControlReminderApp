package com.avisame.calendar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CalendarChoiceTest {
    private val local = CalendarInfo(1, "x", "account_name_local", "LOCAL")
    private val hotmail = CalendarInfo(6, "Personal", "persona@hotmail.com", "com.google")
    private val gmailA = CalendarInfo(9, "Trabajo", "alguien@gmail.com", "com.google")
    private val gmailB = CalendarInfo(12, "Otro", "otro@gmail.com", "com.google")
    private val all = listOf(local, hotmail, gmailA, gmailB)

    @Test
    fun `the calendar chosen in Perfil wins`() = assertEquals(6L, CalendarChoice.pick(6, all))

    @Test
    fun `without a choice it takes the first gmail calendar`() = assertEquals(9L, CalendarChoice.pick(null, all))

    @Test
    fun `a chosen calendar that no longer exists falls back to the default`() = assertEquals(9L, CalendarChoice.pick(99, all))

    @Test
    fun `without gmail it takes the first writable calendar`() = assertEquals(1L, CalendarChoice.pick(null, listOf(local, hotmail)))

    @Test
    fun `no writable calendars means no calendar`() = assertNull(CalendarChoice.pick(5, emptyList()))

    @Test
    fun `labels include the account because names repeat across accounts`() {
        assertEquals("Trabajo · alguien@gmail.com", gmailA.label)
        assertEquals("En este teléfono (no se sincroniza)", local.label)
        // the main calendar of an account is named after the account: do not repeat it
        assertEquals("persona@hotmail.com", CalendarInfo(7, "persona@hotmail.com", "persona@hotmail.com", "com.google").label)
    }
}
