package com.example.calender.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.calender.data.model.CalendarEntry
import com.example.calender.data.model.EntryStatus
import com.example.calender.data.model.OccurrenceItem
import com.example.calender.domain.CurrencyFormat
import com.example.calender.domain.ScheduleAnalyzer
import com.example.calender.ui.DragTaskState
import com.example.calender.ui.theme.BufferStripe
import com.example.calender.ui.theme.accentColor
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

data class TimelineDropMetrics(
    val gridBoundsInRoot: Rect,
    val scrollOffsetPx: Int,
    val hourHeightPx: Float,
    val startHour: Int,
    val days: List<LocalDate>,
    val timeGutterPx: Float
) {
    fun resolveDropTarget(pointerX: Float, pointerY: Float): Pair<LocalDate, Int>? {
        if (!gridBoundsInRoot.contains(androidx.compose.ui.geometry.Offset(pointerX, pointerY))) {
            return null
        }
        val relX = pointerX - gridBoundsInRoot.left - timeGutterPx
        if (relX < 0f || days.isEmpty()) return null
        val columnsWidth = (gridBoundsInRoot.width - timeGutterPx).coerceAtLeast(1f)
        val colIndex = ((relX / columnsWidth) * days.size).toInt().coerceIn(0, days.lastIndex)

        val relY = (pointerY - gridBoundsInRoot.top) + scrollOffsetPx
        val hourFloat = startHour + (relY / hourHeightPx)
        val hour = hourFloat.toInt().coerceIn(startHour, 23)
        return days[colIndex] to hour
    }
}

private data class PositionedOccurrence(
    val occ: OccurrenceItem,
    val colIndex: Int,
    val colCount: Int
)

private fun layoutOverlappingOccurrences(items: List<OccurrenceItem>): List<PositionedOccurrence> {
    if (items.isEmpty()) return emptyList()
    val sorted = items.sortedWith(compareBy<OccurrenceItem> { it.startTime }.thenByDescending { it.endTime })
    val result = mutableListOf<PositionedOccurrence>()

    // Group into connected overlap clusters
    var cluster = mutableListOf<OccurrenceItem>()
    var clusterEnd = LocalTime.MIN
    for (occ in sorted) {
        if (cluster.isEmpty() || occ.startTime.isBefore(clusterEnd)) {
            cluster.add(occ)
            if (occ.endTime.isAfter(clusterEnd)) clusterEnd = occ.endTime
        } else {
            result.addAll(assignColumnsForCluster(cluster))
            cluster = mutableListOf(occ)
            clusterEnd = occ.endTime
        }
    }
    if (cluster.isNotEmpty()) {
        result.addAll(assignColumnsForCluster(cluster))
    }
    return result
}

private fun assignColumnsForCluster(cluster: List<OccurrenceItem>): List<PositionedOccurrence> {
    val columnEndTimes = mutableListOf<LocalTime>()
    val assigned = mutableListOf<Pair<OccurrenceItem, Int>>()
    for (occ in cluster) {
        val freeCol = columnEndTimes.indexOfFirst { !it.isAfter(occ.startTime) }
        val col = if (freeCol >= 0) {
            columnEndTimes[freeCol] = occ.endTime
            freeCol
        } else {
            columnEndTimes.add(occ.endTime)
            columnEndTimes.lastIndex
        }
        assigned.add(occ to col)
    }
    val totalCols = columnEndTimes.size.coerceAtLeast(1)
    return assigned.map { (occ, col) -> PositionedOccurrence(occ, col, totalCols) }
}

