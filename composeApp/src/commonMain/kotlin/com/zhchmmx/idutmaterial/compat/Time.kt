package com.zhchmmx.idutmaterial.compat

import kotlinx.datetime.Clock
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.Instant as KInstant
import kotlinx.datetime.LocalDate as KLocalDate
import kotlinx.datetime.LocalDateTime as KLocalDateTime
import kotlinx.datetime.LocalTime as KLocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime

/**
 * java.time 的跨平台替身：只覆盖原工程实际用到的 API 面，
 * 语义与 java.time 保持一致（本地时区、ISO 解析、格式化模式子集）。
 * 底层 kotlinx-datetime。
 */

class Locale private constructor(val tag: String) {
    companion object {
        val CHINA = Locale("zh-CN")
        val US = Locale("en-US")
        val ROOT = Locale("")
    }
}

class DayOfWeek internal constructor(val value: Int)

class LocalDate internal constructor(internal val k: KLocalDate) : Comparable<LocalDate> {
    val year: Int get() = k.year
    val monthValue: Int get() = k.monthNumber
    val dayOfMonth: Int get() = k.dayOfMonth
    val dayOfWeek: DayOfWeek get() = DayOfWeek(k.dayOfWeek.isoDayNumber)

    fun plusDays(days: Long): LocalDate = LocalDate(k.plus(days.toInt(), DateTimeUnit.DAY))
    fun isBefore(other: LocalDate): Boolean = k < other.k
    fun isAfter(other: LocalDate): Boolean = k > other.k
    fun plusDays(days: Int): LocalDate = plusDays(days.toLong())
    fun minusDays(days: Long): LocalDate = LocalDate(k.minus(days.toInt(), DateTimeUnit.DAY))
    fun minusDays(days: Int): LocalDate = minusDays(days.toLong())
    fun plusWeeks(weeks: Long): LocalDate = plusDays(weeks * 7)
    fun minusWeeks(weeks: Long): LocalDate = minusDays(weeks * 7)
    fun minusMonths(months: Long): LocalDate = LocalDate(k.minus(months.toInt(), DateTimeUnit.MONTH))
    fun plusMonths(months: Long): LocalDate = LocalDate(k.plus(months.toInt(), DateTimeUnit.MONTH))
    fun atStartOfDay(): LocalDateTime = LocalDateTime(k.year, k.monthNumber, k.dayOfMonth, 0, 0, 0)
    fun atStartOfDay(zone: ZoneId): ZonedDateTime = atStartOfDay().atZone(zone)
    fun atTime(time: LocalTime): LocalDateTime =
        LocalDateTime(k.year, k.monthNumber, k.dayOfMonth, time.hour, time.minute, time.second)
    fun atTime(hour: Int, minute: Int): LocalDateTime =
        LocalDateTime(k.year, k.monthNumber, k.dayOfMonth, hour, minute, 0)
    fun format(formatter: DateTimeFormatter): String = formatter.format(this)
    fun toEpochDay(): Long = k.toEpochDays().toLong()
    operator override fun compareTo(other: LocalDate): Int = k.compareTo(other.k)
    override fun equals(other: Any?): Boolean = other is LocalDate && k == other.k
    override fun hashCode(): Int = k.hashCode()
    override fun toString(): String = k.toString()

    companion object {
        fun now(): LocalDate = LocalDate(Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date)
        fun now(zone: ZoneId): LocalDate = LocalDate(Clock.System.now().toLocalDateTime(zone.tz).date)
        fun of(year: Int, month: Int, day: Int): LocalDate = LocalDate(KLocalDate(year, month, day))
        fun parse(text: String): LocalDate = LocalDate(KLocalDate.parse(text))
        fun ofEpochDay(epochDay: Long): LocalDate = LocalDate(KLocalDate.fromEpochDays(epochDay.toInt()))
    }
}

class LocalTime internal constructor(internal val k: KLocalTime) : Comparable<LocalTime> {
    val hour: Int get() = k.hour
    val minute: Int get() = k.minute
    val second: Int get() = k.second

