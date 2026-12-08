package com.zhchmmx.idut.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.zhchmmx.idut.data.AcademicKind
import com.zhchmmx.idut.data.AcademicLoadResult
import com.zhchmmx.idut.data.AcademicReader
import com.zhchmmx.idut.data.ExamCache
import com.zhchmmx.idut.data.ExamData
import com.zhchmmx.idut.ui.ErrorBox
import com.zhchmmx.idut.ui.LoadingBox
import com.zhchmmx.idut.ui.ScreenScaffold
import kotlinx.coroutines.launch

@Composable
fun ExamScreen(
    onBack: () -> Unit,
    onNeedLogin: () -> Unit,
    onOpenWeb: (String, String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var data by remember { mutableStateOf(ExamCache.load()) }
    var loading by remember { mutableStateOf(data == null) }
    var error by remember { mutableStateOf<String?>(null) }
    var needLogin by remember { mutableStateOf(false) }

    fun refresh() {
        scope.launch {
            loading = true
            error = null
            needLogin = false
            when (val result = AcademicReader.read(AcademicKind.EXAM)) {
                is AcademicLoadResult.Exam -> {
                    data = result.data
                    ExamCache.save(result.data)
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
        title = data?.semesterName?.let { "考试 · $it" } ?: "考试安排",
        onBack = onBack,
        actions = {
            IconButton(onClick = { refresh() }) {
                Icon(Icons.Filled.Refresh, contentDescription = "刷新")
            }
        }
    ) { modifier ->
        when {
            loading && data == null -> LoadingBox("正在读取考试安排…", modifier)
            needLogin && data == null -> ErrorBox(
                error ?: "请先登录",
                modifier,
                onRetry = onNeedLogin,
                retryLabel = "去登录"
            )
            data == null -> ErrorBox(
                error ?: "考试安排读取失败",
                modifier,
                onRetry = { refresh() },
                extraAction = {
                    OutlinedButton(onClick = {
                        onOpenWeb("http://jxgl.dlut.edu.cn/student/for-std/exam-arrange", "考试网页版")
                    }) { Text("打开网页版") }
                }
            )
            else -> {
                val exams: ExamData = data!!
                if (exams.records.isEmpty()) {
                    ErrorBox("本学期暂无考试安排", modifier, onRetry = { refresh() }, retryLabel = "刷新")
                } else {
                    LazyColumn(
                        modifier = modifier,
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (error != null) {
                            item {
                                Text(
                                    error!!,
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                        items(exams.records) { record ->
                            Card {
                                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                                    Text(
                                        record.courseName,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        record.examTime,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        listOfNotNull(
                                            record.place,
                                            record.seat?.let { "座位 $it" },
                                            record.type,
                                            record.status
                                        ).joinToString(" · "),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (!record.remark.isNullOrBlank()) {
                                        Text(
                                            record.remark!!,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}