package com.example.calender.domain

import com.example.calender.data.model.CalendarEntry
import com.example.calender.data.model.CategoryTag
import com.example.calender.data.model.EnergyTag
import com.example.calender.data.model.EntryType
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.Month
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.roundToLong

data class ParsedSmartInput(
    val title: String,
    val entryType: EntryType,
    val date: LocalDate?,
    val startTime: LocalTime?,
    val endTime: LocalTime?,
    val durationMinutes: Long,
    val isAllDay: Boolean,
    val recurrenceRule: String?,
    val categoryTag: CategoryTag,
    val energyTag: EnergyTag,
    val plannedAmount: Double,
    val hasTravelBuffer: Boolean
) {
    fun toCalendarEntry(
        overrideBuffer: Boolean? = null,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): CalendarEntry {
        val useBuffer = overrideBuffer ?: hasTravelBuffer
        val startMillis = if (date != null && (startTime != null || isAllDay)) {
            val time = startTime ?: LocalTime.of(9, 0)
            date.atTime(time).atZone(zoneId).toInstant().toEpochMilli()
        } else {
            null
        }
        val endMillis = if (startMillis != null && date != null) {
            val endT = endTime ?: (startTime?.plusMinutes(durationMinutes) ?: LocalTime.of(10, 0))
            val endDate = if (startTime != null && !endT.isAfter(startTime)) date.plusDays(1) else date
            endDate.atTime(endT).atZone(zoneId).toInstant().toEpochMilli()
        } else {
            null
        }
        return CalendarEntry(
            title = title.ifBlank { "Untitled" },
            entryType = if (startMillis == null) EntryType.TASK else entryType,
            startTimeMillis = startMillis,
            endTimeMillis = endMillis,
            isAllDay = isAllDay,
            recurrenceRule = recurrenceRule,
            categoryTag = categoryTag,
            energyTag = energyTag,
            plannedAmount = plannedAmount,
            hasTravelBuffer = useBuffer && startMillis != null && !isAllDay,
            bufferMinutes = 15
        )
    }
}

/**
 * Zero-latency, offline natural-language scheduler.
 * Supports:
 *  - Times & ranges: "4pm", "from 3pm", "11am-12pm", "11-2pm", "14:30"
 *  - Durations: "3hrs music session from 3pm", "45 mins call at 10am", "1h 30m gym 6pm", "1.5hr study"
 *  - Dates: "today", "tomorrow", "mon/friday/next monday", "Dec 15", "15 Dec", "in 3 days"
 *  - Recurrence: "1st of every month", "daily", "weekly", "monthly"
 *  - Cost & tags: "₹1,200", "Rs 500", "$45", "#work", "+buffer"
 */
object SmartInputParser {

    private val currencyRegex = Regex(
        pattern = "(?:₹|\\$|\\b(?:rs\\.?|inr))\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)",
        option = RegexOption.IGNORE_CASE
    )
    private val combinedDurationRegex = Regex(
        pattern = "(?:\\bfor\\s+)?\\b(\\d+(?:\\.\\d+)?)\\s*(?:hours?|hrs?|hr|h)\\s*(?:and\\s+)?(\\d+)\\s*(?:minutes?|mins?|min|m)\\b",
        option = RegexOption.IGNORE_CASE
    )
    private val hoursDurationRegex = Regex(
        pattern = "(?:\\bfor\\s+)?\\b(\\d+(?:\\.\\d+)?)\\s*(?:hours?|hrs?|hr|h)\\b",
        option = RegexOption.IGNORE_CASE
    )
    private val minsDurationRegex = Regex(
        pattern = "(?:\\bfor\\s+)?\\b(\\d+)\\s*(?:minutes?|mins?|min|(?<=\\d)\\s*m)\\b",
        option = RegexOption.IGNORE_CASE
    )
    // Requires at least one am/pm or :mm so "chapters 2-4" is not parsed as a time range.
    private val timeRangeRegex = Regex(
        pattern = "(?:\\bfrom\\s+|\\bbetween\\s+)?\\b(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm)?\\s*(?:-|to|–)\\s*(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm)?\\b",
        option = RegexOption.IGNORE_CASE
    )
    private val singleTimeRegex = Regex(
        pattern = "(?:\\b(?:at|from)\\s+)?(?:\\b(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm)\\b|\\b([01]?\\d|2[0-3]):([0-5]\\d)\\b)",
        option = RegexOption.IGNORE_CASE
    )
    private val monthlyDayRegex = Regex(
        pattern = "\\b(\\d{1,2})(?:st|nd|rd|th)?\\s+of\\s+every\\s+month\\b",
        option = RegexOption.IGNORE_CASE
    )
    private val inDaysRegex = Regex(
        pattern = "\\bin\\s+(\\d+)\\s+days?\\b",
        option = RegexOption.IGNORE_CASE
    )
    private val hashtagRegex = Regex("#(\\w+)")