    fun isBefore(other: LocalTime): Boolean = k < other.k
    fun isAfter(other: LocalTime): Boolean = k > other.k
    fun plusHours(hours: Long): LocalTime = ofSecondOfDay(modDay(k.toSecondOfDay() + hours * 3600))
    fun plusHours(hours: Int): LocalTime = plusHours(hours.toLong())
    fun plusMinutes(minutes: Long): LocalTime = ofSecondOfDay(modDay(k.toSecondOfDay() + minutes * 60))
    fun minusMinutes(minutes: Long): LocalTime = ofSecondOfDay(modDay(k.toSecondOfDay() - minutes * 60))
    fun minusHours(hours: Long): LocalTime = ofSecondOfDay(modDay(k.toSecondOfDay() - hours * 3600))
    fun toSecondOfDay(): Int = k.toSecondOfDay()
    fun format(formatter: DateTimeFormatter): String = formatter.format(this)
    operator override fun compareTo(other: LocalTime): Int = k.compareTo(other.k)
    override fun equals(other: Any?): Boolean = other is LocalTime && k == other.k
    override fun hashCode(): Int = k.hashCode()
    override fun toString(): String = k.toString()

    companion object {
        val MAX: LocalTime = LocalTime(KLocalTime(23, 59, 59, 999_999_999))
        val MIN: LocalTime = LocalTime(KLocalTime(0, 0))
        fun now(): LocalTime = LocalTime(Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).time)
        fun now(zone: ZoneId): LocalTime = LocalTime(Clock.System.now().toLocalDateTime(zone.tz).time)
        fun of(hour: Int, minute: Int, second: Int = 0): LocalTime = LocalTime(KLocalTime(hour, minute, second))
        fun parse(text: String): LocalTime = LocalTime(KLocalTime.parse(text))
        fun ofSecondOfDay(secondOfDay: Int): LocalTime = LocalTime(KLocalTime.fromSecondOfDay(secondOfDay))
    }
}

class LocalDateTime internal constructor(internal val k: KLocalDateTime) : Comparable<LocalDateTime> {
    constructor(year: Int, month: Int, day: Int, hour: Int, minute: Int, second: Int = 0) :
        this(KLocalDateTime(year, month, day, hour, minute, second))

    fun toLocalDate(): LocalDate = LocalDate(k.date)
    fun toLocalTime(): LocalTime = LocalTime(k.time)
    fun atZone(zone: ZoneId): ZonedDateTime = ZonedDateTime(this, zone)
    fun plusDays(days: Long): LocalDateTime = LocalDateTime(KLocalDateTime(k.date.plus(days.toInt(), DateTimeUnit.DAY), k.time))
    fun minusDays(days: Long): LocalDateTime = LocalDateTime(KLocalDateTime(k.date.minus(days.toInt(), DateTimeUnit.DAY), k.time))
    fun format(formatter: DateTimeFormatter): String = formatter.format(this)
    operator override fun compareTo(other: LocalDateTime): Int = k.compareTo(other.k)
    override fun equals(other: Any?): Boolean = other is LocalDateTime && k == other.k
    override fun hashCode(): Int = k.hashCode()
    override fun toString(): String = k.toString()

    companion object {
        fun of(date: LocalDate, time: LocalTime): LocalDateTime = LocalDateTime(KLocalDateTime(date.k, time.k))
        fun of(year: Int, month: Int, day: Int, hour: Int, minute: Int, second: Int = 0): LocalDateTime =
            LocalDateTime(year, month, day, hour, minute, second)
        fun now(): LocalDateTime = LocalDateTime(Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()))
        fun now(zone: ZoneId): LocalDateTime = LocalDateTime(Clock.System.now().toLocalDateTime(zone.tz))
        fun parse(text: String): LocalDateTime = LocalDateTime(KLocalDateTime.parse(text))
    }
}

class ZoneId private constructor(val id: String) {
    internal val tz: TimeZone get() = if (id == "SYSTEM") TimeZone.currentSystemDefault() else TimeZone.of(id)
    companion object {
        fun systemDefault(): ZoneId = ZoneId("SYSTEM")
        fun of(id: String): ZoneId = ZoneId(id)
    }
}

class Instant internal constructor(internal val k: KInstant) : Comparable<Instant> {
    fun toEpochMilli(): Long = k.toEpochMilliseconds()
    fun atZone(zone: ZoneId): ZonedDateTime =
        ZonedDateTime(LocalDateTime(k.toLocalDateTime(zone.tz)), zone)
    fun plusSeconds(seconds: Long): Instant = Instant(k.plus(seconds.toInt(), DateTimeUnit.SECOND))
    fun minusSeconds(seconds: Long): Instant = Instant(k.minus(seconds.toInt(), DateTimeUnit.SECOND))
    operator override fun compareTo(other: Instant): Int = k.compareTo(other.k)
    override fun equals(other: Any?): Boolean = other is Instant && k == other.k
    override fun hashCode(): Int = k.hashCode()
    override fun toString(): String = k.toString()

