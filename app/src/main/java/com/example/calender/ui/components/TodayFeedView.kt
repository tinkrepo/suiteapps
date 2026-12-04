package com.example.calender.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Snooze
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.calender.data.model.CalendarEntry
import com.example.calender.data.model.EnergyTag
import com.example.calender.data.model.EntryStatus
import com.example.calender.data.model.FreeWindow
import com.example.calender.data.model.OccurrenceItem
import com.example.calender.domain.CurrencyFormat
import com.example.calender.ui.theme.accentColor
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

private sealed interface FeedItem {
    data class Occurrence(val item: OccurrenceItem) : FeedItem
    data class FreeZone(val window: FreeWindow) : FeedItem
}

@Composable
fun TodayFeedView(
    selectedDate: LocalDate,
    occurrences: List<OccurrenceItem>,
    freeWindows: List<FreeWindow>,
    onEntryClick: (CalendarEntry) -> Unit,
    onToggleComplete: (String) -> Unit,
    onSmartSnooze: (String) -> Unit,
    onToggleChecklistItem: (entryId: String, itemId: String) -> Unit,
    onScheduleInWindow: (FreeWindow) -> Unit,
    onPrefillSuggestion: (String) -> Unit,
    onNewEventClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val allDayItems = occurrences.filter { it.entry.isAllDay }
    val timedOccurrences = occurrences.filter { !it.entry.isAllDay }

    val timedFeed = remember(selectedDate, occurrences, freeWindows) {
        if (occurrences.isEmpty()) {
            emptyList()
        } else {
            val today = LocalDate.now()
            val now = LocalTime.now().withSecond(0).withNano(0)
            val list = mutableListOf<Pair<LocalTime, FeedItem>>()
            timedOccurrences.forEach { list.add(it.startTime to FeedItem.Occurrence(it)) }

            val upcomingFree = freeWindows.mapNotNull { w ->
                if (selectedDate != today) {
                    w
                } else if (!w.endTime.isAfter(now)) {
                    null
                } else {
                    val roundedNow = LocalTime.of(now.hour, ((now.minute + 14) / 15 * 15) % 60)
                        .let { if (now.minute > 45) it.plusHours(1) else it }
                    val effectiveStart = maxOf(w.startTime, roundedNow)
                    val remaining = Duration.between(effectiveStart, w.endTime).toMinutes().toInt()
                    if (remaining >= 60) {
                        w.copy(startTime = effectiveStart, durationMinutes = remaining)
                    } else {
                        null
                    }
                }
            }
            upcomingFree.forEach { list.add(it.startTime to FeedItem.FreeZone(it)) }
            list.sortedBy { it.first }.map { it.second }
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (allDayItems.isNotEmpty()) {
            items(allDayItems, key = { "allday_${it.entry.id}_${it.date}" }) { occ ->
                AgendaRow(
                    occ = occ,
                    onClick = { onEntryClick(occ.entry) },
                    onToggleComplete = { onToggleComplete(occ.entry.id) },
                    onSmartSnooze = { onSmartSnooze(occ.entry.id) },
                    onToggleChecklistItem = { itemId -> onToggleChecklistItem(occ.entry.id, itemId) }
                )
            }
            if (timedFeed.isNotEmpty()) {
                item(key = "allday_divider") {
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 4.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                    )
                }
            }
        }

        if (occurrences.isEmpty()) {
            item(key = "empty_day") {
                CleanEmptyDayState(
                    selectedDate = selectedDate,
                    onPrefillSuggestion = onPrefillSuggestion,
                    onNewEventClick = onNewEventClick
                )
            }
        } else {
            items(
                items = timedFeed,
                key = { item ->
                    when (item) {
                        is FeedItem.Occurrence -> "occ_${item.item.entry.id}_${item.item.startTime}"
                        is FeedItem.FreeZone -> "free_${item.window.startTime}_${item.window.endTime}"
                    }
                }
            ) { item ->
                when (item) {
                    is FeedItem.Occurrence -> AgendaRow(
                        occ = item.item,
                        onClick = { onEntryClick(item.item.entry) },
                        onToggleComplete = { onToggleComplete(item.item.entry.id) },
                        onSmartSnooze = { onSmartSnooze(item.item.entry.id) },
                        onToggleChecklistItem = { itemId -> onToggleChecklistItem(item.item.entry.id, itemId) }
                    )
                    is FeedItem.FreeZone -> OpenSlotRow(
                        window = item.window,
                        onScheduleHere = { onScheduleInWindow(item.window) }
                    )
                }
            }
        }

        item(key = "bottom_spacer") {
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun AgendaRow(
    occ: OccurrenceItem,
    onClick: () -> Unit,
    onToggleComplete: () -> Unit,
    onSmartSnooze: () -> Unit,
    onToggleChecklistItem: (String) -> Unit
) {
    val isDark = isSystemInDarkTheme()
    val entry = occ.entry
    val accent = entry.categoryTag.accentColor(isDark)
    val isCompleted = entry.status == EntryStatus.COMPLETED
    val timeFmt = DateTimeFormatter.ofPattern("h:mm a")
    var checklistExpanded by remember(entry.id) { mutableStateOf(entry.checklistItems.isNotEmpty()) }

    val durationMins = Duration.between(occ.startTime, occ.endTime).toMinutes()
    val durationText = when {
        entry.isAllDay -> "All day"
        durationMins >= 60 && durationMins % 60 == 0L -> "${durationMins / 60}h"
        durationMins >= 60 -> "${durationMins / 60}h ${durationMins % 60}m"
        else -> "${durationMins}m"
    }

    val metaParts = buildList {
        if (!entry.isAllDay) add(durationText)
        add(entry.categoryTag.dbValue)
        if (entry.energyTag != EnergyTag.NEUTRAL) add(entry.energyTag.shortLabel)
        if (entry.plannedAmount > 0.0) add(CurrencyFormat.formatInr(entry.plannedAmount))
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (isCompleted) 0.55f else 1f),
        verticalAlignment = Alignment.Top
    ) {
        Column(
            modifier = Modifier
                .width(64.dp)
                .padding(top = 12.dp, end = 8.dp),
            horizontalAlignment = Alignment.End
        ) {
            Text(
                text = if (entry.isAllDay) "All day" else occ.startTime.format(timeFmt),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface
            )
            if (!entry.isAllDay) {
                Text(
                    text = occ.endTime.format(timeFmt),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Column(modifier = Modifier.weight(1f)) {
            if (entry.hasTravelBuffer && !entry.isAllDay && !isCompleted) {
                Row(
                    modifier = Modifier.padding(start = 4.dp, bottom = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DirectionsCar,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "${entry.bufferMinutes}m travel buffer (${occ.bufferBeforeStart.format(timeFmt)})",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant,
                        shape = RoundedCornerShape(12.dp)
                    )
                    .clickable(onClick = onClick),
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min)
                ) {
                    Box(
                        modifier = Modifier
                            .width(3.5.dp)
                            .fillMaxHeight()
                            .background(accent)
                    )

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = onToggleComplete,
                                modifier = Modifier.size(22.dp)
                            ) {
                                Icon(
                                    imageVector = if (isCompleted) {
                                        Icons.Outlined.CheckCircle
                                    } else {
                                        Icons.Outlined.RadioButtonUnchecked
                                    },
                                    contentDescription = "Complete",
                                    tint = if (isCompleted) MaterialTheme.colorScheme.secondary else accent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            Spacer(Modifier.width(8.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = entry.title,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = FontWeight.Medium,
                                        textDecoration = if (isCompleted) TextDecoration.LineThrough else TextDecoration.None
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = metaParts.joinToString(" · "),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (entry.recurrenceRule != null) {
                                        Spacer(Modifier.width(5.dp))
                                        Icon(
                                            imageVector = Icons.Outlined.Repeat,
                                            contentDescription = "Recurring",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(12.dp)
                                        )
                                    }
                                }
                            }

                            if (entry.checklistItems.isNotEmpty()) {
                                val doneCount = entry.checklistItems.count { it.isDone }
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable { checklistExpanded = !checklistExpanded }
                                        .padding(horizontal = 5.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Checklist,
                                        contentDescription = "Checklist",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(Modifier.width(3.dp))
                                    Text(
                                        text = "$doneCount/${entry.checklistItems.size}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Icon(
                                        imageVector = if (checklistExpanded) {
                                            Icons.Rounded.ExpandLess
                                        } else {
                                            Icons.Rounded.ExpandMore
                                        },
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }

                            if (!isCompleted && !entry.isAllDay) {
                                IconButton(
                                    onClick = onSmartSnooze,
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Snooze,
                                        contentDescription = "Move to tomorrow",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }

                        AnimatedVisibility(visible = checklistExpanded && entry.checklistItems.isNotEmpty()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp, start = 26.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                entry.checklistItems.forEach { item ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onToggleChecklistItem(item.id) }
                                            .padding(vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Checkbox(
                                            checked = item.isDone,
                                            onCheckedChange = { onToggleChecklistItem(item.id) },
                                            modifier = Modifier.size(18.dp),
                                            colors = CheckboxDefaults.colors(checkedColor = accent)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = item.text,
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                textDecoration = if (item.isDone) TextDecoration.LineThrough else TextDecoration.None
                                            ),
                                            color = if (item.isDone) {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OpenSlotRow(
    window: FreeWindow,
    onScheduleHere: () -> Unit
) {
    val timeFmt = DateTimeFormatter.ofPattern("h:mm a")
    val hours = window.durationMinutes / 60
    val mins = window.durationMinutes % 60
    val durationLabel = if (mins == 0) "${hours}h" else "${hours}h ${mins}m"

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.width(64.dp))
        Row(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(10.dp))
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f),
                    shape = RoundedCornerShape(10.dp)
                )
                .clickable(onClick = onScheduleHere)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "$durationLabel open · ${window.startTime.format(timeFmt)} – ${window.endTime.format(timeFmt)}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(2.dp))
                Text(
                    text = "Add",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun CleanEmptyDayState(
    selectedDate: LocalDate,
    onPrefillSuggestion: (String) -> Unit,
    onNewEventClick: () -> Unit
) {
    val isToday = selectedDate == LocalDate.now()
    val dateLabel = if (isToday) "today" else selectedDate.format(DateTimeFormatter.ofPattern("EEE, MMM d"))

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Outlined.CalendarMonth,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
            modifier = Modifier.size(44.dp)
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = "Nothing scheduled $dateLabel",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Type naturally below or tap + to add an event or task.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(20.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SuggestionChip("Dentist 4pm") { onPrefillSuggestion("Dentist 4pm") }
            SuggestionChip("3hrs music from 3pm") { onPrefillSuggestion("3hrs music session from 3pm") }
            SuggestionChip("+ New") { onNewEventClick() }
        }
    }
}

@Composable
private fun SuggestionChip(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
