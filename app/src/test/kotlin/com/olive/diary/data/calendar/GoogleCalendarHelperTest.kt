package com.olive.diary.data.calendar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

class GoogleCalendarHelperTest {

    @Test
    fun allDayEvents_matchExactUtcCalendarDayWithoutSpillingAcrossTimezones() {
        val zone = ZoneId.of("Asia/Kolkata")
        val targetDate = LocalDate.of(2027, 1, 15)
        val beginUtc = targetDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val endUtc = targetDate.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

        assertTrue(eventFallsOnDate(beginUtc, endUtc, allDay = true, date = targetDate, zone = zone))
        assertFalse(eventFallsOnDate(beginUtc, endUtc, allDay = true, date = targetDate.minusDays(1), zone = zone))
        assertFalse(eventFallsOnDate(beginUtc, endUtc, allDay = true, date = targetDate.plusDays(1), zone = zone))
    }

    @Test
    fun timedEvents_matchLocalDayOverlapOnly() {
        val zone = ZoneId.of("America/New_York")
        val date = LocalDate.of(2027, 3, 10)
        val start = date.atTime(9, 0).atZone(zone).toInstant().toEpochMilli()
        val end = date.atTime(10, 30).atZone(zone).toInstant().toEpochMilli()

        assertTrue(eventFallsOnDate(start, end, allDay = false, date = date, zone = zone))
        assertFalse(eventFallsOnDate(start, end, allDay = false, date = date.plusDays(1), zone = zone))

        val (boundsStart, boundsEnd) = computeDayQueryBoundsMillis(date, zone)
        assertTrue(boundsStart <= start)
        assertTrue(boundsEnd >= end)
    }

    @Test
    fun sortCalendars_prioritizesWritableGoogleAndPrimaryFirst() {
        val localCal = DeviceCalendar(1L, "Local", "LOCAL", "Phone", isPrimary = true, isWritable = true)
        val googleSecondary = DeviceCalendar(2L, "user@gmail.com", "com.google", "Work", isPrimary = false, isWritable = true)
        val googlePrimary = DeviceCalendar(3L, "user@gmail.com", "com.google", "Personal", isPrimary = true, isWritable = true)
        val readOnlyHoliday = DeviceCalendar(4L, "holidays@google.com", "com.google", "Holidays", isPrimary = false, isWritable = false)

        val sorted = sortCalendarsGoogleFirst(listOf(localCal, readOnlyHoliday, googleSecondary, googlePrimary))
        assertEquals(listOf(3L, 2L, 1L), sorted.map { it.calendarId })
    }

    @Test
    fun buildEventDescription_formatsCleanly() {
        assertEquals("Synced from Olive", buildEventDescription("   "))
        assertEquals("Call dentist\n\n— Olive", buildEventDescription("  Call dentist  "))
    }
}