    companion object {
        fun now(): Instant = Instant(Clock.System.now())
        fun ofEpochMilli(milli: Long): Instant = Instant(KInstant.fromEpochMilliseconds(milli))
    }
}

class ZonedDateTime internal constructor(val dateTime: LocalDateTime, val zone: ZoneId) {
    fun toLocalDate(): LocalDate = dateTime.toLocalDate()
    fun toLocalTime(): LocalTime = dateTime.toLocalTime()
    fun toInstant(): Instant = Instant(dateTime.k.toInstant(zone.tz))
    fun toEpochMilli(): Long = toInstant().toEpochMilli()
    fun format(formatter: DateTimeFormatter): String = formatter.format(dateTime)
    fun plusDays(days: Long): ZonedDateTime = ZonedDateTime(dateTime.plusDays(days), zone)
    companion object {
        fun now(): ZonedDateTime = ZonedDateTime(LocalDateTime.now(), ZoneId.systemDefault())
        fun now(zone: ZoneId): ZonedDateTime = ZonedDateTime(LocalDateTime.now(zone), zone)
        fun ofInstant(instant: Instant, zone: ZoneId): ZonedDateTime = instant.atZone(zone)
    }
}

class Duration private constructor(val seconds: Long) {
    fun toMinutes(): Long = seconds / 60
    fun toSeconds(): Long = seconds
    fun toMillis(): Long = seconds * 1000
    companion object {
        fun between(start: LocalTime, end: LocalTime): Duration =
            Duration((end.toSecondOfDay() - start.toSecondOfDay()).toLong())
        fun between(start: Instant, end: Instant): Duration =
            Duration((end.toEpochMilli() - start.toEpochMilli()) / 1000)
        fun ofMinutes(minutes: Long): Duration = Duration(minutes * 60)
        fun ofSeconds(seconds: Long): Duration = Duration(seconds)
        fun ofMillis(millis: Long): Duration = Duration(millis / 1000)
    }
}

class DateTimeFormatter private constructor(val pattern: String, val locale: Locale) {
    fun format(date: LocalDate): String = render(
        year = date.year, month = date.monthValue, day = date.dayOfMonth,
        hour = null, minute = null, second = null, weekday = date.dayOfWeek.value
    )
    fun format(time: LocalTime): String = render(
        year = null, month = null, day = null,
        hour = time.hour, minute = time.minute, second = time.second, weekday = null
    )
    fun format(dateTime: LocalDateTime): String = render(
        year = dateTime.k.year, month = dateTime.k.monthNumber, day = dateTime.k.dayOfMonth,
        hour = dateTime.k.hour, minute = dateTime.k.minute, second = dateTime.k.second,
        weekday = dateTime.k.date.dayOfWeek.isoDayNumber
    )
    fun format(zonedDateTime: ZonedDateTime): String = format(zonedDateTime.dateTime)

    private fun render(
        year: Int?, month: Int?, day: Int?,
        hour: Int?, minute: Int?, second: Int?, weekday: Int?
    ): String {
        val sb = StringBuilder()
        var i = 0
        while (i < pattern.length) {
            val c = pattern[i]
            var run = 1
            while (i + run < pattern.length && pattern[i + run] == c) run++
            when (c) {
                'y' -> sb.append(pad(year ?: 0, run))
                'M' -> when {
                    run >= 3 -> sb.append(monthName(month ?: 1, run >= 4))
                    else -> sb.append(pad(month ?: 0, run))
                }
                'd' -> sb.append(pad(day ?: 0, run))
                'H' -> sb.append(pad(hour ?: 0, run))
                'm' -> sb.append(pad(minute ?: 0, run))
                's' -> sb.append(pad(second ?: 0, run))
                'E' -> sb.append(weekdayName(weekday ?: 1, run >= 4))
                else -> repeat(run) { sb.append(c) }
            }
            i += run
        }
        return sb.toString()
    }

    private fun pad(value: Int, width: Int): String = value.toString().padStart(width, '0')

    private fun weekdayName(isoDay: Int, full: Boolean): String =
        if (locale.tag == "zh-CN") {
            if (full) "星期" + "一二三四五六日"[isoDay - 1] else "周" + "一二三四五六日"[isoDay - 1]
        } else {
            val names = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")
            if (full) names[isoDay - 1] else names[isoDay - 1].take(3)
        }

