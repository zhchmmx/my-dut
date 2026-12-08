package com.zhchmmx.idut.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zhchmmx.idut.data.ScheduleRepository
import com.zhchmmx.idut.data.SessionRefresher
import com.zhchmmx.idut.ui.ErrorBox
import com.zhchmmx.idut.ui.LoadingBox
import com.zhchmmx.idut.ui.ScreenScaffold
import com.zhchmmx.idut.ui.theme.courseColor
import kotlinx.coroutines.launch

private val UnitHeight = 62.dp
private val weekdayNames = listOf("一", "二", "三", "四", "五", "六", "日")

@Composable
fun ScheduleScreen(onBack: () -> Unit, onNeedLogin: () -> Unit) {
    val scope = rememberCoroutineScope()
    var schedule by remember { mutableStateOf(ScheduleRepository.cached()) }
    var loading by remember { mutableStateOf(schedule == null) }
    var error by remember { mutableStateOf<String?>(null) }
    var needLogin by remember { mutableStateOf(false) }
    var week by remember { mutableStateOf(schedule?.currentWeek ?: 1) }

    fun refresh() {
        scope.launch {
            loading = true
            error = null
            needLogin = false
            SessionRefresher.ensure()
            when (val result = ScheduleRepository.load()) {
                is ScheduleRepository.Result.Ok -> {
                    schedule = result.schedule
                    ScheduleRepository.cache(result.schedule)
                    result.schedule.currentWeek?.let { week = it }
                }
                is ScheduleRepository.Result.NeedLogin -> {
                    needLogin = true
                    error = result.message
                }
                is ScheduleRepository.Result.Error -> error = result.message
            }
            loading = false
        }
    }

    LaunchedEffect(Unit) {
        if (schedule == null) refresh()
    }

    ScreenScaffold(
        title = schedule?.semesterName?.let { "课表 · $it" } ?: "课表",
        onBack = onBack,
        actions = {
            IconButton(onClick = { refresh() }) {
                Icon(Icons.Filled.Refresh, contentDescription = "刷新")
            }
        }
    ) { modifier ->
        when {
            loading && schedule == null -> LoadingBox("正在读取课表…", modifier)
            needLogin && schedule == null -> ErrorBox(
                error ?: "请先登录",
                modifier,
                onRetry = onNeedLogin,
                retryLabel = "去登录"
            )
            schedule == null -> ErrorBox(error ?: "课表读取失败", modifier, onRetry = { refresh() })
            else -> {
                val data = schedule!!
                Column(modifier) {
                    if (error != null) {
                        Text(
                            error!!,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                        )
                    }
                    LazyRow(
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items((1..20).toList()) { w ->
                            FilterChip(
                                selected = w == week,
                                onClick = { week = w },
                                label = {
                                    Text(
                                        if (w == data.currentWeek) "第${w}周·本周" else "第${w}周"
                                    )
                                }
                            )
                        }
                    }

                    val maxUnit = maxOf(
                        12,
                        data.courses.maxOfOrNull { it.endUnit } ?: 12
                    )
                    Column(
                        Modifier
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 8.dp, vertical = 8.dp)
                    ) {
                        // 星期表头
                        Row(Modifier.fillMaxWidth()) {
                            Box(Modifier.width(30.dp))
                            weekdayNames.forEach { name ->
                                Box(
                                    Modifier.weight(1f).padding(vertical = 6.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        name,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                        Row(Modifier.fillMaxWidth()) {
                            // 节次列
                            Column(Modifier.width(30.dp)) {
                                for (unit in 1..maxUnit) {
                                    Box(
                                        Modifier.height(UnitHeight).fillMaxWidth(),
                                        contentAlignment = Alignment.TopCenter
                                    ) {
                                        Text(
                                            unit.toString(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(top = 4.dp)
                                        )
                                    }
                                }
                            }
                            // 每天一列，课程按节次偏移摆放
                            for (day in 1..7) {
                                val dayCourses = data.courses.filter { course ->
                                    course.weekday == day &&
                                        (course.weeksAll || week in course.weeks)
                                }
                                Box(Modifier.weight(1f).height(UnitHeight * maxUnit)) {
                                    // 背景网格
                                    Column {
                                        for (unit in 1..maxUnit) {
                                            Box(
                                                Modifier
                                                    .height(UnitHeight)
                                                    .fillMaxWidth()
                                                    .padding(1.dp)
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(
                                                        MaterialTheme.colorScheme.surfaceVariant
                                                            .copy(alpha = 0.35f)
                                                    )
                                            )
                                        }
                                    }
                                    dayCourses.forEach { course ->
                                        val span = course.endUnit - course.startUnit + 1
                                        val color = courseColor(course.name)
                                        Column(
                                            Modifier
                                                .offset(y = UnitHeight * (course.startUnit - 1))
                                                .height(UnitHeight * span)
                                                .fillMaxWidth()
                                                .padding(1.5.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(color.copy(alpha = 0.88f))
                                                .padding(4.dp)
                                        ) {
                                            Text(
                                                course.name,
                                                color = Color.White,
                                                fontSize = 11.sp,
                                                lineHeight = 13.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 4,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (course.room != null) {
                                                Text(
                                                    "@${course.room}",
                                                    color = Color.White.copy(alpha = 0.9f),
                                                    fontSize = 10.sp,
                                                    lineHeight = 12.sp,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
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
    }
}