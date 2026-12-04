package com.example.calender.data.db

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.example.calender.data.model.CalendarEntry
import com.example.calender.data.model.CategoryTag
import com.example.calender.data.model.ChecklistItem
import com.example.calender.data.model.EnergyTag
import com.example.calender.data.model.EntryStatus
import com.example.calender.data.model.EntryType
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

class CalendarDbHelper(context: Context) : SQLiteOpenHelper(
    context.applicationContext,
    DATABASE_NAME,
    null,
    DATABASE_VERSION
) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $TABLE_ENTRIES (
                $COL_ID TEXT PRIMARY KEY,
                $COL_TITLE TEXT NOT NULL,
                $COL_ENTRY_TYPE TEXT NOT NULL,
                $COL_START_TIME INTEGER,
                $COL_END_TIME INTEGER,
                $COL_IS_ALL_DAY INTEGER NOT NULL DEFAULT 0,
                $COL_RECURRENCE_RULE TEXT,
                $COL_CATEGORY_TAG TEXT NOT NULL,
                $COL_ENERGY_TAG TEXT NOT NULL DEFAULT 'NEUTRAL',
                $COL_PLANNED_AMOUNT REAL NOT NULL DEFAULT 0.0,
                $COL_ACTUAL_AMOUNT REAL NOT NULL DEFAULT 0.0,
                $COL_CHECKLIST_ITEMS TEXT NOT NULL DEFAULT '[]',
                $COL_STATUS TEXT NOT NULL DEFAULT 'pending',
                $COL_HAS_TRAVEL_BUFFER INTEGER NOT NULL DEFAULT 0,
                $COL_BUFFER_MINUTES INTEGER NOT NULL DEFAULT 15,
                $COL_IS_MILESTONE INTEGER NOT NULL DEFAULT 0,
                $COL_NOTES TEXT NOT NULL DEFAULT ''
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_entries_start ON $TABLE_ENTRIES($COL_START_TIME)")
        db.execSQL("CREATE INDEX idx_entries_type ON $TABLE_ENTRIES($COL_ENTRY_TYPE)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            // Remove initial v1 demo seed entries so the app starts clean
            db.delete(TABLE_ENTRIES, null, null)
        }
    }

    fun getAllEntries(): List<CalendarEntry> {
        val db = readableDatabase
        val result = mutableListOf<CalendarEntry>()
        db.rawQuery("SELECT * FROM $TABLE_ENTRIES ORDER BY $COL_START_TIME ASC", null).use { cursor ->
            while (cursor.moveToNext()) {
                result.add(cursor.toCalendarEntry())
            }
        }
        return result
    }

    fun upsertEntry(entry: CalendarEntry) {
        val db = writableDatabase
        db.insertWithOnConflict(
            TABLE_ENTRIES,
            null,
            entry.toContentValues(),
            SQLiteDatabase.CONFLICT_REPLACE
        )
    }

    fun deleteEntry(id: String) {
        writableDatabase.delete(TABLE_ENTRIES, "$COL_ID = ?", arrayOf(id))
    }

    private fun CalendarEntry.toContentValues(): ContentValues = ContentValues().apply {
        put(COL_ID, id)
        put(COL_TITLE, title)
        put(COL_ENTRY_TYPE, entryType.dbValue)
        if (startTimeMillis != null) put(COL_START_TIME, startTimeMillis) else putNull(COL_START_TIME)
        if (endTimeMillis != null) put(COL_END_TIME, endTimeMillis) else putNull(COL_END_TIME)
        put(COL_IS_ALL_DAY, if (isAllDay) 1 else 0)
        if (recurrenceRule != null) put(COL_RECURRENCE_RULE, recurrenceRule) else putNull(COL_RECURRENCE_RULE)
        put(COL_CATEGORY_TAG, categoryTag.dbValue)
        put(COL_ENERGY_TAG, energyTag.name)
        put(COL_PLANNED_AMOUNT, plannedAmount)
        put(COL_ACTUAL_AMOUNT, actualAmount)
        put(COL_CHECKLIST_ITEMS, serializeChecklist(checklistItems))
        put(COL_STATUS, status.dbValue)
        put(COL_HAS_TRAVEL_BUFFER, if (hasTravelBuffer) 1 else 0)
        put(COL_BUFFER_MINUTES, bufferMinutes)
        put(COL_IS_MILESTONE, if (isMilestone) 1 else 0)
        put(COL_NOTES, notes)
    }

    private fun Cursor.toCalendarEntry(): CalendarEntry {
        val startIdx = getColumnIndexOrThrow(COL_START_TIME)
        val endIdx = getColumnIndexOrThrow(COL_END_TIME)
        val recIdx = getColumnIndexOrThrow(COL_RECURRENCE_RULE)
        return CalendarEntry(
            id = getString(getColumnIndexOrThrow(COL_ID)),
            title = getString(getColumnIndexOrThrow(COL_TITLE)),
            entryType = EntryType.fromDb(getString(getColumnIndexOrThrow(COL_ENTRY_TYPE))),
            startTimeMillis = if (isNull(startIdx)) null else getLong(startIdx),
            endTimeMillis = if (isNull(endIdx)) null else getLong(endIdx),
            isAllDay = getInt(getColumnIndexOrThrow(COL_IS_ALL_DAY)) == 1,
            recurrenceRule = if (isNull(recIdx)) null else getString(recIdx),
            categoryTag = CategoryTag.fromDb(getString(getColumnIndexOrThrow(COL_CATEGORY_TAG))),
            energyTag = EnergyTag.fromDb(getString(getColumnIndexOrThrow(COL_ENERGY_TAG))),
            plannedAmount = getDouble(getColumnIndexOrThrow(COL_PLANNED_AMOUNT)),
            actualAmount = getDouble(getColumnIndexOrThrow(COL_ACTUAL_AMOUNT)),
            checklistItems = deserializeChecklist(getString(getColumnIndexOrThrow(COL_CHECKLIST_ITEMS))),
            status = EntryStatus.fromDb(getString(getColumnIndexOrThrow(COL_STATUS))),
            hasTravelBuffer = getInt(getColumnIndexOrThrow(COL_HAS_TRAVEL_BUFFER)) == 1,
            bufferMinutes = getInt(getColumnIndexOrThrow(COL_BUFFER_MINUTES)),
            isMilestone = getInt(getColumnIndexOrThrow(COL_IS_MILESTONE)) == 1,
            notes = getString(getColumnIndexOrThrow(COL_NOTES)) ?: ""
        )
    }

    private fun serializeChecklist(items: List<ChecklistItem>): String {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("text", item.text)
                    put("isDone", item.isDone)
                }
            )
        }
        return arr.toString()
    }

    private fun deserializeChecklist(raw: String?): List<ChecklistItem> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        ChecklistItem(
                            id = obj.optString("id", UUID.randomUUID().toString()),
                            text = obj.optString("text", ""),
                            isDone = obj.optBoolean("isDone", false)
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    companion object {
        const val DATABASE_NAME = "calender_entries.db"
        const val DATABASE_VERSION = 2
        const val TABLE_ENTRIES = "entries_table"

        const val COL_ID = "id"
        const val COL_TITLE = "title"
        const val COL_ENTRY_TYPE = "entry_type"
        const val COL_START_TIME = "start_time"
        const val COL_END_TIME = "end_time"
        const val COL_IS_ALL_DAY = "is_all_day"
        const val COL_RECURRENCE_RULE = "recurrence_rule"
        const val COL_CATEGORY_TAG = "category_tag"
        const val COL_ENERGY_TAG = "energy_tag"
        const val COL_PLANNED_AMOUNT = "planned_amount"
        const val COL_ACTUAL_AMOUNT = "actual_amount"
        const val COL_CHECKLIST_ITEMS = "checklist_items"
        const val COL_STATUS = "status"
        const val COL_HAS_TRAVEL_BUFFER = "has_travel_buffer"
        const val COL_BUFFER_MINUTES = "buffer_minutes"
        const val COL_IS_MILESTONE = "is_milestone"
        const val COL_NOTES = "notes"
    }
}
