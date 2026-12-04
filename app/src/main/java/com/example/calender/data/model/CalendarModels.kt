package com.example.calender.data.model

import androidx.compose.runtime.Immutable
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.util.UUID

enum class EntryType(val dbValue: String) {
    EVENT("event"),
    TASK("task"),
    EXPENSE("expense"); // Reserved for seamless expense tracker merger

    companion object {
        fun fromDb(value: String?): EntryType =
            entries.firstOrNull { it.dbValue.equals(value, ignoreCase = true) } ?: EVENT
    }
}

enum class EntryStatus(val dbValue: String) {
    PENDING("pending"),
    COMPLETED("completed"),
    SNOOZED("snoozed");

    companion object {
        fun fromDb(value: String?): EntryStatus =
            entries.firstOrNull { it.dbValue.equals(value, ignoreCase = true) } ?: PENDING
    }
}

enum class CategoryTag(val label: String, val dbValue: String) {
    WORK("Work/College", "Work"),
    PERSONAL("Personal", "Personal"),
    HEALTH("Health", "Health"),
    BILLS("Bills & Deadlines", "Bills");

    companion object {
        fun fromDb(value: String?): CategoryTag =
            entries.firstOrNull {
                it.dbValue.equals(value, ignoreCase = true) ||
                    it.label.equals(value, ignoreCase = true)
            } ?: PERSONAL
    }
}

enum class EnergyTag(val label: String, val shortLabel: String) {
    HIGH_FOCUS("High Focus", "Focus"),
    SOCIAL("Social", "Social"),
    LOW_ENERGY("Low Energy", "Low"),
    NEUTRAL("Balanced", "Balanced");

    companion object {
        fun fromDb(value: String?): EnergyTag =
            entries.firstOrNull {
                it.name.equals(value, ignoreCase = true) ||
                    it.label.equals(value, ignoreCase = true)
            } ?: NEUTRAL
    }
}

@Immutable
data class ChecklistItem(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val isDone: Boolean = false
)

/**
 * Mirrors `entries_table` 1:1 so merging an Expense Tracker later requires zero migration:
 * just unlock `entryType = EntryType.EXPENSE` and write to `actualAmount`.
 */
@Immutable
data class CalendarEntry(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val entryType: EntryType = EntryType.EVENT,
    val startTimeMillis: Long? = null, // null = unscheduled Inbox / Later task
    val endTimeMillis: Long? = null,
    val isAllDay: Boolean = false,
    val recurrenceRule: String? = null, // e.g. "FREQ=DAILY", "FREQ=WEEKLY", "FREQ=MONTHLY;BYMONTHDAY=1"
    val categoryTag: CategoryTag = CategoryTag.PERSONAL,
    val energyTag: EnergyTag = EnergyTag.NEUTRAL,
    val plannedAmount: Double = 0.0,
    val actualAmount: Double = 0.0, // Reserved for expense tracker integration
    val checklistItems: List<ChecklistItem> = emptyList(),
    val status: EntryStatus = EntryStatus.PENDING,
    val hasTravelBuffer: Boolean = false,
    val bufferMinutes: Int = 15,
    val isMilestone: Boolean = false,
    val notes: String = ""
) {
    val isUnscheduledTask: Boolean
        get() = entryType == EntryType.TASK && startTimeMillis == null

    fun startLocalDateTime(zoneId: ZoneId = ZoneId.systemDefault()): LocalDateTime? =
        startTimeMillis?.let { LocalDateTime.ofInstant(Instant.ofEpochMilli(it), zoneId) }

    fun endLocalDateTime(zoneId: ZoneId = ZoneId.systemDefault()): LocalDateTime? =
        endTimeMillis?.let { LocalDateTime.ofInstant(Instant.ofEpochMilli(it), zoneId) }
}

@Immutable
data class OccurrenceItem(
    val entry: CalendarEntry,
    val date: LocalDate,
    val startTime: LocalTime,
    val endTime: LocalTime,
    val isRecurringInstance: Boolean = false
) {
    val bufferBeforeStart: LocalTime
        get() = if (entry.hasTravelBuffer && !entry.isAllDay) {
            val mins = (startTime.toSecondOfDay() / 60 - entry.bufferMinutes).coerceAtLeast(0)
            LocalTime.of(mins / 60, mins % 60)
        } else {
            startTime
        }

    val bufferAfterEnd: LocalTime
        get() = if (entry.hasTravelBuffer && !entry.isAllDay) {
            val mins = (endTime.toSecondOfDay() / 60 + entry.bufferMinutes).coerceAtMost(23 * 60 + 59)
            LocalTime.of(mins / 60, mins % 60)
        } else {
            endTime
        }
}

@Immutable
data class FreeWindow(
    val date: LocalDate,
    val startTime: LocalTime,
    val endTime: LocalTime,
    val durationMinutes: Int
)

enum class CalendarViewMode(val label: String) {
    TODAY("Today"),
    THREE_DAY("3-Day"),
    WEEK("Week"),
    ROLLING_MONTH("5-Week")
}

enum class ContextFilter(val label: String, val category: CategoryTag?) {
    ALL("All", null),
    WORK("Work/College", CategoryTag.WORK),
    PERSONAL("Personal", CategoryTag.PERSONAL),
    HEALTH("Health", CategoryTag.HEALTH),
    BILLS("Bills & Deadlines", CategoryTag.BILLS)
}
