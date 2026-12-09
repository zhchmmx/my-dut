package com.zhchmmx.idutmaterial.notification

import com.zhchmmx.idut.json.JSONArray
import com.zhchmmx.idut.json.JSONObject
import com.zhchmmx.idutmaterial.compat.DateTimeFormatter
import com.zhchmmx.idutmaterial.compat.Instant
import com.zhchmmx.idutmaterial.compat.LocalDate
import com.zhchmmx.idutmaterial.compat.LocalTime
import com.zhchmmx.idutmaterial.compat.PlatformContext
import com.zhchmmx.idutmaterial.compat.ZoneId
import com.zhchmmx.idutmaterial.compat.getSharedPreferences
import com.zhchmmx.idutmaterial.data.AppSettings
import com.zhchmmx.idutmaterial.data.CampusMessage
import com.zhchmmx.idutmaterial.data.ExamData
import com.zhchmmx.idutmaterial.data.ExamRecord
import com.zhchmmx.idutmaterial.data.ScheduleRepository
import com.zhchmmx.idutmaterial.ui.IosNavHub
import platform.Foundation.NSDate
import platform.Foundation.NSDateComponents
import platform.Foundation.dateWithTimeIntervalSince1970
import platform.UserNotifications.UNCalendarNotificationTrigger
import platform.UserNotifications.UNMutableNotificationContent
import platform.UserNotifications.UNNotificationRequest
import platform.UserNotifications.UNNotificationSound
import platform.UserNotifications.UNTimeIntervalNotificationTrigger
import platform.UserNotifications.UNUserNotificationCenter
import kotlin.math.abs

/**
 * iOS 通知/提醒：UNUserNotificationCenter 等价实现 Android 的
 * NotificationManager + AlarmManager。后台轮询由 iosApp 的 BGTaskScheduler 承接。
 */

private fun center() = UNUserNotificationCenter.currentNotificationCenter()

private fun requestAuthOnce() {
    center().requestAuthorizationWithOptions(
        platform.UserNotifications.UNAuthorizationOptionAlert or
            platform.UserNotifications.UNAuthorizationOptionSound or
            platform.UserNotifications.UNAuthorizationOptionBadge
    ) { _, _ -> }
}

private fun post(id: String, title: String, body: String, atMillis: Long? = null) {
    val content = UNMutableNotificationContent()
    content.setTitle(title)
    content.setBody(body)
    content.setSound(UNNotificationSound.defaultSound())
    val trigger = if (atMillis != null) {
        val date = NSDate.dateWithTimeIntervalSince1970(atMillis / 1000.0)
        val comps = NSDateComponents()
        val cal = platform.Foundation.NSCalendar.currentCalendar
        comps.setYear(cal.component(platform.Foundation.NSCalendarUnitYear, date))
        comps.setMonth(cal.component(platform.Foundation.NSCalendarUnitMonth, date))
        comps.setDay(cal.component(platform.Foundation.NSCalendarUnitDay, date))
        comps.setHour(cal.component(platform.Foundation.NSCalendarUnitHour, date))
        comps.setMinute(cal.component(platform.Foundation.NSCalendarUnitMinute, date))
        UNCalendarNotificationTrigger.triggerWithDateMatchingComponents(comps, false)
    } else {
        UNTimeIntervalNotificationTrigger.triggerWithTimeInterval(1.0, false)
    }
    center().addNotificationRequest(
        UNNotificationRequest.requestWithIdentifier(id, content, trigger)
    ) { _ -> }
}

actual object MessageNotifications {
    actual fun ensureChannel(context: PlatformContext) { requestAuthOnce() }

    actual fun notifyNew(context: PlatformContext, message: CampusMessage) {
        requestAuthOnce()
        post("msg-${message.id}", message.title, message.content.take(120))
    }
}

actual object MessagePollingScheduler {
    // iOS 的后台刷新由 iosApp Swift 侧 BGAppRefreshTask 注册；
    // 这里只维护开关，前台轮询由 AppRoot 的 LaunchedEffect 负责。
    actual fun schedule(context: PlatformContext) {
        context.getSharedPreferences("message_polling", 0).edit().putBoolean("enabled", true).apply()
    }

    actual fun cancel(context: PlatformContext) {
        context.getSharedPreferences("message_polling", 0).edit().putBoolean("enabled", false).apply()
    }

    actual fun setEnabled(context: PlatformContext, enabled: Boolean) {
        if (enabled) schedule(context) else cancel(context)
    }
}

