package com.example.calender.ui

import android.app.Application
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.calender.data.model.CalendarEntry
import com.example.calender.data.model.CalendarViewMode
import com.example.calender.data.model.ContextFilter
import com.example.calender.data.model.FreeWindow
import com.example.calender.data.model.OccurrenceItem
import com.example.calender.data.repository.CalendarRepository
import com.example.calender.domain.DayStreakInfo
import com.example.calender.domain.ParsedSmartInput
import com.example.calender.domain.ScheduleAnalyzer
import com.example.calender.domain.SmartInputParser
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Immutable
data class DragTaskState(
    val task: CalendarEntry,
    val pointerX: Float,
    val pointerY: Float,
    val hoveredDate: LocalDate? = null,
    val hoveredHour: Int? = null
)

@Immutable
data class CalendarUiState(
    val selectedDate: LocalDate = LocalDate.now(),
    val viewMode: CalendarViewMode = CalendarViewMode.TODAY,
    val contextFilter: ContextFilter = ContextFilter.ALL,
    val smartInputText: String = "",
    val smartInputBufferOverride: Boolean? = null,
    val parsedPreview: ParsedSmartInput? = null,
    val inboxExpanded: Boolean = false,
    val hourHeightDp: Float = 62f,
    val allEntries: List<CalendarEntry> = emptyList(),
    val filteredEntries: List<CalendarEntry> = emptyList(),
    val inboxTasks: List<CalendarEntry> = emptyList(),
    val todayOccurrences: List<OccurrenceItem> = emptyList(),
    val todayFreeWindows: List<FreeWindow> = emptyList(),
    val milestones: List<Pair<CalendarEntry, Long>> = emptyList(),
    val committedSpendToday: Double = 0.0,
    val streakMap: Map<LocalDate, DayStreakInfo> = emptyMap(),
    val editingEntry: CalendarEntry? = null,
    val showEditorSheet: Boolean = false,
    val dragState: DragTaskState? = null
)

class CalendarViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = CalendarRepository.getInstance(application)

    private val selectedDate = MutableStateFlow(LocalDate.now())
    private val viewMode = MutableStateFlow(CalendarViewMode.TODAY)
    private val contextFilter = MutableStateFlow(ContextFilter.ALL)
    private val smartInputText = MutableStateFlow("")
    private val smartInputBufferOverride = MutableStateFlow<Boolean?>(null)
    private val inboxExpanded = MutableStateFlow(false)
    private val hourHeightDp = MutableStateFlow(62f)
    private val editingEntry = MutableStateFlow<CalendarEntry?>(null)
    private val showEditorSheet = MutableStateFlow(false)
    private val dragState = MutableStateFlow<DragTaskState?>(null)

    private val _events = MutableSharedFlow<String>()
    val events = _events.asSharedFlow()

    val uiState: StateFlow<CalendarUiState> = combine(
        repository.entries,
        selectedDate,
        viewMode,
        contextFilter,
        smartInputText,
        smartInputBufferOverride,
        inboxExpanded,
        hourHeightDp,
        editingEntry,
        showEditorSheet,
        dragState
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val entries = values[0] as List<CalendarEntry>
        val date = values[1] as LocalDate
        val mode = values[2] as CalendarViewMode
        val filter = values[3] as ContextFilter
        val input = values[4] as String
        val bufferOverride = values[5] as Boolean?
        val inboxOpen = values[6] as Boolean
        val hourDp = values[7] as Float
        val editTarget = values[8] as CalendarEntry?
        val sheetVisible = values[9] as Boolean
        val drag = values[10] as DragTaskState?

        val filtered = ScheduleAnalyzer.filterEntries(entries, filter)
        val inbox = filtered.filter { it.isUnscheduledTask }
        val dayOccurrences = ScheduleAnalyzer.occurrencesForDate(filtered, date)
        val freeWindows = ScheduleAnalyzer.findFreeWindows(dayOccurrences, date, minMinutes = 120)
        val milestones = ScheduleAnalyzer.upcomingMilestones(entries)
        val spendToday = dayOccurrences.sumOf { it.entry.plannedAmount }

        val preview = if (input.isNotBlank()) {
            SmartInputParser.parse(input, referenceDate = date)
        } else {
            null
        }

        val anchor = if (date.isBefore(LocalDate.now())) date else LocalDate.now()
        val anchorWeekStart = anchor.minusDays((anchor.dayOfWeek.value - 1).toLong())
        val selectedWeekStart = date.minusDays((date.dayOfWeek.value - 1).toLong())
        val streaks = buildMap {
            for (i in 0 until 42) {
                val d = anchorWeekStart.plusDays(i.toLong())
                put(d, ScheduleAnalyzer.buildDayStreakInfo(filtered, d))
            }
            for (i in 0 until 42) {
                val d = selectedWeekStart.plusDays(i.toLong())
                if (!containsKey(d)) {
                    put(d, ScheduleAnalyzer.buildDayStreakInfo(filtered, d))
                }
            }
        }

        CalendarUiState(
            selectedDate = date,
            viewMode = mode,
            contextFilter = filter,
            smartInputText = input,
            smartInputBufferOverride = bufferOverride,
            parsedPreview = preview,
            inboxExpanded = inboxOpen,
            hourHeightDp = hourDp,
            allEntries = entries,
            filteredEntries = filtered,
            inboxTasks = inbox,
            todayOccurrences = dayOccurrences,
            todayFreeWindows = freeWindows,
            milestones = milestones,
            committedSpendToday = spendToday,
            streakMap = streaks,
            editingEntry = editTarget,
            showEditorSheet = sheetVisible,
            dragState = drag
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CalendarUiState()
    )

    fun selectDate(date: LocalDate) {
        selectedDate.value = date
    }

    fun jumpToToday() {
        selectedDate.value = LocalDate.now()
    }

    fun setViewMode(mode: CalendarViewMode) {
        viewMode.value = mode
    }

    fun setContextFilter(filter: ContextFilter) {
        contextFilter.value = filter
    }

    fun updateSmartInput(text: String) {
        smartInputText.value = text
        if (text.isBlank()) {
            smartInputBufferOverride.value = null
        }
    }

    fun toggleSmartBufferOverride() {
        val currentPreview = uiState.value.parsedPreview
        val currentEffective = smartInputBufferOverride.value ?: currentPreview?.hasTravelBuffer ?: false
        smartInputBufferOverride.value = !currentEffective
    }

    fun submitSmartInput() {
        val raw = smartInputText.value.trim()
        if (raw.isEmpty()) return
        val parsed = SmartInputParser.parse(raw, referenceDate = selectedDate.value)
        val entry = parsed.toCalendarEntry(overrideBuffer = smartInputBufferOverride.value)
        repository.upsertEntry(entry)
        smartInputText.value = ""
        smartInputBufferOverride.value = null

        viewModelScope.launch {
            if (entry.isUnscheduledTask) {
                inboxExpanded.value = true
                _events.emit("Added \"${entry.title}\" to Tasks")
            } else {
                _events.emit("Scheduled \"${entry.title}\"")
            }
        }
    }

    fun prefillSmartBarForWindow(window: FreeWindow) {
        val fmt = DateTimeFormatter.ofPattern("h:mm a")
        val prefix = "${window.startTime.format(fmt)}-${window.endTime.format(fmt)} "
        smartInputText.value = prefix
        selectedDate.value = window.date
    }

    fun toggleInbox() {
        inboxExpanded.value = !inboxExpanded.value
    }

    fun onPinchZoom(zoomFactor: Float) {
        val nextHeight = (hourHeightDp.value * zoomFactor).coerceIn(36f, 110f)
        hourHeightDp.value = nextHeight
        if (zoomFactor < 0.88f && viewMode.value == CalendarViewMode.THREE_DAY) {
            viewMode.value = CalendarViewMode.WEEK
        } else if (zoomFactor > 1.14f && viewMode.value == CalendarViewMode.WEEK) {
            viewMode.value = CalendarViewMode.THREE_DAY
        }
    }

    fun openNewEditor(defaultDate: LocalDate = selectedDate.value, isMilestone: Boolean = false) {
        val defaultHour = if (defaultDate == LocalDate.now()) {
            (LocalTime.now().hour + 1).coerceIn(8, 22)
        } else {
            10
        }
        openNewEditorAt(defaultDate, defaultHour, isMilestone)
    }

    fun openNewEditorAt(date: LocalDate, hour: Int, isMilestone: Boolean = false) {
        val zone = ZoneId.systemDefault()
        val startDt = date.atTime(LocalTime.of(hour.coerceIn(0, 23), 0))
        val endDt = startDt.plusHours(1)
        editingEntry.value = CalendarEntry(
            title = "",
            startTimeMillis = startDt.atZone(zone).toInstant().toEpochMilli(),
            endTimeMillis = endDt.atZone(zone).toInstant().toEpochMilli(),
            isAllDay = isMilestone,
            isMilestone = isMilestone
        )
        showEditorSheet.value = true
    }

    fun openEditorForEntry(entry: CalendarEntry) {
        editingEntry.value = entry
        showEditorSheet.value = true
    }

    fun closeEditor() {
        showEditorSheet.value = false
        editingEntry.value = null
    }

    fun saveEntry(entry: CalendarEntry) {
        repository.upsertEntry(entry)
        closeEditor()
    }

    fun deleteEntry(id: String) {
        repository.deleteEntry(id)
        closeEditor()
        viewModelScope.launch { _events.emit("Deleted") }
    }

    fun toggleChecklistItem(entryId: String, itemId: String) {
        repository.toggleChecklistItem(entryId, itemId)
        editingEntry.value?.let { current ->
            if (current.id == entryId) {
                editingEntry.value = current.copy(
                    checklistItems = current.checklistItems.map {
                        if (it.id == itemId) it.copy(isDone = !it.isDone) else it
                    }
                )
            }
        }
    }

    fun toggleComplete(entryId: String) {
        repository.toggleComplete(entryId)
    }

    fun smartSnoozeToTomorrow(entryId: String) {
        val slot = repository.smartSnoozeToTomorrow(entryId, fromDate = selectedDate.value)
        if (slot != null) {
            val fmt = DateTimeFormatter.ofPattern("h:mm a")
            viewModelScope.launch {
                _events.emit("Moved to tomorrow ${slot.first.format(fmt)}–${slot.second.format(fmt)}")
            }
        }
    }

    fun scheduleInboxTask(taskId: String, date: LocalDate, time: LocalTime) {
        repository.scheduleTaskAt(taskId, date, time)
        viewModelScope.launch {
            _events.emit("Scheduled at ${time.format(DateTimeFormatter.ofPattern("h:mm a"))}")
        }
    }

    fun moveToInbox(entryId: String) {
        repository.moveToInbox(entryId)
        closeEditor()
        viewModelScope.launch { _events.emit("Moved to Tasks") }
    }

    fun buildAvailabilityShareText(): String {
        return ScheduleAnalyzer.buildShareableAvailabilityText(
            allEntries = uiState.value.allEntries,
            startDate = LocalDate.now()
        )
    }

    fun startDraggingTask(task: CalendarEntry, x: Float, y: Float) {
        dragState.value = DragTaskState(task = task, pointerX = x, pointerY = y)
    }

    fun updateDragPosition(x: Float, y: Float, hoveredDate: LocalDate?, hoveredHour: Int?) {
        dragState.value = dragState.value?.copy(
            pointerX = x,
            pointerY = y,
            hoveredDate = hoveredDate,
            hoveredHour = hoveredHour
        )
    }

    fun endDraggingTask() {
        val current = dragState.value
        dragState.value = null
        if (current != null && current.hoveredDate != null && current.hoveredHour != null) {
            scheduleInboxTask(current.task.id, current.hoveredDate, LocalTime.of(current.hoveredHour, 0))
        }
    }

    fun cancelDraggingTask() {
        dragState.value = null
    }
}
