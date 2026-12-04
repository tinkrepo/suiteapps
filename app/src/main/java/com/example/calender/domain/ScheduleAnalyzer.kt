package com.example.calender.domain

import com.example.calender.data.model.CalendarEntry
import com.example.calender.data.model.ContextFilter
import com.example.calender.data.model.EntryStatus
import com.example.calender.data.model.EntryType
import com.example.calender.data.model.FreeWindow
import com.example.calender.data.model.OccurrenceItem
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

data class DayStreakInfo(
    val date: LocalDate,
    val occurrences: List<OccurrenceItem>,
    val plannedSpend: Double,
    val hasProtectedFreeTime: Boolean,
    val isZeroSpendDay: Boolean
)

object ScheduleAnalyzer {

    private val wakingStart = LocalTime.of(8, 0)
    private val wakingEnd = LocalTime.of(22, 0)

    fun filterEntries(entries: List<CalendarEntry>, filter: ContextFilter): List<CalendarEntry> {
        if (filter == ContextFilter.ALL) return entries
        return entries.filter { it.categoryTag == filter.category }
    }

    fun occurrencesForDate(
        entries: List<CalendarEntry>,
        date: LocalDate,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): List<OccurrenceItem> {
        val result = mutableListOf<OccurrenceItem>()
        for (entry in entries) {
            if (entry.entryType == EntryType.EXPENSE) continue
            val startDt = entry.startLocalDateTime(zoneId) ?: continue
            val endDt = entry.endLocalDateTime(zoneId) ?: startDt.plusHours(1)
            val baseDate = startDt.toLocalDate()
            val startTime = startDt.toLocalTime()
            val endTime = if (endDt.toLocalDate() == baseDate) {
                endDt.toLocalTime()
            } else {
                LocalTime.of(23, 59)
            }

            val matches = when {
                baseDate == date -> true
                entry.recurrenceRule != null && !date.isBefore(baseDate) -> {
                    matchesRecurrence(entry.recurrenceRule, baseDate, date)
                }
                else -> false
            }

            if (matches) {
                result.add(
                    OccurrenceItem(
                        entry = entry,
                        date = date,
                        startTime = if (entry.isAllDay) LocalTime.MIDNIGHT else startTime,
                        endTime = if (entry.isAllDay) LocalTime.of(23, 59) else endTime,
                        isRecurringInstance = baseDate != date
                    )
                )
            }
        }
        return result.sortedWith(compareBy<OccurrenceItem> { !it.entry.isAllDay }.thenBy { it.startTime })
    }

    private fun matchesRecurrence(rule: String, baseDate: LocalDate, targetDate: LocalDate): Boolean {
        return when {
            rule.startsWith("FREQ=DAILY", ignoreCase = true) -> true
            rule.startsWith("FREQ=WEEKLY", ignoreCase = true) ->
                baseDate.dayOfWeek == targetDate.dayOfWeek
            rule.startsWith("FREQ=MONTHLY", ignoreCase = true) -> {
                val byMonthDay = Regex("BYMONTHDAY=(\\d+)")
                    .find(rule)?.groupValues?.get(1)?.toIntOrNull()
                    ?: baseDate.dayOfMonth
                val effectiveDay = byMonthDay.coerceAtMost(targetDate.lengthOfMonth())
                targetDate.dayOfMonth == effectiveDay
            }
            else -> false
        }
    }

    fun findFreeWindows(
        occurrences: List<OccurrenceItem>,
        date: LocalDate,
        minMinutes: Int = 120
    ): List<FreeWindow> {
        val timedBlocks = occurrences
            .filter { !it.entry.isAllDay && it.entry.status != EntryStatus.COMPLETED }
            .map { occ ->
                val s = maxOf(wakingStart, occ.bufferBeforeStart)
                val e = minOf(wakingEnd, occ.bufferAfterEnd)
                s to e
            }
            .filter { it.second.isAfter(it.first) }
            .sortedBy { it.first }

        val merged = mutableListOf<Pair<LocalTime, LocalTime>>()
        for (block in timedBlocks) {
            if (merged.isEmpty()) {
                merged.add(block)
            } else {
                val last = merged.last()
                if (!block.first.isAfter(last.second)) {
                    merged[merged.lastIndex] = last.first to maxOf(last.second, block.second)
                } else {
                    merged.add(block)
                }
            }
        }

        val windows = mutableListOf<FreeWindow>()
        var cursor = wakingStart
        for ((busyStart, busyEnd) in merged) {
            if (busyStart.isAfter(cursor)) {
                val mins = Duration.between(cursor, busyStart).toMinutes().toInt()
                if (mins >= minMinutes) {
                    windows.add(FreeWindow(date, cursor, busyStart, mins))
                }
            }
            if (busyEnd.isAfter(cursor)) {
                cursor = busyEnd
            }
        }
        if (wakingEnd.isAfter(cursor)) {
            val mins = Duration.between(cursor, wakingEnd).toMinutes().toInt()
            if (mins >= minMinutes) {
                windows.add(FreeWindow(date, cursor, wakingEnd, mins))
            }
        }
        return windows
    }

