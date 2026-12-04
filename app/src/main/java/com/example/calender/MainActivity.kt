package com.example.calender

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.speech.RecognizerIntent
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.calender.data.model.CalendarViewMode
import com.example.calender.domain.ScheduleAnalyzer
import com.example.calender.ui.CalendarViewModel
import com.example.calender.ui.components.EntryDetailSheet
import com.example.calender.ui.components.InboxTray
import com.example.calender.ui.components.MultiDayTimelineView
import com.example.calender.ui.components.RollingMonthView
import com.example.calender.ui.components.SmartInputBar
import com.example.calender.ui.components.TimelineDropMetrics
import com.example.calender.ui.components.TodayFeedView
import com.example.calender.ui.components.TopCalendarHeader
import com.example.calender.ui.theme.CalenderTheme
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
        setContent {
            CalenderTheme {
                CalendarAppRoot()
            }
        }
    }
}

@Composable
fun CalendarAppRoot(viewModel: CalendarViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current
    var timelineMetrics by remember { mutableStateOf<TimelineDropMetrics?>(null) }

    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spoken = matches?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                viewModel.updateSmartInput(spoken)
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                TopCalendarHeader(
                    selectedDate = state.selectedDate,
                    viewMode = state.viewMode,
                    contextFilter = state.contextFilter,
                    committedSpendToday = state.committedSpendToday,
                    milestones = state.milestones,
                    streakMap = state.streakMap,
                    onPrevDate = {
                        val step = when (state.viewMode) {
                            CalendarViewMode.TODAY -> 1L
                            CalendarViewMode.THREE_DAY -> 3L
                            CalendarViewMode.WEEK -> 7L
                            CalendarViewMode.ROLLING_MONTH -> 7L
                        }
                        viewModel.selectDate(state.selectedDate.minusDays(step))
                    },
                    onNextDate = {
                        val step = when (state.viewMode) {
                            CalendarViewMode.TODAY -> 1L
                            CalendarViewMode.THREE_DAY -> 3L
                            CalendarViewMode.WEEK -> 7L
                            CalendarViewMode.ROLLING_MONTH -> 7L
                        }
                        viewModel.selectDate(state.selectedDate.plusDays(step))
                    },
                    onJumpToday = { viewModel.jumpToToday() },
                    onSelectDate = { viewModel.selectDate(it) },
                    onSelectViewMode = { viewModel.setViewMode(it) },
                    onSelectFilter = { viewModel.setContextFilter(it) },
                    onShareFreeSlots = {
                        val shareText = viewModel.buildAvailabilityShareText()
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("Availability", shareText))
                        scope.launch {
                            snackbarHostState.showSnackbar("Availability copied to clipboard")
                        }
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, shareText)
                        }
                        runCatching {
                            context.startActivity(Intent.createChooser(sendIntent, "Share availability"))
                        }
                    },
                    onAddMilestone = { viewModel.openNewEditor(isMilestone = true) },
                    onMilestoneClick = { viewModel.openEditorForEntry(it) }
                )
            },
            bottomBar = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    InboxTray(
                        tasks = state.inboxTasks,
                        expanded = state.inboxExpanded,
                        dragEnabledHint = state.viewMode == CalendarViewMode.THREE_DAY ||
                            state.viewMode == CalendarViewMode.WEEK,
                        onToggleExpand = { viewModel.toggleInbox() },
                        onTaskClick = { viewModel.openEditorForEntry(it) },
                        onQuickBlockTask = { task ->
                            val preferred = if (state.selectedDate == LocalDate.now()) {
                                val now = LocalTime.now().plusMinutes(15)
                                maxOf(LocalTime.of(9, 0), LocalTime.of(now.hour, (now.minute / 15) * 15))
                            } else {
                                LocalTime.of(10, 0)
                            }
                            val (slotStart, _) = ScheduleAnalyzer.findNextOpenSlot(
                                allEntries = state.allEntries,
                                targetDate = state.selectedDate,
                                durationMinutes = 60,
                                preferredStart = preferred
                            )
                            viewModel.scheduleInboxTask(task.id, state.selectedDate, slotStart)
                        },
                        onDragStart = { task, rootPos ->
                            if (state.viewMode == CalendarViewMode.TODAY ||
                                state.viewMode == CalendarViewMode.ROLLING_MONTH
                            ) {
                                viewModel.setViewMode(CalendarViewMode.THREE_DAY)
                            }
                            viewModel.startDraggingTask(task, rootPos.x, rootPos.y)
                        },
                        onDragMove = { rootPos ->
                            val target = timelineMetrics?.resolveDropTarget(rootPos.x, rootPos.y)
                            viewModel.updateDragPosition(
                                x = rootPos.x,
                                y = rootPos.y,
                                hoveredDate = target?.first,
                                hoveredHour = target?.second
                            )
                        },
                        onDragEnd = { viewModel.endDraggingTask() },
                        onDragCancel = { viewModel.cancelDraggingTask() }
                    )

                    SmartInputBar(
                        inputText = state.smartInputText,
                        parsedPreview = state.parsedPreview,
                        bufferOverride = state.smartInputBufferOverride,
                        onTextChange = { viewModel.updateSmartInput(it) },
                        onToggleBuffer = { viewModel.toggleSmartBufferOverride() },
                        onSubmit = { viewModel.submitSmartInput() },
                        onVoiceClick = {
                            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                putExtra(
                                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                                )
                                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                                putExtra(
                                    RecognizerIntent.EXTRA_PROMPT,
                                    "Say e.g. \"Team sync tomorrow 11am\""
                                )
                            }
                            try {
                                voiceLauncher.launch(intent)
                            } catch (_: Exception) {
                                scope.launch {
                                    snackbarHostState.showSnackbar("Voice input unavailable on this device")
                                }
                            }
                        },
                        onFullEditorClick = { viewModel.openNewEditor() }
                    )
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                when (state.viewMode) {
                    CalendarViewMode.TODAY -> {
                        TodayFeedView(
                            selectedDate = state.selectedDate,
                            occurrences = state.todayOccurrences,
                            freeWindows = state.todayFreeWindows,
                            onEntryClick = { viewModel.openEditorForEntry(it) },
                            onToggleComplete = { viewModel.toggleComplete(it) },
                            onSmartSnooze = { viewModel.smartSnoozeToTomorrow(it) },
                            onToggleChecklistItem = { entryId, itemId ->
                                viewModel.toggleChecklistItem(entryId, itemId)
                            },
                            onScheduleInWindow = { window ->
                                viewModel.prefillSmartBarForWindow(window)
                            },
                            onPrefillSuggestion = { suggestion ->
                                viewModel.updateSmartInput(suggestion)
                            },
                            onNewEventClick = { viewModel.openNewEditor() }
                        )
                    }

                    CalendarViewMode.THREE_DAY -> {
                        MultiDayTimelineView(
                            startDate = state.selectedDate,
                            daysCount = 3,
                            entries = state.filteredEntries,
                            hourHeightDp = state.hourHeightDp,
                            dragState = state.dragState,
                            onPinchZoom = { viewModel.onPinchZoom(it) },
                            onSelectDate = { viewModel.selectDate(it) },
                            onEntryClick = { viewModel.openEditorForEntry(it) },
                            onEmptySlotClick = { day, hour -> viewModel.openNewEditorAt(day, hour) },
                            onMetricsChanged = { timelineMetrics = it }
                        )
                    }

                    CalendarViewMode.WEEK -> {
                        val weekStart = remember(state.selectedDate) {
                            state.selectedDate.minusDays((state.selectedDate.dayOfWeek.value - 1).toLong())
                        }
                        MultiDayTimelineView(
                            startDate = weekStart,
                            daysCount = 7,
                            entries = state.filteredEntries,
                            hourHeightDp = state.hourHeightDp,
                            dragState = state.dragState,
                            onPinchZoom = { viewModel.onPinchZoom(it) },
                            onSelectDate = { viewModel.selectDate(it) },
                            onEntryClick = { viewModel.openEditorForEntry(it) },
                            onEmptySlotClick = { day, hour -> viewModel.openNewEditorAt(day, hour) },
                            onMetricsChanged = { timelineMetrics = it }
                        )
                    }

                    CalendarViewMode.ROLLING_MONTH -> {
                        RollingMonthView(
                            selectedDate = state.selectedDate,
                            streakMap = state.streakMap,
                            onSelectDate = { viewModel.selectDate(it) },
                            onOpenDayInTodayView = { day ->
                                viewModel.selectDate(day)
                                viewModel.setViewMode(CalendarViewMode.TODAY)
                            },
                            onEntryClick = { viewModel.openEditorForEntry(it) }
                        )
                    }
                }
            }
        }

        val drag = state.dragState
        if (drag != null) {
            val dropLabel = if (drag.hoveredDate != null && drag.hoveredHour != null) {
                val timeStr = LocalTime.of(drag.hoveredHour, 0).format(DateTimeFormatter.ofPattern("h a"))
                val dateStr = if (drag.hoveredDate == LocalDate.now()) "Today"
                else drag.hoveredDate.format(DateTimeFormatter.ofPattern("EEE d"))
                " → $dateStr $timeStr"
            } else ""

            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            x = (drag.pointerX - 180f).roundToInt(),
                            y = (drag.pointerY - 90f).roundToInt()
                        )
                    }
                    .shadow(6.dp, RoundedCornerShape(10.dp))
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.primary,
                        shape = RoundedCornerShape(10.dp)
                    )
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(
                    text = "${drag.task.title}$dropLabel",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }

        val editing = state.editingEntry
        if (state.showEditorSheet && editing != null) {
            val isExisting = state.allEntries.any { it.id == editing.id }
            EntryDetailSheet(
                entry = editing,
                isExisting = isExisting,
                onDismiss = { viewModel.closeEditor() },
                onSave = { viewModel.saveEntry(it) },
                onDelete = { viewModel.deleteEntry(it) },
                onSmartSnooze = { viewModel.smartSnoozeToTomorrow(it) },
                onMoveToInbox = { viewModel.moveToInbox(it) }
            )
        }
    }
}
