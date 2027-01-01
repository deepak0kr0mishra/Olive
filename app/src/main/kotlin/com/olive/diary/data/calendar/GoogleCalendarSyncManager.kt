package com.olive.diary.data.calendar

import android.Manifest
import android.accounts.Account
import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import com.olive.diary.data.local.entity.ReminderEntity
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.TimeZone

/** Metadata for a device calendar (including Google account calendars synced via Android). */
data class DeviceCalendar(
    val calendarId: Long,
    val accountName: String,
    val accountType: String,
    val displayName: String,
    val isPrimary: Boolean,
    val isWritable: Boolean,
)

/** A calendar event displayed inside Olive's daily view. */
data class CalendarEventItem(
    val eventId: Long,
    val title: String,
    val description: String,
    val location: String,
    val startMillis: Long,
    val endMillis: Long,
    val allDay: Boolean,
    val calendarName: String,
)

/**
 * Syncs Olive profile reminders & daily agenda with Google Calendar via Android's CalendarContract.
 * Android's built-in Google Calendar sync keeps events synced online with Google's servers while
 * Olive stays free of INTERNET permissions and OAuth setup overhead.
 */
class GoogleCalendarSyncManager(context: Context) {

    private val appContext = context.applicationContext
    private val resolver: ContentResolver = appContext.contentResolver

