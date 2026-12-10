package com.zhchmmx.idutmaterial.notification

import com.zhchmmx.idutmaterial.compat.LocalDate
import com.zhchmmx.idutmaterial.compat.LocalDateTime
import com.zhchmmx.idutmaterial.compat.LocalTime

object ExamTimeParser {

    fun parse(raw: String, today: LocalDate): LocalDateTime? =
        parseRange(raw, today)?.first

    /**
     * 返回 [开始, 结束]；考试时间常见格式是 `09:00-11:00`。
     * 只有开始时间时结束为 null，由调用方决定是否按默认时长处理。
     */
    fun parseRange(raw: String, today: LocalDate): Pair<LocalDateTime, LocalDateTime?>? {
        if (raw.isBlank()) return null
        val normalized = raw
            .replace('：', ':')
            .replace('－', '-')
            .replace('—', '-')
            .replace('\u00A0', ' ')
            .replace(Regex("\\s+"), " ")

        val date = parseDate(normalized, today) ?: return null
        val range = Regex("(\\d{1,2})\\s*:\\s*(\\d{2})\\s*[-~～至到]\\s*(\\d{1,2})\\s*:\\s*(\\d{2})")
            .find(normalized)
        val startMatch = range
            ?: Regex("(\\d{1,2})\\s*:\\s*(\\d{2})").find(normalized)
            ?: return null
        val start = timeOf(startMatch.groupValues[1], startMatch.groupValues[2]) ?: return null
        val end = if (range != null) {
            timeOf(startMatch.groupValues[3], startMatch.groupValues[4])
        } else {
            null
        }
        return LocalDateTime.of(date, start) to end?.let { LocalDateTime.of(date, it) }
    }

    private fun timeOf(hourText: String, minuteText: String): LocalTime? {
        val hour = hourText.toIntOrNull() ?: return null
        val minute = minuteText.toIntOrNull() ?: return null
        if (hour !in 0..23 || minute !in 0..59) return null
        return LocalTime.of(hour, minute)
    }

    private fun parseDate(raw: String, today: LocalDate): LocalDate? {
        val full = Regex("(\\d{4})\\s*[年./-]\\s*(\\d{1,2})\\s*[月./-]\\s*(\\d{1,2})")
            .find(raw)
        if (full != null) {
            val year = full.groupValues[1].toIntOrNull() ?: return null
            val month = full.groupValues[2].toIntOrNull() ?: return null
            val day = full.groupValues[3].toIntOrNull() ?: return null
            return runCatching { LocalDate.of(year, month, day) }.getOrNull()
        }
        val short = Regex("(\\d{1,2})\\s*月\\s*(\\d{1,2})\\s*日")
            .find(raw)
            ?: Regex("(\\d{1,2})\\s*-\\s*(\\d{1,2})")
                .find(raw)
            ?: return null
        val month = short.groupValues[1].toIntOrNull() ?: return null
        val day = short.groupValues[2].toIntOrNull() ?: return null
        var date = runCatching { LocalDate.of(today.year, month, day) }.getOrNull() ?: return null
        if (date.isBefore(today.minusMonths(6))) {
            date = runCatching { LocalDate.of(today.year + 1, month, day) }.getOrNull() ?: date
        }
        return date
    }
}
