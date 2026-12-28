package com.zhchmmx.idutmaterial.data

import com.zhchmmx.idutmaterial.compat.LocalDate
import kotlin.test.*
import kotlinx.coroutines.test.runTest

class ScheduleAdjustmentsTest {
    private val raw = """{"revision":2,"holidays":["2026-05-04"],
        "makeups":[{"date":"2026-05-16","source":"2026-05-04"}]}"""
    private val monday = ScheduleRepository.Course("数学", 1, 1, 2, "A", "王", setOf(1, 3))
    private val saturday = monday.copy(name = "英语", weekday = 6, weeks = setOf(2, 3))
    private val original = ScheduleRepository.Schedule(null, listOf(monday, saturday), 1, "", emptyList())
    private val today = LocalDate.parse("2026-05-06")

    @Test fun moveAcrossWeeks() {
        val result = assertNotNull(ScheduleAdjustments.parse(raw)).applyTo(original, today)
        assertEquals(mapOf(0 to "休", 12 to "补"), result.dayLabels)
        assertEquals(listOf(monday.copy(weeks = setOf(3)), monday.copy(weekday = 6, weeks = setOf(2)),
            saturday.copy(weeks = setOf(3))), result.courses)
    }

    @Test fun rejectInvalidRules() {
        assertNull(ScheduleAdjustments.parse(raw.replace("05-04", "02-30")))
        assertNull(ScheduleAdjustments.parse(raw.replace("05-16", "05-04")))
        assertNull(ScheduleAdjustments.parse(raw.replace("source\":\"2026-05-04", "source\":\"2026-05-05")))
    }

    @Test fun clearAndUnknownWeek() {
        val empty = """{"revision":3,"holidays":[],"makeups":[]}"""
        assertEquals(original, assertNotNull(ScheduleAdjustments.parse(empty)).applyTo(original, today))
        val unknown = original.copy(currentWeek = null)
        assertEquals(unknown, assertNotNull(ScheduleAdjustments.parse(raw)).applyTo(unknown, today))
    }

    @Test fun preferCdnAndRejectStaleData() = runTest {
        val calls = mutableListOf<String>()
        val result = ScheduleAdjustments.fetch(1) { url ->
            calls += url
            if (calls.size == 1) error("offline")
            raw
        }
        assertEquals(raw, result)
        assertTrue(calls.first().startsWith("https://cdn.jsdelivr.net/"))
        assertTrue(calls.last().startsWith("https://raw.githubusercontent.com/"))
        assertNull(ScheduleAdjustments.fetch(3) { raw })
        assertNull(ScheduleAdjustments.fetch(1) { "<html>" })
    }
}
