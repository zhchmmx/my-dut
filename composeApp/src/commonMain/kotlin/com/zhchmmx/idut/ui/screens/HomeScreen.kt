package com.zhchmmx.idut.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.zhchmmx.idut.data.AuthManager
import com.zhchmmx.idut.data.LoginBus
import com.zhchmmx.idut.data.MessageRepository
import com.zhchmmx.idut.data.ScheduleRepository
import com.zhchmmx.idut.ui.Route
import com.zhchmmx.idut.ui.theme.courseColor
import kotlinx.datetime.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.toLocalDateTime

private data class WebService(val title: String, val url: String)

private val webServices = listOf(
    WebService("教务系统", "http://jxgl.dlut.edu.cn/student/"),
    WebService("办事大厅", "https://ehall.dlut.edu.cn/"),
    WebService("校园门户", "https://portal.dlut.edu.cn/tp/"),
    WebService("玉兰卡", "https://card.m.dlut.edu.cn/"),
    WebService("图书馆", "https://lib.dlut.edu.cn/")
)

@Composable
fun HomeScreen(
    onNavigate: (Route) -> Unit,
    onOpenWeb: (String, String) -> Unit
) {
    val loggedIn by LoginBus.state.collectAsState()
    var unread by remember { mutableStateOf(0) }
    var todayCourses by remember { mutableStateOf<List<ScheduleRepository.Course>>(emptyList()) }
    var currentWeek by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(loggedIn) {
        LoginBus.refresh()
        unread = MessageRepository.cached().count { !it.isRead }
        val cached = ScheduleRepository.cached()
        currentWeek = cached?.currentWeek
        if (cached != null) {
            val today = Clock.System.now()
                .toLocalDateTime(TimeZone.currentSystemDefault()).dayOfWeek.isoDayNumber
            val week = cached.currentWeek
            todayCourses = cached.courses
                .filter { it.weekday == today && (week == null || it.weeksAll || week in it.weeks) }
                .sortedBy { it.startUnit }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                )
            ) {
                Column(Modifier.padding(20.dp)) {
                    Text(
                        if (loggedIn) {
                            "你好，${AuthManager.displayName() ?: AuthManager.studentNumber() ?: "同学"}"
                        } else "My大工",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        if (loggedIn) {
                            buildString {
                                append(AuthManager.studentNumber().orEmpty())
                                currentWeek?.let { append(" · 第 $it 教学周") }
                            }
                        } else "登录后使用课表、成绩、考试与校园卡",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    if (!loggedIn) {
                        Spacer(Modifier.height(8.dp))
                        TextButton(onClick = { onNavigate(Route.Login) }) { Text("立即登录") }
                    }
                }
            }
        }

        if (todayCourses.isNotEmpty()) {
            item {
                Text("今日课程", style = MaterialTheme.typography.titleMedium)
            }
            item {
                Card {
                    Column(Modifier.padding(vertical = 8.dp)) {
                        todayCourses.take(4).forEach { course ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onNavigate(Route.Schedule) }
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(courseColor(course.name))
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(course.name, style = MaterialTheme.typography.bodyLarge)
                                    Text(
                                        listOfNotNull(
                                            "第${course.startUnit}-${course.endUnit}节",
                                            course.room
                                        ).joinToString(" · "),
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

        item {
            Text("常用功能", style = MaterialTheme.typography.titleMedium)
        }
        item {
            val tiles = listOf(
                Triple("课表", Icons.Filled.CalendarMonth, Route.Schedule),
                Triple("成绩", Icons.AutoMirrored.Filled.Assignment, Route.Grades),
                Triple("考试", Icons.Filled.Event, Route.Exams),
                Triple("玉兰卡", Icons.Filled.AccountBalanceWallet, Route.Card),
                Triple("消息", Icons.Filled.Notifications, Route.Messages),
                Triple("设置", Icons.Filled.Settings, Route.Settings)
            )
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                tiles.chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        row.forEach { (title, icon, route) ->
                            Card(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { onNavigate(route) }
                            ) {
                                Column(
                                    Modifier.fillMaxWidth().padding(vertical = 16.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Box {
                                        Icon(
                                            icon,
                                            contentDescription = title,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(28.dp)
                                        )
                                        if (route == Route.Messages && unread > 0) {
                                            Badge(modifier = Modifier.align(Alignment.TopEnd)) {
                                                Text(if (unread > 99) "99+" else unread.toString())
                                            }
                                        }
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text(title, style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Text("校园服务", style = MaterialTheme.typography.titleMedium)
        }
        item {
            Card {
                Column(Modifier.padding(vertical = 4.dp)) {
                    webServices.forEach { service ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenWeb(service.url, service.title) }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Filled.Language,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(service.title, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            }
        }

        item {
            Text(
                "KMP 版 · Android / iOS 共享代码",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
            )
        }
    }
}