@Composable
fun MultiDayTimelineView(
    startDate: LocalDate,
    daysCount: Int,
    entries: List<CalendarEntry>,
    hourHeightDp: Float,
    dragState: DragTaskState?,
    onPinchZoom: (Float) -> Unit,
    onSelectDate: (LocalDate) -> Unit,
    onEntryClick: (CalendarEntry) -> Unit,
    onEmptySlotClick: (LocalDate, Int) -> Unit,
    onMetricsChanged: (TimelineDropMetrics?) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = isSystemInDarkTheme()
    val startHour = 0
    val endHour = 24
    val totalHours = endHour - startHour
    val density = LocalDensity.current
    val initialScrollPx = remember { with(density) { (8 * 62f).dp.roundToPx() } }
    val scrollState = rememberScrollState(initial = initialScrollPx)
    val timeGutterWidth = 48.dp
    val timeGutterPx = with(density) { timeGutterWidth.toPx() }
    val hourHeightPx = with(density) { hourHeightDp.dp.toPx() }

    val days = remember(startDate, daysCount) {
        (0 until daysCount).map { startDate.plusDays(it.toLong()) }
    }
    var gridBounds by remember { mutableStateOf<Rect?>(null) }

    LaunchedEffect(gridBounds, scrollState.value, hourHeightPx, days) {
        val bounds = gridBounds
        if (bounds != null) {
            onMetricsChanged(
                TimelineDropMetrics(
                    gridBoundsInRoot = bounds,
                    scrollOffsetPx = scrollState.value,
                    hourHeightPx = hourHeightPx,
                    startHour = startHour,
                    days = days,
                    timeGutterPx = timeGutterPx
                )
            )
        }
    }

    val today = LocalDate.now()

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(vertical = 6.dp)
        ) {
            Spacer(modifier = Modifier.width(timeGutterWidth))
            days.forEach { day ->
                val isToday = day == today
                val isSelected = day == startDate
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onSelectDate(day) }
                        .padding(vertical = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = day.format(DateTimeFormatter.ofPattern("EEE")),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = if (isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(3.dp))
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    isToday -> MaterialTheme.colorScheme.primary
                                    isSelected -> MaterialTheme.colorScheme.primaryContainer
                                    else -> androidx.compose.ui.graphics.Color.Transparent
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = day.dayOfMonth.toString(),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (isToday || isSelected) FontWeight.SemiBold else FontWeight.Normal
                            ),
                            color = when {
                                isToday -> MaterialTheme.colorScheme.onPrimary
                                isSelected -> MaterialTheme.colorScheme.onPrimaryContainer
                                else -> MaterialTheme.colorScheme.onSurface
                            }
                        )
                    }
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .onGloballyPositioned { coords ->
                    gridBounds = coords.boundsInRoot()
                }
                .pointerInput(Unit) {
                    detectTransformGestures { _, _, zoom, _ ->
                        if (kotlin.math.abs(zoom - 1f) > 0.01f) {
                            onPinchZoom(zoom)
                        }
                    }
                }
                .verticalScroll(scrollState)
        ) {
            val totalHeight: Dp = (totalHours * hourHeightDp).dp
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(totalHeight)
            ) {
                Column(modifier = Modifier.width(timeGutterWidth)) {
                    for (h in startHour until endHour) {
                        Box(
                            modifier = Modifier
                                .height(hourHeightDp.dp)
                                .fillMaxWidth()
                                .padding(end = 6.dp),
                            contentAlignment = Alignment.TopEnd
                        ) {
                            val label = LocalTime.of(h, 0).format(DateTimeFormatter.ofPattern("h a"))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                days.forEach { day ->
                    val positioned = remember(entries, day) {
                        val timed = ScheduleAnalyzer.occurrencesForDate(entries, day)
                            .filter { !it.entry.isAllDay }
                        layoutOverlappingOccurrences(timed)
                    }

                    BoxWithConstraints(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .border(
                                width = 0.5.dp,
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                            )
                    ) {
                        val colTotalWidth = maxWidth

                        Column(modifier = Modifier.fillMaxSize()) {
                            for (h in startHour until endHour) {
                                val isHovered = dragState?.hoveredDate == day && dragState.hoveredHour == h
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(hourHeightDp.dp)
                                        .background(
                                            if (isHovered) {
                                                MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                            } else {
                                                androidx.compose.ui.graphics.Color.Transparent
                                            }
                                        )
                                        .clickable { onEmptySlotClick(day, h) }
                                ) {
                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                        thickness = 0.5.dp
                                    )
                                    if (isHovered) {
                                        Text(
                                            text = LocalTime.of(h, 0).format(DateTimeFormatter.ofPattern("h a")),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.align(Alignment.Center)
                                        )
                                    }
                                }
                            }
                        }

                        positioned.forEach { pos ->
                            val occ = pos.occ
                            val startMins = occ.startTime.toSecondOfDay() / 60f
                            val endMins = occ.endTime.toSecondOfDay() / 60f
                            val durHours = ((endMins - startMins) / 60f).coerceAtLeast(0.45f)
                            val topDp = (startMins / 60f) * hourHeightDp
                            val accent = occ.entry.categoryTag.accentColor(isDark)
                            val completed = occ.entry.status == EntryStatus.COMPLETED

                            val slotWidth = colTotalWidth / pos.colCount
                            val leftOffset = slotWidth * pos.colIndex

                            if (occ.entry.hasTravelBuffer && !completed) {
                                val bufMins = occ.entry.bufferMinutes.toFloat()
                                val bufHeightDp = (bufMins / 60f) * hourHeightDp
                                val beforeTopDp = (topDp - bufHeightDp).coerceAtLeast(0f)
                                Box(
                                    modifier = Modifier
                                        .width(slotWidth - 3.dp)
                                        .offset(x = leftOffset + 1.5.dp, y = beforeTopDp.dp)
                                        .height(bufHeightDp.dp)
                                        .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                        .background(BufferStripe.copy(alpha = 0.12f))
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .width(slotWidth - 3.dp)
                                    .offset(x = leftOffset + 1.5.dp, y = topDp.dp)
                                    .height((durHours * hourHeightDp).dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(accent.copy(alpha = if (completed) 0.10f else 0.18f))
                                    .clickable { onEntryClick(occ.entry) }
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(3.dp)
                                        .fillMaxHeight()
                                        .background(accent)
                                )
                                Column(modifier = Modifier.padding(horizontal = 4.dp, vertical = 3.dp)) {
                                    Text(
                                        text = occ.entry.title,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Medium,
                                            fontSize = if (daysCount > 3 || pos.colCount > 1) 9.sp else 11.sp
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = if (durHours >= 1f) 2 else 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (occ.entry.plannedAmount > 0.0 && daysCount <= 3 && durHours >= 0.8f && pos.colCount == 1) {
                                        Text(
                                            text = CurrencyFormat.formatInr(occ.entry.plannedAmount),
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        if (day == today) {
                            val now = LocalTime.now()
                            val nowMins = now.toSecondOfDay() / 60f
                            val lineY = (nowMins / 60f) * hourHeightDp
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .offset(y = (lineY - 3f).roundToInt().dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.error)
                                )
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(1.5.dp)
                                        .background(MaterialTheme.colorScheme.error)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