    private fun monthName(month: Int, full: Boolean): String =
        if (locale.tag == "zh-CN") (if (full) "$month 月" else "$month 月")
        else {
            val names = listOf(
                "January", "February", "March", "April", "May", "June",
                "July", "August", "September", "October", "November", "December"
            )
            if (full) names[month - 1] else names[month - 1].take(3)
        }

    companion object {
        fun ofPattern(pattern: String): DateTimeFormatter = DateTimeFormatter(pattern, Locale.ROOT)
        fun ofPattern(pattern: String, locale: Locale): DateTimeFormatter = DateTimeFormatter(pattern, locale)
    }
}

class Date(val time: Long) {
    constructor() : this(nowMillisCompat())
}

class SimpleDateFormat(private val pattern: String, private val locale: Locale) {
    private val formatter = DateTimeFormatter.ofPattern(pattern, locale)
    fun format(date: Date): String {
        val ldt = Instant.ofEpochMilli(date.time).atZone(ZoneId.systemDefault()).dateTime
        return formatter.format(ldt)
    }
}

private fun nowMillisCompat(): Long = Clock.System.now().toEpochMilliseconds()

private fun modDay(seconds: Long): Int = (((seconds % 86400) + 86400) % 86400).toInt()

/** String.format(Locale, …) 的替身：覆盖原工程用到的 %f/%d/%X/%s 规格。 */
/**
 * %x / %X 的无符号语义，与 java.util.Formatter 对齐：
 * Byte 按低 8 位、Short 按低 16 位、Int/Long 负数按补码全宽输出。
 * （直接 toLong().toString(16) 对负数会得到 "-1" 这种错误结果。）
 */
private fun hexText(arg: Any?, upper: Boolean): String {
    val text = when (arg) {
        is Byte -> (arg.toInt() and 0xff).toString(16)
        is Short -> (arg.toInt() and 0xffff).toString(16)
        is Int -> arg.toUInt().toString(16)
        is Long -> arg.toULong().toString(16)
        is Number -> arg.toLong().toString(16)
        else -> arg?.toString() ?: "null"
    }
    return if (upper) text.uppercase() else text
}

fun formatString(locale: Locale, format: String, vararg args: Any?): String {
    val sb = StringBuilder()
    var i = 0
    var argIndex = 0
    val regex = Regex("%(\\d+\\$)?([-+ 0#,]*)(\\d*)(?:\\.(\\d+))?([a-zA-Z%])")
    while (i < format.length) {
        val m = regex.matchAt(format, i)
        if (m == null || m.range.first != i) {
            sb.append(format[i]); i++; continue
        }
        val (pos, flags, width, precision, conv) = m.destructured
        i = m.range.last + 1
        if (conv == "%") { sb.append('%'); continue }
        val idx = if (pos.isNotEmpty()) pos.dropLast(1).toInt() - 1 else argIndex++
        val arg = args.getOrNull(idx)
        val text = when (conv) {
            "f" -> {
                val v = (arg as? Number)?.toDouble() ?: 0.0
                val p = precision.ifEmpty { "6" }.toInt()
                fixed(v, p)
            }
            "d" -> ((arg as? Number)?.toLong() ?: 0L).toString()
            "X" -> hexText(arg, upper = true)
            "x" -> hexText(arg, upper = false)
            "s" -> arg?.toString() ?: "null"
            else -> arg?.toString() ?: "null"
        }
        var out = text
        if (precision.isNotEmpty() && conv == "s") out = out.take(precision.toInt())
        val w = width.ifEmpty { "0" }.toInt()
        if (out.length < w) {
            out = if (flags.contains('0') && conv != "s") out.padStart(w, '0')
            else if (flags.contains('-')) out.padEnd(w, ' ')
            else out.padStart(w, ' ')
        }
        if (flags.contains('+') && conv in listOf("f", "d") && !out.startsWith("-")) out = "+$out"
        sb.append(out)
    }
    return sb.toString()
}

private fun fixed(value: Double, decimals: Int): String {
    if (value.isNaN() || value.isInfinite()) return value.toString()
    var scaled = kotlin.math.round(value * pow10(decimals)).toLong()
    val neg = scaled < 0
    if (neg) scaled = -scaled
    val intPart = scaled / pow10(decimals)
    val fracPart = scaled % pow10(decimals)
    val sb = StringBuilder()
    if (neg) sb.append('-')
    sb.append(intPart)
    if (decimals > 0) sb.append('.').append(fracPart.toString().padStart(decimals, '0'))
    return sb.toString()
}

private fun pow10(n: Int): Long {
    var r = 1L
    repeat(n) { r *= 10 }
    return r
}