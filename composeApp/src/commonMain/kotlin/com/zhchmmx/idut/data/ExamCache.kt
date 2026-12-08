package com.zhchmmx.idut.data

import com.zhchmmx.idut.json.JSONArray
import com.zhchmmx.idut.json.JSONObject
import com.zhchmmx.idut.util.Prefs

/** 考试安排本地缓存：进页面先显示上次结果，网络刷新成功后覆盖。 */
object ExamCache {

    private val prefs = Prefs("exam_cache")
    private const val KEY_JSON = "exam_json"

    fun load(): ExamData? = runCatching {
        val raw = prefs.getString(KEY_JSON, null) ?: return null
        val json = JSONObject(raw)
        val recordsJson = json.getJSONArray("records")
        val records = (0 until recordsJson.length()).map { i ->
            val o = recordsJson.getJSONObject(i)
            ExamRecord(
                courseName = o.getString("courseName"),
                courseCode = o.optString("courseCode").takeIf { it.isNotBlank() },
                examTime = o.getString("examTime"),
                place = o.getString("place"),
                seat = o.optString("seat").takeIf { it.isNotBlank() },
                type = o.optString("type").takeIf { it.isNotBlank() },
                status = o.optString("status").takeIf { it.isNotBlank() },
                remark = o.optString("remark").takeIf { it.isNotBlank() }
            )
        }
        ExamData(
            semesterName = json.optString("semesterName"),
            records = records
        )
    }.getOrNull()

    fun save(data: ExamData) {
        runCatching {
            val json = JSONObject()
            json.put("semesterName", data.semesterName)
            json.put("records", JSONArray().apply {
                data.records.forEach { record ->
                    put(JSONObject()
                        .put("courseName", record.courseName)
                        .put("courseCode", record.courseCode ?: "")
                        .put("examTime", record.examTime)
                        .put("place", record.place)
                        .put("seat", record.seat ?: "")
                        .put("type", record.type ?: "")
                        .put("status", record.status ?: "")
                        .put("remark", record.remark ?: ""))
                }
            })
            prefs.edit().putString(KEY_JSON, json.toString()).apply()
        }
    }
}