    fun findNextOpenSlot(
        allEntries: List<CalendarEntry>,
        targetDate: LocalDate,
        durationMinutes: Long = 60,
        preferredStart: LocalTime = LocalTime.of(9, 0),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Pair<LocalTime, LocalTime> {
        val safeDuration = durationMinutes.coerceIn(15L, 720L)
        val occurrences = occurrencesForDate(allEntries, targetDate, zoneId)
        val windows = findFreeWindows(occurrences, targetDate, minMinutes = safeDuration.toInt())

        val preferredWindow = windows.firstOrNull {
            !it.endTime.minusMinutes(safeDuration).isBefore(preferredStart)
        }
        if (preferredWindow != null) {
            val start = maxOf(preferredStart, preferredWindow.startTime)
            val clampedStart = if (start.plusMinutes(safeDuration).isAfter(preferredWindow.endTime)) {
                preferredWindow.startTime
            } else {
                start
            }
            return clampedStart to clampedStart.plusMinutes(safeDuration)
        }

        val anyFitWindow = windows.firstOrNull()
        if (anyFitWindow != null) {
            return anyFitWindow.startTime to anyFitWindow.startTime.plusMinutes(safeDuration)
        }

        // No gap fits full duration: use largest open gap >= 15m, or place after last event
        val largestGap = findFreeWindows(occurrences, targetDate, minMinutes = 15)
            .maxByOrNull { it.durationMinutes }
        if (largestGap != null) {
            val cappedEnd = minOf(largestGap.startTime.plusMinutes(safeDuration), LocalTime.of(23, 0))
            return largestGap.startTime to cappedEnd
        }

        val lastEnd = occurrences
            .filter { !it.entry.isAllDay && it.entry.status != EntryStatus.COMPLETED }
            .maxOfOrNull { it.bufferAfterEnd }
        val fallbackStart = if (lastEnd != null && lastEnd.isBefore(LocalTime.of(22, 0))) {
            maxOf(preferredStart, lastEnd)
        } else {
            preferredStart
        }
        val fallbackEnd = if (fallbackStart.plusMinutes(safeDuration).isAfter(LocalTime.of(23, 59))) {
            LocalTime.of(23, 59)
        } else {
            fallbackStart.plusMinutes(safeDuration)
        }
        return fallbackStart to fallbackEnd
    }

    fun buildShareableAvailabilityText(
        allEntries: List<CalendarEntry>,
        startDate: LocalDate = LocalDate.now(),
        daysCount: Int = 4,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String {
        val dayFmt = DateTimeFormatter.ofPattern("EEE, MMM d")
        val timeFmt = DateTimeFormatter.ofPattern("h:mm a")
        val snippets = mutableListOf<String>()

        for (offset in 0 until daysCount) {
            val day = startDate.plusDays(offset.toLong())
            val occs = occurrencesForDate(allEntries, day, zoneId)
            val windows = findFreeWindows(occs, day, minMinutes = 90)
            if (windows.isNotEmpty()) {
                val top = windows.take(2).joinToString(" & ") { w ->
                    "${w.startTime.format(timeFmt)}–${w.endTime.format(timeFmt)}"
                }
                snippets.add("${day.format(dayFmt)}: $top")
            }
        }
        return if (snippets.isEmpty()) {
            "I'm fully booked over the next $daysCount days."
        } else {
            "I'm free:\n" + snippets.joinToString("\n")
        }
    }

    fun buildDayStreakInfo(
        entries: List<CalendarEntry>,
        date: LocalDate,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): DayStreakInfo {
        val occs = occurrencesForDate(entries, date, zoneId)
        val spend = occs.sumOf { it.entry.plannedAmount }
        val freeWindows = findFreeWindows(occs, date, minMinutes = 120)
        return DayStreakInfo(
            date = date,
            occurrences = occs,
            plannedSpend = spend,
            hasProtectedFreeTime = freeWindows.isNotEmpty(),
            isZeroSpendDay = spend <= 0.0
        )
    }

    fun upcomingMilestones(
        entries: List<CalendarEntry>,
        today: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): List<Pair<CalendarEntry, Long>> {
        return entries
            .filter { it.isMilestone && it.startTimeMillis != null && it.status != EntryStatus.COMPLETED }
            .mapNotNull { entry ->
                val date = entry.startLocalDateTime(zoneId)?.toLocalDate() ?: return@mapNotNull null
                val days = Duration.between(today.atStartOfDay(), date.atStartOfDay()).toDays()
                if (days >= 0) entry to days else null
            }
            .sortedBy { it.second }
    }
}