    fun hasCalendarPermissions(): Boolean {
        val readGranted = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.READ_CALENDAR,
        ) == PackageManager.PERMISSION_GRANTED
        val writeGranted = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.WRITE_CALENDAR,
        ) == PackageManager.PERMISSION_GRANTED
        return readGranted && writeGranted
    }

    fun listGoogleCalendars(): List<DeviceCalendar> {
        if (!hasCalendarPermissions()) return emptyList()
        val projection = arrayOf(
            CalendarContract.Calendars._ID,
            CalendarContract.Calendars.ACCOUNT_NAME,
            CalendarContract.Calendars.ACCOUNT_TYPE,
            CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
            CalendarContract.Calendars.IS_PRIMARY,
            CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL,
            CalendarContract.Calendars.VISIBLE,
        )
        val calendars = mutableListOf<DeviceCalendar>()
        runCatching {
            resolver.query(
                CalendarContract.Calendars.CONTENT_URI,
                projection,
                "${CalendarContract.Calendars.VISIBLE} = 1",
                null,
                null,
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(CalendarContract.Calendars._ID)
                val acctNameIdx = cursor.getColumnIndexOrThrow(CalendarContract.Calendars.ACCOUNT_NAME)
                val acctTypeIdx = cursor.getColumnIndexOrThrow(CalendarContract.Calendars.ACCOUNT_TYPE)
                val dispIdx = cursor.getColumnIndexOrThrow(CalendarContract.Calendars.CALENDAR_DISPLAY_NAME)
                val primaryIdx = cursor.getColumnIndexOrThrow(CalendarContract.Calendars.IS_PRIMARY)
                val accessIdx = cursor.getColumnIndexOrThrow(CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL)
                while (cursor.moveToNext()) {
                    val accessLevel = cursor.getInt(accessIdx)
                    val writable = accessLevel >= CalendarContract.Calendars.CAL_ACCESS_CONTRIBUTOR
                    calendars += DeviceCalendar(
                        calendarId = cursor.getLong(idIdx),
                        accountName = cursor.getString(acctNameIdx).orEmpty(),
                        accountType = cursor.getString(acctTypeIdx).orEmpty(),
                        displayName = cursor.getString(dispIdx).orEmpty().ifBlank { "Calendar" },
                        isPrimary = cursor.getInt(primaryIdx) == 1,
                        isWritable = writable,
                    )
                }
            }
        }
        return sortCalendarsGoogleFirst(calendars)
    }

    fun loadEventsForDate(
        calendarId: Long,
        dateIso: String,
        calendarName: String = "Google Calendar",
    ): List<CalendarEventItem> {
        if (!hasCalendarPermissions()) return emptyList()
        val date = runCatching { LocalDate.parse(dateIso) }.getOrNull() ?: return emptyList()
        val zone = ZoneId.systemDefault()
        val (queryStartMs, queryEndMs) = computeDayQueryBoundsMillis(date, zone)

        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon().apply {
            ContentUris.appendId(this, queryStartMs)
            ContentUris.appendId(this, queryEndMs)
        }.build()

        val projection = arrayOf(
            CalendarContract.Instances.EVENT_ID,
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.DESCRIPTION,
            CalendarContract.Instances.EVENT_LOCATION,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END,
            CalendarContract.Instances.ALL_DAY,
            CalendarContract.Instances.STATUS,
        )

        val results = mutableListOf<CalendarEventItem>()
        runCatching {
            resolver.query(
                uri,
                projection,
                "${CalendarContract.Instances.CALENDAR_ID} = ?",
                arrayOf(calendarId.toString()),
                "${CalendarContract.Instances.ALL_DAY} DESC, ${CalendarContract.Instances.BEGIN} ASC",
            )?.use { cursor ->
                val eventIdIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.EVENT_ID)
                val titleIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.TITLE)
                val descIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.DESCRIPTION)
                val locIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.EVENT_LOCATION)
                val beginIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.BEGIN)
                val endIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.END)
                val allDayIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.ALL_DAY)
                val statusIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.STATUS)

                while (cursor.moveToNext()) {
                    val status = cursor.getInt(statusIdx)
                    if (status == CalendarContract.Events.STATUS_CANCELED) continue
                    val begin = cursor.getLong(beginIdx)
                    val end = cursor.getLong(endIdx)
                    val allDay = cursor.getInt(allDayIdx) == 1
                    if (!eventFallsOnDate(begin, end, allDay, date, zone)) continue

                    results += CalendarEventItem(
                        eventId = cursor.getLong(eventIdIdx),
                        title = cursor.getString(titleIdx).orEmpty().ifBlank { "(Untitled event)" },
                        description = cursor.getString(descIdx).orEmpty(),
                        location = cursor.getString(locIdx).orEmpty(),
                        startMillis = begin,
                        endMillis = end,
                        allDay = allDay,
                        calendarName = calendarName,
                    )
                }
            }
        }
        return results.distinctBy { "${it.eventId}_${it.startMillis}" }
    }

    /** Inserts or updates the linked Google Calendar event for an Olive reminder and returns its eventId. */
    fun upsertReminderEvent(
        calendarId: Long,
        existingEventId: Long?,
        reminder: ReminderEntity,
    ): Long? {
        if (!hasCalendarPermissions()) return existingEventId
        val startMs = reminder.triggerAtMillis
        val endMs = startMs + DEFAULT_REMINDER_DURATION_MS
        val values = ContentValues().apply {
            put(CalendarContract.Events.CALENDAR_ID, calendarId)
            put(CalendarContract.Events.TITLE, reminder.title)
            put(CalendarContract.Events.DESCRIPTION, buildEventDescription(reminder.note))
            put(CalendarContract.Events.DTSTART, startMs)
            put(CalendarContract.Events.DTEND, endMs)
            put(CalendarContract.Events.EVENT_TIMEZONE, TimeZone.getDefault().id)
            put(CalendarContract.Events.HAS_ALARM, 1)
            put(CalendarContract.Events.ALL_DAY, 0)
        }

        if (existingEventId != null && existingEventId > 0L && eventExistsAndNotDeleted(existingEventId)) {
            val eventUri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, existingEventId)
            val updatedRows = runCatching {
                resolver.update(eventUri, values, null, null)
            }.getOrDefault(0)
            if (updatedRows > 0) {
                notifyCalendarNetworkChange()
                return existingEventId
            }
        }

        val insertedUri = runCatching {
            resolver.insert(CalendarContract.Events.CONTENT_URI, values)
        }.getOrNull() ?: return null

        val newEventId = runCatching { ContentUris.parseId(insertedUri) }.getOrNull()
        if (newEventId != null && newEventId > 0L) {
            val reminderValues = ContentValues().apply {
                put(CalendarContract.Reminders.EVENT_ID, newEventId)
                put(CalendarContract.Reminders.MINUTES, 0)
                put(CalendarContract.Reminders.METHOD, CalendarContract.Reminders.METHOD_ALERT)
            }
            runCatching { resolver.insert(CalendarContract.Reminders.CONTENT_URI, reminderValues) }
            notifyCalendarNetworkChange()
        }
        return newEventId
    }

    fun deleteEvent(eventId: Long) {
        if (!hasCalendarPermissions() || eventId <= 0L) return
        val eventUri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, eventId)
        val deleted = runCatching { resolver.delete(eventUri, null, null) }.getOrDefault(0)
        if (deleted > 0) notifyCalendarNetworkChange()
    }

    private fun eventExistsAndNotDeleted(eventId: Long): Boolean {
        if (!hasCalendarPermissions() || eventId <= 0L) return false
        return runCatching {
            resolver.query(
                CalendarContract.Events.CONTENT_URI,
                arrayOf(CalendarContract.Events._ID),
                "${CalendarContract.Events._ID} = ? AND ${CalendarContract.Events.DELETED} = 0",
                arrayOf(eventId.toString()),
                null,
            )?.use { cursor -> cursor.moveToFirst() } ?: false
        }.getOrDefault(false)
    }

    fun ensureSyncEnabled(accountName: String?) {
        val cleanName = accountName?.trim().orEmpty()
        if (cleanName.isEmpty()) return
        runCatching {
            val account = Account(cleanName, GOOGLE_ACCOUNT_TYPE)
            ContentResolver.setIsSyncable(account, CalendarContract.AUTHORITY, 1)
            ContentResolver.setSyncAutomatically(account, CalendarContract.AUTHORITY, true)
        }
    }

    fun requestCalendarSync(accountName: String?) {
        val cleanName = accountName?.trim().orEmpty()
        if (cleanName.isEmpty()) return
        ensureSyncEnabled(cleanName)
        notifyCalendarNetworkChange()
        runCatching {
            val account = Account(cleanName, GOOGLE_ACCOUNT_TYPE)
            val extras = Bundle().apply {
                putBoolean(ContentResolver.SYNC_EXTRAS_MANUAL, true)
                putBoolean(ContentResolver.SYNC_EXTRAS_EXPEDITED, true)
                putBoolean(ContentResolver.SYNC_EXTRAS_IGNORE_BACKOFF, true)
                putBoolean(ContentResolver.SYNC_EXTRAS_IGNORE_SETTINGS, true)
            }
            ContentResolver.requestSync(account, CalendarContract.AUTHORITY, extras)
        }
    }

    @Suppress("DEPRECATION")
    private fun notifyCalendarNetworkChange() {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                resolver.notifyChange(CalendarContract.Events.CONTENT_URI, null, ContentResolver.NOTIFY_SYNC_TO_NETWORK)
            } else {
                resolver.notifyChange(CalendarContract.Events.CONTENT_URI, null, true)
            }
        }
    }

    /** Emits whenever the local Android CalendarProvider updates (e.g. background Google Calendar sync). */
    fun observeCalendarChanges(): Flow<Unit> = callbackFlow {
        if (!hasCalendarPermissions()) {
            close()
            return@callbackFlow
        }
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                trySend(Unit)
            }
        }
        val registered = runCatching {
            resolver.registerContentObserver(CalendarContract.Events.CONTENT_URI, true, observer)
            resolver.registerContentObserver(CalendarContract.Instances.CONTENT_URI, true, observer)
            true
        }.getOrDefault(false)
        awaitClose {
            if (registered) {
                runCatching { resolver.unregisterContentObserver(observer) }
            }
        }
    }

    fun buildInsertEventIntent(
        dateIso: String,
        title: String = "",
        description: String = "",
    ): Intent {
        val date = runCatching { LocalDate.parse(dateIso) }.getOrElse { LocalDate.now() }
        val startMs = date.atTime(9, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val endMs = startMs + DEFAULT_REMINDER_DURATION_MS * 2
        return Intent(Intent.ACTION_INSERT).apply {
            data = CalendarContract.Events.CONTENT_URI
            putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, startMs)
            putExtra(CalendarContract.EXTRA_EVENT_END_TIME, endMs)
            if (title.isNotBlank()) putExtra(CalendarContract.Events.TITLE, title.trim())
            if (description.isNotBlank()) putExtra(CalendarContract.Events.DESCRIPTION, description.trim())
        }
    }

    fun buildViewEventIntent(eventId: Long, startMillis: Long): Intent {
        val uri: Uri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, eventId)
        return Intent(Intent.ACTION_VIEW).apply {
            data = uri
            putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, startMillis)
        }
    }

    companion object {
        const val GOOGLE_ACCOUNT_TYPE = "com.google"
        private const val DEFAULT_REMINDER_DURATION_MS = 30 * 60 * 1_000L
    }
}

