package com.zhchmmx.idutmaterial.data

import com.zhchmmx.idutmaterial.compat.CalendarEventDraft
import com.zhchmmx.idutmaterial.compat.LocalDate
import com.zhchmmx.idutmaterial.compat.SystemCalendar
import com.zhchmmx.idutmaterial.compat.ZoneId
import com.zhchmmx.idutmaterial.notification.ExamTimeParser

/**
 * 把考试安排写进系统日历。
 *
 * 去重靠日程描述里的标记行 `MyDUT-EXAM|<课程名>|<开始时间毫秒>`：
 * 每次写入前先读回日历里已有的标记，已存在的不重复添加。
 * 函数都是阻塞的，调用方必须放到 IO 线程。
 */
object ExamCalendar {

    private const val KEY_MARKER = "MyDUT-EXAM|"
    private const val DEFAULT_MINUTES = 120L
    private const val MINUTE_MS = 60_000L

    /** 一次添加的结果：新增、已存在跳过、写入失败、时间解析不出来。 */
    data class Outcome(
        val added: Int,
        val skipped: Int,
        val failed: Int,
        val unparsed: Int
    )

    /** 考试时间解析不出来时返回 null（页面上的按钮会置灰）。 */
    fun draftOf(record: ExamRecord): CalendarEventDraft? {
        val zone = ZoneId.systemDefault()
        val range = ExamTimeParser.parseRange(record.examTime, LocalDate.now(zone)) ?: return null
        val start = range.first.atZone(zone).toInstant().toEpochMilli()
        val parsedEnd = range.second?.atZone(zone)?.toInstant()?.toEpochMilli()
        val end = if (parsedEnd != null && parsedEnd > start) {
            parsedEnd
        } else {
            start + DEFAULT_MINUTES * MINUTE_MS
        }
        val name = record.courseName.trim()
        val key = "$name|$start"
        val detail = buildString {
            append(KEY_MARKER).append(key)
            record.courseCode?.takeIf { it.isNotBlank() }?.let { append('\n').append("课程代码 ").append(it) }
            val where = listOfNotNull(
                record.place.takeIf { it.isNotBlank() },
                record.seat?.takeIf { it.isNotBlank() }?.let { "座位 $it" }
            ).joinToString(" · ")
            if (where.isNotBlank()) append('\n').append(where)
            val meta = listOfNotNull(
                record.type?.takeIf { it.isNotBlank() },
                record.remark?.takeIf { it.isNotBlank() }
            ).joinToString(" · ")
            if (meta.isNotBlank()) append('\n').append(meta)
            append('\n').append("由 My大工 添加")
        }
        return CalendarEventDraft(
            key = key,
            title = "考试：$name",
            description = detail,
            location = record.place,
            startMillis = start,
            endMillis = end
        )
    }

    /** 这场考试在日历里的去重键；时间解析不出来时返回 null。 */
    fun keyOf(record: ExamRecord): String? = draftOf(record)?.key

    /** 日历里已经添加过的考试 key；不支持或没权限时返回空集合。 */
    fun existingKeys(): Set<String> {
        if (!SystemCalendar.supported || !SystemCalendar.hasPermission()) return emptySet()
        return SystemCalendar.existingMarkers()
            .filter { it.startsWith(KEY_MARKER) }
            .map { it.substringAfter('|').trim() }
            .toSet()
    }

    /** 把这场考试从日历里删掉，返回删掉几条。 */
    fun remove(record: ExamRecord): Int {
        val key = keyOf(record) ?: return 0
        if (!SystemCalendar.supported || !SystemCalendar.hasPermission()) return 0
        return SystemCalendar.delete { line ->
            line.startsWith(KEY_MARKER) && line.substringAfter('|').trim() == key
        }
    }

    /** 逐条写入，已存在的跳过。 */
    fun add(records: List<ExamRecord>): Outcome {
        if (!SystemCalendar.supported || !SystemCalendar.hasPermission()) {
            return Outcome(added = 0, skipped = 0, failed = records.size, unparsed = 0)
        }
        val existing = existingKeys()
        var added = 0
        var skipped = 0
        var failed = 0
        var unparsed = 0
        records.forEach { record ->
            val draft = draftOf(record)
            when {
                draft == null -> unparsed++
                draft.key in existing -> skipped++
                SystemCalendar.insert(draft) -> added++
                else -> failed++
            }
        }
        return Outcome(added = added, skipped = skipped, failed = failed, unparsed = unparsed)
    }
}