actual object ReminderNotifications {
    actual fun ensureChannels(context: PlatformContext) { requestAuthOnce() }

    actual fun notifyCourse(context: PlatformContext, title: String, detail: String, startText: String) {
        requestAuthOnce()
        post("course-now-$title-$startText", "上课提醒：$title", "$startText · $detail")
    }

    actual fun notifyExam(context: PlatformContext, title: String, detail: String, startText: String) {
        requestAuthOnce()
        post("exam-now-$title-$startText", "考试提醒：$title", "$startText · $detail")
    }

    actual fun notifyTest(context: PlatformContext) {
        requestAuthOnce()
        post("reminder-test", "提醒测试", "如果你看到这条通知，说明课程/考试提醒已经可用。")
    }
}

actual object ReminderScheduler {
    private const val PREFS = "reminder_prefs"
    private const val KEY_SCHEDULE = "schedule_json"
    private const val KEY_SAVED_AT = "saved_at"
    private const val KEY_EXAMS = "exams_json"
    private const val LEAD_MINUTES = 15L
    private const val HORIZON_DAYS = 14L
    private const val DAY_MS = 24L * 60 * 60 * 1000

    private data class Event(
        val type: String,
        val title: String,
        val detail: String,
        val startText: String,
        val startAt: Long,
        val triggerAt: Long,
        val code: Int
    )

    actual fun updateSchedule(context: PlatformContext, schedule: ScheduleRepository.Schedule) {
        context.getSharedPreferences(PREFS, 0).edit()
            .putString(KEY_SCHEDULE, schedule.rawJson)
            .putLong(KEY_SAVED_AT, com.zhchmmx.idut.util.nowMillis())
            .apply()
        reschedule(context)
    }

    actual fun updateExam(context: PlatformContext, data: ExamData) {
        val array = JSONArray()
        data.records.forEach { record ->
            array.put(
                JSONObject()
                    .put("courseName", record.courseName)
                    .put("examTime", record.examTime)
                    .put("place", record.place)
                    .put("seat", record.seat ?: "")
            )
        }
        context.getSharedPreferences(PREFS, 0).edit()
            .putString(KEY_EXAMS, array.toString())
            .apply()
        reschedule(context)
    }

    actual fun onSettingsChanged(context: PlatformContext) {
        if (!AppSettings.anyReminderEnabled(context)) {
            cancelAll(context)
        } else {
            reschedule(context)
        }
    }

    actual fun scheduleUpcoming(context: PlatformContext) = reschedule(context)

    actual fun scheduleFromStored(context: PlatformContext) = reschedule(context)

    actual fun onAppStart(context: PlatformContext) {
        requestAuthOnce()
        reschedule(context)
    }

    actual fun openSchedule(context: PlatformContext) { IosNavHub.push("schedule") }

    actual fun openExam(context: PlatformContext) { IosNavHub.push("exam") }

    private fun cancelAll(context: PlatformContext) {
        center().removeAllPendingNotificationRequests()
    }

    private fun reschedule(context: PlatformContext) {
        cancelAll(context)
        if (!AppSettings.anyReminderEnabled(context)) return
        val now = com.zhchmmx.idut.util.nowMillis()
        val end = now + HORIZON_DAYS * DAY_MS
        val events = mutableListOf<Event>()
        if (AppSettings.isCourseReminderEnabled(context)) events += courseEvents(context, now, end)
        if (AppSettings.isExamReminderEnabled(context)) events += examEvents(context, now, end)
        events.distinctBy { it.code }.forEach { event ->
            post(
                id = "reminder-${event.code}",
                title = (if (event.type == "course") "上课提醒：" else "考试提醒：") + event.title,
                body = "${event.startText} · ${event.detail}",
                atMillis = event.triggerAt
            )
        }
    }

    private fun courseEvents(context: PlatformContext, now: Long, end: Long): List<Event> {
        val prefs = context.getSharedPreferences(PREFS, 0)
        val raw = prefs.getString(KEY_SCHEDULE, null) ?: return emptyList()
        val savedAt = prefs.getLong(KEY_SAVED_AT, 0L)
        val cache = runCatching { ScheduleRepository.parseCache(raw) }.getOrNull() ?: return emptyList()
        val zone = ZoneId.systemDefault()
        val savedDate = Instant.ofEpochMilli(savedAt).atZone(zone).toLocalDate()
        val baseMonday = savedDate
            .minusDays((savedDate.dayOfWeek.value - 1).toLong())
            .minusWeeks(((cache.currentWeek ?: 1) - 1).toLong())
        val today = LocalDate.now(zone)
        val events = mutableListOf<Event>()
        for (course in cache.courses) {
            val startSlot = cache.timeSlots.firstOrNull { it.indexNo == course.startUnit } ?: continue
            val startTime = runCatching { LocalTime.parse(startSlot.start.take(5)) }.getOrNull() ?: continue
            val endSlot = cache.timeSlots.firstOrNull { it.indexNo == course.endUnit }
            for (week in 1..40) {
                if (!course.weeksAll && course.weeks.isNotEmpty() && week !in course.weeks) continue
                val date = baseMonday.plusWeeks((week - 1).toLong())
                    .plusDays((course.weekday - 1).toLong())
                if (date.isBefore(today) || date.isAfter(today.plusDays(HORIZON_DAYS))) continue
                val startAt = date.atTime(startTime).atZone(zone).toInstant().toEpochMilli()
                val triggerAt = startAt - LEAD_MINUTES * 60_000L
                if (triggerAt <= now || triggerAt > end) continue
                val detail = listOf(course.room.orEmpty(), course.teachers.orEmpty())
                    .filter { it.isNotBlank() }.joinToString(" · ")
                val startText = date.format(DateTimeFormatter.ofPattern("M月d日")) +
                    " " + startSlot.start + if (endSlot == null) "" else "-${endSlot.end}"
                events += Event(
                    type = "course",
                    title = course.name,
                    detail = detail,
                    startText = startText,
                    startAt = startAt,
                    triggerAt = triggerAt,
                    code = stableCode("course:${course.name}:$startAt:${course.room}")
                )
            }
        }
        return events
    }

    private fun examEvents(context: PlatformContext, now: Long, end: Long): List<Event> {
        val raw = context.getSharedPreferences(PREFS, 0).getString(KEY_EXAMS, null) ?: return emptyList()
        val records = runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { i ->
                val item = array.optJSONObject(i) ?: return@mapNotNull null
                ExamRecord(
                    courseName = item.optString("courseName"),
                    courseCode = null,
                    examTime = item.optString("examTime"),
                    place = item.optString("place"),
                    seat = item.optString("seat").takeIf { it.isNotBlank() },
                    type = null,
                    status = null,
                    remark = null
                )
            }
        }.getOrDefault(emptyList())
        val zone = ZoneId.systemDefault()
        return records.mapNotNull { record ->
            val dateTime = ExamTimeParser.parse(record.examTime, LocalDate.now(zone)) ?: return@mapNotNull null
            val startAt = dateTime.atZone(zone).toInstant().toEpochMilli()
            val triggerAt = startAt - LEAD_MINUTES * 60_000L
            if (startAt <= now || triggerAt > end || triggerAt <= now) return@mapNotNull null
            val detail = listOf(record.place, record.seat?.let { "座位 $it" })
                .filter { !it.isNullOrBlank() }.joinToString(" · ")
            val startText = dateTime.format(DateTimeFormatter.ofPattern("M月d日 HH:mm"))
            Event(
                type = "exam",
                title = record.courseName,
                detail = detail,
                startText = startText,
                startAt = startAt,
                triggerAt = triggerAt,
                code = stableCode("exam:${record.courseName}:$startAt:${record.place}")
            )
        }
    }

    private fun stableCode(key: String): Int {
        val code = abs(key.hashCode())
        return if (code == 0) 1 else code
    }
}