    fun parse(rawInput: String, referenceDate: LocalDate = LocalDate.now()): ParsedSmartInput {
        var working = rawInput.trim()

        // 1. Extract buffer flag
        val explicitBuffer = working.contains("+buffer", ignoreCase = true) ||
            working.contains("with buffer", ignoreCase = true)
        working = working
            .replace(Regex("\\+buffer\\b", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\bwith buffer\\b", RegexOption.IGNORE_CASE), "")

        // 2. Extract currency / planned cost
        var plannedAmount = 0.0
        currencyRegex.find(working)?.let { match ->
            val cleanNumber = match.groupValues[1].replace(",", "")
            plannedAmount = cleanNumber.toDoubleOrNull() ?: 0.0
            working = working.removeRange(match.range)
        }

        // 3. Extract hashtags
        var explicitCategory: CategoryTag? = null
        val hashtags = hashtagRegex.findAll(working).toList()
        for (tag in hashtags.reversed()) {
            when (tag.groupValues[1].lowercase(Locale.ROOT)) {
                "work", "college", "study", "office" -> explicitCategory = CategoryTag.WORK
                "personal", "home", "life" -> explicitCategory = CategoryTag.PERSONAL
                "health", "gym", "fitness", "doctor" -> explicitCategory = CategoryTag.HEALTH
                "bill", "bills", "rent", "finance" -> explicitCategory = CategoryTag.BILLS
            }
            working = working.removeRange(tag.range)
        }

        // 4. Extract recurrence
        var recurrenceRule: String? = null
        var parsedDate: LocalDate? = null
        var isAllDay = false

        monthlyDayRegex.find(working)?.let { match ->
            val dom = (match.groupValues[1].toIntOrNull() ?: 1).coerceIn(1, 28)
            recurrenceRule = "FREQ=MONTHLY;BYMONTHDAY=$dom"
            parsedDate = if (referenceDate.dayOfMonth <= dom) {
                referenceDate.withDayOfMonth(dom)
            } else {
                referenceDate.plusMonths(1).withDayOfMonth(dom)
            }
            working = working.removeRange(match.range)
        }

        if (recurrenceRule == null) {
            when {
                working.contains(Regex("\\b(every\\s*day|daily)\\b", RegexOption.IGNORE_CASE)) -> {
                    recurrenceRule = "FREQ=DAILY"
                    parsedDate = referenceDate
                    working = working.replace(Regex("\\b(every\\s*day|daily)\\b", RegexOption.IGNORE_CASE), "")
                }
                working.contains(Regex("\\b(every\\s*week|weekly)\\b", RegexOption.IGNORE_CASE)) -> {
                    recurrenceRule = "FREQ=WEEKLY"
                    parsedDate = referenceDate
                    working = working.replace(Regex("\\b(every\\s*week|weekly)\\b", RegexOption.IGNORE_CASE), "")
                }
                working.contains(Regex("\\b(every\\s*month|monthly)\\b", RegexOption.IGNORE_CASE)) -> {
                    recurrenceRule = "FREQ=MONTHLY;BYMONTHDAY=${referenceDate.dayOfMonth.coerceAtMost(28)}"
                    parsedDate = referenceDate
                    working = working.replace(Regex("\\b(every\\s*month|monthly)\\b", RegexOption.IGNORE_CASE), "")
                }
            }
        }

        // 5. Extract duration (e.g., "3hrs", "2 hours", "1h 30m", "45 mins")
        var parsedDurationMinutes: Long? = null
        combinedDurationRegex.find(working)?.let { match ->
            val hours = match.groupValues[1].toDoubleOrNull() ?: 0.0
            val mins = match.groupValues[2].toLongOrNull() ?: 0L
            val total = (hours * 60.0).roundToLong() + mins
            if (total in 5..720) {
                parsedDurationMinutes = total
                working = working.removeRange(match.range)
            }
        }
        if (parsedDurationMinutes == null) {
            hoursDurationRegex.find(working)?.let { match ->
                val hours = match.groupValues[1].toDoubleOrNull()
                if (hours != null) {
                    val total = (hours * 60.0).roundToLong()
                    if (total in 5..720) {
                        parsedDurationMinutes = total
                        working = working.removeRange(match.range)
                    }
                }
            }
        }
        if (parsedDurationMinutes == null) {
            minsDurationRegex.find(working)?.let { match ->
                val mins = match.groupValues[1].toLongOrNull()
                if (mins != null && mins in 5..720) {
                    parsedDurationMinutes = mins
                    working = working.removeRange(match.range)
                }
            }
        }

        // 6. Extract relative or explicit dates
        if (parsedDate == null) {
            when {
                working.contains(Regex("\\bday after tomorrow\\b", RegexOption.IGNORE_CASE)) -> {
                    parsedDate = referenceDate.plusDays(2)
                    working = working.replace(Regex("\\bday after tomorrow\\b", RegexOption.IGNORE_CASE), "")
                }
                working.contains(Regex("\\btomorrow\\b|\\btmrw\\b", RegexOption.IGNORE_CASE)) -> {
                    parsedDate = referenceDate.plusDays(1)
                    working = working.replace(Regex("\\btomorrow\\b|\\btmrw\\b", RegexOption.IGNORE_CASE), "")
                }
                working.contains(Regex("\\btoday\\b", RegexOption.IGNORE_CASE)) -> {
                    parsedDate = referenceDate
                    working = working.replace(Regex("\\btoday\\b", RegexOption.IGNORE_CASE), "")
                }
                inDaysRegex.containsMatchIn(working) -> {
                    val m = inDaysRegex.find(working)!!
                    val days = (m.groupValues[1].toLongOrNull() ?: 0L).coerceIn(0L, 365L)
                    parsedDate = referenceDate.plusDays(days)
                    working = working.removeRange(m.range)
                }
                else -> {
                    val monthDateResult = extractMonthDate(working, referenceDate)
                    if (monthDateResult != null) {
                        parsedDate = monthDateResult.first
                        working = monthDateResult.second
                    } else {
                        val weekdayResult = extractWeekday(working, referenceDate)
                        if (weekdayResult != null) {
                            parsedDate = weekdayResult.first
                            working = weekdayResult.second
                        }
                    }
                }
            }
        }

        // 7. Extract time range or single time
        var startTime: LocalTime? = null
        var endTime: LocalTime? = null
        val durationToApply = parsedDurationMinutes ?: 60L

        val rangeMatch = timeRangeRegex.find(working)
        val hasTimeMarker = rangeMatch != null && (
            rangeMatch.groupValues[2].isNotEmpty() ||
                rangeMatch.groupValues[3].isNotEmpty() ||
                rangeMatch.groupValues[5].isNotEmpty() ||
                rangeMatch.groupValues[6].isNotEmpty()
            )
        if (rangeMatch != null && hasTimeMarker) {
            val h1 = rangeMatch.groupValues[1].toIntOrNull()
            val m1 = rangeMatch.groupValues[2].toIntOrNull() ?: 0
            val ap1 = rangeMatch.groupValues[3].lowercase(Locale.ROOT)
            val h2 = rangeMatch.groupValues[4].toIntOrNull()
            val m2 = rangeMatch.groupValues[5].toIntOrNull() ?: 0
            val ap2 = rangeMatch.groupValues[6].lowercase(Locale.ROOT)

            if (h1 != null && h2 != null) {
                val (resolvedAp1, resolvedAp2) = resolveRangeAmPm(h1, ap1, h2, ap2)
                startTime = toLocalTime(h1, m1, resolvedAp1)
                endTime = toLocalTime(h2, m2, resolvedAp2)
                working = working.removeRange(rangeMatch.range)
            }
        } else {
            val singleMatch = singleTimeRegex.find(working)
            if (singleMatch != null) {
                if (singleMatch.groupValues[1].isNotEmpty()) {
                    val h = singleMatch.groupValues[1].toIntOrNull()
                    val m = singleMatch.groupValues[2].toIntOrNull() ?: 0
                    val ap = singleMatch.groupValues[3].lowercase(Locale.ROOT)
                    if (h != null) {
                        startTime = toLocalTime(h, m, ap)
                        endTime = startTime.plusMinutes(durationToApply)
                        working = working.removeRange(singleMatch.range)
                    }
                } else if (singleMatch.groupValues[4].isNotEmpty()) {
                    val h = singleMatch.groupValues[4].toIntOrNull()
                    val m = singleMatch.groupValues[5].toIntOrNull() ?: 0
                    if (h != null) {
                        startTime = LocalTime.of(h.coerceIn(0, 23), m.coerceIn(0, 59))
                        endTime = startTime.plusMinutes(durationToApply)
                        working = working.removeRange(singleMatch.range)
                    }
                }
            }
        }

        val finalDurationMinutes = if (startTime != null && endTime != null) {
            val mins = java.time.Duration.between(startTime, endTime).toMinutes()
            if (mins > 0) mins else (24 * 60 + mins)
        } else {
            durationToApply
        }

        // 8. Determine task vs event & fallback date
        val looksLikeTodo = working.contains(Regex("\\btodo\\b|\\btask\\b|\\binbox\\b", RegexOption.IGNORE_CASE))
        working = working.replace(Regex("\\btodo\\b|\\btask\\b|\\binbox\\b", RegexOption.IGNORE_CASE), "")

        if (startTime != null && parsedDate == null) {
            parsedDate = referenceDate
        }
        if (recurrenceRule != null && startTime == null) {
            isAllDay = true
        }
        if (working.contains(Regex("\\ball\\s*day\\b", RegexOption.IGNORE_CASE))) {
            isAllDay = true
            if (parsedDate == null) parsedDate = referenceDate
            working = working.replace(Regex("\\ball\\s*day\\b", RegexOption.IGNORE_CASE), "")
        }

        val entryType = when {
            looksLikeTodo || (startTime == null && parsedDate == null && recurrenceRule == null) -> EntryType.TASK
            else -> EntryType.EVENT
        }

        // Clean leftover connectors/punctuation
        val cleanedTitle = working
            .replace(Regex("\\s+"), " ")
            .trim()
            .replace(Regex("^(?:at|from|on|for|-|,)\\s+", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\s+(?:at|from|on|for|-|,)$", RegexOption.IGNORE_CASE), "")
            .trim()

        val inferredCategory = explicitCategory ?: inferCategory(cleanedTitle)
        val inferredEnergy = inferEnergy(cleanedTitle, inferredCategory)
        val inferredBuffer = explicitBuffer || shouldSuggestBuffer(cleanedTitle, inferredCategory)

        return ParsedSmartInput(
            title = cleanedTitle.ifBlank { rawInput.trim() },
            entryType = entryType,
            date = parsedDate,
            startTime = startTime,
            endTime = endTime,
            durationMinutes = finalDurationMinutes,
            isAllDay = isAllDay,
            recurrenceRule = recurrenceRule,
            categoryTag = inferredCategory,
            energyTag = inferredEnergy,
            plannedAmount = plannedAmount,
            hasTravelBuffer = inferredBuffer
        )
    }

    private fun resolveRangeAmPm(
        h1: Int,
        ap1: String,
        h2: Int,
        ap2: String
    ): Pair<String, String> {
        return when {
            ap1.isNotEmpty() && ap2.isNotEmpty() -> ap1 to ap2
            ap1.isEmpty() && ap2 == "pm" && h1 in 1..11 && h1 > h2 -> "am" to "pm"
            ap1.isEmpty() && ap2.isNotEmpty() -> ap2 to ap2
            ap2.isEmpty() && ap1 == "am" && h2 in 1..11 && h2 < h1 -> "am" to "pm"
            ap2.isEmpty() && ap1.isNotEmpty() -> ap1 to ap1
            else -> ap1 to ap2
        }
    }

    private fun extractMonthDate(text: String, referenceDate: LocalDate): Pair<LocalDate, String>? {
        val months = mapOf(
            "jan" to Month.JANUARY, "january" to Month.JANUARY,
            "feb" to Month.FEBRUARY, "february" to Month.FEBRUARY,
            "mar" to Month.MARCH, "march" to Month.MARCH,
            "apr" to Month.APRIL, "april" to Month.APRIL,
            "may" to Month.MAY,
            "jun" to Month.JUNE, "june" to Month.JUNE,
            "jul" to Month.JULY, "july" to Month.JULY,
            "aug" to Month.AUGUST, "august" to Month.AUGUST,
            "sep" to Month.SEPTEMBER, "sept" to Month.SEPTEMBER, "september" to Month.SEPTEMBER,
            "oct" to Month.OCTOBER, "october" to Month.OCTOBER,
            "nov" to Month.NOVEMBER, "november" to Month.NOVEMBER,
            "dec" to Month.DECEMBER, "december" to Month.DECEMBER
        )
        val monthPattern = months.keys.joinToString("|")
        val regexA = Regex("\\b(?:on\\s+)?($monthPattern)\\s+(\\d{1,2})(?:st|nd|rd|th)?\\b", RegexOption.IGNORE_CASE)
        val regexB = Regex("\\b(?:on\\s+)?(\\d{1,2})(?:st|nd|rd|th)?\\s+($monthPattern)\\b", RegexOption.IGNORE_CASE)

        regexA.find(text)?.let { m ->
            val month = months[m.groupValues[1].lowercase(Locale.ROOT)] ?: return null
            val day = (m.groupValues[2].toIntOrNull() ?: return null).coerceIn(1, month.length(referenceDate.isLeapYear))
            var candidate = LocalDate.of(referenceDate.year, month, day)
            if (candidate.isBefore(referenceDate.minusDays(30))) {
                candidate = candidate.plusYears(1)
            }
            return candidate to text.removeRange(m.range)
        }
        regexB.find(text)?.let { m ->
            val day = m.groupValues[1].toIntOrNull() ?: return null
            val month = months[m.groupValues[2].lowercase(Locale.ROOT)] ?: return null
            val clampedDay = day.coerceIn(1, month.length(referenceDate.isLeapYear))
            var candidate = LocalDate.of(referenceDate.year, month, clampedDay)
            if (candidate.isBefore(referenceDate.minusDays(30))) {
                candidate = candidate.plusYears(1)
            }
            return candidate to text.removeRange(m.range)
        }
        return null
    }

    private fun extractWeekday(text: String, referenceDate: LocalDate): Pair<LocalDate, String>? {
        val map = listOf(
            "monday|mon" to DayOfWeek.MONDAY,
            "tuesday|tue|tues" to DayOfWeek.TUESDAY,
            "wednesday|wed" to DayOfWeek.WEDNESDAY,
            "thursday|thu|thur|thurs" to DayOfWeek.THURSDAY,
            "friday|fri" to DayOfWeek.FRIDAY,
            "saturday|sat" to DayOfWeek.SATURDAY,
            "sunday|sun" to DayOfWeek.SUNDAY
        )
        for ((pattern, dow) in map) {
            val regex = Regex("\\b(?:next\\s+|on\\s+)?($pattern)\\b", RegexOption.IGNORE_CASE)
            val match = regex.find(text)
            if (match != null) {
                val isNext = match.value.contains("next", ignoreCase = true)
                val target = if (isNext) {
                    referenceDate.with(TemporalAdjusters.next(dow))
                } else {
                    referenceDate.with(TemporalAdjusters.nextOrSame(dow))
                }
                return target to text.removeRange(match.range)
            }
        }
        return null
    }

    private fun toLocalTime(hourRaw: Int, minute: Int, amPm: String): LocalTime {
        var h = hourRaw.coerceIn(0, 23)
        if (amPm == "pm" && h < 12) h += 12
        if (amPm == "am" && h == 12) h = 0
        return LocalTime.of(h.coerceIn(0, 23), minute.coerceIn(0, 59))
    }

    private fun inferCategory(title: String): CategoryTag {
        val lower = title.lowercase(Locale.ROOT)
        return when {
            listOf("rent", "bill", "electricity", "wifi", "emi", "tax", "invoice", "pay ").any { it in lower } ->
                CategoryTag.BILLS
            listOf("gym", "dentist", "doctor", "run", "yoga", "workout", "med", "therapy", "stretch").any { it in lower } ->
                CategoryTag.HEALTH
            listOf("sync", "meeting", "standup", "client", "sprint", "review", "exam", "class", "lecture", "deck", "deploy").any { it in lower } ->
                CategoryTag.WORK
            else -> CategoryTag.PERSONAL
        }
    }

    private fun inferEnergy(title: String, category: CategoryTag): EnergyTag {
        val lower = title.lowercase(Locale.ROOT)
        return when {
            listOf("dinner", "coffee", "lunch", "party", "sync", "call", "friends", "meeting").any { it in lower } ->
                EnergyTag.SOCIAL
            listOf("deep", "study", "code", "gym", "workout", "exam", "focus", "design", "music", "practice").any { it in lower } || category == CategoryTag.WORK ->
                EnergyTag.HIGH_FOCUS
            listOf("rent", "groceries", "laundry", "dentist", "stretch", "rest").any { it in lower } ->
                EnergyTag.LOW_ENERGY
            else -> EnergyTag.NEUTRAL
        }
    }

    private fun shouldSuggestBuffer(title: String, category: CategoryTag): Boolean {
        val lower = title.lowercase(Locale.ROOT)
        return listOf("dentist", "doctor", "flight", "dinner", "airport", "office", "lunch").any { it in lower } ||
            category == CategoryTag.HEALTH && "stretch" !in lower && "home" !in lower
    }
}
