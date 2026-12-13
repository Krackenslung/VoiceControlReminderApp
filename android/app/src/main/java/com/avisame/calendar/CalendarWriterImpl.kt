package com.avisame.calendar

import android.Manifest
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.database.Cursor
import android.net.Uri
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import com.avisame.data.repo.CalendarWriter
import com.avisame.domain.Reminder
import java.util.TimeZone

class CalendarWriterImpl(private val context: Context) : CalendarWriter {

    private fun hasPermission(): Boolean {
        return ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED &&
               ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_CALENDAR) == PackageManager.PERMISSION_GRANTED
    }

    private fun getDefaultCalendarId(): Long? {
        val projection = arrayOf(CalendarContract.Calendars._ID, CalendarContract.Calendars.ACCOUNT_NAME, CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL)
        val selection = "${CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL} >= ?"
        val selectionArgs = arrayOf(CalendarContract.Calendars.CAL_ACCESS_CONTRIBUTOR.toString())

        val cursor: Cursor? = context.contentResolver.query(
            CalendarContract.Calendars.CONTENT_URI,
            projection,
            selection,
            selectionArgs,
            null
        )

        cursor?.use {
            while (it.moveToNext()) {
                val id = it.getLong(0)
                val accountName = it.getString(1)
                if (accountName.endsWith("@gmail.com")) {
                    return id
                }
            }
            if (it.moveToFirst()) {
                return it.getLong(0)
            }
        }
        return null
    }

    override fun isAvailable(): Boolean = hasPermission() && runCatching { getDefaultCalendarId() }.getOrNull() != null

    override suspend fun upsert(reminder: Reminder, existingEventId: Long?): Long? {
        if (!hasPermission()) return null

        val calendarId = getDefaultCalendarId() ?: return null

        val values = ContentValues().apply {
            put(CalendarContract.Events.DTSTART, reminder.dueAt)
            put(CalendarContract.Events.DTEND, reminder.dueAt + 30 * 60_000L) // 30 minutes duration
            put(CalendarContract.Events.TITLE, reminder.title)
            put(CalendarContract.Events.DESCRIPTION, "Creado por Avisame · Importancia ${reminder.severity.label}")
            put(CalendarContract.Events.CALENDAR_ID, calendarId)
            put(CalendarContract.Events.EVENT_TIMEZONE, TimeZone.getDefault().id)
        }

        if (existingEventId != null) {
            val uri: Uri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, existingEventId)
            val updated = context.contentResolver.update(uri, values, null, null)
            if (updated > 0) return existingEventId
        }

        val uri: Uri? = context.contentResolver.insert(CalendarContract.Events.CONTENT_URI, values)
        return uri?.lastPathSegment?.toLongOrNull()
    }

    override suspend fun delete(eventId: Long) {
        if (!hasPermission()) return
        val uri: Uri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, eventId)
        context.contentResolver.delete(uri, null, null)
    }
}
