package com.zhchmmx.idutmaterial.data

import com.zhchmmx.idutmaterial.compat.CalendarEventDraft
import com.zhchmmx.idutmaterial.compat.LocalDate
import com.zhchmmx.idutmaterial.compat.LocalTime
import com.zhchmmx.idutmaterial.compat.SystemCalendar
import com.zhchmmx.idutmaterial.compat.ZoneId

/**
 * 把整份课表写进系统日历。
 *
 * 一门课的周次先按连续段切开：连续的若干周写成一条重复日程（`FREQ=WEEKLY;COUNT=n`），
 * 单独一周就写一条普通日程；整份课表所有周次都写，包括已经过去的。
 * 去重靠描述里的标记行 `MyDUT-COURSE|<课程名>|<星期>|<节次>|<教室>|<首次时间>|<次数>`。
 * 函数都是阻塞的，调用方必须放到 IO 线程。
 */
object ScheduleCalendar {

    private const val KEY_MARKER = "MyDUT-COURSE|"
    private const val MINUTE_MS = 60_000L
    private const val FALLBACK_MINUTES = 45L

    data class Outcome(
        val added: Int,
        val skipped: Int,
        val failed: Int
    )

    /** 课表里没有当前周次时无法推算日期，返回 null。 */
    fun drafts(schedule: ScheduleRepository.Schedule): List<CalendarEventDraft>? {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val currentWeek = schedule.currentWeek?.takeIf { it in 1..30 } ?: return null
        val maxWeek = listOfNotNull(
            schedule.courses.filter { !it.weeksAll }.flatMap { it.weeks }.maxOrNull(),
            currentWeek
        ).maxOrNull()?.coerceIn(1, 30) ?: 20
        // 第 1 周的周一：拿本周周一按当前周次往前推。
        val baseMonday = today
            .minusDays((today.dayOfWeek.value - 1).toLong())
            .minusWeeks((currentWeek - 1).toLong())
        val slots = schedule.timeSlots.associateBy { it.indexNo }

        val drafts = mutableListOf<CalendarEventDraft>()
        schedule.courses.forEach { course ->
            val startSlot = slots[course.startUnit] ?: return@forEach
            val endSlot = slots[course.endUnit] ?: startSlot
            val startTime = parseClock(startSlot.start) ?: return@forEach
            val endTime = parseClock(endSlot.end) ?: startTime
            val weeks = if (course.weeksAll || course.weeks.isEmpty()) {
                (1..maxWeek).toList()
            } else {
                course.weeks.sorted()
            }

            // 连续周次合并成一段。
            val runs = mutableListOf<MutableList<Int>>()
            weeks.forEach { week ->
                val last = runs.lastOrNull()
                if (last != null && last.last() + 1 == week) last += week else runs += mutableListOf(week)
            }

            runs.forEach { run ->
                val firstDate = baseMonday.plusWeeks((run.first() - 1).toLong())
                    .plusDays((course.weekday - 1).toLong())
                val start = firstDate.atTime(startTime).atZone(zone).toInstant().toEpochMilli()
                val rawEnd = firstDate.atTime(endTime).atZone(zone).toInstant().toEpochMilli()
                val end = if (rawEnd > start) rawEnd else start + FALLBACK_MINUTES * MINUTE_MS
                val count = run.size
                val room = course.room.orEmpty()
                val key = "${course.name}|${course.weekday}|${course.startUnit}|${course.endUnit}|$room|$start|$count"
                val detail = buildString {
                    append(KEY_MARKER).append(key)
                    if (room.isNotBlank()) append('\n').append("地点 ").append(room)
                    course.teachers?.takeIf { it.isNotBlank() }?.let {
                        append('\n').append("教师 ").append(it)
                    }
                    append('\n').append(if (count > 1) "共 $count 周" else "单周")
                    append('\n').append("由 My大工 添加")
                }
                drafts += CalendarEventDraft(
                    key = key,
                    title = course.name,
                    description = detail,
                    location = room,
                    startMillis = start,
                    endMillis = end,
                    rrule = if (count > 1) "FREQ=WEEKLY;COUNT=$count" else null
                )
            }
        }
        return drafts
    }

    private fun parseClock(value: String): LocalTime? =
        runCatching { LocalTime.parse(value.take(5)) }.getOrNull()

    /** 日历里是否已经有本 App 写入的课表日程。 */
    fun hasAdded(): Boolean {
        if (!SystemCalendar.supported || !SystemCalendar.hasPermission()) return false
        return SystemCalendar.existingMarkers().any { it.startsWith(KEY_MARKER) }
    }

    /** 把本 App 写入的课表日程全部删掉，返回删掉几条。 */
    fun removeAll(): Int {
        if (!SystemCalendar.supported || !SystemCalendar.hasPermission()) return 0
        return SystemCalendar.delete { it.startsWith(KEY_MARKER) }
    }

    /** 一次把整份课表写进日历，已存在的跳过。课表没有当前周次时返回 null。 */
    fun add(schedule: ScheduleRepository.Schedule): Outcome? {
        val drafts = drafts(schedule) ?: return null
        if (!SystemCalendar.supported || !SystemCalendar.hasPermission()) {
            return Outcome(added = 0, skipped = 0, failed = drafts.size)
        }
        val existing = SystemCalendar.existingMarkers()
            .filter { it.startsWith(KEY_MARKER) }
            .map { it.substringAfter('|').trim() }
            .toSet()
        var added = 0
        var skipped = 0
        var failed = 0
        drafts.forEach { draft ->
            when {
                draft.key in existing -> skipped++
                SystemCalendar.insert(draft) -> added++
                else -> failed++
            }
        }
        return Outcome(added = added, skipped = skipped, failed = failed)
    }
}
