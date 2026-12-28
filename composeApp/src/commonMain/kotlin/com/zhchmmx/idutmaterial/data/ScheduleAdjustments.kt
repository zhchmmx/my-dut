package com.zhchmmx.idutmaterial.data

import com.zhchmmx.idut.http.Http
import com.zhchmmx.idutmaterial.compat.LocalDate
import com.zhchmmx.idutmaterial.compat.PlatformContext
import com.zhchmmx.idutmaterial.compat.getSharedPreferences
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.*

internal data class ScheduleAdjustments(
    val revision: Int,
    val holidays: List<String>,
    val makeups: List<Makeup>
) {
    data class Makeup(val date: String, val source: String)

    companion object {
        private val urls = listOf(
            "https://cdn.jsdelivr.net/gh/zhchmmx/my-dut@main/schedule-adjustments.json",
            "https://raw.githubusercontent.com/zhchmmx/my-dut/main/schedule-adjustments.json"
        )

        fun parse(raw: String): ScheduleAdjustments? = runCatching {
            val root = Json.parseToJsonElement(raw).jsonObject
            require(root.keys == setOf("revision", "holidays", "makeups"))
            val rules = ScheduleAdjustments(
                root.getValue("revision").jsonPrimitive.int,
                root.getValue("holidays").jsonArray.map { it.jsonPrimitive.content },
                root.getValue("makeups").jsonArray.map {
                    val move = it.jsonObject
                    Makeup(move.getValue("date").jsonPrimitive.content, move.getValue("source").jsonPrimitive.content)
                }
            )
            val dates = rules.holidays + rules.makeups.map { it.date }
            require(rules.revision > 0 && dates.distinct().size == dates.size)
            require(dates.all { it.length == 10 && LocalDate.parse(it).toString() == it })
            require(rules.makeups.all { it.source in rules.holidays })
            rules
        }.getOrNull()

        suspend fun load(context: PlatformContext): ScheduleAdjustments? {
            val prefs = context.getSharedPreferences("schedule_adjustments", 0)
            val cached = prefs.getString("rules", null)?.let { parse(it) }
            val raw = fetch(cached?.revision ?: 0) { url ->
                val response = Http.request(url = url)
                response.body.takeIf { response.code == 200 }
            } ?: return cached
            prefs.edit().putString("rules", raw).apply()
            return parse(raw)
        }

        internal suspend fun fetch(minRevision: Int, request: suspend (String) -> String?): String? {
            for (url in urls) {
                val raw = try {
                    withTimeoutOrNull(2200L) { request(url) }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    null
                } ?: continue
                val rules = parse(raw) ?: continue
                if (rules.revision >= minRevision) return raw
            }
            return null
        }
    }

    // 只对教务系统刚返回的原始课表执行一次。补课从原始周次读取。
    fun applyTo(schedule: ScheduleRepository.Schedule, today: LocalDate): ScheduleRepository.Schedule {
        val current = schedule.currentWeek?.takeIf { it in 1..30 } ?: return schedule
        val first = today.toEpochDay() - (today.dayOfWeek.value - 1) - 7 * (current - 1)
        fun offset(date: String) = (LocalDate.parse(date).toEpochDay() - first).toInt()
        val off = holidays.map(::offset).filter { it in 0 until 210 }.toSet()
        if (off.isEmpty()) return schedule
        val moves = makeups.associate { offset(it.date) to offset(it.source) }
            .filter { (target, source) -> target in 0 until 210 && source in off }
        val replaced = off + moves.keys
        val courses = schedule.courses.flatMap { course ->
            // parseDatum 已将每门课展开为明确的周次集合。
            val remaining = course.weeks.filterNot {
                (it - 1) * 7 + course.weekday - 1 in replaced
            }.toSet()
            buildList {
                if (remaining.isNotEmpty()) add(course.copy(weeks = remaining))
                for ((target, source) in moves) {
                    if (course.weekday == source % 7 + 1 && source / 7 + 1 in course.weeks) {
                        add(course.copy(weekday = target % 7 + 1, weeks = setOf(target / 7 + 1)))
                    }
                }
            }
        }
        val labels = replaced.associateWith { if (it in off) "休" else "补" }
        return schedule.copy(courses = courses, dayLabels = labels)
    }
}
