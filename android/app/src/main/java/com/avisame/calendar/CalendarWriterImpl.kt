package com.avisame.calendar

import android.Manifest
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import com.avisame.data.repo.CalendarWriter
import com.avisame.domain.Reminder
import java.util.TimeZone

class CalendarWriterImpl(
    private val context: Context,
    /** The calendar chosen in Perfil, or null for the default. */
    private val chosenCalendarId: suspend () -> Long? = { null },
) : CalendarWriter {

    private fun hasPermission(): Boolean {
        return ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED &&
               ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_CALENDAR) == PackageManager.PERMISSION_GRANTED
    }

    /** Calendars where an event can be created (contributor access or better). */
    override fun writableCalendars(): List<CalendarInfo> {
        if (!hasPermission()) return emptyList()
        val projection = arrayOf(
            CalendarContract.Calendars._ID,
            CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
            CalendarContract.Calendars.ACCOUNT_NAME,
            CalendarContract.Calendars.ACCOUNT_TYPE,
        )
        val selection = "${CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL} >= ?"
        val args = arrayOf(CalendarContract.Calendars.CAL_ACCESS_CONTRIBUTOR.toString())
        val out = mutableListOf<CalendarInfo>()
        runCatching {
            context.contentResolver.query(CalendarContract.Calendars.CONTENT_URI, projection, selection, args, CalendarContract.Calendars._ID)?.use {
                while (it.moveToNext()) {
                    out += CalendarInfo(it.getLong(0), it.getString(1).orEmpty(), it.getString(2).orEmpty(), it.getString(3).orEmpty())
                }
            }
        }
        return out
    }

    override fun isAvailable(): Boolean = writableCalendars().isNotEmpty()

    override suspend fun upsert(reminder: Reminder, existingEventId: Long?): Long? {
        if (!hasPermission()) return null

        val calendarId = CalendarChoice.pick(chosenCalendarId(), writableCalendars()) ?: return null

        val values = ContentValues().apply {
            put(CalendarContract.Events.DTSTART, reminder.dueAt)
            put(CalendarContract.Events.DTEND, reminder.dueAt + 30 * 60_000L) // 30 minutes duration
            put(CalendarContract.Events.TITLE, reminder.title)
            put(CalendarContract.Events.DESCRIPTION, "Creado por Avisame · Importancia ${reminder.severity.label}")
            put(CalendarContract.Events.EVENT_TIMEZONE, TimeZone.getDefault().id)
        }

        // An existing event stays in the calendar it was created in (the provider does not allow moving it).
        if (existingEventId != null) {
            val uri: Uri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, existingEventId)
            val updated = context.contentResolver.update(uri, values, null, null)
            if (updated > 0) return existingEventId
        }

        values.put(CalendarContract.Events.CALENDAR_ID, calendarId)
        val uri: Uri? = context.contentResolver.insert(CalendarContract.Events.CONTENT_URI, values)
        return uri?.lastPathSegment?.toLongOrNull()
    }

    override suspend fun delete(eventId: Long) {
        if (!hasPermission()) return
        val uri: Uri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, eventId)
        context.contentResolver.delete(uri, null, null)
    }
}
