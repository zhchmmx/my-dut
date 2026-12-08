package com.zhchmmx.idut.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.zhchmmx.idut.data.AcademicKind
import com.zhchmmx.idut.data.AcademicLoadResult
import com.zhchmmx.idut.data.AcademicReader
import com.zhchmmx.idut.data.GradeCourse
import com.zhchmmx.idut.data.GradeData
import com.zhchmmx.idut.json.JSONArray
import com.zhchmmx.idut.json.JSONObject
import com.zhchmmx.idut.ui.ErrorBox
import com.zhchmmx.idut.ui.LoadingBox
import com.zhchmmx.idut.ui.ScreenScaffold
import com.zhchmmx.idut.util.Prefs
import kotlinx.coroutines.launch

private val gradePrefs = Prefs("grade_cache")

private fun cacheGrades(data: GradeData) {
    runCatching {
        val array = JSONArray()
        data.courses.forEach { c ->
            array.put(JSONObject()
                .put("semester", c.semester)
                .put("name", c.name)
                .put("code", c.code ?: "")
                .put("credit", c.credit ?: "")
                .put("score", c.score ?: "")
                .put("gpa", c.gpa ?: "")
                .put("type", c.type ?: ""))
        }
        gradePrefs.edit().putString("grades", array.toString()).apply()
    }
}

private fun cachedGrades(): GradeData? = runCatching {
    val raw = gradePrefs.getString("grades", null) ?: return null
    val array = JSONArray(raw)
    val courses = (0 until array.length()).mapNotNull { i ->
        val o = array.optJSONObject(i) ?: return@mapNotNull null
        GradeCourse(
            semester = o.optString("semester"),
            name = o.optString("name"),
            code = o.optString("code").takeIf { it.isNotBlank() },
            credit = o.optString("credit").takeIf { it.isNotBlank() },
            score = o.optString("score").takeIf { it.isNotBlank() },
            gpa = o.optString("gpa").takeIf { it.isNotBlank() },
            type = o.optString("type").takeIf { it.isNotBlank() }
        )
    }
    GradeData(courses)
}.getOrNull()

@Composable
fun GradeScreen(
    onBack: () -> Unit,
    onNeedLogin: () -> Unit,
    onOpenWeb: (String, String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var data by remember { mutableStateOf(cachedGrades()) }
    var loading by remember { mutableStateOf(data == null) }
    var error by remember { mutableStateOf<String?>(null) }
    var needLogin by remember { mutableStateOf(false) }
    var semester by remember { mutableStateOf<String?>(null) }

    fun refresh() {
        scope.launch {
            loading = true
            error = null
            needLogin = false
            when (val result = AcademicReader.read(AcademicKind.GRADE)) {
                is AcademicLoadResult.Grade -> {
                    data = result.data
                    cacheGrades(result.data)
                }
                is AcademicLoadResult.NeedLogin -> {
                    needLogin = true
                    error = result.message
                }
                is AcademicLoadResult.Error -> error = result.message
                else -> {}
            }
            loading = false
        }
    }

    LaunchedEffect(Unit) {
        if (data == null) refresh()
    }

    ScreenScaffold(
        title = "成绩",
        onBack = onBack,
        actions = {
            IconButton(onClick = { refresh() }) {
                Icon(Icons.Filled.Refresh, contentDescription = "刷新")
            }
        }
    ) { modifier ->
        when {
            loading && data == null -> LoadingBox("正在读取成绩，可能需要十几秒…", modifier)
            needLogin && data == null -> ErrorBox(
                error ?: "请先登录",
                modifier,
                onRetry = onNeedLogin,
                retryLabel = "去登录"
            )
            data == null -> ErrorBox(
                error ?: "成绩读取失败",
                modifier,
                onRetry = { refresh() },
                extraAction = {
                    OutlinedButton(onClick = {
                        onOpenWeb("http://jxgl.dlut.edu.cn/student/for-std/grade/sheet", "成绩网页版")
                    }) { Text("打开网页版") }
                }
            )
            else -> {
                val all = data!!
                val semesters = all.semesters
                val selected = semester ?: "全部"
                val shown = if (selected == "全部") all else GradeData(
                    all.courses.filter { it.semester == selected }
                )
                LazyColumn(
                    modifier = modifier,
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer
                            )
                        ) {
                            Row(
                                Modifier.fillMaxWidth().padding(20.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        "平均学分绩点（5.0 制）",
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                    Text(
                                        shown.gpa?.let {
                                            ((it * 100).toInt() / 100.0).toString()
                                        } ?: "—",
                                        style = MaterialTheme.typography.headlineMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        "${shown.courses.size} 门课程",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    Text(
                                        "计入绩点 ${shown.gpaCredits} 学分",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }
                    }
                    if (error != null) {
                        item {
                            Text(
                                error!!,
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(listOf("全部") + semesters) { s ->
                                FilterChip(
                                    selected = s == selected,
                                    onClick = { semester = if (s == "全部") null else s },
                                    label = { Text(s) }
                                )
                            }
                        }
                    }
                    items(shown.courses) { course ->
                        Card {
                            Row(
                                Modifier.fillMaxWidth().padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(course.name, style = MaterialTheme.typography.bodyLarge)
                                    Text(
                                        listOfNotNull(
                                            course.semester,
                                            course.credit?.let { "$it 学分" },
                                            course.type
                                        ).joinToString(" · "),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    course.score ?: "—",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}