internal fun buildEventDescription(note: String): String {
    val clean = note.trim()
    return if (clean.isEmpty()) "Synced from Olive" else "$clean\n\n— Olive"
}

/** Expands query bounds slightly to include UTC-midnight all-day events across any local timezone. */
internal fun computeDayQueryBoundsMillis(date: LocalDate, zone: ZoneId): Pair<Long, Long> {
    val localStart = date.atStartOfDay(zone).toInstant().toEpochMilli()
    val localEnd = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1L
    val utcStart = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    val utcEnd = date.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli() - 1L
    return minOf(localStart, utcStart) to maxOf(localEnd, utcEnd)
}

internal fun eventFallsOnDate(
    beginMillis: Long,
    endMillis: Long,
    allDay: Boolean,
    date: LocalDate,
    zone: ZoneId,
): Boolean {
    return if (allDay) {
        val startDay = Instant.ofEpochMilli(beginMillis).atZone(ZoneOffset.UTC).toLocalDate()
        val adjustedEnd = if (endMillis > beginMillis) endMillis - 1L else beginMillis
        val endDay = Instant.ofEpochMilli(adjustedEnd).atZone(ZoneOffset.UTC).toLocalDate()
        !date.isBefore(startDay) && !date.isAfter(endDay)
    } else {
        val dayStart = date.atStartOfDay(zone).toInstant().toEpochMilli()
        val dayEndExclusive = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        beginMillis < dayEndExclusive && endMillis > dayStart
    }
}

internal fun sortCalendarsGoogleFirst(calendars: List<DeviceCalendar>): List<DeviceCalendar> {
    return calendars
        .filter { it.isWritable }
        .ifEmpty { calendars }
        .sortedWith(
            compareByDescending<DeviceCalendar> { it.accountType == GoogleCalendarSyncManager.GOOGLE_ACCOUNT_TYPE }
                .thenByDescending { it.isPrimary }
                .thenBy { it.accountName.lowercase() }
                .thenBy { it.displayName.lowercase() },
        )
}
