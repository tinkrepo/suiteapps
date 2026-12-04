package com.example.calender

import com.example.calender.data.model.CalendarEntry
import com.example.calender.data.model.CategoryTag
import com.example.calender.data.model.EntryType
import com.example.calender.domain.ScheduleAnalyzer
import com.example.calender.domain.SmartInputParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

class SmartCalendarUnitTest {

    private val refDate = LocalDate.of(2026, 12, 4)

    @Test
    fun parseSmartInput_threeHoursFromThreePm() {
        val parsed = SmartInputParser.parse("3hrs music session from 3pm", refDate)
        assertEquals("music session", parsed.title)
        assertEquals(refDate, parsed.date)
        assertEquals(LocalTime.of(15, 0), parsed.startTime)
        assertEquals(LocalTime.of(18, 0), parsed.endTime)
        assertEquals(180L, parsed.durationMinutes)
    }

    @Test
    fun parseSmartInput_combinedHourMinDurationAndMonthDate() {
        val parsed = SmartInputParser.parse("1h 30m guitar practice Dec 15 at 5pm", refDate)
        assertEquals("guitar practice", parsed.title)
        assertEquals(LocalDate.of(2026, 12, 15), parsed.date)
        assertEquals(LocalTime.of(17, 0), parsed.startTime)
        assertEquals(LocalTime.of(18, 30), parsed.endTime)
        assertEquals(90L, parsed.durationMinutes)
    }

    @Test
    fun parseSmartInput_ambiguousAmPmRangeAndNonTimeHyphen() {
        val rangeParsed = SmartInputParser.parse("Workshop 11-2pm", refDate)
        assertEquals(LocalTime.of(11, 0), rangeParsed.startTime)
        assertEquals(LocalTime.of(14, 0), rangeParsed.endTime)

        val chapterTask = SmartInputParser.parse("Read chapters 2-4", refDate)
        assertEquals("Read chapters 2-4", chapterTask.title)
        assertEquals(EntryType.TASK, chapterTask.entryType)
        assertNull(chapterTask.startTime)
    }

    @Test
    fun parseSmartInput_dentistAt4Pm() {
        val parsed = SmartInputParser.parse("Dentist at 4 PM", refDate)
        assertEquals("Dentist", parsed.title)
        assertEquals(refDate, parsed.date)
        assertEquals(LocalTime.of(16, 0), parsed.startTime)
        assertEquals(LocalTime.of(17, 0), parsed.endTime)
        assertEquals(CategoryTag.HEALTH, parsed.categoryTag)
        assertTrue(parsed.hasTravelBuffer)
    }

    @Test
    fun parseSmartInput_teamSyncTomorrowRange() {
        val parsed = SmartInputParser.parse("Team sync tomorrow 11am-12pm", refDate)
        assertEquals("Team sync", parsed.title)
        assertEquals(refDate.plusDays(1), parsed.date)
        assertEquals(LocalTime.of(11, 0), parsed.startTime)
        assertEquals(LocalTime.of(12, 0), parsed.endTime)
        assertEquals(CategoryTag.WORK, parsed.categoryTag)
    }

    @Test
    fun parseSmartInput_monthlyRentWithInrCost() {
        val parsed = SmartInputParser.parse("Pay rent 1st of every month ₹15,000", refDate)
        assertEquals("Pay rent", parsed.title)
        assertEquals("FREQ=MONTHLY;BYMONTHDAY=1", parsed.recurrenceRule)
        assertEquals(15000.0, parsed.plannedAmount, 0.01)
        assertEquals(CategoryTag.BILLS, parsed.categoryTag)
        assertTrue(parsed.isAllDay)
    }

    @Test
    fun parseSmartInput_unscheduledInboxTask() {
        val parsed = SmartInputParser.parse("Buy coffee beans todo", refDate)
        assertEquals("Buy coffee beans", parsed.title)
        assertEquals(EntryType.TASK, parsed.entryType)
        assertNull(parsed.date)
        assertNull(parsed.startTime)
    }

    @Test
    fun scheduleAnalyzer_recurrenceAndFreeWindows() {
        val zone = ZoneId.of("UTC")
        val rentStart = LocalDate.of(2026, 11, 1).atTime(9, 0).atZone(zone).toInstant().toEpochMilli()
        val rent = CalendarEntry(
            title = "Pay rent",
            startTimeMillis = rentStart,
            endTimeMillis = rentStart + 3600_000,
            isAllDay = true,
            recurrenceRule = "FREQ=MONTHLY;BYMONTHDAY=1",
            categoryTag = CategoryTag.BILLS,
            plannedAmount = 15000.0
        )
        val meetingStart = LocalDate.of(2026, 12, 1).atTime(10, 0).atZone(zone).toInstant().toEpochMilli()
        val meeting = CalendarEntry(
            title = "Morning Sync",
            startTimeMillis = meetingStart,
            endTimeMillis = meetingStart + 3600_000,
            hasTravelBuffer = true,
            bufferMinutes = 15
        )

        val occs = ScheduleAnalyzer.occurrencesForDate(
            listOf(rent, meeting),
            LocalDate.of(2026, 12, 1),
            zone
        )
        assertEquals(2, occs.size)

        val freeWindows = ScheduleAnalyzer.findFreeWindows(occs, LocalDate.of(2026, 12, 1), minMinutes = 120)
        val afternoon = freeWindows.firstOrNull { it.startTime == LocalTime.of(11, 15) }
        assertNotNull(afternoon)
        assertEquals(LocalTime.of(22, 0), afternoon?.endTime)
    }

    @Test
    fun scheduleAnalyzer_findNextOpenSlotPreservesLongDuration() {
        val zone = ZoneId.of("UTC")
        val day = LocalDate.of(2026, 12, 5)
        val busy = CalendarEntry(
            title = "Morning Block",
            startTimeMillis = day.atTime(9, 0).atZone(zone).toInstant().toEpochMilli(),
            endTimeMillis = day.atTime(10, 30).atZone(zone).toInstant().toEpochMilli()
        )
        val (start, end) = ScheduleAnalyzer.findNextOpenSlot(
            allEntries = listOf(busy),
            targetDate = day,
            durationMinutes = 180,
            zoneId = zone
        )
        assertEquals(LocalTime.of(10, 30), start)
        assertEquals(LocalTime.of(13, 30), end)
    }
}
