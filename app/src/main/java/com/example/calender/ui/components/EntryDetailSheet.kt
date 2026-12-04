package com.example.calender.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Snooze
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.calender.data.model.CalendarEntry
import com.example.calender.data.model.CategoryTag
import com.example.calender.data.model.ChecklistItem
import com.example.calender.data.model.EnergyTag
import com.example.calender.data.model.EntryType
import com.example.calender.ui.theme.MilestoneGold
import com.example.calender.ui.theme.accentColor
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EntryDetailSheet(
    entry: CalendarEntry,
    isExisting: Boolean,
    onDismiss: () -> Unit,
    onSave: (CalendarEntry) -> Unit,
    onDelete: (String) -> Unit,
    onSmartSnooze: (String) -> Unit,
    onMoveToInbox: (String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isDark = isSystemInDarkTheme()
    val zone = ZoneId.systemDefault()

    var title by remember(entry.id) { mutableStateOf(entry.title) }
    var entryType by remember(entry.id) { mutableStateOf(entry.entryType) }
    var date by remember(entry.id) {
        mutableStateOf(entry.startLocalDateTime(zone)?.toLocalDate() ?: LocalDate.now())
    }
    var isScheduled by remember(entry.id) { mutableStateOf(entry.startTimeMillis != null) }
    var isAllDay by remember(entry.id) { mutableStateOf(entry.isAllDay) }
    var startTime by remember(entry.id) {
        mutableStateOf(entry.startLocalDateTime(zone)?.toLocalTime() ?: LocalTime.of(10, 0))
    }
    var durationMins by remember(entry.id) {
        val s = entry.startLocalDateTime(zone)
        val e = entry.endLocalDateTime(zone)
        val diff = if (s != null && e != null) {
            java.time.Duration.between(s, e).toMinutes().toInt().coerceIn(15, 720)
        } else 60
        mutableStateOf(diff)
    }
    var categoryTag by remember(entry.id) { mutableStateOf(entry.categoryTag) }
    var energyTag by remember(entry.id) { mutableStateOf(entry.energyTag) }
    var plannedAmountText by remember(entry.id) {
        val amt = entry.plannedAmount
        val formatted = when {
            amt <= 0.0 -> ""
            amt % 1.0 == 0.0 -> amt.toLong().toString()
            else -> amt.toString()
        }
        mutableStateOf(formatted)
    }
    var recurrenceRule by remember(entry.id) { mutableStateOf(entry.recurrenceRule) }
    var hasTravelBuffer by remember(entry.id) { mutableStateOf(entry.hasTravelBuffer) }
    var bufferMinutes by remember(entry.id) { mutableStateOf(entry.bufferMinutes) }
    var isMilestone by remember(entry.id) { mutableStateOf(entry.isMilestone) }
    var checklist by remember(entry.id) { mutableStateOf(entry.checklistItems) }
    var newSubtask by remember { mutableStateOf("") }
    var notes by remember(entry.id) { mutableStateOf(entry.notes) }

    fun appendPendingSubtask() {
        val trimmed = newSubtask.trim()
        if (trimmed.isNotEmpty()) {
            checklist = checklist + ChecklistItem(
                id = UUID.randomUUID().toString(),
                text = trimmed
            )
            newSubtask = ""
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isExisting) "Edit" else "New Event",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold)
                )
                if (isExisting) {
                    Row {
                        if (isScheduled && !isAllDay) {
                            IconButton(onClick = {
                                onSmartSnooze(entry.id)
                                onDismiss()
                            }) {
                                Icon(Icons.Outlined.Snooze, contentDescription = "Move to tomorrow")
                            }
                        }
                        if (isScheduled && entryType == EntryType.TASK) {
                            IconButton(onClick = { onMoveToInbox(entry.id) }) {
                                Icon(Icons.Outlined.Inbox, contentDescription = "Move to tasks")
                            }
                        }
                        IconButton(onClick = { onDelete(entry.id) }) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = "Delete",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Title") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = entryType == EntryType.EVENT && isScheduled,
                    onClick = {
                        entryType = EntryType.EVENT
                        isScheduled = true
                    },
                    label = { Text("Event") }
                )
                FilterChip(
                    selected = entryType == EntryType.TASK && isScheduled,
                    onClick = {
                        entryType = EntryType.TASK
                        isScheduled = true
                    },
                    label = { Text("Scheduled Task") }
                )
                FilterChip(
                    selected = !isScheduled,
                    onClick = {
                        entryType = EntryType.TASK
                        isScheduled = false
                    },
                    label = { Text("Unscheduled") }
                )
            }

            if (isScheduled) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = date.format(DateTimeFormatter.ofPattern("EEE, MMM d, yyyy")),
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium)
                    )
                    Row {
                        TextButton(onClick = { date = date.minusDays(1) }) { Text("-1d") }
                        TextButton(onClick = { date = LocalDate.now() }) { Text("Today") }
                        TextButton(onClick = { date = date.plusDays(1) }) { Text("+1d") }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("All-day", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = isAllDay, onCheckedChange = { isAllDay = it })
                }

                if (!isAllDay) {
                    val timeFmt = DateTimeFormatter.ofPattern("h:mm a")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Starts ${startTime.format(timeFmt)}", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "Ends ${startTime.plusMinutes(durationMins.toLong()).format(timeFmt)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(onClick = { startTime = startTime.minusMinutes(30) }) { Text("-30m") }
                            OutlinedButton(onClick = { startTime = startTime.plusMinutes(30) }) { Text("+30m") }
                        }
                    }

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(30, 60, 90, 120, 180, 240).forEach { mins ->
                            FilterChip(
                                selected = durationMins == mins,
                                onClick = { durationMins = mins },
                                label = {
                                    Text(if (mins >= 60) "${mins / 60}h${if (mins % 60 > 0) " 30m" else ""}" else "${mins}m")
                                }
                            )
                        }
                    }
                }
            }

            Text("Category", style = MaterialTheme.typography.labelLarge)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CategoryTag.entries.forEach { cat ->
                    val selected = cat == categoryTag
                    val accent = cat.accentColor(isDark)
                    FilterChip(
                        selected = selected,
                        onClick = { categoryTag = cat },
                        label = {
                            Text(cat.label, color = if (selected) accent else MaterialTheme.colorScheme.onSurface)
                        }
                    )
                }
            }

            OutlinedTextField(
                value = plannedAmountText,
                onValueChange = { raw ->
                    val filtered = raw.filter { it.isDigit() || it == '.' }
                    if (filtered.count { it == '.' } <= 1) {
                        plannedAmountText = filtered
                    }
                },
                label = { Text("Budget / Cost (₹)") },
                placeholder = { Text("Optional") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Text("Energy", style = MaterialTheme.typography.labelLarge)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                EnergyTag.entries.forEach { e ->
                    FilterChip(
                        selected = e == energyTag,
                        onClick = { energyTag = e },
                        label = { Text(e.label) }
                    )
                }
            }

            if (isScheduled && !isAllDay) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Travel buffer", style = MaterialTheme.typography.bodyMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(0, 15, 30).forEach { mins ->
                            val selected = (!hasTravelBuffer && mins == 0) || (hasTravelBuffer && bufferMinutes == mins)
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    if (mins == 0) {
                                        hasTravelBuffer = false
                                    } else {
                                        hasTravelBuffer = true
                                        bufferMinutes = mins
                                    }
                                },
                                label = { Text(if (mins == 0) "None" else "${mins}m") }
                            )
                        }
                    }
                }
            }

            Text("Repeat", style = MaterialTheme.typography.labelLarge)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val options = listOf(
                    null to "Does not repeat",
                    "FREQ=DAILY" to "Daily",
                    "FREQ=WEEKLY" to "Weekly",
                    "FREQ=MONTHLY;BYMONTHDAY=${date.dayOfMonth.coerceAtMost(28)}" to "Monthly"
                )
                options.forEach { (rule, label) ->
                    FilterChip(
                        selected = (rule == null && recurrenceRule == null) ||
                            (rule != null && recurrenceRule?.startsWith(rule.substringBefore(";")) == true),
                        onClick = { recurrenceRule = rule },
                        label = { Text(label) }
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { isMilestone = !isMilestone }
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Flag, contentDescription = null, tint = MilestoneGold, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Pin countdown", style = MaterialTheme.typography.bodyMedium)
                }
                Switch(checked = isMilestone, onCheckedChange = { isMilestone = it })
            }

            Text("Checklist", style = MaterialTheme.typography.labelLarge)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                checklist.forEach { item ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = item.isDone,
                            onCheckedChange = {
                                checklist = checklist.map {
                                    if (it.id == item.id) it.copy(isDone = !it.isDone) else it
                                }
                            }
                        )
                        Text(
                            text = item.text,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                textDecoration = if (item.isDone) TextDecoration.LineThrough else TextDecoration.None
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { checklist = checklist.filterNot { it.id == item.id } },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Remove", modifier = Modifier.size(16.dp))
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = newSubtask,
                        onValueChange = { newSubtask = it },
                        placeholder = { Text("Add item") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { appendPendingSubtask() }),
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { appendPendingSubtask() }) {
                        Icon(Icons.Rounded.Add, contentDescription = "Add item")
                    }
                }
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Notes") },
                maxLines = 3,
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = {
                    val finalChecklist = if (newSubtask.isNotBlank()) {
                        checklist + ChecklistItem(
                            id = UUID.randomUUID().toString(),
                            text = newSubtask.trim()
                        )
                    } else {
                        checklist
                    }
                    val startMillis = if (isScheduled) {
                        val t = if (isAllDay) LocalTime.of(9, 0) else startTime
                        date.atTime(t).atZone(zone).toInstant().toEpochMilli()
                    } else null
                    val endMillis = if (isScheduled) {
                        val t = if (isAllDay) LocalTime.of(10, 0) else startTime.plusMinutes(durationMins.toLong())
                        val endD = if (!isAllDay && !t.isAfter(startTime)) date.plusDays(1) else date
                        endD.atTime(t).atZone(zone).toInstant().toEpochMilli()
                    } else null
                    onSave(
                        entry.copy(
                            title = title.trim().ifBlank { "Untitled" },
                            entryType = if (!isScheduled) EntryType.TASK else entryType,
                            startTimeMillis = startMillis,
                            endTimeMillis = endMillis,
                            isAllDay = isScheduled && isAllDay,
                            recurrenceRule = recurrenceRule,
                            categoryTag = categoryTag,
                            energyTag = energyTag,
                            plannedAmount = plannedAmountText.toDoubleOrNull() ?: 0.0,
                            checklistItems = finalChecklist,
                            hasTravelBuffer = hasTravelBuffer && isScheduled && !isAllDay,
                            bufferMinutes = bufferMinutes,
                            isMilestone = isMilestone,
                            notes = notes
                        )
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 18.dp)
            ) {
                Text(if (isExisting) "Save" else "Add")
            }
        }
    }
}
