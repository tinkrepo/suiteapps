package com.example.calender.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.calender.MainActivity
import com.example.calender.R
import com.example.calender.data.db.CalendarDbHelper
import com.example.calender.data.model.EntryStatus
import com.example.calender.domain.CurrencyFormat
import com.example.calender.domain.ScheduleAnalyzer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

class UpNextWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                updateWidgets(context, appWidgetManager, appWidgetIds)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private val timeFmt = DateTimeFormatter.ofPattern("h:mm a")
        private val dateFmt = DateTimeFormatter.ofPattern("EEE, MMM d")

        fun refreshAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, UpNextWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            if (ids.isNotEmpty()) {
                updateWidgets(context, manager, ids)
            }
        }

        private fun updateWidgets(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray
        ) {
            val db = CalendarDbHelper(context)
            val entries = db.getAllEntries()
            val today = LocalDate.now()
            val now = LocalTime.now()
            val occurrences = ScheduleAnalyzer.occurrencesForDate(entries, today)
            val nextOcc = occurrences.firstOrNull {
                it.entry.status != EntryStatus.COMPLETED &&
                    (it.entry.isAllDay || it.endTime.isAfter(now))
            }
            val freeWindows = ScheduleAnalyzer.findFreeWindows(occurrences, today, minMinutes = 90)
            val largestFree = freeWindows.maxByOrNull { it.durationMinutes }
            val committedSpend = occurrences.sumOf { it.entry.plannedAmount }

            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                0,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val dateLabel = today.format(dateFmt)
            val upNextTitle = nextOcc?.entry?.title ?: "No upcoming events"
            val upNextTime = when {
                nextOcc == null -> "Tap to add an event"
                nextOcc.entry.isAllDay -> "All day"
                else -> "${nextOcc.startTime.format(timeFmt)} – ${nextOcc.endTime.format(timeFmt)}"
            }
            val freeText = if (largestFree != null) {
                "Open: ${largestFree.startTime.format(timeFmt)} – ${largestFree.endTime.format(timeFmt)}"
            } else {
                "Schedule full today"
            }
            val spendText = if (committedSpend > 0.0) {
                CurrencyFormat.formatInr(committedSpend)
            } else {
                ""
            }

            for (appWidgetId in appWidgetIds) {
                val views = RemoteViews(context.packageName, R.layout.widget_up_next).apply {
                    setTextViewText(R.id.widget_date, dateLabel)
                    setTextViewText(R.id.widget_spend, spendText)
                    setViewVisibility(
                        R.id.widget_spend,
                        if (committedSpend > 0.0) android.view.View.VISIBLE else android.view.View.GONE
                    )
                    setTextViewText(R.id.widget_up_next_title, upNextTitle)
                    setTextViewText(R.id.widget_up_next_time, upNextTime)
                    setTextViewText(R.id.widget_free_window, freeText)
                    setOnClickPendingIntent(R.id.widget_root, pendingIntent)
                }
                appWidgetManager.updateAppWidget(appWidgetId, views)
            }
        }
    }
}
