package com.zhchmmx.idutmaterial.compat

import android.Manifest
import android.content.ContentValues
import android.content.pm.PackageManager
import android.provider.CalendarContract
import java.util.TimeZone

/** 日程描述里用来识别「本 App 写入的日程」的标记前缀，后面跟去重键。 */
private const val KEY_MARKER = "MyDUT-"

/** 提前多久提醒。 */
private const val REMINDER_MINUTES = 30

actual object SystemCalendar {

    actual val supported: Boolean = true

    private val permissions = arrayOf(
        Manifest.permission.READ_CALENDAR,
        Manifest.permission.WRITE_CALENDAR
    )

    private val context get() = platformContext().applicationContext

    actual fun hasPermission(): Boolean =
        permissions.all { context.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }

    /** Android 的授权弹窗走 Activity 的 launcher，这里只报告当前状态。 */
    actual fun requestAccessBlocking(): Boolean = hasPermission()

    /** 优先写主日历；没有主日历就取第一个可写的可见日历。 */
    private fun writableCalendarId(): Long? {
        val projection = arrayOf(
            CalendarContract.Calendars._ID,
            CalendarContract.Calendars.IS_PRIMARY
        )
        val selection = "${CalendarContract.Calendars.VISIBLE} = 1 AND " +
            "${CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL} >= " +
            "${CalendarContract.Calendars.CAL_ACCESS_CONTRIBUTOR}"
        val order = "${CalendarContract.Calendars.IS_PRIMARY} DESC, " +
            "${CalendarContract.Calendars._ID} ASC"
        return runCatching {
            context.contentResolver.query(
                CalendarContract.Calendars.CONTENT_URI,
                projection,
                selection,
                null,
                order
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getLong(0) else null
            }
        }.getOrNull()
    }

    /** 描述里第一行形如 `MyDUT-XXX|key` 的标记行。 */
    private fun markerLine(description: String?): String? =
        description?.lineSequence()
            ?.map { it.trim() }
            ?.firstOrNull { it.startsWith(KEY_MARKER) && it.contains('|') }

    /** 日历里由本 App 写入的日程：事件 id + 标记行。 */
    private fun markedEvents(): List<Pair<Long, String>> {
        if (!hasPermission()) return emptyList()
        val projection = arrayOf(
            CalendarContract.Events._ID,
            CalendarContract.Events.DESCRIPTION
        )
        val selection = "${CalendarContract.Events.DESCRIPTION} LIKE ? AND " +
            "${CalendarContract.Events.DELETED} = 0"
        val args = arrayOf("%$KEY_MARKER%")
        return runCatching {
            val list = mutableListOf<Pair<Long, String>>()
            context.contentResolver.query(
                CalendarContract.Events.CONTENT_URI,
                projection,
                selection,
                args,
                null
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(0)
                    val line = markerLine(cursor.getString(1)) ?: continue
                    list += id to line
                }
            }
            list
        }.getOrDefault(emptyList())
    }

    actual fun existingKeys(): Set<String> =
        markedEvents().map { it.second.substringAfter('|').trim() }.toSet()

    actual fun existingMarkers(): Set<String> = markedEvents().map { it.second }.toSet()

    actual fun insert(draft: CalendarEventDraft): Boolean {
        if (!hasPermission()) return false
        val calendarId = writableCalendarId() ?: return false
        val values = ContentValues().apply {
            put(CalendarContract.Events.CALENDAR_ID, calendarId)
            put(CalendarContract.Events.TITLE, draft.title)
            put(CalendarContract.Events.DESCRIPTION, draft.description)
            put(CalendarContract.Events.EVENT_LOCATION, draft.location)
            put(CalendarContract.Events.DTSTART, draft.startMillis)
            put(CalendarContract.Events.EVENT_TIMEZONE, TimeZone.getDefault().id)
            put(CalendarContract.Events.HAS_ALARM, 1)
            val rrule = draft.rrule
            if (!rrule.isNullOrBlank()) {
                // 重复日程必须写 DURATION 而不是 DTEND，否则系统日历会拒收。
                val seconds = ((draft.endMillis - draft.startMillis) / 1000L).coerceAtLeast(60L)
                put(CalendarContract.Events.DURATION, "P${seconds}S")
                put(CalendarContract.Events.RRULE, rrule)
            } else {
                put(CalendarContract.Events.DTEND, draft.endMillis)
            }
        }
        return runCatching {
            val uri = context.contentResolver.insert(CalendarContract.Events.CONTENT_URI, values)
                ?: return false
            val eventId = uri.lastPathSegment?.toLongOrNull() ?: return true
            val reminder = ContentValues().apply {
                put(CalendarContract.Reminders.EVENT_ID, eventId)
                put(CalendarContract.Reminders.MINUTES, REMINDER_MINUTES)
                put(CalendarContract.Reminders.METHOD, CalendarContract.Reminders.METHOD_ALERT)
            }
            context.contentResolver.insert(CalendarContract.Reminders.CONTENT_URI, reminder)
            true
        }.getOrDefault(false)
    }

    actual fun delete(match: (String) -> Boolean): Int {
        if (!hasPermission()) return 0
        val targets = markedEvents().filter { match(it.second) }
        var deleted = 0
        targets.forEach { (id, _) ->
            val count = runCatching {
                context.contentResolver.delete(
                    CalendarContract.Events.CONTENT_URI,
                    "${CalendarContract.Events._ID} = ?",
                    arrayOf(id.toString())
                )
            }.getOrDefault(0)
            deleted += count
        }
        return deleted
    }
}
