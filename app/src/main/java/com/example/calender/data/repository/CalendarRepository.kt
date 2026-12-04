package com.example.calender.data.repository

import android.content.Context
import com.example.calender.data.db.CalendarDbHelper
import com.example.calender.data.model.CalendarEntry
import com.example.calender.data.model.ChecklistItem
import com.example.calender.data.model.EntryStatus
import com.example.calender.domain.ScheduleAnalyzer
import com.example.calender.widget.UpNextWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.UUID

class CalendarRepository private constructor(context: Context) {

    private val appContext = context.applicationContext
    private val dbHelper = CalendarDbHelper(appContext)
    private val ioDispatcher = Dispatchers.IO.limitedParallelism(1)
    private val scope = CoroutineScope(SupervisorJob() + ioDispatcher)
    private val stateLock = Any()

    private val _entries = MutableStateFlow<List<CalendarEntry>>(emptyList())
    val entries: StateFlow<List<CalendarEntry>> = _entries.asStateFlow()

    init {
        scope.launch {
            val loaded = dbHelper.getAllEntries()
            synchronized(stateLock) {
                _entries.value = loaded
            }
            UpNextWidgetProvider.refreshAll(appContext)
        }
    }

    fun upsertEntry(entry: CalendarEntry) {
        synchronized(stateLock) {
            val current = _entries.value.toMutableList()
            val idx = current.indexOfFirst { it.id == entry.id }
            if (idx >= 0) {
                current[idx] = entry
            } else {
                current.add(entry)
            }
            _entries.value = current.sortedBy { it.startTimeMillis ?: Long.MAX_VALUE }
        }
        scope.launch {
            dbHelper.upsertEntry(entry)
            UpNextWidgetProvider.refreshAll(appContext)
        }
    }

    fun deleteEntry(id: String) {
        synchronized(stateLock) {
            _entries.value = _entries.value.filterNot { it.id == id }
        }
        scope.launch {
            dbHelper.deleteEntry(id)
            UpNextWidgetProvider.refreshAll(appContext)
        }
    }

    fun toggleChecklistItem(entryId: String, itemId: String) {
        val updated = synchronized(stateLock) {
            val current = _entries.value.firstOrNull { it.id == entryId } ?: return
            current.copy(
                checklistItems = current.checklistItems.map { item ->
                    if (item.id == itemId) item.copy(isDone = !item.isDone) else item
                }
            )
        }
        upsertEntry(updated)
    }

    fun addChecklistItem(entryId: String, text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        val updated = synchronized(stateLock) {
            val current = _entries.value.firstOrNull { it.id == entryId } ?: return
            current.copy(
                checklistItems = current.checklistItems + ChecklistItem(
                    id = UUID.randomUUID().toString(),
                    text = trimmed,
                    isDone = false
                )
            )
        }
        upsertEntry(updated)
    }

    fun toggleComplete(entryId: String) {
        val updated = synchronized(stateLock) {
            val current = _entries.value.firstOrNull { it.id == entryId } ?: return
            val nextStatus = if (current.status == EntryStatus.COMPLETED) {
                EntryStatus.PENDING
            } else {
                EntryStatus.COMPLETED
            }
            current.copy(status = nextStatus)
        }
        upsertEntry(updated)
    }

    fun scheduleTaskAt(
        entryId: String,
        date: LocalDate,
        startTime: LocalTime,
        durationMinutes: Long = 60,
        zoneId: ZoneId = ZoneId.systemDefault()
    ) {
        val updated = synchronized(stateLock) {
            val current = _entries.value.firstOrNull { it.id == entryId } ?: return
            val startMillis = date.atTime(startTime).atZone(zoneId).toInstant().toEpochMilli()
            val endMillis = date.atTime(startTime).plusMinutes(durationMinutes)
                .atZone(zoneId).toInstant().toEpochMilli()
            current.copy(
                startTimeMillis = startMillis,
                endTimeMillis = endMillis,
                status = EntryStatus.PENDING
            )
        }
        upsertEntry(updated)
    }

    fun moveToInbox(entryId: String) {
        val updated = synchronized(stateLock) {
            val current = _entries.value.firstOrNull { it.id == entryId } ?: return
            current.copy(
                startTimeMillis = null,
                endTimeMillis = null,
                isAllDay = false
            )
        }
        upsertEntry(updated)
    }

    fun smartSnoozeToTomorrow(
        entryId: String,
        fromDate: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Pair<LocalTime, LocalTime>? {
        val snapshot = synchronized(stateLock) { _entries.value }
        val current = snapshot.firstOrNull { it.id == entryId } ?: return null
        val durationMins = if (current.startTimeMillis != null && current.endTimeMillis != null) {
            Duration.between(
                current.startLocalDateTime(zoneId),
                current.endLocalDateTime(zoneId)
            ).toMinutes().coerceIn(15L, 720L)
        } else {
            60L
        }
        val tomorrow = fromDate.plusDays(1)
        val (slotStart, slotEnd) = ScheduleAnalyzer.findNextOpenSlot(
            allEntries = snapshot,
            targetDate = tomorrow,
            durationMinutes = durationMins,
            zoneId = zoneId
        )
        val startMillis = tomorrow.atTime(slotStart).atZone(zoneId).toInstant().toEpochMilli()
        val endMillis = tomorrow.atTime(slotEnd).atZone(zoneId).toInstant().toEpochMilli()
        upsertEntry(
            current.copy(
                startTimeMillis = startMillis,
                endTimeMillis = endMillis,
                isAllDay = false,
                status = EntryStatus.SNOOZED
            )
        )
        return slotStart to slotEnd
    }

    companion object {
        @Volatile
        private var INSTANCE: CalendarRepository? = null

        fun getInstance(context: Context): CalendarRepository {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: CalendarRepository(context).also { INSTANCE = it }
            }
        }
    }
}
